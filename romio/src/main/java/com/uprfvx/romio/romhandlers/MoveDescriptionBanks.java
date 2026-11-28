package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  MoveDescriptionBanks.java - move descriptions stored as text banks    --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import java.util.*;
import java.util.function.IntPredicate;

/**
 * Shared logic for the games that keep move and item descriptions in string list text banks (Gen 4 to 7), added
 * 15/10/2026. A handler subclasses it with the hooks that read and write its banks; this class does the measuring,
 * wrapping, encoding fallback and the TM/HM item refresh, for every language the game carries.
 * <p>
 * Line width per language is measured from the game's own vanilla move descriptions (the 98th percentile of the line
 * lengths in characters), because the fonts are proportional and each language fills its box differently. The number
 * of lines is a property of the box and comes from the handler.
 */
abstract class MoveDescriptionBanks {

    /** Lines of the 98th percentile of all line lengths: long enough for normal text, safe from rare outliers. */
    private static final double WIDTH_PERCENTILE = 0.98;

    private static final String BASIC_CHARS =
            "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 .,!?'-:;()/";

    /**
     * Latin letters and marks of the shared European character set of the DS and 3DS games (every western
     * cartridge carries the glyphs for English, French, German, Italian and Spanish, even if the descriptions of one
     * language never use some of them, such as the inverted marks).
     */
    private static final String EUROPEAN_CHARS =
            "\u00E1\u00E9\u00ED\u00F3\u00FA\u00FC\u00F1\u00C1\u00C9\u00CD\u00D3\u00DA\u00DC\u00D1"
            + "\u00BF\u00A1\u00E0\u00E8\u00EC\u00F2\u00F9\u00E2\u00EA\u00EE\u00F4\u00FB\u00E7\u00EB"
            + "\u00EF\u00C0\u00C8\u00CC\u00D2\u00D9\u00C2\u00CA\u00CE\u00D4\u00DB\u00C7\u00CB\u00CF"
            + "\u00E4\u00F6\u00C4\u00D6\u00DF\u0153\u0152\u00BA\u00AA";

    private static final Set<String> EUROPEAN_LANGUAGES = Set.of("en", "es", "fr", "de", "it");

    private final Map<String, Integer> moveWidthCache = new HashMap<>();
    private final Map<String, Integer> itemWidthCache = new HashMap<>();
    private final Map<String, Set<Integer>> glyphCache = new HashMap<>();

    // ---- hooks ----

    /** Languages with move descriptions, primary first. */
    abstract List<String> languages();

    /** Raw move description bank (with line break codes), or null if the language is not available. */
    abstract List<String> readMoveBank(String language);

    abstract void writeMoveBank(String language, List<String> bank);

    /** Raw item description bank, or null if the language is not available. */
    abstract List<String> readItemBank(String language);

    abstract void writeItemBank(String language, List<String> bank);

    /** The line break code as it appears in the bank strings, for example "\\n". */
    abstract String lineBreak();

    /** Lines of the move description box. */
    abstract int moveLines();

    /** Lines of the TM/HM item description box. */
    abstract int itemLines();

    /**
     * Width in characters of the item box when the item text is a re-wrapped copy of the move text (Gen 4), or -1
     * when the item text is an exact copy of the move text (Gen 5 to 7), whose width is then measured from the bank.
     */
    abstract int rewrappedItemLineWidth(String language);

    /** {item number, move number} for every TM item. */
    abstract List<int[]> tmItems();

    /** {item number, move number} for every HM item. */
    abstract List<int[]> hmItems();

    /** Extra restriction from the game's encoder (for example the Gen 4 character table). */
    boolean encoderAccepts(int codePoint) {
        return true;
    }

    // ---- public logic ----

    final List<String> getMoveDescriptions(String language) {
        String lang = MoveDescriptionText.normalizeLanguage(language);
        if (!languages().contains(lang)) {
            return null;
        }
        List<String> bank = readMoveBank(lang);
        if (bank == null) {
            return null;
        }
        List<String> flat = new ArrayList<>(bank.size());
        for (int i = 0; i < bank.size(); i++) {
            flat.add(i == 0 ? "" : MoveDescriptionText.flatten(bank.get(i), lineBreak()));
        }
        return flat;
    }

