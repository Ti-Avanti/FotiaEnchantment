package gg.fotia.enchantment.pipeline;

import gg.fotia.enchantment.pipeline.condition.ConditionRegistry;
import gg.fotia.enchantment.pipeline.effect.EffectRegistry;
import gg.fotia.enchantment.pipeline.trigger.TriggerRegistry;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EffectPipelineCatalogTest {

    @Test
    void bothAuthoringGuidesMatchTheRegisteredCatalogs() throws IOException {
        TriggerRegistry triggers = new TriggerRegistry();
        ConditionRegistry conditions = new ConditionRegistry();
        EffectRegistry actions = new EffectRegistry();
        EffectPipeline.registerBuiltinTriggers(triggers);
        EffectPipeline.registerBuiltinConditions(conditions);
        EffectPipeline.registerBuiltinEffects(actions);

        assertEquals(162, triggers.getRegisteredIds().size());
        assertEquals(156, conditions.getRegisteredIds().size());
        assertEquals(292, actions.getRegisteredIds().size());
        for (String name : new String[]{"VIBEDOC.md", "VIBEDOC.en.md"}) {
            String guide = Files.readString(Path.of(name), StandardCharsets.UTF_8);
            assertEquals(triggers.getRegisteredIds(), rows(guide, "trigger: ([A-Z_0-9]+)"), name);
            assertEquals(conditions.getRegisteredIds(), rows(block(guide, "id=\"conditions\"", "id=\"direct\""),
                    "([a-z_0-9]+)"), name);
            assertEquals(actions.getRegisteredIds(), rows(block(guide, "id=\"direct\"", "id=\"lore\""),
                    "([A-Z_0-9]+)` \\| `[A-Z_0-9]+"), name);
        }
        if (Files.isRegularFile(Path.of("..", "wiki", "app.js"))) {
            assertEquals(wikiConditionIds(), conditions.getRegisteredIds());
            assertEquals(wikiEffectIds(), actions.getRegisteredIds());
        }
    }

    @Test
    void miningGuardKeepsDropAndItemEffectsEnabledDuringSecondaryBreaks() {
        EffectRegistry actions = new EffectRegistry();
        EffectPipeline.registerBuiltinEffects(actions);
        for (String id : actions.getRegisteredIds()) {
            boolean editsBlocks = id.matches("(BLOCK|AREA|SPHERE|LINE)_.+") || id.equals("VEIN_MINE");
            assertEquals(editsBlocks, actions.get(id).isBlockOperation(), id);
        }
    }

    private static Set<String> rows(String guide, String idPattern) {
        Matcher matcher = Pattern.compile("(?m)^\\| `" + idPattern + "` \\|").matcher(guide);
        Set<String> ids = new TreeSet<>();
        while (matcher.find()) {
            assertTrue(ids.add(matcher.group(1)), "Duplicate guide row: " + matcher.group(1));
        }
        return ids;
    }

    private static Set<String> wikiConditionIds() throws IOException {
        String source = wikiApp();
        Set<String> ids = new TreeSet<>();
        ids.addAll(extractEntryIds(block(source, "const conditions", "const effects"), false));
        return ids;
    }

    private static Set<String> wikiEffectIds() throws IOException {
        String source = wikiApp();
        return extractEntryIds(block(source, "const effects", "function td"), true);
    }

    private static String wikiApp() throws IOException {
        Path path = Path.of("..", "wiki", "app.js");
        return Files.readString(path, StandardCharsets.UTF_8);
    }

    private static String block(String source, String startToken, String endToken) {
        int start = source.indexOf(startToken);
        int end = source.indexOf(endToken, start + startToken.length());
        if (start < 0 || end < 0) {
            throw new IllegalStateException("Cannot locate wiki block " + startToken + " -> " + endToken);
        }
        return source.substring(start, end);
    }

    private static Set<String> extractEntryIds(String source, boolean upper) {
        Set<String> ids = new TreeSet<>();
        Matcher matcher = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"").matcher(source);
        while (matcher.find()) {
            ids.add(normalize(matcher.group(1), upper));
        }
        return ids;
    }

    private static String normalize(String id, boolean upper) {
        return upper ? id.toUpperCase(Locale.ROOT) : id.toLowerCase(Locale.ROOT);
    }
}
