package gg.fotia.enchantment.pipeline.condition.impl;

import gg.fotia.enchantment.pipeline.MaterialFilter;
import gg.fotia.enchantment.pipeline.condition.Condition;
import gg.fotia.enchantment.pipeline.condition.ConditionContext;
import org.bukkit.Material;

public final class EventBlockIsCondition implements Condition {
    @Override
    public String getId() {
        return "event_block_is";
    }

    @Override
    public boolean check(ConditionContext context) {
        Material type = context.getTriggerContext().getEventBlockType();
        return type != null && MaterialFilter.matches(type.name(),
                MaterialFilter.values(context.getConfig().getExtraParams(), "blocks"));
    }
}
