package gg.fotia.enchantment.pipeline.trigger.impl;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.integration.WorldGuardHook;
import gg.fotia.enchantment.pipeline.EffectPipeline;
import gg.fotia.enchantment.pipeline.trigger.Trigger;
import gg.fotia.enchantment.pipeline.trigger.TriggerContext;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 同一个管道内，进入和离开只读取一次目的地的 WorldGuard 区域。 */
public final class RegionTransitions implements Listener {
    private final Map<UUID, Position> previous = new ConcurrentHashMap<>();
    private final Set<String> subscribed = ConcurrentHashMap.newKeySet();
    private volatile EffectPipeline pipeline;

    public Trigger trigger(String id) {
        return new Trigger() {
            @Override
            public String getId() {
                return id;
            }

            @Override
            public void register(EffectPipeline owner) {
                if (subscribed.isEmpty()) {
                    FotiaEnchantment plugin = owner.getPlugin();
                    WorldGuardHook hook = plugin.getIntegrationManager().getWorldGuardHook();
                    if (hook == null || !hook.isAvailable()) {
                        return;
                    }
                    pipeline = owner;
                    plugin.getServer().getPluginManager().registerEvents(RegionTransitions.this, plugin);
                }
                subscribed.add(id);
            }

            @Override
            public void unregister() {
                if (subscribed.remove(id) && subscribed.isEmpty()) {
                    pipeline = null;
                    HandlerList.unregisterAll(RegionTransitions.this);
                    previous.clear();
                }
            }
        };
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        EffectPipeline owner = pipeline;
        Location from = event.getFrom();
        Location to = event.getTo();
        if (owner == null || to == null || !event.hasChangedBlock()) {
            return;
        }
        WorldGuardHook hook = owner.getPlugin().getIntegrationManager().getWorldGuardHook();
        if (hook == null || !hook.isAvailable()) {
            return;
        }
        UUID id = event.getPlayer().getUniqueId();
        Position cached = previous.get(id);
        Set<String> before = cached != null && cached.matches(from) ? cached.ids() : hook.getRegionIds(from);
        Set<String> after = hook.getRegionIds(to);
        previous.put(id, new Position(to, after));
        if (before.equals(after)) {
            return;
        }
        int entered = differenceSize(after, before);
        dispatch(owner, event, "EXIT_REGION", before.size() - after.size() + entered, after.size());
        dispatch(owner, event, "ENTER_REGION", entered, after.size());
    }

    static int differenceSize(Set<String> current, Set<String> previous) {
        int count = 0;
        for (String id : current) {
            if (!previous.contains(id)) {
                count++;
            }
        }
        return count;
    }

    private void dispatch(EffectPipeline owner, PlayerMoveEvent event, String id, int count, int current) {
        if (count <= 0 || !subscribed.contains(id)) {
            return;
        }
        Player player = event.getPlayer();
        owner.execute(TriggerContext.builder().player(player).event(event)
                .item(player.getInventory().getItemInMainHand())
                .value(count).altValue(current).triggerId(id).build());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        previous.remove(event.getPlayer().getUniqueId());
    }

    private record Position(UUID world, int x, int y, int z, Set<String> ids) {
        Position(Location location, Set<String> ids) {
            this(location.getWorld().getUID(), location.getBlockX(), location.getBlockY(),
                    location.getBlockZ(), Set.copyOf(ids));
        }

        boolean matches(Location location) {
            return x == location.getBlockX() && y == location.getBlockY() && z == location.getBlockZ()
                    && world.equals(location.getWorld().getUID());
        }
    }
}
