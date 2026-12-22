package gg.fotia.enchantment.mining;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.mining.BlockCursor.Offset;
import gg.fotia.enchantment.mining.BlockCursor.Shape;
import gg.fotia.enchantment.pipeline.MaterialFilter;
import gg.fotia.enchantment.pipeline.effect.EffectContext;
import gg.fotia.enchantment.pipeline.effect.TargetSelector;
import gg.fotia.enchantment.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.util.Vector;

import java.util.Locale;

/** 所有方块动作通过同一套筛选、权限、分批和重入保护。任务跟随玩家所在区域执行。 */
public final class BlockOperations {
    private static final ThreadLocal<Boolean> APPLYING = new ThreadLocal<>();

    private BlockOperations() {}

    public static boolean isApplying() {
        return Boolean.TRUE.equals(APPLYING.get());
    }

    public static void execute(String scope, String operation, EffectContext context) {
        if (isApplying()) {
            context.skip();
            return;
        }
        var trigger = context.getTriggerContext();
        Player player = trigger.getPlayer();
        Block base = trigger.getEventBlock();
        if (base == null && player != null) {
            base = player.getTargetBlockExact(Math.clamp(context.getIntParam("distance", 6), 1, 64));
        }
        if (base == null || player == null || !Bukkit.isOwnedByCurrentRegion(base)
                || !base.getWorld().equals(player.getWorld()) || context.getPlugin() == null
                || "VEIN".equals(scope) && !(trigger.getEvent() instanceof BlockBreakEvent)) {
            context.skip();
            return;
        }

        Shape shape = "AREA".equals(scope)
                ? Shape.valueOf(context.getExtraParam("shape", "CUBE").trim().toUpperCase(Locale.ROOT))
                : Shape.valueOf(scope);
        Job job = new Job(context, operation, base, shape);
        if (!job.eligible()) {
            context.skip();
            return;
        }
        if (trigger.getEvent() instanceof BlockBreakEvent || trigger.getEvent() instanceof BlockDropItemEvent
                || "BREAK".equals(operation) && trigger.getEvent() instanceof Cancellable) {
            job.schedule();
        } else if (!job.step()) {
            context.skip();
        }
    }

    private static final class Job {
        private final EffectContext context;
        private final FotiaEnchantment plugin;
        private final long generation;
        private final Player player;
        private final Block base;
        private final World world;
        private final BlockData original;
        private final String operation;
        private final BlockCursor cursor;
        private final MaterialFilter filter;
        private final boolean same;
        private final boolean vein;
        private final boolean requireTool;
        private final boolean naturalOnly;
        private final boolean brokenCenter;
        private final int maxBlocks;
        private final int perTick;
        private final int checksPerTick;
        private final int maxWaitTicks;
        private final int reserve;
        private final int heldSlot;
        private final ItemStack tool;
        private final Material replacement;
        private int processed;
        private int waitTicks;

