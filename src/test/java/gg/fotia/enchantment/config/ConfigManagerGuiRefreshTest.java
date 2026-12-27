package gg.fotia.enchantment.config;

import org.junit.jupiter.api.Test;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigManagerGuiRefreshTest {

    @Test
    void insertsDescriptionLinesBeforeEffectLinesForOldGuideLore() {
        List<String> refreshed = ConfigManager.refreshEnchantmentGuideLore(List.of(
                "lang:guide-gui.rarity-line",
                "{curse_line}",
                "",
                "{effect_lines}"
        ));

        assertEquals(List.of(
                "lang:guide-gui.rarity-line",
                "{curse_line}",
                "",
                "{description_lines}",
                "",
                "{effect_lines}"
        ), refreshed);
    }

    @Test
    void replacesOldTriggerLinesWithDescriptionLines() {
        List<String> refreshed = ConfigManager.refreshEnchantmentGuideLore(List.of(
                "lang:guide-gui.rarity-line",
                "{trigger_lines}"
        ));

        assertEquals(List.of(
                "lang:guide-gui.rarity-line",
                "{description_lines}"
        ), refreshed);
    }

    @Test
    void leavesCurrentGuideLoreUnchanged() {
        List<String> current = List.of(
                "lang:guide-gui.rarity-line",
                "",
                "{description_lines}",
                "",
                "{effect_lines}"
        );

        assertTrue(ConfigManager.refreshEnchantmentGuideLore(current) == current);
    }

    @Test
    void anvilDefaultsAreAddedOnceAndPreserveExistingSwitches() {
        YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                new java.io.File("src/main/resources/config.yml"));
        assertEquals(Boolean.FALSE, defaults.get("anvil.prevent-no-upgrade"));
        assertTrue(defaults.getBoolean("anvil.allow-partial-apply"));
        YamlConfiguration config = new YamlConfiguration();
        config.set("obtain.anvil", false);
        config.set("anvil.allow-partial-apply", false);

        assertTrue(ConfigManager.refreshAnvilConfig(config, defaults));
        assertEquals(Boolean.FALSE, config.get("anvil.prevent-no-upgrade"));
        assertFalse(config.getBoolean("anvil.allow-partial-apply"));
        assertFalse(config.getBoolean("obtain.anvil"));
        assertFalse(ConfigManager.refreshAnvilConfig(config, defaults));
    }

    @Test
    void anvilUpgradeKeepsProtectionWhenAnAdministratorEnabledIt() {
        YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                new java.io.File("src/main/resources/config.yml"));
        YamlConfiguration config = new YamlConfiguration();
        config.set("anvil.prevent-no-upgrade", true);

        assertTrue(ConfigManager.refreshAnvilConfig(config, defaults));
        assertTrue(config.getBoolean("anvil.prevent-no-upgrade"));
        assertTrue(config.getBoolean("anvil.allow-partial-apply"));
        assertFalse(ConfigManager.refreshAnvilConfig(config, defaults));
    }

    @Test
    void oldLimitsConfigGainsSpearGroupFromTridents() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("item-groups.tridents", 6);

        assertTrue(ConfigManager.refreshLimitsConfig(config));
        assertEquals(6, config.getInt("item-groups.spears"));
        assertTrue(config.getBoolean("mob-drop-enchantment-limit.enabled"));
        assertEquals("TRIM", config.getString("mob-drop-enchantment-limit.overflow-action"));
    }

    @Test
    void customSpearGroupLimitIsPreserved() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("item-groups.tridents", 6);
        config.set("item-groups.spears", 4);
        config.set("mob-drop-enchantment-limit.enabled", false);
        config.set("mob-drop-enchantment-limit.overflow-action", "REMOVE_DROP");

        assertFalse(ConfigManager.refreshLimitsConfig(config));
        assertEquals(4, config.getInt("item-groups.spears"));
        assertFalse(config.getBoolean("mob-drop-enchantment-limit.enabled"));
        assertEquals("REMOVE_DROP", config.getString("mob-drop-enchantment-limit.overflow-action"));
    }

    @Test
    void oldLimitsConfigGainsMobDropEnchantmentLimitSettings() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("item-groups.spears", 4);

        assertTrue(ConfigManager.refreshLimitsConfig(config));
        assertTrue(config.getBoolean("mob-drop-enchantment-limit.enabled"));
        assertEquals("TRIM", config.getString("mob-drop-enchantment-limit.overflow-action"));
    }

    @Test
    void oldCustomItemsConfigGainsAnvilBreakthroughStone() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("stellaris-codex.preview.material", "ENCHANTED_BOOK");

        assertTrue(ConfigManager.refreshCustomItemsConfig(config));
        assertEquals("ECHO_SHARD", config.getString("anvil-breakthrough-stone.material"));
        assertEquals(10030, config.getInt("anvil-breakthrough-stone.custom-model-data"));
        assertEquals("", config.getString("anvil-breakthrough-stone.item-model"));
        assertEquals("", config.getString("anvil-breakthrough-stone.tooltip-style"));
        assertEquals("", config.getString("anvil-breakthrough-stone.craftengine-item"));
        assertTrue(config.getBoolean("anvil-breakthrough-stone.glow"));
    }

    @Test
    void customAnvilBreakthroughStoneConfigIsPreservedWhileNewDisenchantItemsAreAdded() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("anvil-breakthrough-stone.material", "AMETHYST_SHARD");
        config.set("anvil-breakthrough-stone.custom-model-data", 7);

        assertTrue(ConfigManager.refreshCustomItemsConfig(config));
        assertEquals("AMETHYST_SHARD", config.getString("anvil-breakthrough-stone.material"));
        assertEquals(7, config.getInt("anvil-breakthrough-stone.custom-model-data"));
        assertEquals("VANILLA", config.getString("disenchant-stone.items.pure-law-glass.source"));
    }

    @Test
    void oldCustomItemsConfigGainsSourceSpecificDisenchantItems() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("disenchant-stone.tiers.tier-1.material", "PRISMARINE_SHARD");

        assertTrue(ConfigManager.refreshCustomItemsConfig(config));
        assertEquals("VANILLA", config.getString("disenchant-stone.items.pure-law-glass.source"));
        assertEquals("FOTIA", config.getString("disenchant-stone.items.star-scar-prism.source"));
        assertEquals("ANY", config.getString("disenchant-stone.items.origin-sanctum-core.source"));
        assertEquals(80, config.getInt("disenchant-stone.items.pure-law-glass.success-chance"));
        assertEquals(90, config.getInt("disenchant-stone.items.star-scar-prism.success-chance"));
        assertEquals(100, config.getInt("disenchant-stone.items.origin-sanctum-core.success-chance"));
    }
}
