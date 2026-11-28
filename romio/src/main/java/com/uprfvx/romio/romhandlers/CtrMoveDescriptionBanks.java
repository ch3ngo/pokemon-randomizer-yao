package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  CtrMoveDescriptionBanks.java - move descriptions of the 3DS games     --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Move descriptions of the Gen 6 and Gen 7 games, added 15/10/2026. Every 3DS cartridge carries all its text
 * languages, each in its own text GARC ({@code TextStrings}, {@code TextStringsEs}, and so on); the game shows the
 * one chosen on the system or save file, so all of them are kept in sync, each with its own descriptions.
 * <p>
 * The primary (English) bank is the handler's cached {@code stringsGarc}, written when the ROM is saved. The other
 * languages are read, changed and written back at once, so other code that rewrites those GARCs in the meantime
 * never loses its changes and never undoes ours.
 */
abstract class CtrMoveDescriptionBanks extends MoveDescriptionBanks {

    /** Internal bank name to the ROM entry file key suffix. Japanese kana is internal only ("ja" covers both). */
    private static final Map<String, String> BANK_TO_KEY_SUFFIX = new LinkedHashMap<>();

    static {
        BANK_TO_KEY_SUFFIX.put("en", "");
        BANK_TO_KEY_SUFFIX.put("fr", "Fr");
        BANK_TO_KEY_SUFFIX.put("it", "It");
        BANK_TO_KEY_SUFFIX.put("de", "De");
        BANK_TO_KEY_SUFFIX.put("es", "Es");
        BANK_TO_KEY_SUFFIX.put("ja", "JaKanji");
        BANK_TO_KEY_SUFFIX.put("ja-kana", "JaKana");
        BANK_TO_KEY_SUFFIX.put("ko", "Ko");
        BANK_TO_KEY_SUFFIX.put("zh-hans", "ZhSimplified");
        BANK_TO_KEY_SUFFIX.put("zh-hant", "ZhTraditional");
    }

    private List<String> languages;

    // ---- hooks ----

    /** Whether the ROM entry lists this file key (for example "TextStringsEs"). */
    abstract boolean hasTextFile(String key);

    /** Strings of one file of the text GARC with this key; the primary key uses the handler's cached GARC. */
    abstract List<String> readStrings(String key, int fileIndex);

    abstract void writeStrings(String key, int fileIndex, List<String> strings);

    abstract int moveDescriptionsFile();

    abstract int itemDescriptionsFile();

    // ---- MoveDescriptionBanks ----

    @Override
    final List<String> languages() {
        if (languages == null) {
            List<String> found = new ArrayList<>();
            if (moveDescriptionsFile() > 0 && itemDescriptionsFile() > 0) {
                for (Map.Entry<String, String> e : BANK_TO_KEY_SUFFIX.entrySet()) {
                    if (e.getKey().equals("ja-kana")) {
                        continue;
                    }
                    String key = "TextStrings" + e.getValue();
                    if (!hasTextFile(key)) {
                        continue;
                    }
                    try {
                        if (readStrings(key, moveDescriptionsFile()) != null) {
                            found.add(e.getKey());
                        }
                    } catch (RuntimeException ex) {
                        // a language the ROM does not really have: leave it out
                    }
                }
            }
            languages = found;
        }
        return new ArrayList<>(languages);
    }

    @Override
    final List<String> banksFor(String language) {
        if ("ja".equals(language) && hasTextFile("TextStringsJaKana")) {
            return List.of("ja", "ja-kana");
        }
        return List.of(language);
    }

    private String keyFor(String bank) {
        String suffix = BANK_TO_KEY_SUFFIX.get(bank);
        if (suffix == null) {
            return null;
        }
        String key = "TextStrings" + suffix;
        return hasTextFile(key) ? key : null;
    }

    @Override
    final List<String> readMoveBank(String bank) {
        String key = keyFor(bank);
        return key == null ? null : readStrings(key, moveDescriptionsFile());
    }

    @Override
    final void writeMoveBank(String bank, List<String> strings) {
        String key = keyFor(bank);
        if (key != null) {
            writeStrings(key, moveDescriptionsFile(), new ArrayList<>(strings));
        }
    }

    @Override
    final List<String> readItemBank(String bank) {
        String key = keyFor(bank);
        return key == null ? null : readStrings(key, itemDescriptionsFile());
    }

    @Override
    final void writeItemBank(String bank, List<String> strings) {
        String key = keyFor(bank);
        if (key != null) {
            writeStrings(key, itemDescriptionsFile(), new ArrayList<>(strings));
        }
    }

    @Override
    final String lineBreak() {
        return "\\n";
    }

    @Override
    final int moveLines() {
        return 3;
    }

    @Override
    final int itemLines() {
        return 3;
    }

    @Override
    final int rewrappedItemLineWidth(String language) {
        return -1;
    }
}
