package gg.fotia.enchantment.listener;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.core.EnchantmentData;
import gg.fotia.enchantment.lore.item.EnchantmentLoreCleaner;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

public final class AnvilBreakthroughService {

    private final FotiaEnchantment plugin;

    public AnvilBreakthroughService(FotiaEnchantment plugin) {
        this.plugin = plugin;
    }

    public Preview preview(Player player, ItemStack target, ItemStack book) {
        if (target == null || target.getType().isAir()) {
            return Preview.failure(FailureReason.MISSING_TARGET);
        }
        if (target.getAmount() != 1) {
            return Preview.failure(FailureReason.TARGET_STACK);
        }
        if (book == null || book.getType() != Material.ENCHANTED_BOOK) {
            return Preview.failure(FailureReason.MISSING_BOOK);
        }

        AnvilBookMerge.Plan plan = AnvilBookMerge.plan(plugin, target, book);
        if (plan.total() == 0) {
            return Preview.failure(FailureReason.EMPTY_BOOK);
        }
        if (!plan.allowed()) {
            return Preview.failure(FailureReason.NO_VALID_ENCHANTMENT);
        }
        ItemStack result = plan.apply(plugin, player, target);
        EnchantmentLoreCleaner.applyGeneratedLoreFromSource(plugin, player, result, target);
        return Preview.success(result, plan.customLevels());
    }

    public static Result mergeCustomEnchantments(Map<String, Integer> existing,
                                                 Map<String, Integer> incoming,
                                                 Function<String, EnchantmentData> dataResolver,
                                                 Predicate<EnchantmentData> applicable,
                                                 boolean targetIsEnchantedBook,
                                                 int currentEnchantCount,
                                                 int maxEnchantments) {
        AnvilCustomEnchantMerge.Result merge = AnvilCustomEnchantMerge.merge(
                existing,
                incoming,
                dataResolver,
                applicable,
                targetIsEnchantedBook,
                currentEnchantCount,
                maxEnchantments
        );
        return new Result(merge.enchantments(), merge.modified());
    }

    public static <T> VanillaResult<T> mergeVanillaEnchantments(Map<T, Integer> existing,
                                                                Map<T, Integer> incoming,
                                                                Predicate<T> applicable,
                                                                BiPredicate<T, Map<T, Integer>> conflicts,
                                                                ToIntFunction<T> maxLevelResolver,
                                                                int currentEnchantCount,
                                                                int maxEnchantments) {
        AnvilBookMerge.NativeResult<T> merge = AnvilBookMerge.mergeVanillaEnchantments(
                existing, incoming, applicable, conflicts, maxLevelResolver, currentEnchantCount, maxEnchantments);
        return new VanillaResult<>(merge.enchantments(), merge.upgrades() > 0);
    }

    public record Result(Map<String, Integer> enchantments, boolean modified) {
    }

    public record VanillaResult<T>(Map<T, Integer> enchantments, boolean modified) {
    }

    public record Preview(boolean success,
                          ItemStack result,
                          Map<String, Integer> enchantments,
                          FailureReason failureReason) {

        static Preview success(ItemStack result, Map<String, Integer> enchantments) {
            return new Preview(true, result, Map.copyOf(enchantments), null);
        }

        static Preview failure(FailureReason reason) {
            return new Preview(false, null, Map.of(), reason);
        }
    }

    public enum FailureReason {
        MISSING_TARGET,
        TARGET_STACK,
        MISSING_BOOK,
        EMPTY_BOOK,
        NO_VALID_ENCHANTMENT
    }
}
