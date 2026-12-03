package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CtrAbilityCapsuleTextTest {

    @Test
    void rewritesVanillaEnglishAndSpanishPromptsAndDropsAbilityToken() {
        String en = CtrAbilityCapsuleText.rewritePrompt(
                "Would you like to change [VAR PKNICK(0000)]\u2019s\nAbility to [VAR ABILITY(0001)]?", "en");
        assertNotNull(en);
        assertTrue(en.contains("[VAR PKNICK(0000)]"));
        assertFalse(en.contains("[VAR ABILITY(0001)]"));

        String es = CtrAbilityCapsuleText.rewritePrompt(
                "\u00bfQuieres que la habilidad de [VAR PKNICK(0000)]\npase a ser [VAR ABILITY(0001)]?", "es");
        assertNotNull(es);
        assertTrue(es.contains("[VAR PKNICK(0000)]"));
        assertFalse(es.contains("[VAR ABILITY(0001)]"));
    }

    @Test
    void leavesUnexpectedStringsUntouchedWithWarning() {
        assertNull(CtrAbilityCapsuleText.rewritePrompt("Some unrelated dialog", "en"));

        Map<String, List<String>> banks = new HashMap<>();
        banks.put("TextStrings", new ArrayList<>(List.of("Other", "Unexpected text")));
        banks.put("TextStringsEs", new ArrayList<>(List.of("Otro", "\u00bfQuieres que la habilidad de [VAR PKNICK(0000)]\npase a ser [VAR ABILITY(0001)]?")));

        String note = CtrAbilityCapsuleText.apply(new CtrAbilityCapsuleText.TextBankAccess() {
            @Override public boolean hasTextFile(String key) { return banks.containsKey(key); }
            @Override public List<String> readStrings(String key, int fi) { return banks.get(key); }
            @Override public void writeStrings(String key, int fi, List<String> strings) { banks.put(key, strings); }
        }, 1, 1);

        assertEquals("Unexpected text", banks.get("TextStrings").get(1));
        assertFalse(banks.get("TextStringsEs").get(1).contains("[VAR ABILITY(0001)]"));
        assertTrue(note.contains("Spanish"));
        assertTrue(note.contains("Skipped English"));
    }
}
