package gg.fotia.enchantment.pipeline;

/** 按 tick 为整组动作预留额度，避免限流截断动作链。 */
final class EffectBudget {
    private long tick;
    private int used;
    private final ThreadLocal<Batch> mining = new ThreadLocal<>();

    // 先为这一批的方块事件预留额度，Folia 其他区域不能在破坏与掉落之间挤占它。
    synchronized int beginMiningBatch(int requested, int perBlock, int limit) {
        if (perBlock <= 0) return requested;
        int cost = Math.min(perBlock, limit);
        int count = Math.min(requested, (limit - used) / cost);
        if (count <= 0) return 0;
        int reserved = count * cost;
        mining.set(new Batch(tick, reserved));
        used += reserved;
        return count;
    }

    void endMiningBatch() {
        Batch batch = mining.get();
        mining.remove();
        if (batch != null) release(batch.tick, batch.remaining);
    }

    synchronized int used() {
        return used;
    }

    synchronized long reserve(int actions, int limit) {
        if (actions <= 0) return -1L;
        Batch batch = mining.get();
        int covered = batch != null && batch.tick == tick ? Math.min(actions, batch.remaining) : 0;
        if (actions - covered > limit - used) return -1L;
        if (covered > 0) batch.remaining -= covered;
        used += actions - covered;
        return tick;
    }

    synchronized void release(long reservationTick, int actions) {
        if (tick == reservationTick && actions > 0) {
            used = Math.max(0, used - actions);
        }
    }

    private static final class Batch {
        private final long tick;
        private int remaining;

        private Batch(long tick, int remaining) {
            this.tick = tick;
            this.remaining = remaining;
        }
    }

    synchronized void reset() {
        tick++;
        used = 0;
    }
}