        Job(EffectContext context, String operation, Block base, Shape shape) {
            this.context = context;
            this.operation = operation;
            this.plugin = context.getPlugin();
            generation = plugin.getEffectPipeline().generation();
            player = context.getTriggerContext().getPlayer();
            this.base = base;
            world = base.getWorld();
            var event = context.getTriggerContext().getEvent();
            brokenCenter = event instanceof BlockBreakEvent || event instanceof BlockDropItemEvent;
            original = event instanceof BlockDropItemEvent drop ? drop.getBlockState().getBlockData() : base.getBlockData();
            vein = shape == Shape.VEIN;
            filter = MaterialFilter.blocks(context.parameters());
            same = context.getBooleanParam("same-material", vein);
            requireTool = context.getBooleanParam("require-correct-tool", false);
            naturalOnly = context.getBooleanParam("skip-player-placed", false);
            reserve = Math.max(0, context.getIntParam("durability-reserve", 0));
            heldSlot = player.getInventory().getHeldItemSlot();
            tool = normalized(player.getInventory().getItemInMainHand());

            YamlConfiguration config = plugin.getConfigManager().getMainConfig();
            int maxRadius = Math.clamp(config.getInt("mining.range.max-radius", 8), 1, 32);
            int maxDepth = Math.clamp(config.getInt("mining.range.max-depth", 32), 1, 128);
            int limit = Math.clamp(config.getInt("mining.range.max-blocks", 512), 1, 4096);
            perTick = Math.clamp(config.getInt("mining.range.blocks-per-tick", 32), 1, 256);
            checksPerTick = Math.clamp(config.getInt("mining.range.checks-per-tick", 512), 1, 4096);
            maxWaitTicks = Math.clamp(config.getInt("mining.range.max-wait-ticks", 20), 0, 200);
            int radius = Math.clamp(context.getIntParam("radius", 2), 0, maxRadius);
            int depth = Math.clamp(context.getIntParam("depth", radius * 2 + 1), 1, maxDepth);
            maxBlocks = Math.clamp(context.getIntParam("max-blocks", vein ? 16 : limit), 0, limit);
            BlockFace face = player.getLocation().getPitch() > 45 ? BlockFace.DOWN
                    : player.getLocation().getPitch() < -45 ? BlockFace.UP : player.getFacing();
            cursor = new BlockCursor(shape, radius, depth, face);
            String material = context.getExtraParam("material", context.getExtraParam("block"));
            replacement = material == null ? null : Material.getMaterial(MaterialFilter.normalize(material));
        }

        boolean eligible() {
            if (maxBlocks == 0 || brokenCenter && "BREAK".equals(operation) && cursor.isSingle()
                    || vein && (!filter.accepts(original.getMaterial()) || !same && !filter.hasWhitelist())) {
                return false;
            }
            if (cursor.isSingle() && !filter.accepts(original.getMaterial())) return false;
            if (brokenCenter && !BlockProtection.allowed(plugin, player, base, true)) return false;
            if (naturalOnly && plugin.getNaturalOreTracker().isPlayerPlacedOre(base.getLocation(), original.getMaterial())) {
                return false;
            }
            return !"REPLANT".equals(operation) || !brokenCenter || CropOperations.canReplant(context, original, replacement);
        }

        void schedule() {
            SchedulerUtils.runEntityTaskLater(plugin, player, this::step, 1);
        }

        boolean step() {
            if (!plugin.getEffectPipeline().isActive(generation) || !player.isOnline() || player.isDead()
                    || !player.getWorld().equals(world)
                    || context.getTriggerContext().getEvent() instanceof Cancellable event && event.isCancelled()
                    || !BlockProtection.loaded(world, base.getX(), base.getY(), base.getZ())
                    || brokenCenter && processed == 0 && base.getType() == original.getMaterial()) return false;
            if (!validTool(player.getInventory().getItemInMainHand())) return false;
            int before = processed;
            int checked = 0;
            boolean harvest = "BREAK".equals(operation) || "REPLANT".equals(operation);
            int batch = Math.min(perTick, maxBlocks - processed);
            if (harvest) {
                batch = plugin.getEffectPipeline().beginMiningBatch(player, batch);
                if (batch == 0) {
                    // 持续过载时终止任务，避免待执行的挖掘不断积压。
                    if (++waitTicks > maxWaitTicks) return false;
                    schedule();
                    return true;
                }
                waitTicks = 0;
            }
            APPLYING.set(true);
            try {
                while (cursor.hasNext() && processed < maxBlocks && processed - before < batch && checked++ < checksPerTick) {
                    Offset offset = cursor.next();
                    if (offset == null || brokenCenter && offset.equals(Offset.CENTER)
                            && !"REPLANT".equals(operation) && !"REPLACE".equals(operation) && !"PLACE".equals(operation)) {
                        continue;
                    }
                    int x = base.getX() + offset.x(), y = base.getY() + offset.y(), z = base.getZ() + offset.z();
                    if (!BlockProtection.loaded(world, x, y, z)) continue;
                    Block block = world.getBlockAt(x, y, z);
                    boolean center = brokenCenter && offset.equals(Offset.CENTER);
                    if (center && !block.isEmpty()) continue;
                    Material type = center ? original.getMaterial() : block.getType();
                    if (same && type != original.getMaterial() || !filter.accepts(type)) continue;
                    boolean breaking = "BREAK".equals(operation);
                    if (breaking && (block.isEmpty() || block.isLiquid() || type.getHardness() < 0)) continue;
                    if (naturalOnly && plugin.getNaturalOreTracker().isPlayerPlacedOre(block)) continue;
                    ItemStack current = player.getInventory().getItemInMainHand();
                    if (processed > before && (breaking || brokenCenter || "REPLANT".equals(operation))
                            && !validTool(current)) break;
                    if (requireTool && !correctTool(center ? original : block.getBlockData(), current)) continue;
                    if (!BlockProtection.allowed(plugin, player, block, breaking)) continue;
                    if (apply(block, center)) {
                        processed++;
                        cursor.expand(offset);
                    }
                }
            } finally {
                APPLYING.remove();
                if (harvest) plugin.getEffectPipeline().endMiningBatch();
            }
            if (cursor.hasNext() && processed < maxBlocks && validTool(player.getInventory().getItemInMainHand())) {
                schedule();
                return true;
            }
            return processed > before;
        }

