package gg.fotia.enchantment.pipeline.effect.impl;

import gg.fotia.enchantment.pipeline.MaterialFilter;
import gg.fotia.enchantment.pipeline.effect.Effect;
import gg.fotia.enchantment.pipeline.effect.EffectContext;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

/**
 * 移除自身的药水效果
 *
 * <p>参数：potion - 药水类型 ID
 */
public class RemovePotionEffect implements Effect {

    @Override
    public String getId() {
        return "REMOVE_POTION";
    }

    @Override
    public void execute(EffectContext context) {
        Player player = context.getTriggerContext().getPlayer();
        if (player == null) return;

        boolean removed = false;
        for (String name : MaterialFilter.values(context.parameters(), "potion", "potions")) {
            PotionEffectType type = AddPotionSelfEffect.resolvePotionType(name);
            if (type != null && player.hasPotionEffect(type)) {
                player.removePotionEffect(type);
                removed = true;
            }
        }
        if (!removed) context.skip();
    }
}
