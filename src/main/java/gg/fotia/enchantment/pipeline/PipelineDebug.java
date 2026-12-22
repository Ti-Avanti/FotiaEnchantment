package gg.fotia.enchantment.pipeline;

import gg.fotia.enchantment.FotiaEnchantment;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 只向主动开启调试的玩家回显自己的附魔，每秒限制输出条数。 */
public final class PipelineDebug {
    private final FotiaEnchantment plugin;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    PipelineDebug(FotiaEnchantment plugin) {
        this.plugin = plugin;
    }

    public boolean enabled(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    public void enable(Player player, String enchantment) {
        sessions.put(player.getUniqueId(), new Session(enchantment));
    }

    public void clear(UUID playerId) {
        sessions.remove(playerId);
    }

    void clearAll() {
        sessions.clear();
    }

    void report(Player player, String trigger, String enchantment, String result, String detail) {
        if (sessions.isEmpty()) return;
        Session session = sessions.get(player.getUniqueId());
        if (session == null || !session.accepts(enchantment)) return;
        if (!player.hasPermission("fotia.enchantment.debug")) {
            clear(player.getUniqueId());
            return;
        }
        plugin.getMessageHelper().sendMessage(player, "debug-" + result, Map.of(
                "trigger", trigger, "enchant_id", enchantment, "detail", detail));
    }

    private static final class Session {
        private final String filter;
        private long window;
        private int count;

        private Session(String filter) {
            this.filter = filter;
        }

        private synchronized boolean accepts(String id) {
            if (filter != null && !filter.equalsIgnoreCase(id)) return false;
            long now = System.nanoTime();
            if (now - window >= 1_000_000_000L || now < window) {
                window = now;
                count = 0;
            }
            return count++ < 8;
        }
    }
}