        // isPreferredTool 在不要求工具即可掉落的方块上也返回 true，例如用镐挖泥土。
        private static boolean correctTool(BlockData data, ItemStack item) {
            if (item.isEmpty()) return false;
            return data.requiresCorrectToolForDrops() ? data.isPreferredTool(item) : data.getDestroySpeed(item, false) > 1;
        }

        private boolean validTool(ItemStack current) {
            if (heldSlot != player.getInventory().getHeldItemSlot() || current.getType() != tool.getType()
                    || !tool.isSimilar(normalized(current))) return false;
            if (reserve <= 0 || !(current.getItemMeta() instanceof Damageable damage) || damage.isUnbreakable()) return true;
            int max = damage.hasMaxDamage() ? damage.getMaxDamage() : current.getType().getMaxDurability();
            return max <= 0 || max - damage.getDamage() > reserve;
        }

        private static ItemStack normalized(ItemStack input) {
            ItemStack copy = input.clone();
            if (copy.hasItemMeta() && copy.getItemMeta() instanceof Damageable damage && damage.hasDamage()) {
                damage.setDamage(0);
                copy.setItemMeta(damage);
            }
            return copy;
        }

        private boolean apply(Block block, boolean center) {
            return switch (operation) {
                case "BREAK" -> player.breakBlock(block);
                case "PLACE", "REPLACE" -> place(block, replacement == null ? Material.STONE : replacement);
                case "AGE_CROP" -> CropOperations.grow(context, player, block);
                case "REPLANT" -> CropOperations.replant(context, player, block,
                        center ? original : block.getBlockData(), replacement);
                case "TILL" -> place(block, Material.FARMLAND);
                case "MELT" -> (block.getType() == Material.ICE || block.getType() == Material.PACKED_ICE
                        || block.getType() == Material.BLUE_ICE) && place(block, Material.WATER);
                case "FREEZE_WATER" -> block.getType() == Material.WATER && place(block, Material.ICE);
                case "LIGHTNING" -> {
                    world.strikeLightningEffect(block.getLocation().add(0.5, 0, 0.5));
                    yield true;
                }
                case "EXPLOSION" -> world.createExplosion(block.getLocation(),
                        (float) Math.clamp(context.getDoubleParam("power", context.amount(2)), 0, 16),
                        false, context.getBooleanParam("break-blocks", false), player);
                case "SHOCKWAVE" -> shockwave(block);
                default -> false;
            };
        }

        private boolean place(Block block, Material material) {
            return material.isBlock() && BlockProtection.place(plugin, player, block, material.createBlockData(), material);
        }

        private boolean shockwave(Block block) {
            var center = block.getLocation();
            world.spawnParticle(Particle.EXPLOSION, center, 1);
            double power = context.amount(1);
            for (LivingEntity entity : TargetSelector.nearby(context, center, "ALL", 4)) {
                Vector vector = entity.getLocation().toVector().subtract(center.toVector());
                if (vector.lengthSquared() > 0) entity.setVelocity(vector.normalize().multiply(Math.max(0.1, power)));
                entity.damage(Math.max(0.5, power), player);
            }
            return true;
        }
    }
}
