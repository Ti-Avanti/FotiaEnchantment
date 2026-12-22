package gg.fotia.enchantment.pipeline;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class BonusDropEffectStructureTest {

    @Test
    void bonusDropHandlesBlockBreakEventDrops() throws IOException {
        String source = Files.readString(Path.of(
                "src/main/java/gg/fotia/enchantment/pipeline/effect/impl/BonusDropEffect.java"));

        String drops = Files.readString(Path.of(
                "src/main/java/gg/fotia/enchantment/pipeline/effect/DropActions.java"));

        assertTrue(source.contains("DropActions.modify(context"), "BONUS_DROP must use actual drops");
        assertTrue(drops.contains("event instanceof BlockBreakEvent block") && drops.contains("drops.enqueue(block, op)"));
        assertTrue(drops.contains("onDrops(BlockDropItemEvent event)") && drops.contains("batch.event.isCancelled()"));
        assertTrue(drops.contains("harvest.getItemsHarvested()"));
        assertTrue(!source.contains(".getDrops(") && !drops.contains(".getBlock().getDrops("),
                "Never reroll loot or spawn replacements during a cancellable break event");
    }
}
