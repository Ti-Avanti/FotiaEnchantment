package gg.fotia.enchantment;

import gg.fotia.enchantment.command.CommandManager;
import gg.fotia.enchantment.config.ConfigManager;
import gg.fotia.enchantment.config.EnchantmentConfig;
import gg.fotia.enchantment.config.RuntimeConfiguration;
import gg.fotia.enchantment.config.VanillaConfig;
import gg.fotia.enchantment.reload.PluginReloadService;
import gg.fotia.enchantment.core.EnchantmentManager;
import gg.fotia.enchantment.pipeline.EffectPipeline;
import gg.fotia.enchantment.core.VanillaManager;
import gg.fotia.enchantment.gui.GUIManager;
import gg.fotia.enchantment.integration.IntegrationManager;
import gg.fotia.enchantment.integration.RequiredPluginChecker;
import gg.fotia.enchantment.item.CustomItemManager;
import gg.fotia.enchantment.lang.LanguageManager;
import gg.fotia.enchantment.lang.MessageHelper;
import gg.fotia.enchantment.listener.EnchantListener;
import gg.fotia.enchantment.listener.EnchantmentDisplayListener;
import gg.fotia.enchantment.listener.GrindstoneDisableListener;
import gg.fotia.enchantment.listener.ItemDropListener;
import gg.fotia.enchantment.listener.ItemUseListener;
import gg.fotia.enchantment.listener.MobDropEnchantmentLimitListener;
import gg.fotia.enchantment.listener.TradeListener;
import gg.fotia.enchantment.mining.NaturalOreTracker;
import gg.fotia.enchantment.update.UpdateChecker;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public class FotiaEnchantment extends JavaPlugin {

    private static FotiaEnchantment instance;
    private ConfigManager configManager;
    private LanguageManager languageManager;
    private MessageHelper messageHelper;
    private EnchantmentManager enchantmentManager;
    private EffectPipeline effectPipeline;
    private VanillaManager vanillaManager;
    private CustomItemManager customItemManager;
    private IntegrationManager integrationManager;
    private GUIManager guiManager;
    private CommandManager commandManager;
    private UpdateChecker updateChecker;
    private NaturalOreTracker naturalOreTracker;
    private EnchantmentDisplayListener enchantmentDisplayListener;
    private volatile RuntimeConfiguration runtimeConfiguration;
    private PluginReloadService reloadService;

    @Override
    public void onLoad() {
        instance = this;
        // WorldGuard Flag 必须在 onLoad 注册
        integrationManager = new IntegrationManager(this);
        integrationManager.onLoad();
    }

    @Override
    public void onEnable() {
        instance = this;
        runtimeConfiguration = null;

        if (!RequiredPluginChecker.verifyOrDisable(this)) {
            return;
        }

        // 初始化配置管理器
        configManager = new ConfigManager(this);
        configManager.loadAll();

        // 记录玩家放置的矿石，供所有挖矿掉落路径统一判定
        naturalOreTracker = new NaturalOreTracker(this);
        naturalOreTracker.init();

        // 初始化多语言系统
        languageManager = new LanguageManager(this);
        languageManager.init();
        messageHelper = new MessageHelper(this, languageManager);

        if (!RequiredPluginChecker.verifyPacketEventsVersion(this)) {
            return;
        }

        // 初始化附魔管理器
        EnchantmentConfig.initializeMaterialIndex();
        enchantmentManager = new EnchantmentManager(this);
        enchantmentManager.init();

        // 初始化原版附魔覆盖管理器
        vanillaManager = new VanillaManager(this);
        vanillaManager.init();

        // 初始化自定义道具管理器
        customItemManager = new CustomItemManager(this);
        customItemManager.init();

        // 初始化集成管理器
        if (integrationManager == null) {
            integrationManager = new IntegrationManager(this);
        }
        integrationManager.onEnable();

        // 初始化 GUI 管理器
        guiManager = new GUIManager(this);

        // 初始化效果管道
        effectPipeline = new EffectPipeline(this);
        effectPipeline.init();

        // 初始化命令管理器
        reloadService = new PluginReloadService(this);
        commandManager = new CommandManager(this);
        commandManager.init();

        updateChecker = new UpdateChecker(this);
        updateChecker.checkOnStartup();

        // 注册监听器
        registerListeners();

        getLogger().info("FotiaEnchantment 已启用");
    }

    @Override
    public void onDisable() {
        if (reloadService != null) {
            reloadService.shutdown();
        }
        if (guiManager != null) {
            guiManager.shutdown();
        }
        if (enchantmentDisplayListener != null) {
            enchantmentDisplayListener.shutdown();
        }
        if (naturalOreTracker != null) {
            naturalOreTracker.shutdown();
        }
        if (effectPipeline != null) {
            effectPipeline.shutdown();
        }
        if (integrationManager != null) {
            integrationManager.shutdown();
        }
        if (vanillaManager != null) {
            vanillaManager.shutdown();
        }
        if (enchantmentManager != null) {
            getEnchantmentManager().shutdown();
        }
        if (updateChecker != null) {
            updateChecker.shutdown();
        }
        getLogger().info("FotiaEnchantment 已禁用");
    }

    private void registerListeners() {
        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(guiManager, this);
        pm.registerEvents(new ItemUseListener(this), this);
        pm.registerEvents(new ItemDropListener(this), this);
        pm.registerEvents(new MobDropEnchantmentLimitListener(this), this);
        pm.registerEvents(new EnchantListener(this), this);
        enchantmentDisplayListener = new EnchantmentDisplayListener(this);
        pm.registerEvents(enchantmentDisplayListener, this);
        pm.registerEvents(new GrindstoneDisableListener(this), this);
        pm.registerEvents(new TradeListener(this), this);
    }

    public static FotiaEnchantment getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        RuntimeConfiguration current = runtimeConfiguration;
        return current == null ? configManager : current.config();
    }

    public LanguageManager getLanguageManager() {
        RuntimeConfiguration current = runtimeConfiguration;
        return current == null ? languageManager : current.language();
    }

    public MessageHelper getMessageHelper() {
        RuntimeConfiguration current = runtimeConfiguration;
        return current == null ? messageHelper : current.messages();
    }

    public EnchantmentManager getEnchantmentManager() {
        RuntimeConfiguration current = runtimeConfiguration;
        return current == null ? enchantmentManager : current.enchantments();
    }

    public VanillaConfig currentVanillaConfig(VanillaConfig initial) {
        RuntimeConfiguration current = runtimeConfiguration;
        return current == null ? initial : current.vanilla();
    }

    public void publishConfiguration(RuntimeConfiguration prepared) {
        runtimeConfiguration = prepared;
    }

    public PluginReloadService getReloadService() {
        return reloadService;
    }

    public VanillaManager getVanillaManager() {
        return vanillaManager;
    }

    public CustomItemManager getCustomItemManager() {
        return customItemManager;
    }

    public IntegrationManager getIntegrationManager() {
        return integrationManager;
    }

    public GUIManager getGuiManager() {
        return guiManager;
    }

    public EffectPipeline getEffectPipeline() {
        return effectPipeline;
    }

    public CommandManager getCommandManager() {
        return commandManager;
    }

    public UpdateChecker getUpdateChecker() {
        return updateChecker;
    }

    public NaturalOreTracker getNaturalOreTracker() {
        return naturalOreTracker;
    }

    public EnchantmentDisplayListener getEnchantmentDisplayListener() {
        return enchantmentDisplayListener;
    }
}
