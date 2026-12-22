package gg.fotia.enchantment.mining;

import gg.fotia.enchantment.pipeline.effect.EffectContext;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

final class CropOperations {
    private CropOperations() {}

    static boolean grow(EffectContext context, Player player, Block block) {
        if (context.getTriggerContext().getEvent() instanceof BlockFertilizeEvent event) {
            for (BlockState state : event.getBlocks()) {
                if (!state.getBlock().equals(block) || !(state.getBlockData() instanceof Ageable crop)) continue;
                if (!advance(crop, context)) return false;
                // 肥料事件提交时会覆盖世界中的方块，应直接更新待提交的状态。
                state.setBlockData(crop);
                return true;
            }
            return false;
        }
        if (!(block.getBlockData() instanceof Ageable crop) || !advance(crop, context)) return false;
        return BlockProtection.place(context.getPlugin(), player, block, crop, null);
    }

    private static boolean advance(Ageable crop, EffectContext context) {
        int steps = context.getIntParam("stages", crop.getMaximumAge());
        if (steps <= 0 || crop.getAge() >= crop.getMaximumAge()) return false;
        crop.setAge(crop.getAge() + Math.min(steps, crop.getMaximumAge() - crop.getAge()));
        return true;
    }

    static boolean canReplant(EffectContext context, BlockData data, Material replacement) {
        return data instanceof Ageable crop
                && (!context.getBooleanParam("require-mature", true) || crop.getAge() == crop.getMaximumAge())
                && seed(replacement == null ? data.getMaterial() : replacement) != null;
    }

    static boolean replant(EffectContext context, Player player, Block block, BlockData previous, Material material) {
        if (!(previous instanceof Ageable source)) return false;
        if (context.getBooleanParam("require-mature", true) && source.getAge() < source.getMaximumAge()) return false;
        Material crop = material == null ? previous.getMaterial() : material;
        Material seed = seed(crop);
        if (seed == null) return false;
        BlockData next = crop == previous.getMaterial() ? previous.clone() : crop.createBlockData();
        if (!(next instanceof Ageable fresh)) return false;
        fresh.setAge(0);
        if (!fresh.isSupported(block)) return false;
        boolean consume = context.getBooleanParam("consume-seed", false) && player.getGameMode() != GameMode.CREATIVE;
        if (!consume) return harvestAndPlant(context, player, block, fresh, seed);

        PlayerInventory inventory = player.getInventory();
        ItemStack seedItem = new ItemStack(seed);
        int slot = inventory.first(seedItem);
        if (slot < 0) {
            ItemStack[] contents = inventory.getStorageContents();
            for (int i = 0; i < contents.length; i++) {
                if (contents[i] != null && contents[i].isSimilar(seedItem)) {
                    slot = i;
                    break;
                }
            }
        }
        if (slot < 0) return false;
        ItemStack stack = inventory.getItem(slot);
        if (stack == null || stack.getAmount() < 1) return false;
        stack.setAmount(stack.getAmount() - 1);
        inventory.setItem(slot, stack.getAmount() == 0 ? null : stack);
        boolean placed = false;
        try {
            placed = harvestAndPlant(context, player, block, fresh, seed);
            return placed;
        } finally {
            if (!placed) {
                inventory.addItem(new ItemStack(seed)).values().forEach(item ->
                        player.getWorld().dropItemNaturally(player.getLocation(), item));
            }
        }
    }

    private static boolean harvestAndPlant(EffectContext context, Player player, Block block,
                                           BlockData fresh, Material seed) {
        // 中心已经由原事件采收。周边成熟作物必须先通过破坏事件，保留原版掉落和领地判断。
        if (!block.isEmpty() && (!BlockProtection.allowed(context.getPlugin(), player, block, true)
                || !player.breakBlock(block) || !block.isEmpty())) return false;
        return BlockProtection.place(context.getPlugin(), player, block, fresh, seed);
    }

    private static Material seed(Material crop) {
        return switch (crop) {
            case WHEAT -> Material.WHEAT_SEEDS;
            case BEETROOTS -> Material.BEETROOT_SEEDS;
            case CARROTS -> Material.CARROT;
            case POTATOES -> Material.POTATO;
            case NETHER_WART -> Material.NETHER_WART;
            case COCOA -> Material.COCOA_BEANS;
            case MELON_STEM -> Material.MELON_SEEDS;
            case PUMPKIN_STEM -> Material.PUMPKIN_SEEDS;
            case SWEET_BERRY_BUSH -> Material.SWEET_BERRIES;
            case TORCHFLOWER_CROP -> Material.TORCHFLOWER_SEEDS;
            default -> null;
        };
    }
}
