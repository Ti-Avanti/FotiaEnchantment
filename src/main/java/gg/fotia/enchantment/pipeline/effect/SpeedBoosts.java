package gg.fotia.enchantment.pipeline.effect;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.compat.BukkitAttributes;
import gg.fotia.enchantment.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 百分比加速只管理自己的临时属性，保留其他插件和药水的修饰符。 */
public final class SpeedBoosts {
    private final FotiaEnchantment plugin;
    private final NamespacedKey key;
    private final Map<UUID, Boost> active = new ConcurrentHashMap<>();

    public SpeedBoosts(FotiaEnchantment plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "speed_boost");
    }

    public void apply(Player player, double percent, int duration) {
        if (!Double.isFinite(percent) || percent <= 0) {
            return;
        }
        AttributeInstance speed = BukkitAttributes.get(player, BukkitAttributes.movementSpeed());
        if (speed == null) {
            return;
        }
        UUID id = player.getUniqueId();
        double amount = percent / 100.0;
        AttributeModifier current = speed.getModifier(key);
        if (current != null && current.getAmount() > amount) {
            return;
        }
        if (current == null || current.getAmount() != amount) {
            if (current != null) {
                speed.removeModifier(current);
            }
            speed.addTransientModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.ADD_SCALAR));
        }
        Boost boost = new Boost();
        Boost previous = active.put(id, boost);
        if (previous != null) {
            SchedulerUtils.cancelTask(previous.expiry);
        }
        boost.expiry = SchedulerUtils.runEntityTaskLater(plugin, player, () -> expire(player, boost), duration);
        if (boost.expiry == null) {
            expire(player, boost);
        }
    }

    public void clear(Player player) {
        Boost boost = active.get(player.getUniqueId());
        if (boost != null) {
            SchedulerUtils.cancelTask(boost.expiry);
            expire(player, boost);
        }
    }

    private void expire(Player player, Boost boost) {
        if (!active.remove(player.getUniqueId(), boost)) {
            return;
        }
        AttributeInstance speed = BukkitAttributes.get(player, BukkitAttributes.movementSpeed());
        if (speed != null) {
            speed.removeModifier(key);
        }
    }

    public void clearAll() {
        active.forEach((id, boost) -> {
            Player player = Bukkit.getPlayer(id);
            if (player == null) {
                active.remove(id, boost);
            } else if (Bukkit.isOwnedByCurrentRegion(player)) {
                expire(player, boost);
            } else if (plugin.isEnabled()) {
                SchedulerUtils.runEntityTask(plugin, player, () -> expire(player, boost),
                        () -> active.remove(id, boost));
            }
        });
    }

    private static final class Boost {
        private Object expiry;
    }
}