    final int maxMoveDescriptionLength(String language) {
        String lang = MoveDescriptionText.normalizeLanguage(language);
        if (!languages().contains(lang)) {
            return 0;
        }
        int max = wrapWidth(lang) * moveLines();
        int itemWidth = rewrappedItemLineWidth(lang);
        if (itemWidth > 0) {
            max = Math.min(max, itemWidth * itemLines());
        }
        return Math.max(0, max);
    }

    final Set<Integer> setMoveDescriptions(String language, Map<Integer, String> descriptions) {
        Set<Integer> written = new TreeSet<>();
        String lang = MoveDescriptionText.normalizeLanguage(language);
        if (descriptions == null || descriptions.isEmpty() || !languages().contains(lang)) {
            return written;
        }
        boolean first = true;
        for (String bankName : banksFor(lang)) {
            Set<Integer> inBank = setInBank(bankName, descriptions);
            if (first) {
                written.addAll(inBank);
                first = false;
            }
        }
        return written;
    }

    /**
     * The internal text banks one language is stored in. Normally just the language itself; the 3DS games keep
     * Japanese twice (kanji and kana), and both get the same text.
     */
    List<String> banksFor(String language) {
        return List.of(language);
    }

    /** Every internal text bank, for the TM item refresh. */
    List<String> allBanks() {
        List<String> banks = new ArrayList<>();
        for (String lang : languages()) {
            banks.addAll(banksFor(lang));
        }
        return banks;
    }

    private Set<Integer> setInBank(String lang, Map<Integer, String> descriptions) {
        Set<Integer> written = new TreeSet<>();
        List<String> bank = readMoveBank(lang);
        if (bank == null) {
            return written;
        }
        int width = wrapWidth(lang);
        IntPredicate encodable = encodable(lang);
        for (Map.Entry<Integer, String> e : descriptions.entrySet()) {
            Integer move = e.getKey();
            if (move == null || move <= 0 || move >= bank.size()) {
                continue;
            }
            String text = MoveDescriptionText.toEncodable(MoveDescriptionText.sanitize(e.getValue()), encodable);
            if (text.isEmpty()) {
                continue;
            }
            String wrapped = MoveDescriptionText.wrapJoined(text, width, moveLines(), lineBreak(), String::length);
            if (wrapped == null || !fitsItemBox(lang, text)) {
                continue;
            }
            bank.set(move, wrapped);
            written.add(move);
        }
        if (written.isEmpty()) {
            return written;
        }
        writeMoveBank(lang, bank);
        refreshItems(lang, bank, written);
        return written;
    }

    final List<String> getTMHMItemDescriptions(String language) {
        String lang = MoveDescriptionText.normalizeLanguage(language);
        if (!languages().contains(lang)) {
            return null;
        }
        List<String> items = readItemBank(lang);
        if (items == null) {
            return null;
        }
        List<String> flat = new ArrayList<>();
        List<int[]> pairs = new ArrayList<>(tmItems());
        pairs.addAll(hmItems());
        for (int[] pair : pairs) {
            flat.add(pair[0] < items.size() ? MoveDescriptionText.flatten(items.get(pair[0]), lineBreak()) : null);
        }
        return flat;
    }

    /** After the TM moves changed: every TM item in every language mirrors its move again. */
    final void refreshTMItemsAllLanguages() {
        for (String lang : allBanks()) {
            List<String> bank = readMoveBank(lang);
            if (bank != null) {
                refreshItems(lang, bank, null);
            }
        }
    }

    // ---- internals ----

    private boolean fitsItemBox(String lang, String flat) {
        int itemWidth = rewrappedItemLineWidth(lang);
        if (itemWidth <= 0) {
            return true; // exact copy, already wrapped to a width that fits both boxes
        }
        return MoveDescriptionText.wrap(flat, itemWidth, itemLines(), String::length) != null;
    }

