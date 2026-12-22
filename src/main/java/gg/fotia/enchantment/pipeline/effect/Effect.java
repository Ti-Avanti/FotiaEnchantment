package gg.fotia.enchantment.pipeline.effect;

/**
 * 效果动作接口 - 定义附魔实际执行的动作
 */
public interface Effect {

    /**
     * 获取效果ID（对应配置中的 type 字段值，如 "TRUE_DAMAGE"）
     */
    String getId();

    /** 范围任务处理的邻格可继续产生掉落，但不得启动新的方块任务。 */
    default boolean isBlockOperation() {
        return false;
    }

    /**
     * 执行效果动作
     */
    void execute(EffectContext context);
}
