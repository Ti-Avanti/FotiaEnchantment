package gg.fotia.enchantment.config;

import gg.fotia.enchantment.pipeline.EffectPipeline;
import gg.fotia.enchantment.pipeline.condition.ConditionRegistry;
import gg.fotia.enchantment.pipeline.effect.EffectRegistry;
import gg.fotia.enchantment.pipeline.trigger.TriggerRegistry;

import java.util.Locale;
import java.util.Set;

/** 从实际注册入口读取 ID，不实例化监听器，也不启动定时任务。 */
final class PipelineIds {
    private static final Set<String> TRIGGERS;
    private static final Set<String> CONDITIONS;
    private static final Set<String> ACTIONS;

    static {
        TriggerRegistry triggers = new TriggerRegistry();
        ConditionRegistry conditions = new ConditionRegistry();
        EffectRegistry actions = new EffectRegistry();
        EffectPipeline.registerBuiltinTriggers(triggers);
        EffectPipeline.registerBuiltinConditions(conditions);
        EffectPipeline.registerBuiltinEffects(actions);
        TRIGGERS = Set.copyOf(triggers.getRegisteredIds());
        CONDITIONS = Set.copyOf(conditions.getRegisteredIds());
        ACTIONS = Set.copyOf(actions.getRegisteredIds());
    }

    private PipelineIds() {}

    static boolean trigger(String name) {
        return TRIGGERS.contains(name.trim().toUpperCase(Locale.ROOT));
    }

    static boolean condition(String name) {
        return CONDITIONS.contains(name.trim().toLowerCase(Locale.ROOT));
    }

    static boolean action(String name) {
        return ACTIONS.contains(name.trim().toUpperCase(Locale.ROOT));
    }
}
