package gg.fotia.enchantment.config;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnchantmentConfigValidationTest {

    @TempDir
    Path tempDir;

    @Test
    void invalidMaterialReportsExactConfigPath() {
        File file = tempDir.resolve("bad_material.yml").toFile();
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", "bad_material");
        yaml.set("applicable-items", List.of("NOT_A_MATERIAL"));

        List<EnchantmentConfig.ConfigIssue> issues = EnchantmentConfig.validateForLoad(yaml, file);

        assertEquals(1, issues.size());
        assertEquals("bad_material", issues.get(0).enchantmentId());
        assertEquals(file.getAbsolutePath(), issues.get(0).filePath());
        assertEquals("applicable-items[0]", issues.get(0).path());
        assertTrue(issues.get(0).message().contains("未知物品或物品类别"));
    }

    @Test
    void missingApplicableItemsRejectsTheEnchantmentConfiguration() {
        File file = tempDir.resolve("missing_applicable_items.yml").toFile();
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", "missing_applicable_items");

        List<EnchantmentConfig.ConfigIssue> issues = EnchantmentConfig.validateForLoad(yaml, file);

        assertTrue(issues.stream().anyMatch(issue ->
                "applicable-items".equals(issue.path())), () -> issues.toString());
    }

    @Test
    void emptyApplicableItemsRejectsTheEnchantmentConfiguration() {
        File file = tempDir.resolve("empty_applicable_items.yml").toFile();
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", "empty_applicable_items");
        yaml.set("applicable-items", List.of());

        List<EnchantmentConfig.ConfigIssue> issues = EnchantmentConfig.validateForLoad(yaml, file);

        assertTrue(issues.stream().anyMatch(issue ->
                "applicable-items".equals(issue.path())), () -> issues.toString());
    }

    @Test
    void allApplicableItemsSentinelIsAcceptedExplicitly() {
        File file = tempDir.resolve("all_applicable_items.yml").toFile();
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", "all_applicable_items");
        yaml.set("applicable-items", List.of("ALL"));

        List<EnchantmentConfig.ConfigIssue> issues = EnchantmentConfig.validateForLoad(yaml, file);

        assertTrue(issues.isEmpty(), () -> issues.toString());
    }

    @Test
    void invalidEffectReportsExactNestedConfigPaths() {
        File file = tempDir.resolve("bad_effect.yml").toFile();
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", "bad_effect");
        yaml.set("effects", List.of(Map.of(
                "cooldown", -1,
                "actions", List.of(Map.of("value", 1))
        )));

        List<EnchantmentConfig.ConfigIssue> issues = EnchantmentConfig.validateForLoad(yaml, file);

        assertTrue(issues.stream().anyMatch(issue ->
                "effects[0].trigger".equals(issue.path())
                        && issue.message().contains("缺少必填字段")));
        assertTrue(issues.stream().anyMatch(issue ->
                "effects[0].cooldown".equals(issue.path())
                        && issue.message().contains("不能小于 0")));
        assertTrue(issues.stream().anyMatch(issue ->
                "effects[0].actions[0].type".equals(issue.path())
                        && issue.message().contains("缺少必填字段")));
    }

    @Test
    void invalidYamlReportsFileAndLineLocation() throws IOException {
        File file = tempDir.resolve("broken.yml").toFile();
        Files.writeString(file.toPath(), "id: broken\neffects:\n  - trigger: HOLD\n    actions: [\n",
                StandardCharsets.UTF_8);

        Exception ex = assertThrows(Exception.class, () -> EnchantmentConfig.loadYaml(file));
        EnchantmentConfig.ConfigIssue issue = EnchantmentConfig.yamlLoadIssue(file, ex);

        assertEquals("broken", issue.enchantmentId());
        assertEquals(file.getAbsolutePath(), issue.filePath());
        assertTrue(issue.path().contains("line"));
        assertTrue(issue.path().contains("column"));
        assertTrue(issue.message().contains("YAML 语法错误"));
    }

    @Test
    void villagerTradePriceRangeAcceptsLegacyMinMaxSection() {
        File file = tempDir.resolve("legacy_price_range.yml").toFile();
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", "legacy_price_range");
        yaml.createSection("villager-trade-price-range", Map.of(
                "min", 12,
                "max", 32
        ));

        List<EnchantmentConfig.ConfigIssue> issues = EnchantmentConfig.validateForLoad(yaml, file);

        assertTrue(issues.stream().noneMatch(issue ->
                "villager-trade-price-range".equals(issue.path())), () -> issues.toString());
    }

    @Test
    void emptyVillagerTradePriceRangeIsIgnoredWhenVillagerTradeDisabled() {
        File file = tempDir.resolve("disabled_villager_trade.yml").toFile();
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", "disabled_villager_trade");
        yaml.set("villager-trade-price-range", List.of());
        yaml.createSection("obtain", Map.of(
                "villager-trade", false,
                "villager-trade-price-range", List.of()
        ));

        List<EnchantmentConfig.ConfigIssue> issues = EnchantmentConfig.validateForLoad(yaml, file);

        assertTrue(issues.stream().noneMatch(issue ->
                issue.path().contains("villager-trade-price-range")), () -> issues.toString());
    }

    @Test
    void bundledEnchantmentResourcesPassRuntimeValidation() throws IOException, InvalidConfigurationException {
        Path enchantments = Path.of("src", "main", "resources", "enchantments");
        try (Stream<Path> stream = Files.walk(enchantments)) {
            for (Path path : stream.filter(file -> file.toString().endsWith(".yml")).toList()) {
                File file = path.toFile();
                YamlConfiguration yaml = EnchantmentConfig.loadYaml(file);
                List<EnchantmentConfig.ConfigIssue> issues = EnchantmentConfig.validateForLoad(yaml, file);

                assertTrue(issues.isEmpty(), () -> path + " should pass runtime validation: " + issues);
            }
        }
    }

    @Test
    void bothGuidesUseValidYamlAndRunnableEventActionPairs() throws Exception {
        Pattern examples = Pattern.compile("(?m)^\\| `(\\w+)` \\| `(\\w+)` \\| .*?`(\\{type: .+})` \\|$");
        Pattern fences = Pattern.compile("(?s)```yaml\\s*\\n(.+?)```");
        for (String name : List.of("VIBEDOC.md", "VIBEDOC.en.md")) {
            String guide = Files.readString(Path.of(name), StandardCharsets.UTF_8);
            var code = fences.matcher(guide);
            while (code.find()) {
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.loadFromString(code.group(1));
                if (yaml.contains("effects")) {
                    if (!yaml.contains("applicable-items")) yaml.set("applicable-items", List.of("ALL"));
                    var issues = EnchantmentConfig.validateForLoad(yaml, new File(name));
                    assertTrue(issues.isEmpty(), () -> name + ": " + code.group(1) + issues);
                }
            }
            var rows = examples.matcher(guide);
            int count = 0;
            while (rows.find()) {
                String id = rows.group(1);
                if (!PipelineIds.action(id)) continue;
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.loadFromString("applicable-items: [ALL]\neffects:\n  - trigger: " + rows.group(2)
                        + "\n    actions:\n      - " + rows.group(3));
                var issues = EnchantmentConfig.validateForLoad(yaml, new File(name));
                assertTrue(issues.isEmpty(), () -> name + ": " + id + issues);
                count++;
            }
            assertEquals(292, count, name);
        }
    }

    @Test
    void rejectsUnknownIdsIncludingNestedConditions() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("applicable-items", List.of("BOOTS"));
        yaml.set("effects", List.of(Map.of("trigger", "WEARR",
                "conditions", List.of(Map.of("type", "none_of",
                        "conditions", List.of(Map.of("type", "chacne")))),
                "actions", List.of(Map.of("type", "SPEEED_BOOST")))));
        var issues = EnchantmentConfig.validateForLoad(yaml, tempDir.resolve("invalid.yml").toFile());
        assertEquals(List.of("effects[0].trigger", "effects[0].conditions[0].conditions[0].type",
                "effects[0].actions[0].type"), issues.stream().map(EnchantmentConfig.ConfigIssue::path).toList());
    }

    @Test
    void validatesEventCompatibilityFiltersAndActionConditionsAtTheirOwnPaths() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("applicable-items", List.of("PICKAXE"));
        yaml.set("effects", List.of(Map.of("trigger", "MINE_BLOCK", "actions", List.of(
                Map.of("type", "XP_MULTIPLY", "value", 2),
                Map.of("type", "AREA_BREAK", "allowed-blocks", List.of("STONE", "BAD_STONE_ID"),
                        "conditions", List.of(Map.of("type", "time", "value", "25000-30000"))),
                Map.of("type", "NEARBY_ENEMY_SLOW", "target-filter", Map.of("max-target", 1)),
                Map.of("type", "SOUND", "sound", "block.note_block.harp", "pitch", "{bad} * 2")))));
        var issues = EnchantmentConfig.validateForLoad(yaml, tempDir.resolve("invalid.yml").toFile());
        var paths = issues.stream().map(EnchantmentConfig.ConfigIssue::path).toList();
        assertTrue(paths.containsAll(List.of("effects[0].actions[0].type", "effects[0].actions[1].allowed-blocks",
                "effects[0].actions[1].conditions[0].value", "effects[0].actions[2].target-filter.max-target",
                "effects[0].actions[3].pitch")), paths.toString());
    }

    @Test
    void rejectsMissingEventObjectsAndInvalidSmeltRecipes() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("applicable-items", List.of("PICKAXE"));
        yaml.set("effects", List.of(Map.of("trigger", "GAIN_XP",
                        "conditions", List.of(Map.of("type", "event_block_is", "blocks", List.of("STONE"))),
                        "actions", List.of(Map.of("type", "ADD_POTION_TARGET", "potion", "slowness"))),
                Map.of("trigger", "MINE_BLOCK", "actions", List.of(
                        Map.of("type", "DROP_AUTO_SMELT", "recipes", Map.of("RAW_IRON", "BAD_INGOT_ID"))))));
        var issues = EnchantmentConfig.validateForLoad(yaml, tempDir.resolve("invalid.yml").toFile());
        var paths = issues.stream().map(EnchantmentConfig.ConfigIssue::path).toList();
        assertEquals(List.of("effects[0].conditions[0].type", "effects[0].actions[0].type",
                "effects[1].actions[0].recipes.RAW_IRON"), paths);
    }

    @Test
    void migratesOnlyTheExactBundledWindwalkerEffects() {
        var old = List.of(Map.of("trigger", "HOLD", "conditions", List.of(), "actions",
                List.of(Map.of("type", "SPEED_BOOST", "value", "{level} * 10"),
                        Map.of("type", "PARTICLE", "particle", "CLOUD", "count", 2))));
        var migrated = EnchantmentConfig.upgradeWindwalker("windwalker", old);
        assertEquals("WEAR", ((Map<?, ?>) migrated.getFirst()).get("trigger"));
        assertEquals(old, EnchantmentConfig.upgradeWindwalker("custom", old));
        var custom = List.of(Map.of("trigger", "HOLD", "conditions", List.of(), "actions",
                List.of(Map.of("type", "SPEED_BOOST", "value", "{level} * 5"))));
        assertEquals(custom, EnchantmentConfig.upgradeWindwalker("windwalker", custom));
    }
}
