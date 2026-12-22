package gg.fotia.enchantment.config;

import gg.fotia.enchantment.pipeline.LevelCooldownPolicy;
import gg.fotia.enchantment.pipeline.MaterialFilter;
import gg.fotia.enchantment.pipeline.condition.impl.TimeCondition;
import gg.fotia.enchantment.util.ExpressionParser;
import gg.fotia.enchantment.util.ExpressionPredicate;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 在建立运行时索引之前验证会产生歧义或不安全行为的参数。 */
final class EffectValidation {
    private static final Map<String, Double> SAMPLE = Map.of("level", 2D, "value", 7D, "alt_value", 3D);
    private static final Set<String> DAMAGE_EVENTS = Set.of("BOW_ATTACK", "CROSSBOW_ATTACK", "TRIDENT_ATTACK",
            "HEADSHOT", "TAKE_DAMAGE", "TAKE_ENTITY_DAMAGE", "TAKE_PLAYER_DAMAGE", "TAKE_PROJECTILE_DAMAGE",
            "FALL_DAMAGE", "FIRE_DAMAGE", "EXPLOSION_DAMAGE", "POISON_DAMAGE", "WITHER_DAMAGE",
            "DROWNING_DAMAGE", "VOID_DAMAGE", "MAGIC_DAMAGE", "SHIELD_BLOCK", "ARMOR_ABSORB", "NEAR_DEATH", "FREEZE");
    private static final Set<String> BREAK_EVENTS = Set.of("MINE_BLOCK", "MINE_ORE", "MINE_DEEPSLATE",
            "BREAK_SPAWNER", "HARVEST_TREE");
    private static final Set<String> DROP_EVENTS = Set.of("BLOCK_ITEM_DROP", "HARVEST", "KILL", "KILL_BOSS",
            "ASSIST", "KILL_STREAK", "DROP_ITEM", "CATCH_FISH", "CATCH_TREASURE", "CATCH_JUNK");
    private static final Set<String> SHOTS = Set.of("BOW_SHOOT", "CROSSBOW_SHOOT", "TRIDENT_THROW",
            "THROW_SNOWBALL", "THROW_EGG", "THROW_ENDER_PEARL");
    private static final Set<String> LIVING_EVENTS = Set.of("BOW_ATTACK", "CROSSBOW_ATTACK", "TRIDENT_ATTACK",
            "HEADSHOT", "PROJECTILE_HIT_ENTITY", "TAKE_ENTITY_DAMAGE", "TAKE_PLAYER_DAMAGE", "TAKE_PROJECTILE_DAMAGE",
            "SHIELD_BLOCK", "DODGE", "SHEAR_ENTITY", "TAME_ANIMAL", "MILK_COW", "CATCH_ENTITY",
            "ENTITY_TARGET_ME", "ENTITY_SPAWN_NEAR", "COLLIDE_WITH_ENTITY", "LEASH_ENTITY", "UNLEASH_ENTITY",
            "INTERACT_ENTITY", "MOUNT_ENTITY", "DISMOUNT_ENTITY");
    private static final Set<String> BLOCK_EVENTS = Set.of("MINE_BLOCK_PROGRESS", "BLOCK_ITEM_DROP", "PLACE_BLOCK",
            "INTERACT_BLOCK", "HARVEST", "BONEMEAL_CROP", "PLANT_SEED", "SHEAR_BLOCK", "COMPOST_ITEM",
            "PRESSURE_PLATE", "TRIPWIRE", "BELL_RING", "NOTE_BLOCK_PLAY", "CAULDRON_LEVEL_CHANGE",
            "PROJECTILE_HIT_BLOCK", "ARROW_BOUNCE", "USE_FIREWORK", "ELYTRA_BOOST");
    private static final Set<String> DIRECT_TARGET = Set.of("IGNITE_TARGET", "ADD_POTION_TARGET",
            "TRUE_DAMAGE", "LIGHTNING", "LAUNCH");
    private static final Set<String> VALUE_REQUIRED = Set.of("XP_MULTIPLY", "DAMAGE_ADD", "DAMAGE_MULTIPLY",
            "DAMAGE_REDUCE", "TRUE_DAMAGE", "THORNS", "HEAL", "LAUNCH", "LIFESTEAL");
    private static final Set<String> NUMERIC = Set.of("value", "amount", "radius", "max-blocks", "depth",
            "duration", "interval", "cap", "amplifier", "multiplier", "count", "offset", "power", "pitch",
            "volume", "distance", "turn-rate", "damage", "level", "stages", "durability-reserve",
            "chain-targets", "chain-radius", "chain-falloff", "model", "custom-model-data");
    private static final Set<String> BOOLEANS = Set.of("same-material", "require-correct-tool", "skip-player-placed",
            "consume-seed", "require-mature", "continuous", "break-blocks", "fire", "exclude-self",
            "exclude-tamed", "exclude-teammates", "require-line-of-sight");
    private static final Set<String> EFFECT_KEYS = Set.of("trigger", "cooldown", "cooldown-levels",
            "cooldown-formula", "cooldown-group", "conditions", "actions", "interaction", "armor-change");
    private static final Set<String> FILTER_KEYS = Set.of("types", "sort", "max-targets", "exclude-self",
            "exclude-tamed", "exclude-teammates", "require-line-of-sight");

