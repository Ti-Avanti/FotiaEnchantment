package gg.fotia.enchantment.pipeline;

import gg.fotia.enchantment.core.EnchantmentData;
import gg.fotia.enchantment.mining.BlockOperations;
import gg.fotia.enchantment.pipeline.EffectPipeline.ActiveEnchantment;
import gg.fotia.enchantment.pipeline.condition.Condition;
import gg.fotia.enchantment.pipeline.condition.ConditionContext;
import gg.fotia.enchantment.pipeline.effect.Effect;
import gg.fotia.enchantment.pipeline.effect.EffectContext;
import gg.fotia.enchantment.pipeline.trigger.TimerEquipment;
import gg.fotia.enchantment.pipeline.trigger.TriggerContext;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 一个效果块只判定一次公共条件，每个动作保留自己待提交的条件。 */
final class EffectRunner {
    private static final Set<String> BREAK_TRIGGERS = Set.of("MINE_BLOCK", "MINE_ORE", "MINE_DEEPSLATE",
            "HARVEST_TREE", "BREAK_SPAWNER", "BLOCK_ITEM_DROP", "DAMAGE_ITEM", "ITEM_BREAK");
    private final EffectPipeline pipeline;
    private final EffectBudget budget;
    private final Set<Group> executingGroups = ConcurrentHashMap.newKeySet();

    EffectRunner(EffectPipeline pipeline, EffectBudget budget) {
        this.pipeline = pipeline;
        this.budget = budget;
    }

    void execute(ActiveEnchantment active, TriggerContext trigger, TimerEquipment equipment) {
        Player player = trigger.getPlayer();
        EnchantmentData.EffectBlock block = active.getEffectBlock();
        if (block == null || block.getActions() == null) return;
        boolean nested = BlockOperations.isApplying();
        if (nested && onlyBlockOperations(block)) return;

        Group group = block.getCooldownGroup() == null ? null : new Group(player.getUniqueId(), active.getCooldownKey());
        if (group != null && !executingGroups.add(group)) return;
        try {
            run(active, trigger, equipment, block, nested);
        } finally {
            if (group != null) executingGroups.remove(group);
        }
    }

    int secondaryBreakCost(EnchantmentData enchantment) {
        int cost = 0;
        for (var block : enchantment.getEffects()) {
            if (block == null || block.getTrigger() == null
                    || !BREAK_TRIGGERS.contains(block.getTrigger().toUpperCase(Locale.ROOT))) continue;
            for (var action : block.getActions()) {
                if (action != null && !isBlockOperation(action)) cost++;
            }
        }
        return cost;
    }

    private boolean isBlockOperation(EnchantmentData.ActionConfig action) {
        Effect effect = pipeline.getEffectRegistry().get(action.getType());
        return effect != null && effect.isBlockOperation();
    }

    private boolean onlyBlockOperations(EnchantmentData.EffectBlock block) {
        for (var action : block.getActions()) {
            if (action != null && !isBlockOperation(action)) return false;
        }
        return true;
    }

    private void run(ActiveEnchantment active, TriggerContext trigger, TimerEquipment equipment,
                     EnchantmentData.EffectBlock block, boolean nested) {
        Player player = trigger.getPlayer();
        Map<String, Double> variables = new HashMap<>();
        variables.put("level", (double) active.getLevel());
        variables.put("value", trigger.getValue());
        variables.put("alt_value", trigger.getAltValue());

        long ticks = LevelCooldownPolicy.resolveCooldownTicks(block, active.getLevel(), variables);
        String key = active.getCooldownKey();
        if (ticks > 0 || block.getCooldownGroup() != null) {
            long remaining = pipeline.getCooldownManager().getRemaining(player.getUniqueId(), key);
            if (remaining > 0) {
                report(active, trigger, "cooldown", Long.toString(remaining));
                return;
            }
        }

        List<Commit> shared = new ArrayList<>(1);
        if (!check(block.getConditions(), active, trigger, variables, shared, "")) return;
        List<Pending> pending = new ArrayList<>(block.getActions().size());
        for (EnchantmentData.ActionConfig action : block.getActions()) {
            if (action == null) continue;
            Effect effect = pipeline.getEffectRegistry().get(action.getType());
            if (effect == null || nested && effect.isBlockOperation()) continue;
            List<Commit> commits = action.getConditions().isEmpty() ? List.of() : new ArrayList<>(1);
            if (check(action.getConditions(), active, trigger, variables, commits, action.getType())) {
                pending.add(new Pending(effect, action, commits));
            }
        }
        if (pending.isEmpty()) return;
        long reservation = budget.reserve(pending.size(), pipeline.getMaxEffectsPerTick());
        if (reservation < 0L) {
            report(active, trigger, "budget", "");
            return;
        }

        int attempted = 0;
        boolean executed = false;
        try {
            for (Pending action : pending) {
                attempted++;
                EffectContext context = new EffectContext(pipeline.getPlugin(), trigger, action.config(),
                        active.getLevel(), variables);
                try {
                    action.effect().execute(context);
                    if (!context.isSkipped()) {
                        executed = true;
                        commit(action.commits());
                    }
                    report(active, trigger, context.isSkipped() ? "skipped" : "success", action.config().getType());
                } catch (RuntimeException ex) {
                    pipeline.getPlugin().getLogger().warning("执行效果 " + action.config().getType() + " 时出错: " + ex.getMessage());
                    report(active, trigger, "error", action.config().getType());
                }
                if (context.isStopChain()) break;
            }
        } finally {
            budget.release(reservation, pending.size() - attempted);
            if (equipment != null && attempted > 0) equipment.invalidate();
        }
        if (!executed) return;
        commit(shared);
        if (ticks > 0) pipeline.getCooldownManager().setCooldown(player.getUniqueId(), key, ticks);
    }

    private boolean check(List<EnchantmentData.ConditionConfig> conditions, ActiveEnchantment active,
                          TriggerContext trigger, Map<String, Double> variables, List<Commit> commits, String action) {
        if (conditions == null) return true;
        for (EnchantmentData.ConditionConfig config : conditions) {
            if (config == null) return false;
            Condition condition = pipeline.getConditionRegistry().get(config.getType());
            ConditionContext context = new ConditionContext(pipeline.getPlugin(), trigger, config, active.getLevel(),
                    variables, active.getData().getId());
            try {
                if (condition == null || !condition.check(context)) {
                    report(active, trigger, "condition", action.isEmpty() ? config.getType() : action + " / " + config.getType());
                    return false;
                }
                if (condition.requiresPostCommit()) commits.add(new Commit(condition, context));
            } catch (RuntimeException ex) {
                pipeline.getPlugin().getLogger().warning("检查条件 " + config.getType() + " 时出错: " + ex.getMessage());
                report(active, trigger, "error", config.getType());
                return false;
            }
        }
        return true;
    }

    private void commit(List<Commit> commits) {
        for (Commit commit : commits) {
            try {
                commit.condition().onEffectsExecuted(commit.context());
            } catch (RuntimeException ex) {
                pipeline.getPlugin().getLogger().warning("提交条件 " + commit.condition().getId() + " 时出错: " + ex.getMessage());
            }
        }
    }

    private void report(ActiveEnchantment active, TriggerContext trigger, String key, String detail) {
        pipeline.getDebug().report(trigger.getPlayer(), trigger.getTriggerId(), active.getData().getId(), key, detail);
    }

    private record Group(UUID player, String key) {}
    private record Pending(Effect effect, EnchantmentData.ActionConfig config, List<Commit> commits) {}
    private record Commit(Condition condition, ConditionContext context) {}
}
