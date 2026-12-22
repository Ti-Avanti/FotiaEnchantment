package gg.fotia.enchantment.pipeline.effect.impl;

import gg.fotia.enchantment.mining.BlockOperations;
import gg.fotia.enchantment.pipeline.effect.Effect;
import gg.fotia.enchantment.pipeline.effect.EffectContext;

public final class VeinMineEffect implements Effect {
    @Override
    public String getId() {
        return "VEIN_MINE";
    }

    @Override
    public boolean isBlockOperation() {
        return true;
    }

    @Override
    public void execute(EffectContext context) {
        BlockOperations.execute("VEIN", "BREAK", context);
    }
}
