package gg.fotia.enchantment.pipeline.effect.impl;

import gg.fotia.enchantment.mining.BlockOperations;
import gg.fotia.enchantment.compat.BukkitAttributes;
import gg.fotia.enchantment.compat.BukkitRegistryCompat;
import gg.fotia.enchantment.pipeline.effect.Effect;
import gg.fotia.enchantment.pipeline.effect.TargetSelector;
import gg.fotia.enchantment.pipeline.effect.ProjectileHoming;
import gg.fotia.enchantment.pipeline.effect.EffectContext;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Locale;

/**
 * 对标目录效果实现。
 *
 * <p>目录 ID 形如 TARGET_DAMAGE_ADD、AREA_EXPLOSION。前缀决定作用对象或形状，
 * 后缀决定动作。所有 ID 都进入同一套执行器，保持配置可解析、可测试。</p>
 */
public class CatalogEffect implements Effect {

    private static final List<String> TARGET_PREFIXES = List.of(
            "NEARBY_ENEMY", "NEARBY_ALLY", "HELD_ITEM", "TARGET_ITEM", "INVENTORY",
            "PROJECTILE", "TARGET", "SPHERE", "BLOCK", "AREA", "LINE", "DROP", "SELF");

    private final String id;
    private final Parts parts;

    public CatalogEffect(String id) {
        this.id = id == null ? "" : id.toUpperCase(Locale.ROOT);
        this.parts = parse(this.id);
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public boolean isBlockOperation() {
        return parts != null && !isLivingOperation(parts.operation()) && !isItemOperation(parts.operation());
    }

    @Override
    public void execute(EffectContext context) {
        if (parts == null || context == null || context.getTriggerContext() == null) {
            return;
        }

        if (isLivingOperation(parts.operation())) {
            livingOperation(parts, context);
            return;
        }
        if (isItemOperation(parts.operation())) {
            ItemOperations.execute(parts.target(), parts.operation(), context);
            return;
        }
        BlockOperations.execute(parts.target(), parts.operation(), context);
    }

    private static Parts parse(String id) {
        for (String prefix : TARGET_PREFIXES) {
            String marker = prefix + "_";
            if (id.startsWith(marker)) {
                return new Parts(prefix, id.substring(marker.length()));
            }
        }
        return null;
    }

    private static boolean isLivingOperation(String op) {
        return switch (op) {
            case "DAMAGE_ADD", "DAMAGE_MULTIPLY", "DAMAGE_REDUCE", "TRUE_DAMAGE", "HEAL",
                    "LIFESTEAL", "ABSORB", "BLEED", "POISON", "WITHER", "BURN", "FREEZE",
                    "EXECUTE", "REFLECT", "SHIELD", "ARMOR_PIERCE", "CRIT_BOOST", "DAMAGE_CAP",
                    "PUSH", "PULL", "KNOCKUP", "TELEPORT", "DASH", "BLINK", "HOMING",
                    "ROOT", "STUN", "SILENCE", "SLOW", "SPEED", "GRAVITY", "GLIDE_BOOST",
                    "SAFE_FALL", "SWAP_POSITION", "ROTATE", "VORTEX" -> true;
            default -> false;
        };
    }

    private static boolean isItemOperation(String op) {
        return switch (op) {
            case "REPAIR", "DAMAGE", "DUPLICATE", "CONSUME", "TRANSFORM", "ADD_LORE",
                    "SET_NAME", "SET_MODEL", "ADD_ENCHANT", "REMOVE_ENCHANT",
                    "TRANSFER_ENCHANT", "AUTO_SMELT", "AUTO_PICKUP", "MULTIPLY_DROPS",
                    "FILTER_DROPS", "TELEKINESIS" -> true;
            default -> false;
        };
    }

    private static void livingOperation(Parts parts, EffectContext context) {
        Player player = context.getTriggerContext().getPlayer();
        if (player == null) {
            return;
        }
        if ("HOMING".equals(parts.operation()) && "PROJECTILE".equals(parts.target())) {
            ProjectileHoming.apply(context, context.getTriggerContext().getTarget());
            return;
        }
        double value = context.amount(1);
        if ("VORTEX".equals(parts.operation())) {
            List<LivingEntity> nearby = TargetSelector.nearby(context, player.getLocation(),
                    "NEARBY_ENEMY".equals(parts.target()) ? parts.target() : "ALL", 6);
            if (nearby.isEmpty()) context.skip();
            for (LivingEntity entity : nearby) pullTo(entity, player.getLocation(), value);
            return;
        }
        if ("TARGET".equals(parts.target()) && "DAMAGE_ADD".equals(parts.operation())
                && context.parameters().containsKey("chain-targets")) {
            double falloff = Math.clamp(context.getDoubleParam("chain-falloff", 1), 0, 1);
            for (LivingEntity entity : TargetSelector.chain(context, context.getTriggerContext().getTarget())) {
                damage(entity, value, player);
                value *= falloff;
            }
            return;
        }
        List<LivingEntity> targets = TargetSelector.resolve(parts.target(), context);
        if (targets.isEmpty()) {
            context.skip();
            return;
        }
        // 修改的是同一个伤害事件，即使附近存在多个目标也只能结算一次。
        switch (parts.operation()) {
            case "DAMAGE_MULTIPLY" -> { multiplyDamageEvent(context, value); return; }
            case "DAMAGE_REDUCE" -> { reduceDamageEvent(context, value); return; }
            case "DAMAGE_CAP" -> { capDamageEvent(context, value); return; }
            case "HOMING" -> { ProjectileHoming.apply(context, targets.getFirst()); return; }
        }
        int duration = context.getIntParam("duration", 100);
        int amplifier = context.getIntParam("amplifier", Math.max(0, (int) value - 1));

        for (LivingEntity entity : targets) {
            if (entity == null || entity.isDead()) {
                continue;
            }
            switch (parts.operation()) {
                case "DAMAGE_ADD", "TRUE_DAMAGE", "ARMOR_PIERCE", "CRIT_BOOST" -> damage(entity, Math.max(0, value), player);
                case "HEAL" -> heal(entity, value);
                case "LIFESTEAL" -> heal(player, Math.max(0, value));
                case "ABSORB" -> entity.setAbsorptionAmount(Math.max(entity.getAbsorptionAmount(), value));
                case "SHIELD" -> context.getPlugin().getEffectPipeline().getTimedEffects().shield(context, entity, value);
                case "BLEED" -> context.getPlugin().getEffectPipeline().getTimedEffects().bleed(context, entity, Math.max(1, value));
                case "POISON" -> potion(entity, "poison", duration, amplifier);
                case "WITHER" -> potion(entity, "wither", duration, amplifier);
                case "BURN" -> entity.setFireTicks(Math.max(entity.getFireTicks(), Math.max(1, duration)));
                case "FREEZE" -> entity.setFreezeTicks(Math.max(entity.getFreezeTicks(), Math.max(1, duration)));
                case "EXECUTE" -> {
                    if (entity.getHealth() <= Math.max(1, value)) {
                        damage(entity, entity.getHealth() + 100.0D, player);
                    }
                }
                case "REFLECT" -> {
                    if (context.getTriggerContext().getTarget() != null) {
                        damage(context.getTriggerContext().getTarget(), Math.max(0, value), player);
                    }
                }
                case "PUSH" -> pushAway(entity, player.getLocation(), value);
                case "PULL" -> pullTo(entity, player.getLocation(), value);
                case "KNOCKUP" -> entity.setVelocity(entity.getVelocity().setY(Math.max(value, 0.5D)));
                case "TELEPORT", "BLINK" -> entity.teleportAsync(offsetLocation(player.getLocation(), context));
                case "DASH", "GLIDE_BOOST" -> entity.setVelocity(player.getLocation().getDirection().normalize().multiply(Math.max(0.1D, value)));
                case "ROOT", "STUN" -> potion(entity, "slowness", duration, Math.max(amplifier, 4));
                case "SILENCE" -> entity.addScoreboardTag("fotia:silenced");
                case "SLOW" -> potion(entity, "slowness", duration, amplifier);
                case "SPEED" -> potion(entity, "speed", duration, amplifier);
                case "GRAVITY" -> potion(entity, "levitation", duration, 0);
                case "SAFE_FALL" -> entity.setFallDistance(0);
                case "SWAP_POSITION" -> swap(player, entity);
                case "ROTATE" -> rotate(entity, value);
                default -> {
                }
            }
        }
    }

    private static void damage(LivingEntity entity, double amount, Entity source) {
        if (amount > 0) {
            entity.damage(amount, source);
        }
    }

    private static void multiplyDamageEvent(EffectContext context, double multiplier) {
        if (context.getTriggerContext().getEvent() instanceof EntityDamageEvent event) {
            event.setDamage(Math.max(0, event.getDamage() * multiplier));
        }
    }

    private static void reduceDamageEvent(EffectContext context, double value) {
        if (context.getTriggerContext().getEvent() instanceof EntityDamageEvent event) {
            double amount = value <= 1.0D ? event.getDamage() * value : value;
            event.setDamage(Math.max(0, event.getDamage() - amount));
        }
    }

    private static void capDamageEvent(EffectContext context, double value) {
        if (context.getTriggerContext().getEvent() instanceof EntityDamageEvent event) {
            event.setDamage(Math.min(event.getDamage(), Math.max(0, value)));
        }
    }

    private static void heal(LivingEntity entity, double amount) {
        double max = BukkitAttributes.maxHealthValue(entity);
        entity.setHealth(Math.min(max, Math.max(0, entity.getHealth() + amount)));
    }

    private static void potion(LivingEntity entity, String potion, int duration, int amplifier) {
        NamespacedKey key = NamespacedKey.minecraft(potion.toLowerCase(Locale.ROOT));
        PotionEffectType type = BukkitRegistryCompat.potionEffect(key);
        if (type != null) {
            entity.addPotionEffect(new PotionEffect(type, Math.max(1, duration), Math.max(0, amplifier), true, true, true));
        }
    }

    private static void pushAway(LivingEntity entity, Location from, double power) {
        Vector vector = entity.getLocation().toVector().subtract(from.toVector());
        if (vector.lengthSquared() == 0) {
            vector = from.getDirection();
        }
        entity.setVelocity(vector.normalize().multiply(Math.max(0.1D, power)));
    }

    private static void pullTo(LivingEntity entity, Location to, double power) {
        Vector vector = to.toVector().subtract(entity.getLocation().toVector());
        if (vector.lengthSquared() > 0) {
            entity.setVelocity(vector.normalize().multiply(Math.max(0.1D, power)));
        }
    }

    private static Location offsetLocation(Location base, EffectContext context) {
        return base.clone().add(base.getDirection().normalize().multiply(context.getDoubleParam("distance", 4.0D)));
    }

    private static void swap(Player player, LivingEntity entity) {
        Location playerLocation = player.getLocation();
        Location entityLocation = entity.getLocation();
        player.teleportAsync(entityLocation);
        entity.teleportAsync(playerLocation);
    }

    private static void rotate(LivingEntity entity, double degrees) {
        Location location = entity.getLocation();
        location.setYaw(location.getYaw() + (float) degrees);
        entity.teleportAsync(location);
    }

    private record Parts(String target, String operation) {
    }
}
