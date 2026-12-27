package gg.fotia.enchantment.listener;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.config.ConfigManager;
import gg.fotia.enchantment.core.EnchantmentData;
import gg.fotia.enchantment.core.EnchantmentGroupPolicy;
import gg.fotia.enchantment.core.EnchantmentLimitPolicy;
import gg.fotia.enchantment.core.EnchantmentManager;
import gg.fotia.enchantment.core.EnchantmentRegistry;
import gg.fotia.enchantment.core.PDCManager;
import gg.fotia.enchantment.core.VanillaManager;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** 从原始输入计算一次合并方案，预览和取出时使用同一套规则。 */
public final class AnvilBookMerge {

    private AnvilBookMerge() {
    }

    public static Plan plan(FotiaEnchantment plugin, AnvilInventory inventory) {
        ItemStack left = inventory.getItem(0);
        ItemStack right = inventory.getItem(1);
        if (left == null || right == null || left.getType().isAir() || right.getType().isAir()) {
            return null;
        }
        if (right.getType() == Material.ENCHANTED_BOOK) {
            return plan(plugin, left, right);
        }
        return left.getType() == Material.ENCHANTED_BOOK ? plan(plugin, right, left) : null;
    }

    static Plan plan(FotiaEnchantment plugin, ItemStack target, ItemStack book) {
        ConfigManager config = plugin.getConfigManager();
        VanillaManager vanilla = plugin.getVanillaManager();
        EnchantmentManager manager = plugin.getEnchantmentManager();
        PDCManager pdc = manager.getPdcManager();
        ItemMeta bookMeta = book.getItemMeta();
        ItemMeta targetMeta = target.getItemMeta();
        Map<Enchantment, Integer> incoming = nativeEnchants(bookMeta);
        Map<String, Integer> incomingCustom = pdc.getEnchantments(bookMeta);
        Map<String, Integer> existingCustom = pdc.getEnchantments(targetMeta);
        boolean toBook = target.getType() == Material.ENCHANTED_BOOK;
        int max = config.getMaxEnchantmentsForMaterial(target.getType());
        int count = EnchantmentLimitPolicy.countEnchantments(targetMeta, pdc);

        NativeResult<Enchantment> nativeMerge = mergeVanillaEnchantments(
                nativeEnchants(targetMeta), incoming,
                enchant -> !vanilla.isDisabled(enchant) && (toBook || vanilla.isApplicable(enchant, target)),
                (enchant, kept) -> vanilla.hasAnvilConflict(enchant, kept)
                        || existingCustom.keySet().stream().anyMatch(id ->
                                vanilla.conflictsWithCustom(enchant, manager.getEnchantment(id))),
                vanilla::getMaxLevel, count, max);

        // 真附魔和旧版 PDC 统一按 Fotia ID 处理，避免重复升级或重复占用槽位。
        AnvilCustomEnchantMerge.Result custom = AnvilCustomEnchantMerge.mergeApplicable(
                existingCustom, config.isAnvilEnabled() ? incomingCustom : Map.of(),
                manager::getEnchantment,
                data -> (toBook || pdc.isApplicable(target, data))
                        && nativeMerge.enchantments().keySet().stream()
                                .noneMatch(enchant -> vanilla.conflictsWithCustom(enchant, data)),
                count + nativeMerge.added(), max,
                (data, ids) -> EnchantmentGroupPolicy.canAddToGroup(config, manager, ids, data));

        int total = incoming.size() + incomingCustom.size();
        int eligible = nativeMerge.eligible() + custom.eligible();
        int upgrades = nativeMerge.upgrades() + custom.upgrades();
        boolean allowed = allows(total, eligible, upgrades,
                config.isAnvilNoUpgradePrevented(), config.isAnvilPartialApplyAllowed());
        return new Plan(target, nativeMerge.enchantments(), custom.enchantments(), total, allowed,
                custom.modified(), custom.eligible() > 0);
    }

    static boolean allows(int total, int eligible, int upgrades, boolean preventNoUpgrade, boolean allowPartial) {
        int accepted = preventNoUpgrade ? upgrades : eligible;
        return accepted > 0 && (allowPartial || accepted == total);
    }

