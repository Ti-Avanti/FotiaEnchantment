package gg.fotia.enchantment.pipeline.trigger;

import gg.fotia.enchantment.core.PDCManager;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.IdentityHashMap;
import java.util.Map;

/** 只在单个玩家的一次实体回调内复用装备；执行动作后重新读取，以兼容换装和物品修改。 */
public final class TimerEquipment {
    public static final int HAND = 0;
    public static final int HELMET = 2;
    public static final int SLOTS = 6;

    private final PlayerInventory inventory;
    private final ItemStack[] items = new ItemStack[SLOTS];
    private final Map<ItemStack, Map<String, Integer>> parsed = new IdentityHashMap<>(SLOTS);
    private int loaded;

    TimerEquipment(PlayerInventory inventory) {
        this.inventory = inventory;
    }

    public ItemStack item(int slot) {
        int bit = 1 << slot;
        if ((loaded & bit) == 0) {
            items[slot] = switch (slot) {
                case HAND -> inventory.getItemInMainHand();
                case 1 -> inventory.getItemInOffHand();
                case HELMET -> inventory.getHelmet();
                case 3 -> inventory.getChestplate();
                case 4 -> inventory.getLeggings();
                case 5 -> inventory.getBoots();
                default -> throw new IllegalArgumentException("Invalid slot " + slot);
            };
            loaded |= bit;
        }
        return items[slot];
    }

    public Map<String, Integer> enchantments(ItemStack item, PDCManager pdc) {
        return parsed.computeIfAbsent(item, stack -> stack.hasItemMeta()
                ? pdc.getEnchantments(stack.getItemMeta()) : Map.of());
    }

    public void invalidate() {
        loaded = 0;
        parsed.clear();
    }
}
