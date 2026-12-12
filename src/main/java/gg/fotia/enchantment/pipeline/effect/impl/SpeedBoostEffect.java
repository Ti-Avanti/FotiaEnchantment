package gg.fotia.enchantment.pipeline.effect.impl;

import gg.fotia.enchantment.pipeline.effect.Effect;
import gg.fotia.enchantment.pipeline.effect.EffectContext;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * 速度提升效果 - 给予 SPEED 药水效果
 *
 * <p>参数：
 * <ul>
 *     <li>value - 默认使用药水等级（0 表示 I 级），mode 为 PERCENT 时使用移动速度百分比</li>
 *     <li>duration - 持续 ticks，默认 100</li>
 * </ul>
 */
public class SpeedBoostEffect implements Effect {

    @Override
    public String getId() {
        return "SPEED_BOOST";
    }

    @Override
    public void execute(EffectContext context) {
        Player player = context.getTriggerContext().getPlayer();
        if (player == null) return;

        String valueStr = context.getConfigValue();
        double value = valueStr == null || valueStr.isEmpty() ? 0 : Math.max(0, context.evaluateExpression(valueStr));
        int duration = Math.max(1, context.getIntParam("duration", 100));
        if (context.getConfig().isPercentSpeedBoost()) {
            context.getPlugin().getEffectPipeline().getSpeedBoosts().apply(player, value, duration);
            return;
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, duration, (int) value, true, true, true));
    }
}