    private final File file;
    private boolean canSupplyBlock;
    private final String id;
    private final List<EnchantmentConfig.ConfigIssue> issues;

    EffectValidation(File file, String id, List<EnchantmentConfig.ConfigIssue> issues) {
        this.file = file;
        this.id = id;
        this.issues = issues;
    }

    void block(Map<?, ?> block, String path) {
        String trigger = text(block, "trigger");
        canSupplyBlock = BREAK_EVENTS.contains(trigger) || BLOCK_EVENTS.contains(trigger)
                && !("INTERACT_BLOCK".equals(trigger) && "AIR".equals(text(block, "interaction")));
        keys(block, path, EFFECT_KEYS);
        choice(block, path, "interaction", "AIR", "BLOCK", "BOTH");
        choice(block, path, "armor-change", "ANY", "EQUIP", "UNEQUIP");
        if (block.containsKey("interaction") && !"INTERACT_BLOCK".equals(trigger)) {
            issue(path + ".interaction", "仅适用于 INTERACT_BLOCK");
        }
        if (block.containsKey("armor-change") && !"CHANGE_ARMOR".equals(trigger)) {
            issue(path + ".armor-change", "仅适用于 CHANGE_ARMOR");
        }
        if (block.containsKey("cooldown-group") && (!(block.get("cooldown-group") instanceof String name) || name.isBlank())) {
            issue(path + ".cooldown-group", "冷却组必须是非空字符串");
        }
        if (block.containsKey("cooldown-levels")) {
            if (block.get("cooldown-levels") instanceof Map<?, ?> levels) {
                for (var entry : levels.entrySet()) {
                    if (!integer(entry.getKey(), 1) || !integer(entry.getValue(), 0)) {
                        issue(path + ".cooldown-levels." + entry.getKey(), "等级必须是正整数，冷却必须是非负整数");
                    }
                }
            } else issue(path + ".cooldown-levels", "必须是等级和 tick 数的映射");
        }
        if (block.containsKey("cooldown-formula")) {
            expression(LevelCooldownPolicy.normalizeFormula(String.valueOf(block.get("cooldown-formula"))),
                    path + ".cooldown-formula", false);
        }
        conditions(block.get("conditions"), path + ".conditions", 0);
        if (!(block.get("actions") instanceof List<?> actions)) return;
        for (int i = 0; i < actions.size(); i++) {
            if (!(actions.get(i) instanceof Map<?, ?> action)) continue;
            String actionPath = path + ".actions[" + i + "]";
            conditions(action.get("conditions"), actionPath + ".conditions", 0);
            String type = text(action, "type");
            if (PipelineIds.action(type)) action(action, actionPath, type, trigger);
        }
    }

