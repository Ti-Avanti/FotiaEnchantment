package gg.fotia.enchantment.pipeline.effect;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.pipeline.MaterialFilter;
import gg.fotia.enchantment.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDropItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** 破坏阶段只登记动作，等原版和保护插件确认真实掉落后按顺序修改同一批物品。 */
public final class DropActions implements Listener {
    private final FotiaEnchantment plugin;
    private final Map<Key, Pending> waiting = new ConcurrentHashMap<>();

    public DropActions(FotiaEnchantment plugin) {
        this.plugin = plugin;
    }

    public void register() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void clear() {
        waiting.clear();
    }

    public void shutdown() {
        HandlerList.unregisterAll(this);
        clear();
    }

    public static void modify(EffectContext context, Consumer<ItemStack> change) {
        submit(context, new Operation(MaterialFilter.items(context.parameters()), change, null, false));
    }

    public static void afterDrop(EffectContext context, Consumer<ItemStack> change) {
        submit(context, new Operation(MaterialFilter.items(context.parameters()), change, null, true));
    }

    public static void pickup(EffectContext context) {
        submit(context, new Operation(MaterialFilter.items(context.parameters()), null,
                context.getExtraParam("overflow", "DROP"), true));
    }

    private static void submit(EffectContext context, Operation op) {
        var trigger = context.getTriggerContext();
        Player player = trigger.getPlayer();
        Event event = trigger.getEvent();
        Material type = trigger.getEventBlockType();
        MaterialFilter blocks = MaterialFilter.blocks(context.parameters());
        if (type == null ? blocks.hasWhitelist() : !blocks.accepts(type)) {
            context.skip();
            return;
        }
        DropActions drops = context.getPlugin().getEffectPipeline().getDrops();
        if (event instanceof BlockBreakEvent block) {
            if (!block.isDropItems() || block.isCancelled()) {
                context.skip();
                return;
            }
            drops.enqueue(block, op);
        } else if (!drops.apply(event, player, op)) {
            context.skip();
        }
    }

