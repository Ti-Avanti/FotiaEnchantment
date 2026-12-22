package gg.fotia.enchantment.pipeline.effect.impl;

import gg.fotia.enchantment.pipeline.MaterialFilter;
import gg.fotia.enchantment.pipeline.effect.DropActions;
import gg.fotia.enchantment.pipeline.effect.Effect;
import gg.fotia.enchantment.pipeline.effect.EffectContext;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

public class SmeltEffect implements Effect {

    private static final Map<Material, Material> SMELT_MAP = new HashMap<>();

    static {
        // 铁
        SMELT_MAP.put(Material.IRON_ORE, Material.IRON_INGOT);
        SMELT_MAP.put(Material.DEEPSLATE_IRON_ORE, Material.IRON_INGOT);
        SMELT_MAP.put(Material.RAW_IRON, Material.IRON_INGOT);
        // 金
        SMELT_MAP.put(Material.GOLD_ORE, Material.GOLD_INGOT);
        SMELT_MAP.put(Material.DEEPSLATE_GOLD_ORE, Material.GOLD_INGOT);
        SMELT_MAP.put(Material.NETHER_GOLD_ORE, Material.GOLD_INGOT);
        SMELT_MAP.put(Material.RAW_GOLD, Material.GOLD_INGOT);
        // 铜
        SMELT_MAP.put(Material.COPPER_ORE, Material.COPPER_INGOT);
        SMELT_MAP.put(Material.DEEPSLATE_COPPER_ORE, Material.COPPER_INGOT);
        SMELT_MAP.put(Material.RAW_COPPER, Material.COPPER_INGOT);
        // 远古残骸
        SMELT_MAP.put(Material.ANCIENT_DEBRIS, Material.NETHERITE_SCRAP);
        // 其它常见
        SMELT_MAP.put(Material.COBBLESTONE, Material.STONE);
        SMELT_MAP.put(Material.COBBLED_DEEPSLATE, Material.DEEPSLATE);
        SMELT_MAP.put(Material.SAND, Material.GLASS);
        SMELT_MAP.put(Material.RED_SAND, Material.GLASS);
        SMELT_MAP.put(Material.CLAY_BALL, Material.BRICK);
        SMELT_MAP.put(Material.NETHERRACK, Material.NETHER_BRICK);
        SMELT_MAP.put(Material.WET_SPONGE, Material.SPONGE);
        SMELT_MAP.put(Material.SEA_PICKLE, Material.LIME_DYE);
        SMELT_MAP.put(Material.KELP, Material.DRIED_KELP);
        SMELT_MAP.put(Material.BASALT, Material.SMOOTH_BASALT);
    }

    @Override
    public String getId() {
        return "SMELT";
    }

    @Override
    public void execute(EffectContext context) {
        DropActions.modify(context, stack -> smelt(stack, context));
    }

    static void smelt(ItemStack stack, EffectContext context) {
        Material output = SMELT_MAP.get(stack.getType());
        if (context.parameters().get("recipes") instanceof Map<?, ?> recipes) {
            for (var entry : recipes.entrySet()) {
                if (stack.getType().name().equals(MaterialFilter.normalize(String.valueOf(entry.getKey())))) {
                    output = Material.getMaterial(MaterialFilter.normalize(String.valueOf(entry.getValue())));
                    break;
                }
            }
        }
        if (output != null && output.isItem() && !output.isAir() && stack.getAmount() <= output.getMaxStackSize()) {
            stack.setType(output);
        }
    }
}
