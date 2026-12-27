package gg.fotia.enchantment.config;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.core.EnchantingTableLevelPolicy;
import gg.fotia.enchantment.core.EnchantmentLimitPolicy;
import gg.fotia.enchantment.core.MobDropOverflowAction;
import gg.fotia.enchantment.item.CodexRarityWeights;
import gg.fotia.enchantment.lore.item.EnchantmentRarityOrder;
import gg.fotia.enchantment.lore.item.EnchantmentSlotLore;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class ConfigManager {

    private static final String GRINDSTONE_CONFIG_BLOCK = """

            # ============================================
            # 砂轮
            # EN: Grindstone behavior
            # ============================================
            grindstone:
              # 是否禁用原版砂轮交互；启用后玩家无法打开或使用砂轮
              # EN: Whether to disable vanilla grindstones; when true, players cannot open or use grindstones
              disabled: false
            """;

    private static final String NATURAL_ORE_PROTECTION_CONFIG_BLOCK = """

            # ============================================
            # 自然矿石保护
            # EN: Natural ore protection
            # ============================================
            mining:
              natural-ore-protection:
                # 启用后，玩家放置的矿石不会触发挖矿自定义道具掉落、MINE_ORE、BLOCK_ITEM_DROP 或 BONUS_DROP。
                # 标记保存在区块数据中，服务器重启或区块卸载后仍然有效，可阻止精准采集矿石反复放置、挖掘刷取掉落。
                # EN: Prevent player-placed ores from triggering mining drops and related effects; markers persist in chunk data.
                enabled: true
                # 需要追踪的方块。支持精确 Bukkit Material 名称，以及前缀或后缀通配符 *。
                # 默认 *_ORE 包含普通、深板岩和下界矿石；ANCIENT_DEBRIS 需要单独列出。
                # EN: Tracked Bukkit materials. Exact names and prefix/suffix wildcards are supported.
                tracked-materials:
                  - "*_ORE"
                  - "ANCIENT_DEBRIS"
            """;

    private static final List<String> NATURAL_ORE_PROTECTION_CHILD_LINES = List.of(
            "  natural-ore-protection:",
            "    # 启用后，玩家放置的矿石不会触发挖矿自定义道具掉落、MINE_ORE、BLOCK_ITEM_DROP 或 BONUS_DROP。",
            "    # 标记保存在区块数据中，服务器重启或区块卸载后仍然有效，可阻止精准采集矿石反复放置、挖掘刷取掉落。",
            "    # EN: Prevent player-placed ores from triggering mining drops and related effects; markers persist in chunk data.",
            "    enabled: true",
            "    # 需要追踪的方块。支持精确 Bukkit Material 名称，以及前缀或后缀通配符 *。",
            "    # 默认 *_ORE 包含普通、深板岩和下界矿石；ANCIENT_DEBRIS 需要单独列出。",
            "    # EN: Tracked Bukkit materials. Exact names and prefix/suffix wildcards are supported.",
            "    tracked-materials:",
            "      - \"*_ORE\"",
            "      - \"ANCIENT_DEBRIS\"");

    private final FotiaEnchantment plugin;
    private volatile YamlConfiguration mainConfig;
    private volatile YamlConfiguration rarityConfig;
    private volatile YamlConfiguration groupsConfig;
    private volatile YamlConfiguration itemsConfig;
    private volatile YamlConfiguration enchantmentBooksConfig;
    private volatile YamlConfiguration limitsConfig;
    private volatile Map<String, YamlConfiguration> guiConfigs = new HashMap<>();
    private List<EnchantmentConfig.ConfigIssue> configIssues = Collections.emptyList();
    private boolean bundledDefaultEnchantmentsInstalled;

    // ==================== 派生缓存 (加载/重载时重建, 供热路径 O(1) 读取) ====================

    /** 材质 → 附魔数量上限 惰性缓存, 避免每次查询遍历 limits.yml */
    private final Map<Material, Integer> materialLimitCache = new ConcurrentHashMap<>();

    /** 稀有度 → 排序名次 预计算表 */
    private volatile Map<String, Integer> rarityRankCache = Map.of();

    /** 未预载 GUI id 的动态加载缓存, 避免重复磁盘读取 */
    private final Map<String, YamlConfiguration> dynamicGuiConfigs = new ConcurrentHashMap<>();

    /** 单件装备默认附魔上限缓存 */
    private volatile int maxEnchantmentsPerItem = 8;

    /** 附魔槽位显示模式缓存 */
    private volatile String enchantSlotDisplayMode = EnchantmentSlotLore.MODE_LINES;

    /** 是否限制生物死亡掉落装备的附魔数量 */
    private volatile boolean mobDropEnchantmentLimitEnabled = true;

    /** 生物掉落装备超过附魔上限时的处理方式 */
    private volatile MobDropOverflowAction mobDropOverflowAction = MobDropOverflowAction.TRIM;

    /** 附魔组 → max-per-item 上限 预解析表 (groups.yml) */
    private volatile Map<String, Integer> groupMaxPerItem = Map.of();

    /** 配置代数, 每次加载/重载递增; 供监听器判断自身派生缓存是否过期 */
    private volatile int configGeneration;

    private static final List<String> GUI_CONFIG_IDS = List.of(
            "admin", "fragment-craft", "codex", "enchantment-guide", "disenchant", "anvil-breakthrough");

    public ConfigManager(FotiaEnchantment plugin) {
        this.plugin = plugin;
    }

    /** 在后台构建独立实例，不修改正在被游戏线程读取的配置。 */
    public ConfigManager prepareReload() {
        ConfigManager prepared = new ConfigManager(plugin);
        prepared.configGeneration = configGeneration;
        prepared.reload();
        return prepared;
    }

    /**
     * 加载所有配置文件
     */
    public void loadAll() {
        List<EnchantmentConfig.ConfigIssue> issues = new ArrayList<>();
        bundledDefaultEnchantmentsInstalled = false;
        // 保存默认配置文件
        saveDefaultResource("config.yml");
        saveDefaultResource("rarity.yml");
        saveDefaultResource("groups.yml");
        saveDefaultGuiConfigs();
        saveDefaultResource("limits.yml");
        saveDefaultResource("items/custom-items.yml");
        saveDefaultResource("items/enchantment-books.yml");

        // 保存默认原版附魔覆盖配置
        saveDefaultResource("vanilla/sharpness.yml");
        saveDefaultResource("vanilla/mending.yml");
        saveDefaultResource("vanilla/lunge.yml");

        // 保存默认自定义附魔配置
        saveDefaultEnchantments();

        loadFiles(issues);
    }

    public void reload() {
        bundledDefaultEnchantmentsInstalled = false;
        saveDefaultGuiConfigs();
        loadFiles(new ArrayList<>());
    }

    private void loadFiles(List<EnchantmentConfig.ConfigIssue> issues) {
        mainConfig = loadConfig("config.yml", issues);
        if (issues.isEmpty() && appendMissingGrindstoneConfig(mainConfig)) {
            mainConfig = loadConfig("config.yml", issues);
        }
        if (issues.isEmpty() && ensureEnchantingTableLevelRollConfig(mainConfig)) {
            mainConfig = loadConfig("config.yml", issues);
        }
        if (issues.isEmpty() && appendMissingNaturalOreProtectionConfig(mainConfig)) {
            mainConfig = loadConfig("config.yml", issues);
        }
        if (issues.isEmpty() && appendMissingRangeConfig(mainConfig)) {
            mainConfig = loadConfig("config.yml", issues);
        }
        if (issues.isEmpty() && ensureItemValidityBatchConfig(mainConfig)) {
            mainConfig = loadConfig("config.yml", issues);
        }
        if (issues.isEmpty()) {
            ensureAnvilConfig(mainConfig);
        }
        rarityConfig = loadConfig("rarity.yml", issues);
        groupsConfig = loadConfig("groups.yml", issues);
        loadGuiConfigs(issues);
        limitsConfig = loadConfig("limits.yml", issues);
        if (issues.isEmpty()) {
            refreshAndSaveLimitsConfig(limitsConfig);
        }
        itemsConfig = loadConfig("items/custom-items.yml", issues);
        if (issues.isEmpty()) {
            refreshAndSaveCustomItemsConfig(itemsConfig);
        }
        enchantmentBooksConfig = loadConfig("items/enchantment-books.yml", issues);
        rebuildDerivedCaches();
        configIssues = List.copyOf(issues);
    }

    /**
     * 重建配置派生缓存, 必须在全部配置加载完成后调用
     */
    private void rebuildDerivedCaches() {
        materialLimitCache.clear();
        dynamicGuiConfigs.clear();
        rarityRankCache = EnchantmentRarityOrder.rankMap(rarityConfig);
        maxEnchantmentsPerItem = mainConfig.getInt("max-enchantments-per-item", 8);
        enchantSlotDisplayMode = EnchantmentSlotLore.normalizeDisplayMode(
                mainConfig.getString("item-lore.enchant-slots.display-mode", EnchantmentSlotLore.MODE_LINES));
        mobDropEnchantmentLimitEnabled = limitsConfig.getBoolean("mob-drop-enchantment-limit.enabled", true);
        mobDropOverflowAction = MobDropOverflowAction.parse(
                limitsConfig.getString("mob-drop-enchantment-limit.overflow-action", "TRIM"));
        groupMaxPerItem = buildGroupLimits(groupsConfig);
        configGeneration++;
    }

    private static Map<String, Integer> buildGroupLimits(YamlConfiguration config) {
        if (config == null) {
            return Map.of();
        }
        Map<String, Integer> limits = new HashMap<>();
        for (String key : config.getKeys(false)) {
            int max = config.getInt(key + ".max-per-item", -1);
            if (max >= 0) {
                limits.put(key.toLowerCase(Locale.ROOT), max);
            }
        }
        return limits.isEmpty() ? Map.of() : Map.copyOf(limits);
    }

    /**
     * 获取附魔组在单件物品上的数量上限; 未配置返回 -1 (不限制)
     */
    public int getGroupMaxPerItem(String group) {
        if (group == null || group.isBlank()) {
            return -1;
        }
        Integer limit = groupMaxPerItem.get(group.toLowerCase(Locale.ROOT));
        return limit != null ? limit : -1;
    }

    /**
     * 当前配置代数, 每次加载/重载递增
     */
    public int getConfigGeneration() {
        return configGeneration;
    }

    /**
     * 加载指定配置文件
     */
    private YamlConfiguration loadConfig(String path, List<EnchantmentConfig.ConfigIssue> issues) {
        File file = new File(plugin.getDataFolder(), path);
        if (!file.exists()) {
            saveDefaultResource(path);
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (Exception ex) {
            EnchantmentConfig.ConfigIssue issue = EnchantmentConfig.yamlLoadIssue(file, ex);
            issues.add(issue);
            plugin.getLogger().warning(EnchantmentConfig.formatConfigIssue(issue));
        }
        return yaml;
    }

    /**
     * 保存默认资源文件（如果不存在）
     */
    private void saveDefaultResource(String resourcePath) {
        File outFile = new File(plugin.getDataFolder(), resourcePath);
        if (outFile.exists()) {
            return;
        }

        // 确保父目录存在
        File parentDir = outFile.getParentFile();
        if (!parentDir.exists()) {
            parentDir.mkdirs();
        }

        try (InputStream in = plugin.getResource(resourcePath)) {
            if (in == null) {
                plugin.getLogger().warning("无法在jar中找到资源文件: " + resourcePath);
                return;
            }
            try (OutputStream out = Files.newOutputStream(outFile.toPath())) {
                byte[] buf = new byte[1024];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
            }
        } catch (IOException e) {
            plugin.getLogger().severe("无法保存默认配置文件: " + resourcePath);
            e.printStackTrace();
        }
    }

    private void ensureAnvilConfig(YamlConfiguration config) {
        if (config.contains("anvil.prevent-no-upgrade") && config.contains("anvil.allow-partial-apply")) {
            return;
        }
        File file = new File(plugin.getDataFolder(), "config.yml");
        try (InputStream stream = plugin.getResource("config.yml")) {
            if (stream == null) return;
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new java.io.InputStreamReader(stream, StandardCharsets.UTF_8));
            boolean append = !config.contains("anvil");
            if (!refreshAnvilConfig(config, defaults)) return;
            if (append) {
                // 首次迁移只追加新段落，保留服主已有的注释和排版。
                YamlConfiguration addition = new YamlConfiguration();
                refreshAnvilConfig(addition, defaults);
                Files.writeString(file.toPath(), "\n" + addition.saveToString(), StandardCharsets.UTF_8,
                        StandardOpenOption.APPEND);
            } else {
                config.save(file);
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("无法向 config.yml 写入铁砧配置: " + ex.getMessage());
        }
    }

    static boolean refreshAnvilConfig(YamlConfiguration config, YamlConfiguration defaults) {
        ConfigurationSection anvil = defaults.getConfigurationSection("anvil");
        if (anvil == null || (config.contains("anvil") && !config.isConfigurationSection("anvil"))) {
            return false;
        }
        boolean changed = false;
        for (String key : anvil.getKeys(false)) {
            String path = "anvil." + key;
            if (config.contains(path, true)) continue;
            config.set(path, anvil.get(key));
            config.setComments(path, anvil.getComments(key));
            changed = true;
        }
        return changed;
    }

    private boolean appendMissingGrindstoneConfig(YamlConfiguration config) {
        if (config == null || config.contains("grindstone")) {
            return false;
        }

        File file = new File(plugin.getDataFolder(), "config.yml");
        try {
            Files.writeString(file.toPath(), GRINDSTONE_CONFIG_BLOCK, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            return true;
        } catch (IOException ex) {
            plugin.getLogger().warning("无法向 config.yml 追加砂轮配置: " + ex.getMessage());
            return false;
        }
    }

    private boolean appendMissingRangeConfig(YamlConfiguration config) {
        if (config == null || config.contains("mining.range.max-wait-ticks")) return false;
        Path path = new File(plugin.getDataFolder(), "config.yml").toPath();
        try (InputStream stream = plugin.getResource("config.yml")) {
            if (stream == null) return false;
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new java.io.InputStreamReader(stream, StandardCharsets.UTF_8));
            ConfigurationSection limits = defaults.getConfigurationSection("mining.range");
            if (limits == null) return false;
            List<String> lines = new ArrayList<>(Files.readAllLines(path, StandardCharsets.UTF_8));
            for (int i = 0; i < lines.size(); i++) {
                if (!lines.get(i).matches("^mining:\\s*(#.*)?$")) continue;
                if (config.contains("mining.range")) {
                    for (int j = i + 1; j < lines.size(); j++) {
                        String line = lines.get(j);
                        if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
                        if (!line.startsWith(" ")) break;
                        if (!line.matches("^  range:\\s*(#.*)?$")) continue;
                        lines.add(j + 1, "    max-wait-ticks: " + limits.getInt("max-wait-ticks"));
                        Files.write(path, lines, StandardCharsets.UTF_8);
                        return true;
                    }
                    return false;
                }
                List<String> additions = new ArrayList<>();
                additions.add("  # 范围操作的全局安全上限，超出每批限额时分批继续。");
                additions.add("  range:");
                for (String key : limits.getKeys(false)) {
                    additions.add("    " + key + ": " + limits.getInt(key));
                }
                lines.addAll(i + 1, additions);
                Files.write(path, lines, StandardCharsets.UTF_8);
                return true;
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("无法向 config.yml 写入范围上限: " + ex.getMessage());
        }
        return false;
    }

    private boolean appendMissingNaturalOreProtectionConfig(YamlConfiguration config) {
        if (config == null || config.contains("mining.natural-ore-protection")) {
            return false;
        }

        File file = new File(plugin.getDataFolder(), "config.yml");
        try {
            if (config.contains("mining")) {
                List<String> lines = new ArrayList<>(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8));
                for (int index = 0; index < lines.size(); index++) {
                    String line = lines.get(index);
                    String stripped = line.stripLeading();
                    boolean topLevel = stripped.length() == line.length();
                    if (!topLevel || !(stripped.equals("mining:") || stripped.startsWith("mining: #"))) {
                        continue;
                    }
                    lines.addAll(index + 1, NATURAL_ORE_PROTECTION_CHILD_LINES);
                    Files.write(file.toPath(), lines, StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
                    return true;
                }
                config.set("mining.natural-ore-protection.enabled", true);
                config.set("mining.natural-ore-protection.tracked-materials",
                        List.of("*_ORE", "ANCIENT_DEBRIS"));
                config.save(file);
                return true;
            }
            Files.writeString(file.toPath(), NATURAL_ORE_PROTECTION_CONFIG_BLOCK, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            return true;
        } catch (IOException ex) {
            plugin.getLogger().warning("无法向 config.yml 追加自然矿石保护配置: " + ex.getMessage());
            return false;
        }
    }

    private boolean ensureItemValidityBatchConfig(YamlConfiguration config) {
        if (config == null || config.contains("performance.item-validity-check-players-per-run")) {
            return false;
        }

        Path path = new File(plugin.getDataFolder(), "config.yml").toPath();
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(path, StandardCharsets.UTF_8));
            for (int index = 0; index < lines.size(); index++) {
                String line = lines.get(index);
                if (!line.trim().startsWith("item-validity-check-interval:")) {
                    continue;
                }
                String indent = line.substring(0, line.indexOf(line.trim()));
                lines.add(index + 1, indent + "# 每轮最多处理的玩家数。在线人数较多时可调低，完整检查会自动分到后续轮次");
                lines.add(index + 2, indent + "# EN: Maximum players processed per run; remaining players are handled in later runs");
                lines.add(index + 3, indent + "item-validity-check-players-per-run: 8");
                Files.write(path, lines, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
                return true;
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("无法向 config.yml 写入物品有效性检查批次配置: " + ex.getMessage());
        }
        return false;
    }

    private boolean ensureEnchantingTableLevelRollConfig(YamlConfiguration config) {
        if (config == null || config.contains("enchanting-table.level-roll", true)) {
            return false;
        }

        config.set("enchanting-table.level-roll.enabled", true);
        writeDefaultLevelTier(config, "low", 10, Map.of(1, 100, 2, 10));
        writeDefaultLevelTier(config, "medium", 20, Map.of(1, 70, 2, 45, 3, 15, 4, 3));
        writeDefaultLevelTier(config, "high", 30, Map.of(1, 35, 2, 45, 3, 30, 4, 14, 5, 5));

        try {
            config.save(new File(plugin.getDataFolder(), "config.yml"));
            return true;
        } catch (IOException ex) {
            plugin.getLogger().warning("无法向 config.yml 写入附魔台等级权重配置: " + ex.getMessage());
            return false;
        }
    }

    private static void writeDefaultLevelTier(YamlConfiguration config,
                                              String key,
                                              int maxCost,
                                              Map<Integer, Integer> weights) {
        String path = "enchanting-table.level-roll.tiers." + key;
        config.set(path + ".max-cost", maxCost);
        for (Map.Entry<Integer, Integer> entry : weights.entrySet()) {
            config.set(path + ".weights." + entry.getKey(), entry.getValue());
        }
    }

    private void saveDefaultGuiConfigs() {
        for (String id : GUI_CONFIG_IDS) {
            String resourcePath = "gui/" + id + ".yml";
            saveDefaultResource(resourcePath);
            refreshExistingGuiConfig(resourcePath);
        }
    }

    private void refreshExistingGuiConfig(String resourcePath) {
        if (!"gui/enchantment-guide.yml".equals(resourcePath)) {
            return;
        }

        File file = new File(plugin.getDataFolder(), resourcePath);
        if (!file.exists() || !file.isFile()) {
            return;
        }

        try {
            YamlConfiguration yaml = EnchantmentConfig.loadYaml(file);
            String path = "menus.enchantment-guide.items.enchantment.lore";
            List<String> current = yaml.getStringList(path);
            List<String> refreshed = refreshEnchantmentGuideLore(current);
            if (refreshed != current) {
                yaml.set(path, refreshed);
                yaml.save(file);
            }
        } catch (IOException | org.bukkit.configuration.InvalidConfigurationException ex) {
            plugin.getLogger().warning("无法更新图鉴 GUI 配置: " + resourcePath + "，" + ex.getMessage());
        }
    }

    static List<String> refreshEnchantmentGuideLore(List<String> lore) {
        if (lore == null || lore.isEmpty()) {
            return lore;
        }

        boolean changed = false;
        List<String> refreshed = new ArrayList<>(lore.size() + 2);
        for (String line : lore) {
            if (isPlaceholder(line, "trigger_lines")) {
                refreshed.add("{description_lines}");
                changed = true;
            } else {
                refreshed.add(line);
            }
        }

        boolean hasDescriptionLines = refreshed.stream().anyMatch(line -> isPlaceholder(line, "description_lines"));
        if (!hasDescriptionLines) {
            int effectIndex = indexOfPlaceholder(refreshed, "effect_lines");
            if (effectIndex >= 0) {
                refreshed.add(effectIndex, "");
                refreshed.add(effectIndex, "{description_lines}");
                changed = true;
            }
        }

        return changed ? List.copyOf(refreshed) : lore;
    }

    private static int indexOfPlaceholder(List<String> lines, String placeholder) {
        for (int i = 0; i < lines.size(); i++) {
            if (isPlaceholder(lines.get(i), placeholder)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isPlaceholder(String line, String placeholder) {
        return line != null && line.trim().equals("{" + placeholder + "}");
    }

    private void loadGuiConfigs(List<EnchantmentConfig.ConfigIssue> issues) {
        Map<String, YamlConfiguration> loaded = new HashMap<>();
        for (String id : GUI_CONFIG_IDS) {
            loaded.put(id, loadConfig("gui/" + id + ".yml", issues));
        }
        guiConfigs = Map.copyOf(loaded);
    }

    private void refreshAndSaveLimitsConfig(YamlConfiguration config) {
        if (!refreshLimitsConfig(config)) {
            return;
        }
        try {
            config.save(new File(plugin.getDataFolder(), "limits.yml"));
        } catch (IOException ex) {
            plugin.getLogger().warning("无法保存附魔数量限制迁移配置: limits.yml，" + ex.getMessage());
        }
    }

    static boolean refreshLimitsConfig(YamlConfiguration config) {
        if (config == null) {
            return false;
        }

        boolean changed = false;
        if (config.isConfigurationSection("item-groups") && !config.contains("item-groups.spears", true)) {
            config.set("item-groups.spears", config.getInt("item-groups.tridents", 6));
            changed = true;
        }
        if (!config.contains("mob-drop-enchantment-limit.enabled", true)) {
            config.set("mob-drop-enchantment-limit.enabled", true);
            changed = true;
        }
        if (!config.contains("mob-drop-enchantment-limit.overflow-action", true)) {
            config.set("mob-drop-enchantment-limit.overflow-action", "TRIM");
            changed = true;
        }
        return changed;
    }

    private void refreshAndSaveCustomItemsConfig(YamlConfiguration config) {
        if (!refreshCustomItemsConfig(config)) {
            return;
        }
        try {
            config.save(new File(plugin.getDataFolder(), "items/custom-items.yml"));
        } catch (IOException ex) {
            plugin.getLogger().warning("无法保存自定义道具迁移配置: items/custom-items.yml，" + ex.getMessage());
        }
    }

    static boolean refreshCustomItemsConfig(YamlConfiguration config) {
        if (config == null) {
            return false;
        }

        boolean changed = false;
        if (!config.contains("anvil-breakthrough-stone", true)) {
            config.set("anvil-breakthrough-stone.material", "ECHO_SHARD");
            config.set("anvil-breakthrough-stone.custom-model-data", 10030);
            config.set("anvil-breakthrough-stone.item-model", "");
            config.set("anvil-breakthrough-stone.tooltip-style", "");
            config.set("anvil-breakthrough-stone.craftengine-item", "");
            config.set("anvil-breakthrough-stone.glow", true);
            changed = true;
        }

        changed |= ensureDisenchantItem(config, "pure-law-glass", "VANILLA",
                "AMETHYST_SHARD", 10031, true, 1, false, 80, "divine");
        changed |= ensureDisenchantItem(config, "star-scar-prism", "FOTIA",
                "PRISMARINE_CRYSTALS", 10032, true, 3, true, 90, "divine");
        changed |= ensureDisenchantItem(config, "origin-sanctum-core", "ANY",
                "HEART_OF_THE_SEA", 10033, true, 5, true, 100, "divine");
        return changed;
    }

    private static boolean ensureDisenchantItem(YamlConfiguration config,
                                                String id,
                                                String source,
                                                String material,
                                                int customModelData,
                                                boolean glow,
                                                int maxRemove,
                                                boolean selectable,
                                                int successChance,
                                                String maxRarity) {
        String path = "disenchant-stone.items." + id;
        if (config.contains(path, true)) {
            return false;
        }

        config.set(path + ".source", source);
        config.set(path + ".material", material);
        config.set(path + ".custom-model-data", customModelData);
        config.set(path + ".item-model", "");
        config.set(path + ".tooltip-style", "");
        config.set(path + ".craftengine-item", "");
        config.set(path + ".glow", glow);
        config.set(path + ".max-remove", maxRemove);
        config.set(path + ".selectable", selectable);
        config.set(path + ".success-chance", successChance);
        config.set(path + ".destroy-on-fail", false);
        config.set(path + ".keep-level", true);
        config.set(path + ".max-rarity", maxRarity);
        return true;
    }

    /**
     * 保存内置的示例自定义附魔配置。
     */
    private void saveDefaultEnchantments() {
        if (!shouldSaveDefaultEnchantments(plugin.getDataFolder())) {
            return;
        }
        bundledDefaultEnchantmentsInstalled = true;
        for (String resource : listBundledEnchantmentResources()) {
            saveDefaultResource(resource);
        }
    }

    static boolean shouldSaveDefaultEnchantments(File dataFolder) {
        return !new File(dataFolder, "enchantments").exists();
    }

    private List<String> listBundledEnchantmentResources() {
        try {
            Path location = Path.of(plugin.getClass()
                    .getProtectionDomain()
                    .getCodeSource()
                    .getLocation()
                    .toURI());
            if (Files.isDirectory(location)) {
                Path enchantmentDir = location.resolve("enchantments");
                if (!Files.isDirectory(enchantmentDir)) {
                    return Collections.emptyList();
                }
                try (var stream = Files.walk(enchantmentDir)) {
                    return stream
                            .filter(path -> path.toString().toLowerCase().endsWith(".yml"))
                            .map(location::relativize)
                            .map(path -> path.toString().replace(File.separatorChar, '/'))
                            .sorted()
                            .toList();
                }
            }

            List<String> resources = new ArrayList<>();
            try (JarFile jar = new JarFile(location.toFile())) {
                var entries = jar.entries();
                while (entries.hasMoreElements()) {
                    JarEntry entry = entries.nextElement();
                    String name = entry.getName();
                    if (!entry.isDirectory()
                            && name.startsWith("enchantments/")
                            && name.toLowerCase().endsWith(".yml")) {
                        resources.add(name);
                    }
                }
            }
            Collections.sort(resources);
            return resources;
        } catch (IOException | URISyntaxException | IllegalArgumentException ex) {
            plugin.getLogger().warning("无法枚举内置附魔资源: " + ex.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== Getter 方法 ====================

    /**
     * 获取主配置
     */
    public YamlConfiguration getMainConfig() {
        return mainConfig;
    }

    /**
     * 获取稀有度配置
     */
    public YamlConfiguration getRarityConfig() {
        return rarityConfig;
    }

    /**
     * 获取附魔组配置
     */
    public YamlConfiguration getGroupsConfig() {
        return groupsConfig;
    }

    /**
     * 获取自定义道具配置
     */
    public YamlConfiguration getItemsConfig() {
        return itemsConfig;
    }

    /**
     * 获取自定义附魔书外观配置
     */
    public YamlConfiguration getEnchantmentBooksConfig() {
        return enchantmentBooksConfig;
    }

    /**
     * 获取 GUI 配置 (未预载的 id 首次从磁盘加载后缓存)
     */
    public YamlConfiguration getGuiConfig(String id) {
        YamlConfiguration config = guiConfigs.get(id);
        if (config != null) {
            return config;
        }
        YamlConfiguration dynamic = dynamicGuiConfigs.get(id);
        if (dynamic != null) {
            return dynamic;
        }
        List<EnchantmentConfig.ConfigIssue> issues = new ArrayList<>();
        YamlConfiguration loaded = loadConfig("gui/" + id + ".yml", issues);
        if (!issues.isEmpty()) {
            List<EnchantmentConfig.ConfigIssue> combined = new ArrayList<>(configIssues);
            combined.addAll(issues);
            configIssues = List.copyOf(combined);
        }
        dynamicGuiConfigs.put(id, loaded);
        return loaded;
    }

    public List<EnchantmentConfig.ConfigIssue> getConfigIssues() {
        return configIssues;
    }

    public boolean wereBundledDefaultEnchantmentsInstalled() {
        return bundledDefaultEnchantmentsInstalled;
    }

    /**
     * 获取附魔数量限制配置
     */
    public YamlConfiguration getLimitsConfig() {
        return limitsConfig;
    }

    // ==================== 便捷访问方法 ====================

    /**
     * 获取单件装备最大附魔数量
     */
    public int getMaxEnchantmentsPerItem() {
        return maxEnchantmentsPerItem;
    }

    /**
     * 获取指定材料的单件物品附魔数量上限 (按材质缓存, O(1))。
     */
    public int getMaxEnchantmentsForMaterial(Material material) {
        if (material == null) {
            return maxEnchantmentsPerItem;
        }
        Integer cached = materialLimitCache.get(material);
        if (cached != null) {
            return cached;
        }
        int resolved = EnchantmentLimitPolicy.resolveLimit(limitsConfig, material, maxEnchantmentsPerItem);
        materialLimitCache.put(material, resolved);
        return resolved;
    }

    public boolean isMobDropEnchantmentLimitEnabled() {
        return mobDropEnchantmentLimitEnabled;
    }

    public MobDropOverflowAction getMobDropOverflowAction() {
        return mobDropOverflowAction;
    }

    /**
     * 获取稀有度的排序名次 (预计算, 数值越小稀有度越靠前)。未知稀有度返回一个较大的名次。
     */
    public int getRarityRank(String rarity) {
        return EnchantmentRarityOrder.rank(rarityRankCache, rarity);
    }

    /**
     * 获取物品 lore 中附魔槽位的显示模式。
     */
    public String getEnchantSlotDisplayMode() {
        return enchantSlotDisplayMode;
    }

    /**
     * 获取默认语言
     */
    public String getDefaultLanguage() {
        return mainConfig.getString("default-language", "zh_cn");
    }

    /**
     * 是否检查更新
     */
    public boolean isCheckUpdate() {
        return mainConfig.getBoolean("check-update", true);
    }

    public boolean isUpdateCheckerEnabled() {
        return mainConfig.getBoolean("update-checker.enabled", isCheckUpdate());
    }

    public boolean isUpdateCheckOnStartup() {
        return mainConfig.getBoolean("update-checker.check-on-startup", true);
    }

    public int getUpdateCheckDelaySeconds() {
        return Math.max(0, mainConfig.getInt("update-checker.check-delay-seconds", 5));
    }

    public String getUpdateCheckerApiUrl() {
        String owner = mainConfig.getString("update-checker.owner", "Ti-Avanti");
        String repository = mainConfig.getString("update-checker.repository", "FotiaEnchantment");
        String fallback = "https://api.github.com/repos/" + owner + "/" + repository + "/releases/latest";
        return mainConfig.getString("update-checker.api-url", fallback)
                .replace("{owner}", owner)
                .replace("{repository}", repository);
    }

    public String getUpdateCheckerDownloadUrl() {
        String owner = mainConfig.getString("update-checker.owner", "Ti-Avanti");
        String repository = mainConfig.getString("update-checker.repository", "FotiaEnchantment");
        String fallback = "https://github.com/" + owner + "/" + repository + "/releases/latest";
        return mainConfig.getString("update-checker.download-url", fallback)
                .replace("{owner}", owner)
                .replace("{repository}", repository);
    }

    public boolean isUpdateNotifyConsole() {
        return mainConfig.getBoolean("update-checker.notify.console", true);
    }

    public boolean isUpdateNotifyOps() {
        return mainConfig.getBoolean("update-checker.notify.ops", true);
    }

    /**
     * 附魔台是否可获取自定义附魔
     */
    public boolean isEnchantingTableEnabled() {
        return mainConfig.getBoolean("obtain.enchanting-table", true);
    }

    /**
     * 铁砧合成是否启用
     */
    public boolean isAnvilEnabled() {
        return mainConfig.getBoolean("obtain.anvil", true);
    }

    public boolean isAnvilNoUpgradePrevented() {
        return mainConfig.getBoolean("anvil.prevent-no-upgrade", false);
    }

    public boolean isAnvilPartialApplyAllowed() {
        return mainConfig.getBoolean("anvil.allow-partial-apply", true);
    }

    /**
     * 村民交易是否启用
     */
    public boolean isVillagerTradeEnabled() {
        return mainConfig.getBoolean("obtain.villager-trade", true);
    }

    /**
     * 砂轮是否被禁用。
     */
    public boolean isGrindstoneDisabled() {
        return mainConfig.getBoolean("grindstone.disabled", false);
    }

    public int getEnchantingTableCustomRolls() {
        return Math.max(0, mainConfig.getInt("enchanting-table.custom-rolls", 3));
    }

    public double getEnchantingTableBaseChance() {
        return mainConfig.getDouble("enchanting-table.base-custom-chance", 0.35);
    }

    public double getEnchantingTableChancePerLevel() {
        return mainConfig.getDouble("enchanting-table.custom-chance-per-level", 0.03);
    }

    public double getEnchantingTableMaxChance() {
        return mainConfig.getDouble("enchanting-table.max-custom-chance", 0.95);
    }

    public boolean isEnchantingTableLevelRollEnabled() {
        return mainConfig.getBoolean("enchanting-table.level-roll.enabled", true);
    }

    public List<EnchantingTableLevelPolicy.LevelTier> getEnchantingTableLevelTiers() {
        ConfigurationSection tiersSection = mainConfig.getConfigurationSection("enchanting-table.level-roll.tiers");
        if (tiersSection == null) {
            return EnchantingTableLevelPolicy.defaultTiers();
        }

        List<EnchantingTableLevelPolicy.LevelTier> tiers = new ArrayList<>();
        for (String key : tiersSection.getKeys(false)) {
            ConfigurationSection tierSection = tiersSection.getConfigurationSection(key);
            if (tierSection == null) {
                continue;
            }
            int maxCost = tierSection.getInt("max-cost", -1);
            ConfigurationSection weightsSection = tierSection.getConfigurationSection("weights");
            Map<Integer, Integer> weights = new HashMap<>();
            if (weightsSection != null) {
                for (String weightKey : weightsSection.getKeys(false)) {
                    try {
                        int level = Integer.parseInt(weightKey);
                        int weight = weightsSection.getInt(weightKey, 0);
                        if (level > 0 && weight > 0) {
                            weights.put(level, weight);
                        }
                    } catch (NumberFormatException ignored) {
                        // Ignore invalid custom keys so one typo cannot break the whole table.
                    }
                }
            }
            if (maxCost > 0 && !weights.isEmpty()) {
                tiers.add(new EnchantingTableLevelPolicy.LevelTier(maxCost, weights));
            }
        }
        return tiers.isEmpty() ? EnchantingTableLevelPolicy.defaultTiers() : tiers;
    }

    /**
     * 获取持续类触发器 (如 ELYTRA_GLIDE) 的检查间隔（tick）
     */
    public int getEffectCheckInterval() {
        return mainConfig.getInt("performance.effect-check-interval", 1);
    }

    public long getItemValidityCheckInterval() {
        return Math.max(20L, mainConfig.getLong("performance.item-validity-check-interval", 40L));
    }

    public int getItemValidityCheckPlayersPerRun() {
        return Math.max(1, mainConfig.getInt("performance.item-validity-check-players-per-run", 8));
    }

    /**
     * 获取星芒魔典合成所需碎片数量
     */
    public int getStellarisCodexFragmentCost() {
        return mainConfig.getInt("stellaris-codex.fragment-cost", 5);
    }

    /**
     * 获取碎片合成星芒魔典时各品质的随机权重。
     */
    public Map<String, Integer> getStellarisCodexRarityWeights() {
        return CodexRarityWeights.resolve(mainConfig, rarityConfig);
    }
}
