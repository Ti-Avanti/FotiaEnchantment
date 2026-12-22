package gg.fotia.enchantment.config;

import gg.fotia.enchantment.FotiaEnchantment;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** 只匹配旧版原样的 effects。读取包内修正版，不覆盖玩家文件和其他自定义字段。 */
final class BundledEffectUpgrade {
    private BundledEffectUpgrade() {}

    static void apply(FotiaEnchantment plugin, String id, YamlConfiguration config) {
        Default legacy = legacy(id);
        if (legacy == null || !legacy.effects.equals(config.getList("effects"))) return;
        String file = "enchantments/" + legacy.category + "/" + id + ".yml";
        try (var stream = plugin.getResource(file)) {
            if (stream == null) return;
            YamlConfiguration current = new YamlConfiguration();
            current.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            if (current.isList("effects")) config.set("effects", current.getList("effects"));
        } catch (Exception ex) {
            plugin.getLogger().warning("无法读取内置附魔修正 " + file + ": " + ex.getMessage());
        }
    }

    private static Default legacy(String id) {
        return switch (id) {
            case "xp_boost" -> new Default("universal",
                    List.of(Map.of("trigger", "GAIN_XP", "conditions", List.of(), "actions", List.of(
                            Map.of("type", "DAMAGE_MULTIPLY", "value", "1 + {level} * 0.25"),
                            Map.of("type", "ADD_POTION_SELF", "potion", "LUCK", "duration", "40", "amplifier", 0),
                            Map.of("type", "PARTICLE", "particle", "ENCHANT", "count", 5)))));
            case "frost_arrow" -> new Default("ranged",
                    List.of(Map.of("trigger", "PROJECTILE_HIT_ENTITY", "cooldown", 65, "conditions", List.of(Map.of("type", "chance", "value", "{level} * 9"),
                            Map.of("type", "target_is_living")), "actions", List.of(
                            Map.of("type", "ADD_POTION_TARGET", "potion", "SLOWNESS", "duration", "{level} * 40", "amplifier", 0),
                            Map.of("type", "DAMAGE_ADD", "value", "{level} * 0.8"),
                            Map.of("type", "PARTICLE", "particle", "SNOWFLAKE", "count", 16, "offset", "0.35", "at", "TARGET"),
                            Map.of("type", "SOUND", "sound", "block.powder_snow.step", "volume", "0.8", "pitch", "0.7", "at", "TARGET")))));
            case "piercing_gust" -> new Default("ranged",
                    List.of(Map.of("trigger", "PROJECTILE_HIT_ENTITY", "cooldown", 70, "conditions", List.of(Map.of("type", "chance", "value", "{level} * 8"),
                            Map.of("type", "target_is_living")), "actions", List.of(
                            Map.of("type", "DAMAGE_ADD", "value", "{level} * 1.2"),
                            Map.of("type", "LAUNCH", "value", "{level} * 0.15", "direction", "UP"),
                            Map.of("type", "PARTICLE", "particle", "CLOUD", "count", 16, "offset", "0.35", "at", "TARGET"),
                            Map.of("type", "SOUND", "sound", "entity.phantom.flap", "volume", "0.6", "pitch", "1.4", "at", "TARGET")))));
            case "homing_arrow" -> new Default("ranged",
                    List.of(Map.of("trigger", "PROJECTILE_HIT_ENTITY", "conditions", List.of(Map.of("type", "chance", "value", "{level} * 25")), "actions", List.of(
                            Map.of("type", "ADD_POTION_TARGET", "potion", "GLOWING", "duration", "{level} * 100", "amplifier", 0),
                            Map.of("type", "PARTICLE", "particle", "END_ROD", "count", 8),
                            Map.of("type", "SOUND", "sound", "block.beacon.activate", "volume", 0.6, "pitch", 1.8)), "cooldown", 80)));
            case "thorn_nova" -> new Default("armor",
                    List.of(Map.of("trigger", "TAKE_ENTITY_DAMAGE", "conditions", List.of(Map.of("type", "chance", "value", "{level} * 15"),
                            Map.of("type", "players_nearby", "radius", 5, "min-count", 2)), "actions", List.of(
                            Map.of("type", "EXPLODE", "power", "{level} * 0.5", "break-blocks", false),
                            Map.of("type", "TRUE_DAMAGE", "value", "{level} * 1.0"),
                            Map.of("type", "PARTICLE", "particle", "HAPPY_VILLAGER", "count", 20),
                            Map.of("type", "SOUND", "sound", "entity.evoker_fangs.attack", "volume", 0.7, "pitch", 1.2)), "cooldown", 160)));
            case "quarry_echo" -> new Default("tools",
                    List.of(Map.of("trigger", "MINE_BLOCK", "cooldown", 80, "conditions", List.of(Map.of("type", "chance", "value", "{level} * 8"),
                            Map.of("type", "standing_on_block", "value", "STONE")), "actions", List.of(
                            Map.of("type", "BONUS_DROP", "value", "{level}", "excluded-blocks", List.of("ANCIENT_DEBRIS"), "excluded-block-groups", List.of("SHULKER_BOX")),
                            Map.of("type", "PARTICLE", "particle", "NOTE", "count", 8, "offset", "0.35", "at", "BLOCK"),
                            Map.of("type", "SOUND", "sound", "block.note_block.basedrum", "volume", "0.6", "pitch", "1.0", "at", "SELF")))));
            case "gardener_grace" -> new Default("tools",
                    List.of(Map.of("trigger", "BONEMEAL_CROP", "cooldown", 45, "conditions", List.of(Map.of("type", "chance", "value", "{level} * 12")), "actions", List.of(
                            Map.of("type", "BONUS_DROP", "value", "{level}", "excluded-blocks", List.of("ANCIENT_DEBRIS"), "excluded-block-groups", List.of("SHULKER_BOX")),
                            Map.of("type", "PARTICLE", "particle", "HAPPY_VILLAGER", "count", 10, "offset", "0.35", "at", "BLOCK"),
                            Map.of("type", "SOUND", "sound", "item.bone_meal.use", "volume", "0.5", "pitch", "1.4", "at", "SELF")))));
            default -> null;
        };
    }

    private record Default(String category, List<?> effects) {}
}