    /**
     * Rewrites the TM items (all of them when {@code onlyMoves} is null) and the HM items whose move is in
     * {@code onlyMoves}, from the given move bank.
     */
    private void refreshItems(String lang, List<String> moveBank, Set<Integer> onlyMoves) {
        List<String> items = readItemBank(lang);
        if (items == null) {
            return;
        }
        boolean changed = false;
        List<int[]> pairs = new ArrayList<>(tmItems());
        if (onlyMoves != null) {
            pairs.addAll(hmItems());
        }
        for (int[] pair : pairs) {
            int item = pair[0];
            int move = pair[1];
            if (item <= 0 || item >= items.size() || move <= 0 || move >= moveBank.size()) {
                continue;
            }
            if (onlyMoves != null && !onlyMoves.contains(move)) {
                continue;
            }
            String newText = itemTextFor(lang, moveBank.get(move));
            if (newText != null && !newText.equals(items.get(item))) {
                items.set(item, newText);
                changed = true;
            }
        }
        if (changed) {
            writeItemBank(lang, items);
        }
    }

    private String itemTextFor(String lang, String moveText) {
        int itemWidth = rewrappedItemLineWidth(lang);
        if (itemWidth <= 0) {
            return moveText;
        }
        String flat = MoveDescriptionText.flatten(moveText, lineBreak());
        String wrapped = MoveDescriptionText.wrapJoined(flat, itemWidth, itemLines(), lineBreak(), String::length);
        if (wrapped == null) {
            // a vanilla text that does not fit: wrap it without the line limit, as FVX always did
            List<String> lines = MoveDescriptionText.wrap(flat, itemWidth, Integer.MAX_VALUE, String::length);
            wrapped = lines == null ? flat : String.join(lineBreak(), lines);
        }
        return wrapped;
    }

    /** Width used to wrap new text: fits the move box, and the item box too when the item is an exact copy. */
    final int wrapWidth(String lang) {
        int width = moveWidthCache.computeIfAbsent(lang, l -> measureWidth(readMoveBank(l), null));
        if (rewrappedItemLineWidth(lang) <= 0) {
            int itemWidth = itemWidthCache.computeIfAbsent(lang, l -> measureWidth(readItemBank(l), itemIndices()));
            if (itemWidth > 0) {
                width = Math.min(width, itemWidth);
            }
        }
        return width;
    }

    private Set<Integer> itemIndices() {
        Set<Integer> indices = new HashSet<>();
        for (int[] pair : tmItems()) {
            indices.add(pair[0]);
        }
        for (int[] pair : hmItems()) {
            indices.add(pair[0]);
        }
        return indices;
    }

    private int measureWidth(List<String> bank, Set<Integer> onlyIndices) {
        if (bank == null) {
            return 0;
        }
        List<Integer> lengths = new ArrayList<>();
        for (int i = 1; i < bank.size(); i++) {
            if (onlyIndices != null && !onlyIndices.contains(i)) {
                continue;
            }
            String s = bank.get(i);
            if (s == null || s.isEmpty()) {
                continue;
            }
            for (String line : s.split(java.util.regex.Pattern.quote(lineBreak()), -1)) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty() && !trimmed.matches("[-?\\u30FC\\uFF1F]+")) {
                    lengths.add(trimmed.length());
                }
            }
        }
        return percentile(lengths, WIDTH_PERCENTILE);
    }

    static int percentile(List<Integer> values, double p) {
        if (values.isEmpty()) {
            return 0;
        }
        List<Integer> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int index = (int) Math.floor(p * (sorted.size() - 1));
        return sorted.get(Math.max(0, Math.min(sorted.size() - 1, index)));
    }

    private IntPredicate encodable(String lang) {
        Set<Integer> glyphs = glyphCache.computeIfAbsent(lang, l -> {
            Set<Integer> set = new HashSet<>();
            BASIC_CHARS.codePoints().forEach(set::add);
            if (EUROPEAN_LANGUAGES.contains(l)) {
                EUROPEAN_CHARS.codePoints().forEach(set::add);
            }
            for (List<String> bank : Arrays.asList(readMoveBank(l), readItemBank(l))) {
                if (bank == null) {
                    continue;
                }
                for (String s : bank) {
                    if (s != null) {
                        MoveDescriptionText.flatten(s, lineBreak()).codePoints().forEach(set::add);
                    }
                }
            }
            set.remove((int) '\\');
            set.remove((int) '[');
            set.remove((int) ']');
            return set;
        });
        return cp -> glyphs.contains(cp) && encoderAccepts(cp);
    }
}
