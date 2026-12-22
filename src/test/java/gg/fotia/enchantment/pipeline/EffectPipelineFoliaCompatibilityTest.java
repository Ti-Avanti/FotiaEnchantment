package gg.fotia.enchantment.pipeline;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EffectPipelineFoliaCompatibilityTest {

    private static final Path ROOT = Path.of("").toAbsolutePath();

    @Test
    void miningBatchKeepsEntireDropChainsWithinBudgetAndReturnsUnusedSlots() {
        EffectBudget budget = new EffectBudget();
        assertEquals(16, budget.beginMiningBatch(26, 3, 50));
        assertEquals(48, budget.used());
        for (int i = 0; i < 15; i++) assertEquals(0L, budget.reserve(3, 50));
        budget.endMiningBatch();
        assertEquals(45, budget.used());
        assertEquals(1, budget.beginMiningBatch(11, 3, 50));
        assertEquals(0L, budget.reserve(3, 50));
        budget.endMiningBatch();
        assertEquals(0, budget.beginMiningBatch(10, 3, 50));
        budget.reset();
        assertEquals(10, budget.beginMiningBatch(10, 3, 50));
        assertEquals(30, budget.used());
        budget.endMiningBatch();
        assertEquals(0, budget.used());
    }

    @Test
    void miningBatchDoesNotReleaseOtherRegionsOrNewTickReservations() throws Exception {
        EffectBudget budget = new EffectBudget();
        assertEquals(2, budget.beginMiningBatch(9, 3, 7));
        var other = new java.util.concurrent.FutureTask<>(() -> budget.reserve(2, 7));
        Thread.ofPlatform().start(other);
        assertEquals(-1L, other.get());
        budget.reset();
        assertEquals(1L, budget.reserve(3, 7));
        budget.endMiningBatch();
        assertEquals(3, budget.used());
        assertEquals(7, budget.beginMiningBatch(7, 0, 7));
        budget.endMiningBatch();
        assertEquals(3, budget.used());
    }

    @Test
    void resettingEffectBudgetDoesNotRequireACurrentTickingRegion() throws IOException {
        String source = Files.readString(ROOT.resolve(
                "src/main/java/gg/fotia/enchantment/pipeline/EffectPipeline.java"));
        int methodStart = source.indexOf("public void resetTickCounter()");
        int methodEnd = source.indexOf("\n    }", methodStart);
        String method = source.substring(methodStart, methodEnd);

        assertFalse(method.contains("Bukkit.getCurrentTick()"));
        assertTrue(method.contains("effectBudget.reset()"));
    }
}
