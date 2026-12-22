package gg.fotia.enchantment.pipeline.effect;

import gg.fotia.enchantment.pipeline.MaterialFilter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.concurrent.ThreadLocalRandom;

/** 未配置 types 时保留原有附近玩家与非玩家的划分。 */
public final class TargetSelector {
    private final Player player;
    private final List<String> types;
    private final boolean excludeSelf;
    private final boolean excludeTamed;
    private final boolean lineOfSight;
    private final Team team;
    private final int limit;
    private final String sort;

    public TargetSelector(EffectContext context, boolean nearby) {
        player = context.getTriggerContext().getPlayer();
        Map<?, ?> filter = context.parameters().get("target-filter") instanceof Map<?, ?> map ? map : Map.of();
        types = MaterialFilter.values(filter, "types");
        excludeSelf = flag(filter, "exclude-self", nearby);
        excludeTamed = flag(filter, "exclude-tamed", false);
        lineOfSight = flag(filter, "require-line-of-sight", false);
        team = flag(filter, "exclude-teammates", false) ? player.getScoreboard().getEntityTeam(player) : null;
        sort = filter.containsKey("sort") ? filter.get("sort").toString().toUpperCase(Locale.ROOT) : "DEFAULT";
        limit = filter.containsKey("max-targets")
                ? Math.clamp((int) context.evaluateExpression(filter.get("max-targets").toString()), 0, 512)
                : Integer.MAX_VALUE;
    }

    private static boolean flag(Map<?, ?> map, String key, boolean fallback) {
        return map.containsKey(key) ? Boolean.parseBoolean(String.valueOf(map.get(key))) : fallback;
    }

    public boolean accepts(LivingEntity candidate, String scope) {
        if (candidate == null || limit == 0 || !Bukkit.isOwnedByCurrentRegion(candidate) || candidate.isDead()
                || !candidate.getWorld().equals(player.getWorld()) || excludeSelf && candidate.equals(player)) return false;
        if (types.isEmpty()) {
            if ("NEARBY_ENEMY".equals(scope) && candidate instanceof Player) return false;
            if ("NEARBY_ALLY".equals(scope) && !(candidate instanceof Player)) return false;
        } else if (!types.contains(candidate.getType().name()) && !types.contains("LIVING")
                && !(types.contains("MONSTER") && candidate instanceof Monster)
                && !(types.contains("ANIMAL") && candidate instanceof Animals)) {
            return false;
        }
        if (excludeTamed && candidate instanceof Tameable tameable && tameable.isTamed()) return false;
        if (team != null && team.equals(player.getScoreboard().getEntityTeam(candidate))) return false;
        return !lineOfSight || player.hasLineOfSight(candidate);
    }

    public static boolean direct(EffectContext context, LivingEntity candidate) {
        if (candidate != null && new TargetSelector(context, false).accepts(candidate, "TARGET")) return true;
        context.skip();
        return false;
    }

    /** 包含首目标，后续每一跳都以刚命中的目标为中心，绝不重复命中。 */
    public static List<LivingEntity> chain(EffectContext context, LivingEntity first) {
        if (!direct(context, first)) return List.of();
        int count = Math.clamp(context.getIntParam("chain-targets", 1), 1, 16);
        if (count == 1) return List.of(first);
        TargetSelector selector = new TargetSelector(context, true);
        double range = Math.clamp(context.getDoubleParam("chain-radius", 4), 0, 16);
        List<LivingEntity> result = new ArrayList<>();
        result.add(first);
        while (result.size() < Math.min(count, selector.limit)) {
            Location center = result.getLast().getLocation();
            List<LivingEntity> choices = selector.select(center, "NEARBY_ENEMY", range,
                    entity -> !result.contains(entity) && !entity.equals(selector.player)
                            && entity.getLocation().distanceSquared(center) <= range * range);
            if (choices.isEmpty()) break;
            LivingEntity next = "DEFAULT".equals(selector.sort)
                    ? Collections.min(choices, Comparator.comparingDouble(e -> e.getLocation().distanceSquared(center)))
                    : choices.getFirst();
            result.add(next);
        }
        return result;
    }

    public static List<LivingEntity> resolve(String scope, EffectContext context) {
        var trigger = context.getTriggerContext();
        Player player = trigger.getPlayer();
        if (scope.startsWith("NEARBY_")) return nearby(context, player.getLocation(), scope, 6);
        LivingEntity target = "SELF".equals(scope) ? player : trigger.getTarget();
        if (target == null && !context.parameters().containsKey("target-filter")) {
            target = player;
        }
        return new TargetSelector(context, false).accepts(target, scope) ? List.of(target) : List.of();
    }

    public static List<LivingEntity> nearby(EffectContext context, Location center, String scope, double fallback) {
        return new TargetSelector(context, true).select(center, scope, context.getDoubleParam("radius", fallback));
    }

    public List<LivingEntity> select(Location center, String scope, double requestedRadius) {
        return select(center, scope, requestedRadius, candidate -> true);
    }

    public List<LivingEntity> select(Location center, String scope, double requestedRadius, Predicate<LivingEntity> extra) {
        double radius = Math.clamp(requestedRadius, 0, 64);
        if (radius <= 0 || limit == 0 || !Bukkit.isOwnedByCurrentRegion(player)) return List.of();
        List<LivingEntity> result = new ArrayList<>();
        for (Entity entity : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (entity instanceof LivingEntity living && accepts(living, scope) && extra.test(living)) result.add(living);
        }
        switch (sort) {
            case "NEAREST" -> result.sort(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(center)));
            case "LOWEST_HEALTH" -> result.sort(Comparator.comparingDouble(LivingEntity::getHealth));
            case "RANDOM" -> Collections.shuffle(result, ThreadLocalRandom.current());
        }
        return result.size() <= limit ? result : result.subList(0, limit);
    }
}
