package gg.fotia.enchantment.pipeline;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 方块和掉落物共用的材质规则。空白名单表示不限，显式排除始终优先。 */
public record MaterialFilter(List<String> allowed, List<String> excluded, List<String> groups, List<String> deniedGroups) {
    public static final Set<String> GROUPS = Set.of("SHULKER", "SHULKER_BOX", "SHULKER_BOXES",
            "CONTAINERS", "ORES", "LOGS", "CROPS");
    private static final Set<String> CONTAINERS = Set.of("CHEST", "TRAPPED_CHEST", "ENDER_CHEST",
            "BARREL", "FURNACE", "BLAST_FURNACE", "SMOKER", "BREWING_STAND", "HOPPER",
            "DROPPER", "DISPENSER", "CRAFTER", "CHISELED_BOOKSHELF", "DECORATED_POT", "LECTERN",
            "JUKEBOX", "BEACON", "CAMPFIRE", "SOUL_CAMPFIRE", "BEEHIVE", "BEE_NEST");
    private static final Set<String> CROPS = Set.of("WHEAT", "BEETROOTS", "CARROTS", "POTATOES",
            "NETHER_WART", "COCOA", "SWEET_BERRY_BUSH", "TORCHFLOWER_CROP", "PITCHER_CROP",
            "MELON_STEM", "PUMPKIN_STEM");

    public static MaterialFilter blocks(Map<?, ?> params) {
        return new MaterialFilter(values(params, "allowed-blocks"),
                values(params, "excluded-blocks", "exclude-blocks", "excluded-materials", "exclude-materials"),
                values(params, "allowed-block-groups"),
                values(params, "excluded-block-groups", "exclude-block-groups", "excluded-groups", "exclude-groups"));
    }

    public static MaterialFilter items(Map<?, ?> params) {
        return new MaterialFilter(values(params, "allowed-items"), values(params, "excluded-items"), List.of(), List.of());
    }

    public static List<String> values(Map<?, ?> params, String... keys) {
        List<String> result = new ArrayList<>();
        for (String key : keys) {
            Object raw = params.get(key);
            if (raw == null) continue;
            Iterable<?> entries = raw instanceof Iterable<?> list ? list : List.of(raw);
            for (Object entry : entries) {
                if (entry == null) continue;
                for (String token : entry.toString().split("[,;]")) {
                    if (!token.isBlank()) result.add(normalize(token));
                }
            }
        }
        return List.copyOf(result);
    }

    public static String normalize(String input) {
        String token = input.trim();
        return token.substring(token.indexOf(':') + 1).trim().replace('-', '_').replace(' ', '_').toUpperCase(Locale.ROOT);
    }

    public boolean hasWhitelist() {
        return !allowed.isEmpty() || !groups.isEmpty();
    }

    public boolean accepts(Material material) {
        if (material == null) return false;
        String name = material.name();
        if (matches(name, excluded) || member(name, deniedGroups)) return false;
        return !hasWhitelist() || matches(name, allowed) || member(name, groups);
    }

    public static boolean matches(String name, List<String> patterns) {
        for (String pattern : patterns) {
            if (pattern.equals(name)
                    || pattern.startsWith("*") && name.endsWith(pattern.substring(1))
                    || pattern.endsWith("*") && name.startsWith(pattern.substring(0, pattern.length() - 1))) {
                return true;
            }
        }
        return false;
    }

    private static boolean member(String name, List<String> groups) {
        for (String group : groups) {
            boolean matched = switch (group) {
                case "ORES" -> name.endsWith("_ORE") || name.equals("ANCIENT_DEBRIS");
                case "LOGS" -> name.endsWith("_LOG") || name.endsWith("_WOOD")
                        || (name.endsWith("_STEM") && !CROPS.contains(name) && !name.startsWith("ATTACHED_"))
                        || name.endsWith("_HYPHAE");
                case "CROPS" -> CROPS.contains(name);
                case "CONTAINERS" -> CONTAINERS.contains(name) || name.endsWith("SHULKER_BOX")
                        || name.endsWith("_SHELF") || name.endsWith("_CHEST");
                case "SHULKER", "SHULKER_BOX", "SHULKER_BOXES" -> name.endsWith("SHULKER_BOX");
                default -> false;
            };
            if (matched) return true;
        }
        return false;
    }
}
