package gg.fotia.enchantment.command.impl;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.command.SubCommand;
import gg.fotia.enchantment.pipeline.PipelineDebug;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class DebugCommand implements SubCommand {
    private final FotiaEnchantment plugin;

    public DebugCommand(FotiaEnchantment plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getName() {
        return "debug";
    }

    @Override
    public String getPermission() {
        return "fotia.enchantment.debug";
    }

    @Override
    public String getUsage() {
        return "/fe debug [on [id]|off]";
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(getUsage());
            return;
        }
        PipelineDebug debug = plugin.getEffectPipeline().getDebug();
        if (args.length > 2 || (args.length > 0 && !"on".equalsIgnoreCase(args[0])
                && !(args.length == 1 && "off".equalsIgnoreCase(args[0])))) {
            plugin.getMessageHelper().sendMessage(player, "debug-usage");
            return;
        }
        if (args.length == 0 ? debug.enabled(player) : "off".equalsIgnoreCase(args[0])) {
            debug.clear(player.getUniqueId());
            plugin.getMessageHelper().sendMessage(player, "debug-off");
        } else {
            String id = args.length == 2 ? args[1].toLowerCase(Locale.ROOT) : null;
            if (id != null && !plugin.getEnchantmentManager().getRegistry().getAllEnchantments().containsKey(id)) {
                plugin.getMessageHelper().sendMessage(player, "enchant-not-found", Map.of("enchant_id", id));
                return;
            }
            debug.enable(player, id);
            plugin.getMessageHelper().sendMessage(player, "debug-on", Map.of("enchant_id", id == null ? "*" : id));
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return List.of("on", "off").stream().filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && "on".equalsIgnoreCase(args[0])) {
            return plugin.getEnchantmentManager().getRegistry().getAllEnchantments().keySet().stream()
                    .filter(s -> s.startsWith(args[1].toLowerCase(Locale.ROOT))).sorted().toList();
        }
        return List.of();
    }
}
