package gg.fotia.enchantment.mining;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.integration.WorldGuardHook;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockCanBuildEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

final class BlockProtection {
    private BlockProtection() {}

    static boolean loaded(World world, int x, int y, int z) {
        return y >= world.getMinHeight() && y < world.getMaxHeight()
                && world.isChunkLoaded(x >> 4, z >> 4) && Bukkit.isOwnedByCurrentRegion(world, x >> 4, z >> 4);
    }

    static boolean allowed(FotiaEnchantment plugin, Player player, Block block, boolean breaking) {
        if (player.getGameMode() == GameMode.SPECTATOR || !player.getWorld().equals(block.getWorld())
                || !block.getWorld().getWorldBorder().isInside(block.getLocation())) return false;
        WorldGuardHook guard = plugin.getIntegrationManager() == null ? null
                : plugin.getIntegrationManager().getWorldGuardHook();
        return guard == null || guard.canModify(player, block.getLocation(), breaking);
    }

    /** 写入前检查建造权限，放置事件被取消时恢复原状态。物品容器不允许直接覆盖。 */
    static boolean place(FotiaEnchantment plugin, Player player, Block block, BlockData data, Material used) {
        if (player.getGameMode() == GameMode.ADVENTURE || block.getY() <= block.getWorld().getMinHeight()
                || block.getType().getHardness() < 0 && !block.isLiquid()
                || !allowed(plugin, player, block, false)
                || !block.isEmpty() && !allowed(plugin, player, block, true)) return false;
        BlockState previous = block.getState();
        if (previous instanceof TileState || previous.getBlockData().equals(data)) return false;
        BlockCanBuildEvent canBuild = new BlockCanBuildEvent(block, player, data, true, EquipmentSlot.HAND);
        Bukkit.getPluginManager().callEvent(canBuild);
        if (!canBuild.isBuildable() || !block.getBlockData().equals(previous.getBlockData())) return false;
        ItemStack hand = used != null && used.isItem() && !used.isAir()
                ? new ItemStack(used) : player.getInventory().getItemInMainHand().clone();
        block.setBlockData(data, false);
        boolean accepted = false;
        try {
            BlockPlaceEvent event = new BlockPlaceEvent(block, previous, block.getRelative(BlockFace.DOWN),
                    hand, player, true, EquipmentSlot.HAND);
            Bukkit.getPluginManager().callEvent(event);
            accepted = event.canBuild() && !event.isCancelled();
            return accepted;
        } finally {
            if (!accepted) previous.update(true, false);
        }
    }
}
