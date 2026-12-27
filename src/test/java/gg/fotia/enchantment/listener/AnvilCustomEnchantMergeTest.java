package gg.fotia.enchantment.listener;

import gg.fotia.enchantment.core.EnchantmentData;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnvilCustomEnchantMergeTest {

    @Test
    void sameLevelBooksUpgradeEvenWhenEnchantDoesNotApplyToBooks() {
        EnchantmentData data = enchant("blaze_resist", 3);

        AnvilCustomEnchantMerge.Result result = AnvilCustomEnchantMerge.merge(
                Map.of("blaze_resist", 1),
                Map.of("blaze_resist", 1),
                id -> data,
                ignored -> false,
                true,
                1,
                8
        );

        assertTrue(result.modified());
        assertEquals(2, result.enchantments().get("blaze_resist"));
    }

    @Test
    void itemTargetsStillRequireApplicability() {
        EnchantmentData data = enchant("blaze_resist", 3);

        AnvilCustomEnchantMerge.Result result = AnvilCustomEnchantMerge.merge(
                Map.of(),
                Map.of("blaze_resist", 1),
                id -> data,
                ignored -> false,
                false,
                0,
                8
        );

        assertFalse(result.modified());
        assertEquals(Map.of(), result.enchantments());
    }

    @Test
    void equalLevelsAreCappedAtMaxLevel() {
        EnchantmentData data = enchant("blaze_resist", 2);

        AnvilCustomEnchantMerge.Result result = AnvilCustomEnchantMerge.merge(
                Map.of("blaze_resist", 2),
                Map.of("blaze_resist", 2),
                id -> data,
                ignored -> true,
                true,
                1,
                8
        );

        assertFalse(result.modified());
        assertEquals(2, result.enchantments().get("blaze_resist"));
    }

    @Test
    void levelFourPlusLevelFourUpgradesToLevelFive() {
        EnchantmentData data = enchant("blaze_resist", 5);

        AnvilCustomEnchantMerge.Result result = AnvilCustomEnchantMerge.merge(
                Map.of("blaze_resist", 4),
                Map.of("blaze_resist", 4),
                id -> data,
                ignored -> true,
                false,
                1,
                8
        );

        assertTrue(result.modified());
        assertEquals(5, result.enchantments().get("blaze_resist"));
    }

    @Test
    void anvilListenerAcceptsSameTypeItemsAsCustomEnchantMergeInputs() throws Exception {
        String source = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/gg/fotia/enchantment/listener/EnchantListener.java"));

        assertTrue(source.contains("first.getType() == second.getType()"),
                "Fotia anvil merging must also accept same-type item + item inputs, not only enchanted books");
    }

    @Test
    void anvilListenerReadsExistingCustomEnchantsFromInputTarget() throws Exception {
        String source = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/gg/fotia/enchantment/listener/EnchantListener.java"));

        assertTrue(source.contains("ItemStack mergeTarget = inputs.target()"),
                "Anvil merging must read existing Fotia data from the left input target, not Bukkit's preview result");
        assertTrue(source.contains("Map<String, Integer> existing = pdc.getEnchantments(mergeTarget)"),
                "Existing custom enchant levels must come from the merge target before writing the preview result");
    }

    @Test
    void newEnchantRespectsExistingEnchantLimitCount() {
        EnchantmentData data = enchant("blaze_resist", 3);

        AnvilCustomEnchantMerge.Result result = AnvilCustomEnchantMerge.merge(
                Map.of(),
                Map.of("blaze_resist", 1),
                id -> data,
                ignored -> true,
                false,
                8,
                8
        );

        assertFalse(result.modified());
        assertEquals(Map.of(), result.enchantments());
    }

    @Test
    void unlimitedEnchantLimitAllowsNewEnchantments() {
        EnchantmentData data = enchant("blaze_resist", 3);

        AnvilCustomEnchantMerge.Result result = AnvilCustomEnchantMerge.merge(
                Map.of(),
                Map.of("blaze_resist", 1),
                id -> data,
                ignored -> true,
                false,
                128,
                -1
        );

        assertTrue(result.modified());
        assertEquals(1, result.enchantments().get("blaze_resist"));
    }

    @Test
    void overLimitExistingEnchantCanStillUpgradeSameEntry() {
        EnchantmentData data = enchant("blaze_resist", 3);

        AnvilCustomEnchantMerge.Result result = AnvilCustomEnchantMerge.merge(
                Map.of("blaze_resist", 1),
                Map.of("blaze_resist", 1),
                id -> data,
                ignored -> true,
                false,
                9,
                8
        );

        assertTrue(result.modified());
        assertEquals(2, result.enchantments().get("blaze_resist"));
    }

    @Test
    void reverseConflictDefinitionBlocksIncomingEnchant() {
        EnchantmentData incoming = enchant("blaze_resist", 3);
        EnchantmentData existing = enchant("frost_shield", 3);
        existing.setConflicts(java.util.List.of("blaze_resist"));

        AnvilCustomEnchantMerge.Result result = AnvilCustomEnchantMerge.merge(
                Map.of("frost_shield", 1),
                Map.of("blaze_resist", 1),
                id -> "frost_shield".equals(id) ? existing : incoming,
                ignored -> true,
                false,
                1,
                8
        );

        assertFalse(result.modified());
        assertEquals(Map.of("frost_shield", 1), result.enchantments());
    }

    @Test
    void incompatibleBooksAreDeniedEvenWithVanillaConsumptionEnabled() {
        assertFalse(AnvilBookMerge.allows(1, 0, 0, false, true));
        assertFalse(AnvilBookMerge.allows(0, 0, 0, false, false));
        assertTrue(AnvilBookMerge.allows(1, 1, 0, false, false));
        assertFalse(AnvilBookMerge.allows(1, 1, 0, true, true));
    }

    @Test
    void strictModeChecksAllEntriesAcrossBothEnchantTypes() {
        assertTrue(AnvilBookMerge.allows(2, 1, 1, true, true));
        assertFalse(AnvilBookMerge.allows(2, 1, 1, false, false));
        assertFalse(AnvilBookMerge.allows(2, 2, 1, true, false));
        assertTrue(AnvilBookMerge.allows(2, 2, 1, false, false));
        assertTrue(AnvilBookMerge.allows(2, 2, 2, true, false));
    }

    @Test
    void customMergeSeparatesNoGainFromInvalidEntries() {
        EnchantmentData data = enchant("xp_boost", 3);
        var result = AnvilCustomEnchantMerge.merge(Map.of("xp_boost", 3),
                Map.of("xp_boost", 2, "missing", 1),
                id -> "xp_boost".equals(id) ? data : null, ignored -> true, false, 1, 8);
        assertEquals(1, result.eligible());
        assertEquals(0, result.upgrades());
        assertEquals(Map.of("xp_boost", 3), result.enchantments());
    }

    @Test
    void vanillaMergeUsesConfiguredCapForEqualLevelsAndHigherBooks() {
        var result = AnvilBookMerge.mergeVanillaEnchantments(Map.of("sharpness", 5, "mending", 1),
                Map.of("sharpness", 5, "mending", 1, "protection", 8, "wrong", 2),
                id -> !"wrong".equals(id), (id, existing) -> false,
                id -> switch (id) {
                    case "sharpness" -> 10;
                    case "protection" -> 4;
                    default -> 1;
                }, 2, -1);
        assertEquals(Map.of("sharpness", 6, "mending", 1, "protection", 4), result.enchantments());
        assertEquals(3, result.eligible());
        assertEquals(2, result.upgrades());
        assertEquals(1, result.added());
    }

    private static EnchantmentData enchant(String id, int maxLevel) {
        EnchantmentData data = new EnchantmentData();
        data.setId(id);
        data.setEnabled(true);
        data.setMaxLevel(maxLevel);
        data.getObtain().setAnvil(true);
        return data;
    }
}
