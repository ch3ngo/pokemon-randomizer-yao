package com.uprfvx.random.web;

import com.uprfvx.romio.MiscTweak;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Prevent English-only setting descriptions and tweak text from returning to the Spanish interface. */
class SpanishInterfaceCoverageTest {
    private Map<?, ?> resource(String name) throws Exception {
        try (InputStream in = getClass().getResourceAsStream(name)) {
            assertNotNull(in, name);
            return (Map<?, ?>) Json.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test
    void everyNativeSettingLabelOptionAndTooltipHasASpanishEntry() throws Exception {
        Map<?, ?> dictionary = resource("i18n-es.json");
        List<String> missing = new ArrayList<>();
        check(resource("settings-meta.json"), dictionary, missing);
        assertEquals(List.of(), missing);
    }

    private void check(Object value, Map<?, ?> dictionary, List<String> missing) {
        if (value instanceof Map<?, ?> map) {
            map.forEach((key, child) -> {
                if (List.of("label", "title", "tooltip", "description").contains(key)
                        && child instanceof String text && text.matches("(?s).*[A-Za-z]{3}.*")) {
                    if (!(dictionary.get(text) instanceof String translated) || translated.isBlank()) missing.add(text);
                } else check(child, dictionary, missing);
            });
        } else if (value instanceof List<?> list) list.forEach(child -> check(child, dictionary, missing));
    }

    @Test
    void everyMiscellaneousTweakNameAndDescriptionHasASpanishEntry() throws Exception {
        Map<?, ?> dictionary = resource("i18n-es.json");
        for (MiscTweak tweak : MiscTweak.allTweaks) {
            assertTrue(dictionary.containsKey(TweakTexts.name(tweak.getID())), tweak.getID() + " name");
            String tooltip = TweakTexts.tooltip(tweak.getID());
            if (tooltip != null) assertTrue(dictionary.containsKey(tooltip), tweak.getID() + " tooltip");
        }
    }

    @Test
    void handwrittenCardTitlesAndSubtitlesHaveSpanishEntries() throws Exception {
        Map<?,?> dictionary=resource("i18n-es.json");
        String app;
        try(var in=getClass().getResourceAsStream("app.js")) {
            assertNotNull(in);app=new String(in.readAllBytes(),StandardCharsets.UTF_8);
        }
        var heads=java.util.regex.Pattern.compile("sectionHead\\(\\s*'((?:\\\\.|[^'\\\\])*)'\\s*,\\s*'((?:\\\\.|[^'\\\\])*)'").matcher(app);
        int count=0;
        while(heads.find()) for(int group=1;group<=2;group++) {
            String text=heads.group(group).replace("\\'","'");
            assertTrue(dictionary.containsKey(text),"Missing card translation: "+text);count++;
        }
        assertTrue(count>30,"Card scanner did not cover the handwritten cards");
        for(String text:List.of("English text","Spanish text","is ready","Extra shop items","Custom evolutions"))
            assertTrue(dictionary.containsKey(text),text);
    }

    @Test
    void spanishTerminologyAndRestrictionLabelsFollowTheUiContract() throws Exception {
        Map<?,?> dictionary=resource("i18n-es.json");
        dictionary.forEach((key,value)-> {
            if(key.toString().startsWith("_"))return;
            String text=value.toString().toLowerCase(java.util.Locale.ROOT);
            assertFalse(text.contains("aleatoriz")||text.contains("variocolor")||text.contains("tope de nivel"),key.toString());
        });
        var metadata=(Map<?,?>)resource("settings-meta.json").get("fields");
        for(var entry:metadata.entrySet())if(entry.getKey().toString().startsWith("ban")) {
            String label=((Map<?,?>)entry.getValue()).get("label").toString();
            assertTrue(label.startsWith("Ban ")||label.startsWith("No ")||label.startsWith("Exclude "),label);
        }
    }

    @Test
    void numericTemplatesRetainTheirValuesAndDoNotTranslateRomData() throws Exception {
        Map<?, ?> dictionary = resource("i18n-es.json");
        dictionary.forEach((english, spanish) -> {
            if (english instanceof String en && spanish instanceof String es && !en.startsWith("_")) {
                var pattern = java.util.regex.Pattern.compile("\\{\\d+}");
                var expected = pattern.matcher(en).results().map(java.util.regex.MatchResult::group).distinct().sorted().toList();
                var actual = pattern.matcher(es).results().map(java.util.regex.MatchResult::group).distinct().sorted().toList();
                assertEquals(expected, actual, en);
            }
        });
        assertFalse(dictionary.containsKey("Charizard-Mega-X"));
    }
}
