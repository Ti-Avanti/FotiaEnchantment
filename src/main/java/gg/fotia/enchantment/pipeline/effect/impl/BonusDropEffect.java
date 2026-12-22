package gg.fotia.enchantment.pipeline.effect.impl;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.pipeline.MaterialFilter;
import gg.fotia.enchantment.pipeline.effect.DropActions;
import gg.fotia.enchantment.pipeline.effect.Effect;
import gg.fotia.enchantment.pipeline.effect.EffectContext;
import org.bukkit.Material;
import org.bukkit.event.Event;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public final class BonusDropEffect implements Effect {
    @Override
    public String getId() {
        return "BONUS_DROP";
    }

    @Override
    public void execute(EffectContext context) {
        Event event = context.getTriggerContext().getEvent();
        double multiplier = multiplier(context);
        if (!Double.isFinite(multiplier) || multiplier <= 1.0 || isPlayerPlacedOre(context, event)
                || isExcludedBlock(context.getTriggerContext().getEventBlockType(), context.parameters())) {
            context.skip();
            return;
        }
        DropActions.modify(context, stack -> stack.setAmount(multipliedAmount(stack, multiplier)));
    }

    private boolean isPlayerPlacedOre(EffectContext context, Event event) {
        FotiaEnchantment plugin = context.getPlugin();
        if (plugin == null || plugin.getNaturalOreTracker() == null) {
            return false;
        }
        if (event instanceof BlockDropItemEvent dropEvent) {
            return plugin.getNaturalOreTracker().isPlayerPlacedOre(dropEvent.getBlockState());
        }
        if (event instanceof BlockBreakEvent breakEvent) {
            return plugin.getNaturalOreTracker().isPlayerPlacedOre(breakEvent.getBlock());
        }
        return false;
    }

    static boolean isExcludedBlock(Material type, Map<String, Object> params) {
        return type != null && params != null && !MaterialFilter.blocks(params).accepts(type);
    }

    private double multiplier(EffectContext context) {
        String explicitMultiplier = context.getExtraParam("multiplier");
        if (explicitMultiplier != null && !explicitMultiplier.isEmpty()) {
            return context.evaluateExpression(explicitMultiplier);
        }

        String value = context.getConfigValue();
        if (value == null || value.isEmpty()) {
            return 1.0D;
        }
        double bonus = context.evaluateExpression(value);
        return bonus <= 0.0D ? 1.0D : 1.0D + bonus;
    }

    static int multipliedAmount(ItemStack stack, double multiplier) {
        int original = stack.getAmount();
        int newAmount = (int) Math.max(1, Math.ceil(original * multiplier));
        return Math.min(newAmount, stack.getMaxStackSize());
    }
}
