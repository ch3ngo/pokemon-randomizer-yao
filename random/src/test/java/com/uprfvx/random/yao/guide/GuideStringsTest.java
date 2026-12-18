package com.uprfvx.random.yao.guide;

import com.uprfvx.random.web.Json;
import com.uprfvx.romio.gamedata.EvolutionType;
import com.uprfvx.romio.gamedata.MoveCategory;
import com.uprfvx.romio.gamedata.Type;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Added for YAO (12/10/2026): the guide's one EN/ES dictionary must be complete. Every key has both languages, a
 * Spanish text may only equal the English one when the key is explicitly allowed, every key the page asks for
 * exists, and the data driven keys (evolution methods, types, move categories) cover everything the game data can
 * contain.
 */
public class GuideStringsTest {

    private static String read(String resource) throws Exception {
        try (var in = HtmlGuideWriter.class.getResourceAsStream(resource)) {
            assertNotNull(in, resource);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> dictionary() throws Exception {
        return Json.parseObject(read(HtmlGuideWriter.STRINGS_RESOURCE));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Map<String, Object>> strings() throws Exception {
        return (Map<String, Map<String, Object>>) (Map<?, ?>) dictionary().get("strings");
    }

    @SuppressWarnings("unchecked")
    private static Set<String> allowSame() throws Exception {
        return new HashSet<>((List<String>) (List<?>) dictionary().get("allowSame"));
    }

    private static final List<String> TEMPLATES = List.of(
            "/com/uprfvx/random/yao/guide/guide.html",
            "/com/uprfvx/random/yao/guide/pokedex.html",
            "/com/uprfvx/random/yao/guide/tracker.html"
    );

    private static String template() throws Exception {
        return read("/com/uprfvx/random/yao/guide/guide.html");
    }

    private static String allTemplates() throws Exception {
        StringBuilder sb = new StringBuilder();
        for (String res : TEMPLATES) {
            sb.append(read(res)).append('\n');
        }
        return sb.toString();
    }

    @Test
    public void everyKeyHasBothLanguagesAndSpanishIsReallyTranslated() throws Exception {
        Set<String> allowed = allowSame();
        for (Map.Entry<String, Map<String, Object>> e : strings().entrySet()) {
            String en = String.valueOf(e.getValue().get("en"));
            String es = String.valueOf(e.getValue().get("es"));
            assertFalse(en.isBlank() || en.equals("null"), "empty English text for " + e.getKey());
            assertFalse(es.isBlank() || es.equals("null"), "empty Spanish text for " + e.getKey());
            if (en.equals(es)) {
                assertTrue(allowed.contains(e.getKey()), e.getKey() + " is identical in both languages; translate it "
                        + "or add it to allowSame");
            }
        }
        for (String key : allowed) {
            assertTrue(strings().containsKey(key), "allowSame names an unknown key: " + key);
        }
    }

    @Test
    public void spanishDoesNotUseMachineLiteralWords() throws Exception {
        for (Map.Entry<String, Map<String, Object>> e : strings().entrySet()) {
            String es = String.valueOf(e.getValue().get("es")).toLowerCase(Locale.ROOT);
            assertFalse(es.contains("variocolor") || es.contains("tope de nivel"), e.getKey());
            assertFalse(es.contains("aleatorizador"), e.getKey());
        }
    }

    @Test
    public void noDashCharactersThatTheProjectForbids() throws Exception {
        assertFalse(read(HtmlGuideWriter.STRINGS_RESOURCE).contains("\u2014"), "em dash in strings");
        for (String res : TEMPLATES) {
            assertFalse(read(res).contains("\u2014"), "em dash in " + res);
        }
    }

    @Test
    public void everyKeyThePageAsksForExists() throws Exception {
        String html = allTemplates();
        Set<String> keys = strings().keySet();
        Matcher m = Pattern.compile("(?<![\\w.])(?:t|has)\\(\"([A-Za-z0-9_]+)\"").matcher(html);
        while (m.find()) {
            assertTrue(keys.contains(m.group(1)), "the page uses a missing string key: " + m.group(1));
        }
    }

    @Test
    public void dataDrivenKeysCoverEveryEvolutionTypeTypeAndCategory() throws Exception {
        Set<String> keys = strings().keySet();
        for (EvolutionType type : EvolutionType.values()) {
            assertTrue(keys.contains("evo" + type.name()), "no text for evolution method " + type);
        }
        for (Type type : Type.values()) {
            assertTrue(keys.contains("type" + type.name()), "no text for type " + type);
        }
        for (MoveCategory category : MoveCategory.values()) {
            assertTrue(keys.contains("cat" + category.name()), "no text for move category " + category);
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    public void areaAndShopTermsAreRealTranslations() throws Exception {
        for (String list : new String[]{"areaTerms", "shopTerms"}) {
            List<List<String>> terms = (List<List<String>>) (List<?>) dictionary().get(list);
            assertFalse(terms.isEmpty(), list);
            for (List<String> pair : terms) {
                assertEquals(2, pair.size(), list);
                assertFalse(pair.get(0).isBlank() || pair.get(1).isBlank(), list + " has an empty entry");
                assertNotEquals(pair.get(0), pair.get(1), list + " entry is not translated: " + pair.get(0));
            }
        }
    }

    @Test
    public void theTemplateStaysOneOfflineFile() throws Exception {
        for (String res : TEMPLATES) {
            String html = read(res);
            Matcher m = Pattern.compile("(?:src|href)=\"(https?:[^\"]+)\"").matcher(html);
            while (m.find()) {
                String url = m.group(1);
                assertTrue(url.startsWith("https://fonts.googleapis.com")
                        || url.startsWith("https://fonts.gstatic.com")
                        || url.startsWith("https://github.com/ch3ngo/pokemon-randomizer-yao")
                        || url.startsWith("https://pokerandom-yao.chengo.dev")
                        || url.startsWith("https://ch3ngo.github.io/pokemon-randomizer-yao"),
                        "external resource in " + res + ": " + url);
            }
            assertFalse(html.contains("<script src="), "no external scripts in " + res);
            assertTrue(html.contains("@media print"), "has a print stylesheet in " + res);
            assertTrue(html.contains("prefers-reduced-motion"), "respects reduced motion in " + res);
            assertTrue(html.contains("data-theme=\"light\""), "has a light theme in " + res);
        }
    }

    @Test
    public void theStringsAreInjectedIntoThePageAndNoPlaceholderIsLeft() throws Exception {
        String page = HtmlGuideWriter.injectStrings(
                HtmlGuideWriter.inject(template(), "{\"meta\":{},\"original\":{},\"randomized\":{}}"),
                HtmlGuideWriter.loadStrings());
        assertFalse(page.contains("/*__GUIDE_DATA__*/"));
        assertFalse(page.contains("/*__GUIDE_STRINGS__*/"));
        assertTrue(page.contains("\"Gu\u00eda de Pok\u00e9mon Randomizer YAO\"") || page.contains("Guía de Pokémon Randomizer YAO"));
        assertFalse(page.contains("</script><"), "the strings must not be able to close the script element");
    }
}
