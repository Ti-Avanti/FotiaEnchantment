package gg.fotia.enchantment.pipeline.effect;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.compat.BukkitAttributes;
import gg.fotia.enchantment.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TimedEffects {
    private final FotiaEnchantment plugin;
    private final NamespacedKey shieldKey;
    private final Map<UUID, Shield> shields = new ConcurrentHashMap<>();
    private final ThreadLocal<Boolean> secondaryDamage = new ThreadLocal<>();

    public TimedEffects(FotiaEnchantment plugin) {
        this.plugin = plugin;
        shieldKey = new NamespacedKey(plugin, "temporary_shield");
    }

    public boolean isSecondaryDamage() {
        return Boolean.TRUE.equals(secondaryDamage.get());
    }

    public void bleed(EffectContext context, LivingEntity target, double damage) {
        if (isSecondaryDamage() || damage <= 0 || !Double.isFinite(damage)) {
            context.skip();
            return;
        }
        int duration = Math.clamp(context.getIntParam("duration", 1), 1, 1200);
        int interval = Math.clamp(context.getIntParam("interval", 20), 1, 1200);
        pulse(context.getTriggerContext().getPlayer(), target, damage, duration, interval,
                plugin.getEffectPipeline().generation());
    }

    private void pulse(Player source, LivingEntity target, double amount, int remaining, int interval, long generation) {
        if (!plugin.getEffectPipeline().isActive(generation) || !target.isValid() || target.isDead()
                || !Bukkit.isOwnedByCurrentRegion(source) || !source.isOnline() || source.isDead()
                || !source.getWorld().equals(target.getWorld())) return;
        secondaryDamage.set(true);
        try {
            target.damage(amount, source);
        } finally {
            secondaryDamage.remove();
        }
        if (remaining > interval && !target.isDead()) {
            SchedulerUtils.runEntityTaskLater(plugin, target,
                    () -> pulse(source, target, amount, remaining - interval, interval, generation), interval);
        }
    }

    public void shield(EffectContext context, LivingEntity entity, double value) {
        double amount = Math.min(value, context.getDoubleParam("cap", value));
        if (!Double.isFinite(amount) || amount <= 0) {
            context.skip();
            return;
        }
        double before = entity.getAbsorptionAmount();
        int duration = Math.clamp(context.getIntParam("duration", 0), 0, 72000);
        if (duration == 0) {
            entity.setAbsorptionAmount(Math.max(before, amount));
            return;
        }
        UUID id = entity.getUniqueId();
        Shield previous = shields.get(id);
        if (before > amount || previous == null && before == amount) return;
        double baseline = previous == null ? before : Math.min(previous.baseline, before);
        if (previous != null) SchedulerUtils.cancelTask(previous.expiry);
        AttributeInstance maximum = BukkitAttributes.get(entity, BukkitAttributes.maxAbsorption());
        if (maximum != null) {
            maximum.removeModifier(shieldKey);
            double extra = amount - maximum.getValue();
            if (extra > 0) {
                maximum.addTransientModifier(new AttributeModifier(shieldKey, extra, AttributeModifier.Operation.ADD_NUMBER));
            }
        }
        entity.setAbsorptionAmount(Math.max(before, amount));
        Shield shield = new Shield(entity, baseline, Math.max(0, entity.getAbsorptionAmount() - baseline));
        shields.put(id, shield);
        shield.expiry = entity.getScheduler().runDelayed(plugin, task -> expire(shield),
                () -> shields.remove(id, shield), duration);
        if (shield.expiry == null) expire(shield);
    }

    public void clear(LivingEntity entity) {
        Shield shield = shields.get(entity.getUniqueId());
        if (shield != null) expire(shield);
    }

    private void expire(Shield shield) {
        LivingEntity entity = shield.entity;
        if (!shields.remove(entity.getUniqueId(), shield)) return;
        SchedulerUtils.cancelTask(shield.expiry);
        double current = entity.getAbsorptionAmount();
        double remaining = Math.max(0, Math.min(shield.granted, current - shield.baseline));
        if (remaining > 0) entity.setAbsorptionAmount(current - remaining);
        AttributeInstance maximum = BukkitAttributes.get(entity, BukkitAttributes.maxAbsorption());
        if (maximum != null) maximum.removeModifier(shieldKey);
    }

    public void clearAll() {
        shields.forEach((id, shield) -> {
            if (Bukkit.isOwnedByCurrentRegion(shield.entity)) expire(shield);
            else if (plugin.isEnabled()) SchedulerUtils.runEntityTask(plugin, shield.entity, () -> expire(shield),
                    () -> shields.remove(id, shield));
        });
    }

    private static final class Shield {
        final LivingEntity entity;
        final double baseline;
        final double granted;
        Object expiry;

        Shield(LivingEntity entity, double baseline, double granted) {
            this.entity = entity;
            this.baseline = baseline;
            this.granted = granted;
        }
    }
}