    private void conditions(Object raw, String path, int depth) {
        if (!(raw instanceof List<?> list) || depth > 16) return;
        for (int i = 0; i < list.size(); i++) {
            if (!(list.get(i) instanceof Map<?, ?> condition)) continue;
            String at = path + "[" + i + "]";
            switch (text(condition, "type")) {
                case "EVENT_BLOCK_IS" -> {
                    keys(condition, at, Set.of("type", "blocks"));
                    materials(condition, at, "blocks", false);
                    if (!canSupplyBlock) issue(at + ".type", "当前触发器不提供事件方块");
                }
                case "TIME" -> {
                    if (!TimeCondition.valid(text(condition, "value"))) {
                        issue(at + ".value", "请填写 day、night 或 0 至 23999 的时间段，例如 13000-23000");
                    }
                }
                case "CHANCE" -> expression(condition.get("value"), at + ".value", false);
                case "EXPRESSION_TRUE", "EXPRESSION_FALSE" -> {
                    String field = condition.containsKey("expression") ? "expression" : "value";
                    expression(condition.get(field), at + "." + field, true);
                }
                case "PLAYERS_NEARBY" -> {
                    keys(condition, at, Set.of("type", "radius", "min", "max"));
                    for (String key : List.of("min", "max", "radius")) {
                        if (condition.containsKey(key)) expression(condition.get(key), at + "." + key, false);
                    }
                }
                case "ALL_OF", "ANY_OF", "NONE_OF", "AT_LEAST_OF" ->
                        conditions(condition.get("conditions"), at + ".conditions", depth + 1);
            }
        }
    }

