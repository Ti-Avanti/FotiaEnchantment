package gg.fotia.enchantment.pipeline;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogDropTelekinesisStructureTest {

    @Test
    void dropTelekinesisConsumesOriginalDropsBeforeAddingToInventory() throws IOException {
        String source = Files.readString(Path.of(
                "src/main/java/gg/fotia/enchantment/pipeline/effect/DropActions.java"));
        String items = Files.readString(Path.of(
                "src/main/java/gg/fotia/enchantment/pipeline/effect/impl/ItemOperations.java"));

        assertTrue(items.contains("DropActions.pickup(context)"));
        assertTrue(source.contains("!item.isValid()") && source.contains("cancelled.isCancelled()"));
        assertTrue(source.contains("if (overflow.isEmpty())") && source.contains("item.remove()"));
        assertTrue(source.contains("item.setItemStack(remaining)"));
        assertTrue(!items.contains("getTriggerContext().getItem()"),
                "Missing drops must never fall back to modifying the tool in hand");
    }
}
