package gg.fotia.enchantment.pipeline.condition.impl;

import gg.fotia.enchantment.pipeline.condition.Condition;
import gg.fotia.enchantment.pipeline.condition.ConditionContext;
import gg.fotia.enchantment.core.EnchantmentData;
import org.bukkit.entity.Player;

/**
 * 时间条件 - 判断当前世界时间属于白天或夜晚
 */
public class TimeCondition implements Condition {

    @Override
    public String getId() {
        return "time";
    }

    @Override
    public boolean check(ConditionContext context) {
        Player player = context.getTriggerContext().getPlayer();
        if (player == null) {
            return false;
        }
        EnchantmentData.ConditionConfig cfg = context.getConfig();
        if (cfg == null) {
            return false;
        }
        String value = cfg.getString("value");
        if (value == null || value.isEmpty()) {
            return false;
        }

        return matches(player.getWorld().getTime(), value.strip());
    }

    public static boolean valid(String value) {
        if (value == null) return false;
        if ("day".equalsIgnoreCase(value) || "night".equalsIgnoreCase(value)) return true;
        if (!value.matches("\\d{1,5}\\s*-\\s*\\d{1,5}")) return false;
        String[] parts = value.split("\\s*-\\s*");
        return Integer.parseInt(parts[0]) < 24000 && Integer.parseInt(parts[1]) < 24000;
    }

    static boolean matches(long time, String value) {
        boolean day = time < 12300 || time >= 23850;
        if ("day".equalsIgnoreCase(value)) return day;
        if ("night".equalsIgnoreCase(value)) return !day;
        if (!valid(value)) return false;
        String[] parts = value.split("\\s*-\\s*");
        int start = Integer.parseInt(parts[0]);
        int end = Integer.parseInt(parts[1]);
        return start <= end ? time >= start && time <= end : time >= start || time <= end;
    }
}
