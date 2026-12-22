package gg.fotia.enchantment.pipeline.effect.impl;

import gg.fotia.enchantment.pipeline.effect.Effect;
import gg.fotia.enchantment.pipeline.effect.TargetSelector;
import gg.fotia.enchantment.pipeline.effect.EffectContext;
import org.bukkit.entity.LivingEntity;

/**
 * 闪电效果 - 在目标位置召唤闪电
 *
 * <p>参数：damage - 额外造成的真实伤害（可选），不设置则使用闪电默认伤害
 */
public class LightningEffect implements Effect {

    @Override
    public String getId() {
        return "LIGHTNING";
    }

    @Override
    public void execute(EffectContext context) {
        double damage = context.getDoubleParam("damage", 0);
        double falloff = Math.clamp(context.getDoubleParam("chain-falloff", 1), 0, 1);
        for (LivingEntity target : TargetSelector.chain(context, context.getTriggerContext().getTarget())) {
            target.getWorld().strikeLightning(target.getLocation());
            if (damage > 0 && !target.isDead()) target.setHealth(Math.max(0, target.getHealth() - damage));
            damage *= falloff;
        }
    }
}
