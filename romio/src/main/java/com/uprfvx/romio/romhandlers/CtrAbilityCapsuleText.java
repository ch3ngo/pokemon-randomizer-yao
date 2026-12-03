package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  CtrAbilityCapsuleText.java - spoiler-free Ability Capsule prompt.     --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import java.util.ArrayList;
import java.util.List;

/**
 * Added for YAO (28/11/2026, Phase 23): removes the target ability name token from the
 * Ability Capsule confirmation prompt in Gen 6 (XY/ORAS) and Gen 7 (SM/USUM), in English
 * and Spanish, so the player is not spoiled on the new ability before confirming.
 *
 * <p>Auto-fallback: only rewrites a string if it contains both {@code [VAR PKNICK(0000)]}
 * and {@code [VAR ABILITY(0001)]}; otherwise leaves that language bank untouched and reports it.
 */
final class CtrAbilityCapsuleText {

    static final String TOKEN_PKNICK = "[VAR PKNICK(0000)]";
    static final String TOKEN_ABILITY = "[VAR ABILITY(0001)]";
    static final String REPLACEMENT_EN = "Would you like to change\n" + TOKEN_PKNICK + "\u2019s Ability?";
    static final String REPLACEMENT_ES = "\u00bfQuieres cambiar la habilidad\nde " + TOKEN_PKNICK + "?";

    interface TextBankAccess {
        boolean hasTextFile(String key);
        List<String> readStrings(String key, int fileIndex);
        void writeStrings(String key, int fileIndex, List<String> strings);
    }

    private CtrAbilityCapsuleText() {
    }

    /**
     * Rewrites the Ability Capsule confirmation string if it matches the expected vanilla token layout.
     * Returns the replacement string, or null if the original does not match (auto-fallback).
     */
    static String rewritePrompt(String original, String language) {
        if (original == null || !original.contains(TOKEN_PKNICK) || !original.contains(TOKEN_ABILITY)) {
            return null;
        }
        return "es".equals(language) ? REPLACEMENT_ES : REPLACEMENT_EN;
    }

    /** Applies the text patch to English and Spanish text GARCs and returns a summary note. */
    static String apply(TextBankAccess access, int fileIndex, int stringIndex) {
        List<String> updated = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        applyOne(access, "TextStrings", "en", "English", fileIndex, stringIndex, updated, skipped);
        applyOne(access, "TextStringsEs", "es", "Spanish", fileIndex, stringIndex, updated, skipped);

        if (updated.isEmpty()) {
            return "Spoiler-free Ability Capsule prompt: skipped because the expected prompt layout was not found"
                    + (skipped.isEmpty() ? "." : " (" + String.join(", ", skipped) + ").");
        }
        String note = "Spoiler-free Ability Capsule prompt: updated " + String.join(" and ", updated) + " text.";
        if (!skipped.isEmpty()) {
            note += " Skipped " + String.join(", ", skipped) + " (unexpected layout).";
        }
        return note;
    }

    private static void applyOne(TextBankAccess access, String key, String lang, String label,
                                 int fileIndex, int stringIndex, List<String> updated, List<String> skipped) {
        if (!access.hasTextFile(key)) {
            return;
        }
        List<String> strings = access.readStrings(key, fileIndex);
        if (strings == null || stringIndex < 0 || stringIndex >= strings.size()) {
            skipped.add(label);
            return;
        }
        String replaced = rewritePrompt(strings.get(stringIndex), lang);
        if (replaced == null) {
            skipped.add(label);
            return;
        }
        List<String> copy = new ArrayList<>(strings);
        copy.set(stringIndex, replaced);
        access.writeStrings(key, fileIndex, copy);
        updated.add(label);
    }
}