    private static boolean integer(Object raw, int min) {
        try {
            return Integer.parseInt(String.valueOf(raw)) >= min;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private void action(Map<?, ?> action, String path, String type, String trigger) {
        boolean block = type.matches("(BLOCK|AREA|LINE|SPHERE)_.+") || "VEIN_MINE".equals(type);
        boolean pickup = type.endsWith("_TELEKINESIS") || type.endsWith("_AUTO_PICKUP");
        boolean drops = pickup || type.startsWith("DROP_") || type.equals("BONUS_DROP") || type.equals("SMELT");
        boolean damage = type.equals("DAMAGE_ADD") || type.endsWith("DAMAGE_MULTIPLY")
                || type.endsWith("DAMAGE_REDUCE") || type.endsWith("DAMAGE_CAP") || type.equals("THORNS");
        if (PipelineIds.trigger(trigger) && (damage && !trigger.startsWith("MELEE_ATTACK") && !DAMAGE_EVENTS.contains(trigger)
                || DIRECT_TARGET.contains(type) && !trigger.startsWith("MELEE_ATTACK") && !LIVING_EVENTS.contains(trigger)
                || "XP_MULTIPLY".equals(type) && !"GAIN_XP".equals(trigger)
                || "VEIN_MINE".equals(type) && !BREAK_EVENTS.contains(trigger)
                || drops && !BREAK_EVENTS.contains(trigger) && !DROP_EVENTS.contains(trigger)
                || "PROJECTILE_HOMING".equals(type) && !SHOTS.contains(trigger)
                && !("PROJECTILE_HIT_ENTITY".equals(trigger) && !Boolean.TRUE.equals(action.get("continuous"))))) {
            issue(path + ".type", type + " 与触发器 " + trigger + " 不兼容");
        }
        if (type.equals("LAUNCH")) choice(action, path, "direction", "UP", "AWAY", "TOWARD");
        if (type.equals("SPEED_BOOST")) choice(action, path, "mode", "PERCENT", "POTION");
        if (type.equals("SOUND") || type.equals("PARTICLE")) {
            String at = text(action, "at");
            if ("BLOCK".equals(at) && !canSupplyBlock) issue(path + ".at", "当前触发器不提供事件方块");
            if ("PROJECTILE".equals(at) && !SHOTS.contains(trigger) && !trigger.startsWith("PROJECTILE_HIT_")
                    && !"ARROW_BOUNCE".equals(trigger)) issue(path + ".at", "当前触发器不提供弹射物");
        }
        if (VALUE_REQUIRED.contains(type) && !action.containsKey("value")) issue(path + ".value", "缺少数值表达式");
        for (Object raw : action.keySet()) {
            String key = String.valueOf(raw);
            if (NUMERIC.contains(key)) {
                expression(action.get(key), path + "." + key, false);
                if (action.get(key) instanceof Number number && number.doubleValue() < 0
                        && (key.equals("radius") || key.equals("max-blocks") || key.equals("durability-reserve")
                        || type.equals("XP_MULTIPLY") && key.equals("value"))) {
                    issue(path + "." + key, "不能小于 0");
                }
            }
            if (BOOLEANS.contains(key)) bool(action, path, key);
        }
        if (block || drops) {
            for (String key : List.of("allowed-blocks", "excluded-blocks", "exclude-blocks",
                    "excluded-materials", "exclude-materials", "allowed-items", "excluded-items")) {
                if (action.containsKey(key)) materials(action, path, key, false);
            }
            for (String key : List.of("allowed-block-groups", "excluded-block-groups", "exclude-block-groups",
                    "excluded-groups", "exclude-groups")) {
                if (action.containsKey(key)) materials(action, path, key, true);
            }
        }
        if (block) {
            if (action.containsKey("shape") && !type.startsWith("AREA_")) issue(path + ".shape", "仅 AREA 动作支持 shape");
            choice(action, path, "shape", "CUBE", "PLANE", "TUNNEL");
            if (action.containsKey("depth") && !"TUNNEL".equals(text(action, "shape"))) {
                issue(path + ".depth", "仅 TUNNEL 形状使用 depth");
            }
            if ("VEIN_MINE".equals(type) && Boolean.FALSE.equals(action.get("same-material"))
                    && !MaterialFilter.blocks(action).hasWhitelist()) {
                issue(path + ".same-material", "跨材质连锁必须指定 allowed-blocks 或 allowed-block-groups");
            }
            for (String key : List.of("material", "block")) {
                if (action.containsKey(key) && !EffectMaterials.matches(text(action, key), false, false)) issue(path + "." + key, "无效方块材质");
            }
        }
        if (type.endsWith("_TRANSFORM") || type.endsWith("_FILTER_DROPS")) {
            String key = action.containsKey("material") ? "material" : "item";
            if (!EffectMaterials.matches(text(action, key), true, false)) issue(path + "." + key, "缺少或无效的物品材质");
        }
        if (type.equals("PARTICLE")) choice(action, path, "shape", "POINT", "RING", "LINE", "AREA");
        if (type.equals("SOUND") || type.equals("PARTICLE")) choice(action, path, "at", "SELF", "TARGET", "BLOCK", "PROJECTILE");
        if (pickup) choice(action, path, "overflow", "DROP", "PLAYER");
        if (action.containsKey("target-filter")) {
            if (DIRECT_TARGET.contains(type) || type.startsWith("NEARBY_") || type.startsWith("TARGET_")
                    || type.startsWith("PROJECTILE_") || type.startsWith("SELF_") || type.endsWith("_SHOCKWAVE")) {
                targetFilter(action.get("target-filter"), path + ".target-filter");
            } else issue(path + ".target-filter", "该动作不支持目标筛选");
        }
        if (action.containsKey("recipes")) {
            if (!type.equals("SMELT") && !type.endsWith("_AUTO_SMELT")) {
                issue(path + ".recipes", "仅熔炼动作支持自定义映射");
            } else if (action.get("recipes") instanceof Map<?, ?> recipes && !recipes.isEmpty()) {
                for (var entry : recipes.entrySet()) {
                    if (!EffectMaterials.matches(String.valueOf(entry.getKey()), true, false)
                            || !EffectMaterials.matches(String.valueOf(entry.getValue()), true, false)) {
                        issue(path + ".recipes." + entry.getKey(), "无效熔炼材质");
                    }
                }
            } else issue(path + ".recipes", "必须是非空的输入和输出材质映射");
        }
        ActionParameters.validate(type, action, path, this::issue);
    }

    private void targetFilter(Object value, String path) {
        if (!(value instanceof Map<?, ?> filter)) {
            issue(path, "必须是目标筛选配置段");
            return;
        }
        keys(filter, path, FILTER_KEYS);
        for (String key : FILTER_KEYS) {
            if (BOOLEANS.contains(key) && filter.containsKey(key)) bool(filter, path, key);
        }
        if (filter.containsKey("max-targets")) expression(filter.get("max-targets"), path + ".max-targets", false);
        choice(filter, path, "sort", "NEAREST", "RANDOM", "LOWEST_HEALTH");
        if (!filter.containsKey("types")) return;
        List<String> types = MaterialFilter.values(filter, "types");
        if (types.isEmpty()) issue(path + ".types", "目标类型不能为空");
        for (String type : types) {
            if (Set.of("LIVING", "ANIMAL", "MONSTER", "PLAYER").contains(type)) continue;
            try {
                org.bukkit.entity.EntityType.valueOf(type);
            } catch (IllegalArgumentException ex) {
                issue(path + ".types", "未知实体类型 " + type);
            }
        }
    }

    private void materials(Map<?, ?> source, String path, String key, boolean groups) {
        List<String> entries = MaterialFilter.values(source, key);
        if (entries.isEmpty()) issue(path + "." + key, "材质或分类列表不能为空");
        for (String entry : entries) {
            boolean valid = groups ? MaterialFilter.GROUPS.contains(entry)
                    : EffectMaterials.matches(entry, key.endsWith("items"), true);
            if (!valid) issue(path + "." + key, "无效材质或分类 " + entry);
        }
    }

    private void expression(Object value, String path, boolean predicate) {
        String expression = value == null ? "" : value.toString().trim();
        try {
            if (expression.isEmpty() || expression.length() > 512) throw new IllegalArgumentException();
            if (predicate) {
                if (expression.matches("^(?:[!=<>]=?|==).*|.*[!=<>]=?$")) throw new IllegalArgumentException();
                ExpressionPredicate.evaluate(expression, SAMPLE);
            } else if (!Double.isFinite(ExpressionParser.evaluate(expression, SAMPLE))) {
                throw new IllegalArgumentException();
            }
        } catch (ArithmeticException ex) {
            // 示例变量可能恰好令合法表达式的分母为零，常量除零才是确定的错误。
            if (!expression.contains("{")) issue(path, "表达式除以零");
        } catch (IllegalArgumentException ex) {
            issue(path, "无效表达式 " + expression);
        }
    }

    private void bool(Map<?, ?> input, String path, String key) {
        if (!(input.get(key) instanceof Boolean)) issue(path + "." + key, "必须是布尔值 true 或 false");
    }

    private void choice(Map<?, ?> input, String path, String key, String... options) {
        if (input.containsKey(key) && !List.of(options).contains(text(input, key))) {
            issue(path + "." + key, "可选值为 " + String.join(", ", options));
        }
    }

    private void keys(Map<?, ?> input, String path, Set<String> allowed) {
        for (Object key : input.keySet()) {
            if (!allowed.contains(String.valueOf(key))) issue(path + "." + key, "不支持的参数");
        }
    }

    private static String text(Map<?, ?> input, String key) {
        return String.valueOf(input.get(key)).trim().toUpperCase(Locale.ROOT);
    }

    private void issue(String path, String message) {
        issues.add(new EnchantmentConfig.ConfigIssue(id, file.getAbsolutePath(), path, message));
    }
}