    private static Map<Enchantment, Integer> nativeEnchants(ItemMeta meta) {
        if (meta == null) return Map.of();
        Map<Enchantment, Integer> levels = meta instanceof EnchantmentStorageMeta storage
                ? storage.getStoredEnchants() : meta.getEnchants();
        if (levels.isEmpty()) return Map.of();
        Map<Enchantment, Integer> result = new LinkedHashMap<>();
        levels.forEach((enchant, level) -> {
            if (!EnchantmentRegistry.getNamespace().equals(enchant.getKey().getNamespace())) {
                result.put(enchant, level);
            }
        });
        return result;
    }

    static <T> NativeResult<T> mergeVanillaEnchantments(Map<T, Integer> existing,
                                                        Map<T, Integer> incoming,
                                                        Predicate<T> applicable,
                                                        BiPredicate<T, Map<T, Integer>> conflicts,
                                                        ToIntFunction<T> maxLevelResolver,
                                                        int currentEnchantCount,
                                                        int maxEnchantments) {
        Map<T, Integer> result = existing == null ? new HashMap<>() : new HashMap<>(existing);
        if (incoming == null || incoming.isEmpty()) {
            return new NativeResult<>(result, 0, 0, 0);
        }

        int eligible = 0;
        int upgrades = 0;
        int added = 0;
        for (Map.Entry<T, Integer> entry : incoming.entrySet()) {
            T enchantment = entry.getKey();
            int incomingLevel = entry.getValue() == null ? 0 : entry.getValue();
            if (enchantment == null || incomingLevel <= 0 || !applicable.test(enchantment)) {
                continue;
            }
            if (conflicts.test(enchantment, result)) {
                continue;
            }

            int resultLevel = result.getOrDefault(enchantment, 0);
            if (resultLevel <= 0
                    && !EnchantmentLimitPolicy.canAddNewEnchantment(currentEnchantCount + added, maxEnchantments)) {
                continue;
            }

            eligible++;
            int mergedLevel = VanillaManager.mergeAnvilLevel(resultLevel, incomingLevel,
                    maxLevelResolver.applyAsInt(enchantment));
            if (mergedLevel > resultLevel) {
                result.put(enchantment, mergedLevel);
                upgrades++;
                if (resultLevel <= 0) {
                    added++;
                }
            }
        }
        return new NativeResult<>(result, eligible, upgrades, added);
    }

    record NativeResult<T>(Map<T, Integer> enchantments, int eligible, int upgrades, int added) {
    }

    public record Plan(ItemStack target, Map<Enchantment, Integer> nativeLevels, Map<String, Integer> customLevels,
                       int total, boolean allowed, boolean customUpgraded, boolean customApplicable) {

        public boolean matches(PDCManager pdc, ItemStack result) {
            if (!allowed || result == null || result.getType() != target.getType()) return false;
            ItemMeta meta = result.getItemMeta();
            return nativeLevels.equals(nativeEnchants(meta)) && customLevels.equals(pdc.getEnchantments(meta));
        }

        public ItemStack apply(FotiaEnchantment plugin, Player player, ItemStack base) {
            // 保留原版结果的命名和修复惩罚，只替换合并后的附魔。
            ItemStack result = base.clone();
            ItemMeta meta = result.getItemMeta();
            PDCManager pdc = plugin.getEnchantmentManager().getPdcManager();
            Map<Enchantment, Integer> preview = nativeEnchants(meta);
            if (!nativeLevels.equals(preview)) {
                if (meta instanceof EnchantmentStorageMeta storage) {
                    preview.keySet().forEach(storage::removeStoredEnchant);
                    nativeLevels.forEach((enchant, level) -> storage.addStoredEnchant(enchant, level, true));
                } else {
                    preview.keySet().forEach(meta::removeEnchant);
                    nativeLevels.forEach((enchant, level) -> meta.addEnchant(enchant, level, true));
                }
                result.setItemMeta(meta);
            }
            if (!customLevels.equals(pdc.getEnchantments(meta))) {
                pdc.setEnchantments(result, customLevels);
            }
            if (customUpgraded && target.getType() == Material.ENCHANTED_BOOK && customLevels.size() == 1
                    && nativeLevels.isEmpty() && plugin.getCustomItemManager() != null
                    && plugin.getCustomItemManager().getStellarisCodex() != null) {
                Map.Entry<String, Integer> entry = customLevels.entrySet().iterator().next();
                EnchantmentData data = plugin.getEnchantmentManager().getEnchantment(entry.getKey());
                if (data != null) {
                    plugin.getCustomItemManager().getStellarisCodex()
                            .updateEnchantedBookDisplay(player, result, data, entry.getValue());
                }
            }
            return result;
        }
    }
}
