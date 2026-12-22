package gg.fotia.enchantment.config;

import gg.fotia.enchantment.pipeline.MaterialFilter;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/** 只检查对应动作真正消费的字段，避免拼错过滤参数时扩大操作范围。 */
final class ActionParameters {
    private static final Set<String> BLOCK_FILTER = Set.of("allowed-blocks", "allowed-block-groups",
            "excluded-blocks", "excluded-block-groups", "exclude-blocks", "exclude-block-groups",
            "excluded-materials", "exclude-materials", "excluded-groups", "exclude-groups");
    private static final Set<String> TARGETS = Set.of("TRUE_DAMAGE", "LAUNCH", "ADD_POTION_TARGET", "IGNITE_TARGET", "LIGHTNING");

    private ActionParameters() {}

    static void validate(String type, Map<?, ?> action, String path, BiConsumer<String, String> error) {
        Set<String> keys = new HashSet<>(Set.of("type", "conditions"));
        if (TARGETS.contains(type)) keys.add("target-filter");
        if (type.equals("TARGET_DAMAGE_ADD") || type.equals("LIGHTNING")) {
            add(keys, "chain-targets", "chain-radius", "chain-falloff");
        }
        if (type.equals("BONUS_DROP") || type.equals("SMELT") || type.startsWith("DROP_")
                || type.endsWith("_TELEKINESIS") || type.endsWith("_AUTO_PICKUP")) {
            keys.addAll(BLOCK_FILTER);
            add(keys, "allowed-items", "excluded-items");
        }
        switch (type) {
            case "XP_MULTIPLY", "DAMAGE_MULTIPLY", "DAMAGE_ADD", "DAMAGE_REDUCE", "TRUE_DAMAGE",
                    "THORNS", "HEAL", "LIFESTEAL" -> keys.add("value");
            case "DODGE" -> { }
            case "ADD_POTION_TARGET", "ADD_POTION_SELF" -> {
                add(keys, "potion", "duration", "amplifier");
                required(action, path, error, "potion");
            }
            case "REMOVE_POTION" -> {
                add(keys, "potion", "potions");
                if (MaterialFilter.values(action, "potion", "potions").isEmpty()) {
                    error.accept(path + ".potions", "至少需要一个药水效果");
                }
            }
            case "SPEED_BOOST" -> add(keys, "mode", "duration", "value");
            case "LAUNCH" -> add(keys, "direction", "value");
            case "BONUS_DROP" -> {
                add(keys, "value", "multiplier");
                if (!action.containsKey("multiplier")) required(action, path, error, "value");
            }
            case "SMELT" -> keys.add("recipes");
            case "PARTICLE" -> add(keys, "particle", "count", "at", "offset", "shape", "radius");
            case "SOUND" -> {
                add(keys, "sound", "pitch", "volume", "at", "radius");
                required(action, path, error, "sound");
            }
            case "LIGHTNING" -> keys.add("damage");
            case "EXPLODE" -> add(keys, "break-blocks", "fire", "power");
            case "IGNITE_TARGET" -> keys.add("duration");
            default -> {
                if (type.matches("(BLOCK|LINE|AREA|SPHERE)_.+") || type.equals("VEIN_MINE")) {
                    world(type, keys);
                } else if (type.matches("(HELD_ITEM|TARGET_ITEM|DROP|INVENTORY)_.+")) {
                    item(type, keys);
                    if (type.endsWith("_ENCHANT") && !action.containsKey("enchantment")) {
                        required(action, path, error, "enchant");
                    }
                } else {
                    living(type, keys);
                }
            }
        }
        for (Object raw : action.keySet()) {
            String key = String.valueOf(raw);
            if (!keys.contains(key)) error.accept(path + "." + key, type + " 不支持该参数");
        }
    }

    private static void world(String type, Set<String> keys) {
        keys.addAll(BLOCK_FILTER);
        add(keys, "radius", "distance", "max-blocks", "require-correct-tool", "same-material",
                "skip-player-placed", "durability-reserve");
        if (type.startsWith("AREA_")) add(keys, "shape", "depth");
        if (type.endsWith("_PLACE") || type.endsWith("_REPLACE") || type.endsWith("_REPLANT")) {
            add(keys, "material", "block");
        }
        if (type.endsWith("_AGE_CROP")) keys.add("stages");
        if (type.endsWith("_REPLANT")) add(keys, "consume-seed", "require-mature");
        if (type.endsWith("_EXPLOSION")) add(keys, "value", "amount", "power", "break-blocks");
        if (type.endsWith("_SHOCKWAVE")) add(keys, "value", "amount", "target-filter");
    }

    private static void item(String type, Set<String> keys) {
        if (type.endsWith("_AUTO_PICKUP") || type.endsWith("_TELEKINESIS")) keys.add("overflow");
        if (type.endsWith("_REPAIR") || type.endsWith("_DAMAGE") || type.endsWith("_MULTIPLY_DROPS")) {
            add(keys, "amount", "value");
        }
        if (type.endsWith("_MULTIPLY_DROPS")) keys.add("multiplier");
        if (type.endsWith("_CONSUME")) keys.add("amount");
        if (type.endsWith("_AUTO_SMELT")) keys.add("recipes");
        if (type.endsWith("_ENCHANT")) add(keys, "enchant", "enchantment", "level");
        if (type.endsWith("_TRANSFORM") || type.endsWith("_FILTER_DROPS")) add(keys, "material", "item");
        if (type.endsWith("_SET_NAME")) add(keys, "text", "name");
        if (type.endsWith("_ADD_LORE")) add(keys, "text", "lore");
        if (type.endsWith("_SET_MODEL")) add(keys, "model", "custom-model-data");
    }

    private static void living(String type, Set<String> keys) {
        add(keys, "target-filter", "amount", "value");
        if (type.startsWith("NEARBY_") || type.endsWith("_VORTEX")) keys.add("radius");
        if (type.matches(".*_(POISON|WITHER|BURN|FREEZE|ROOT|STUN|SLOW|SPEED|GRAVITY|BLEED|SHIELD)")) {
            keys.add("duration");
        }
        if (type.matches(".*_(POISON|WITHER|ROOT|STUN|SLOW|SPEED)")) keys.add("amplifier");
        if (type.endsWith("_BLEED")) keys.add("interval");
        if (type.endsWith("_SHIELD")) keys.add("cap");
        if (type.endsWith("_TELEPORT") || type.endsWith("_BLINK")) keys.add("distance");
        if (type.equals("PROJECTILE_HOMING")) add(keys, "continuous", "radius", "interval", "duration", "turn-rate");
    }

    private static void required(Map<?, ?> action, String path, BiConsumer<String, String> error, String key) {
        if (action.get(key) == null || action.get(key).toString().isBlank()) error.accept(path + "." + key, "缺少必填参数");
    }

    private static void add(Set<String> keys, String... names) {
        keys.addAll(Arrays.asList(names));
    }
}