    private void enqueue(BlockBreakEvent event, Operation op) {
        Key key = new Key(event.getPlayer().getUniqueId(), event.getBlock().getLocation());
        Pending pending = waiting.get(key);
        if (pending == null || pending.event != event) {
            Pending batch = new Pending(event, event.getBlock().getType(), new ArrayList<>());
            waiting.put(key, batch);
            SchedulerUtils.runTaskLater(plugin, () -> waiting.remove(key, batch), 2);
            pending = batch;
        }
        pending.operations.add(op);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDrops(BlockDropItemEvent event) {
        if (waiting.isEmpty()) return;
        Pending batch = waiting.remove(new Key(event.getPlayer().getUniqueId(), event.getBlock().getLocation()));
        if (batch == null || batch.event.isCancelled() || !batch.event.isDropItems()
                || batch.material != event.getBlockState().getType()) return;
        for (Operation op : batch.operations) {
            try {
                apply(event, event.getPlayer(), op);
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("处理方块掉落失败: " + ex.getMessage());
            }
        }
    }

    private boolean apply(Event event, Player player, Operation op) {
        if (event instanceof BlockDropItemEvent block) {
            boolean changed = false;
            var iterator = block.getItems().iterator();
            while (iterator.hasNext()) {
                Item item = iterator.next();
                if (!op.matches(item.getItemStack())) continue;
                if (op.deferred()) {
                    scheduleInventoryChange(player, item, block, op);
                    changed = true;
                } else {
                    ItemStack stack = item.getItemStack().clone();
                    op.change.accept(stack);
                    if (stack.isEmpty()) iterator.remove();
                    else item.setItemStack(stack);
                    changed = true;
                }
            }
            return changed;
        }
        if (event instanceof PlayerHarvestBlockEvent harvest) {
            return modifyList(player, harvest.getItemsHarvested(), harvest.getHarvestedBlock().getLocation(),
                    harvest, op);
        }
        if (event instanceof EntityDeathEvent death && !(death instanceof PlayerDeathEvent)
                && Bukkit.isOwnedByCurrentRegion(death.getEntity())) {
            return modifyList(player, death.getDrops(), death.getEntity().getLocation(), death, op);
        }
        Item item = switch (event) {
            case PlayerDropItemEvent drop -> drop.getItemDrop();
            case EntityDropItemEvent drop -> drop.getItemDrop();
            case PlayerFishEvent fish when fish.getState() == PlayerFishEvent.State.CAUGHT_FISH
                    && fish.getCaught() instanceof Item caught -> caught;
            default -> null;
        };
        if (item == null || !op.matches(item.getItemStack())) return false;
        if (op.deferred()) {
            scheduleInventoryChange(player, item, event, op);
        } else {
            ItemStack stack = item.getItemStack().clone();
            op.change.accept(stack);
            if (stack.isEmpty()) item.remove();
            else item.setItemStack(stack);
        }
        return true;
    }

    private boolean modifyList(Player player, List<ItemStack> items, Location location, Event event, Operation op) {
        boolean changed = false;
        var iterator = items.listIterator();
        while (iterator.hasNext()) {
            ItemStack stack = iterator.next();
            if (!op.matches(stack)) continue;
            ItemStack copy = stack.clone();
            if (op.deferred()) {
                iterator.remove();
                SchedulerUtils.runAtLocation(plugin, location, () -> {
                    if (event instanceof Cancellable cancelled && cancelled.isCancelled()) return;
                    if (!Bukkit.isOwnedByCurrentRegion(player) || !player.isOnline()
                            || !player.getWorld().equals(location.getWorld())) {
                        location.getWorld().dropItemNaturally(location, copy);
                    } else if (op.pickup()) {
                        Location destination = op.atPlayer() ? player.getLocation() : location;
                        for (ItemStack remaining : player.getInventory().addItem(copy).values()) {
                            destination.getWorld().dropItemNaturally(destination, remaining);
                        }
                    } else {
                        try {
                            op.change.accept(copy);
                        } finally {
                            if (!copy.isEmpty()) location.getWorld().dropItemNaturally(location, copy);
                        }
                    }
                });
            } else {
                op.change.accept(copy);
                if (copy.isEmpty()) iterator.remove();
                else iterator.set(copy);
            }
            changed = true;
        }
        return changed;
    }

    private void scheduleInventoryChange(Player player, Item item, Event event, Operation op) {
        // 等待物品实体真正生成。事件取消、已被其他插件移除或已被拾取时不再发放。
        SchedulerUtils.runEntityTask(plugin, player, () -> {
            if (event instanceof Cancellable cancelled && cancelled.isCancelled()
                    || !player.isOnline() || !Bukkit.isOwnedByCurrentRegion(item) || !item.isValid()
                    || !item.getWorld().equals(player.getWorld())) return;
            ItemStack stack = item.getItemStack();
            if (!op.matches(stack)) return;
            if (!op.pickup()) {
                ItemStack copy = stack.clone();
                op.change.accept(copy);
                if (!copy.equals(stack)) item.setItemStack(copy);
                return;
            }
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(stack.clone());
            if (overflow.isEmpty()) {
                item.remove();
            } else {
                ItemStack remaining = overflow.values().iterator().next();
                item.setItemStack(remaining);
                if (op.atPlayer()) item.teleportAsync(player.getLocation());
            }
        });
    }

    private record Key(UUID player, Location location) {}
    private record Pending(BlockBreakEvent event, Material material, List<Operation> operations) {}
    private record Operation(MaterialFilter filter, Consumer<ItemStack> change, String overflow, boolean deferred) {
        boolean matches(ItemStack item) {
            return item != null && !item.isEmpty() && filter.accepts(item.getType());
        }

        boolean pickup() {
            return change == null;
        }

        boolean atPlayer() {
            return "PLAYER".equalsIgnoreCase(overflow);
        }
    }
}
