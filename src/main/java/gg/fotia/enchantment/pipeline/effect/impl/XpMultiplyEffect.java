package gg.fotia.enchantment.pipeline.effect.impl;

import gg.fotia.enchantment.pipeline.effect.Effect;
import gg.fotia.enchantment.pipeline.effect.EffectContext;
import org.bukkit.event.player.PlayerExpChangeEvent;

public final class XpMultiplyEffect implements Effect {
    @Override
    public String getId() {
        return "XP_MULTIPLY";
    }

    @Override
    public void execute(EffectContext context) {
        if (!(context.getTriggerContext().getEvent() instanceof PlayerExpChangeEvent event)
                || event.getAmount() <= 0 || context.getConfigValue() == null) {
            context.skip();
            return;
        }
        double factor = context.evaluateExpression(context.getConfigValue());
        if (!Double.isFinite(factor) || factor < 0) {
            context.skip();
            return;
        }
        event.setAmount(scaledAmount(event.getAmount(), factor));
    }

    static int scaledAmount(int amount, double factor) {
        return (int) Math.min(Integer.MAX_VALUE, Math.round(amount * factor));
    }
}
