package gg.fotia.enchantment.pipeline.effect.impl;

import gg.fotia.enchantment.pipeline.effect.EffectContext;
import gg.fotia.enchantment.pipeline.effect.ProjectileHoming;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;

/** 让同一组音效和粒子共享定位规则。没有方块的事件不伪造方块坐标。 */
final class EffectLocation {
    private EffectLocation() {}

    static Location resolve(EffectContext context, double entityOffset) {
        var trigger = context.getTriggerContext();
        String at = context.getExtraParam("at", "TARGET").trim();
        if ("PROJECTILE".equalsIgnoreCase(at)) {
            var projectile = ProjectileHoming.projectile(trigger.getEvent());
            return projectile == null ? null : projectile.getLocation();
        }
        if ("BLOCK".equalsIgnoreCase(at)) {
            Block block = trigger.getEventBlock();
            return block == null ? null : block.getLocation().add(0.5, 0.5, 0.5);
        }
        LivingEntity source = "SELF".equalsIgnoreCase(at) ? null : trigger.getTarget();
        if (source == null) {
            source = trigger.getPlayer();
        }
        return source == null ? null : source.getLocation().add(0, entityOffset, 0);
    }
}
