package gg.fotia.enchantment.listener;

import gg.fotia.enchantment.core.EnchantmentData;
import gg.fotia.enchantment.core.EnchantmentConflictPolicy;
import gg.fotia.enchantment.core.VanillaManager;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;

public final class AnvilCustomEnchantMerge {

    private AnvilCustomEnchantMerge() {
    }

    public static Result merge(Map<String, Integer> existing,
                               Map<String, Integer> incoming,
                               Function<String, EnchantmentData> dataResolver,
                               Predicate<EnchantmentData> applicable,
                               boolean targetIsEnchantedBook,
                               int currentEnchantCount,
                               int maxEnchantments) {
        return merge(existing, incoming, dataResolver, applicable,
                targetIsEnchantedBook, currentEnchantCount, maxEnchantments, null);
    }

    /**
     * @param groupLimitAllows 同组附魔上限检查 (候选附魔, 当前已合并附魔ID集合) → 是否允许新增; null 表示不检查
     */
    public static Result merge(Map<String, Integer> existing,
                               Map<String, Integer> incoming,
                               Function<String, EnchantmentData> dataResolver,
                               Predicate<EnchantmentData> applicable,
                               boolean targetIsEnchantedBook,
                               int currentEnchantCount,
                               int maxEnchantments,
                               BiPredicate<EnchantmentData, Set<String>> groupLimitAllows) {
        return mergeApplicable(existing, incoming, dataResolver,
                data -> targetIsEnchantedBook || applicable == null || applicable.test(data),
                currentEnchantCount, maxEnchantments, groupLimitAllows);
    }

    static Result mergeApplicable(Map<String, Integer> existing,
                                  Map<String, Integer> incoming,
                                  Function<String, EnchantmentData> dataResolver,
                                  Predicate<EnchantmentData> allowed,
                                  int currentEnchantCount,
                                  int maxEnchantments,
                                  BiPredicate<EnchantmentData, Set<String>> groupLimitAllows) {
        Map<String, Integer> merged = normalizedCopy(existing);
        if (incoming == null || incoming.isEmpty() || dataResolver == null) {
            return new Result(Map.copyOf(merged), 0, 0);
        }

        int currentCount = Math.max(merged.size(), currentEnchantCount);
        boolean limited = maxEnchantments >= 0;
        int eligible = 0;
        int upgrades = 0;

        for (Map.Entry<String, Integer> entry : incoming.entrySet()) {
            String id = normalize(entry.getKey());
            int incomingLevel = entry.getValue() == null ? 0 : entry.getValue();
            if (id.isEmpty() || incomingLevel <= 0) {
                continue;
            }

            EnchantmentData data = dataResolver.apply(id);
            if (data == null || !data.isEnabled() || data.getMaxLevel() < 1 || !data.getObtain().isAnvil()) {
                continue;
            }
            if (!allowed.test(data)) {
                continue;
            }
            if (EnchantmentConflictPolicy.hasCustomConflict(id, data, merged, dataResolver)) {
                continue;
            }

            int existingLevel = merged.getOrDefault(id, 0);
            int newLevel = VanillaManager.mergeAnvilLevel(existingLevel, incomingLevel, data.getMaxLevel());
            if (existingLevel == 0) {
                if (limited && currentCount >= maxEnchantments) {
                    continue;
                }
                // 同组附魔数量上限 (groups.yml max-per-item)
                if (groupLimitAllows != null && !groupLimitAllows.test(data, merged.keySet())) {
                    continue;
                }
                currentCount++;
            }
            eligible++;
            if (newLevel > existingLevel) {
                merged.put(id, newLevel);
                upgrades++;
            }
        }

        return new Result(Map.copyOf(merged), eligible, upgrades);
    }

    private static Map<String, Integer> normalizedCopy(Map<String, Integer> source) {
        Map<String, Integer> copy = new LinkedHashMap<>();
        if (source == null) {
            return copy;
        }
        for (Map.Entry<String, Integer> entry : source.entrySet()) {
            String id = normalize(entry.getKey());
            int level = entry.getValue() == null ? 0 : entry.getValue();
            if (!id.isEmpty() && level > 0) {
                copy.merge(id, level, Math::max);
            }
        }
        return copy;
    }

    private static String normalize(String id) {
        return EnchantmentConflictPolicy.normalizeCustomId(id);
    }

    /** eligible 包含适用但已达上限的条目，upgrades 仅统计真正新增或升级的条目。 */
    public record Result(Map<String, Integer> enchantments, int eligible, int upgrades) {
        public Result(Map<String, Integer> enchantments, boolean modified) {
            this(enchantments, modified ? 1 : 0, modified ? 1 : 0);
        }

        public boolean modified() {
            return upgrades > 0;
        }
    }
}
