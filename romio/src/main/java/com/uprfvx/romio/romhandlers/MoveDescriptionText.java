package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  MoveDescriptionText.java - text helpers for in-game move descriptions --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntPredicate;
import java.util.function.ToIntFunction;

/**
 * Pure text helpers behind {@link RomHandler#setMoveDescriptions(String, Map)} and friends (added 15/10/2026), plus
 * the public helpers callers use to find out which description languages a loaded game carries.
 * <p>
 * Nothing here throws on bad input: unknown characters fall back to their unaccented letter or are dropped, and text
 * that does not fit a box is reported as {@code null} so the handler can skip it.
 * <p>
 * Language codes are lowercase ISO 639-1 codes: {@code en, es, fr, de, it, ja, ko}, plus {@code zh-hans} and
 * {@code zh-hant} for the two Chinese text banks of the Gen 7 games.
 */
public final class MoveDescriptionText {

    private MoveDescriptionText() {
    }

    // ------------------------------------------------------------------
    // Public helpers for callers
    // ------------------------------------------------------------------

    /**
     * The move description languages of a loaded game, primary (the language the game is normally played in, or the
     * first bank) first. Empty when the game stores no move descriptions (Gen 1, Gen 2) or the handler is null.
     * Never throws.
     */
    public static List<String> languagesOf(RomHandler romHandler) {
        if (romHandler == null) {
            return Collections.emptyList();
        }
        try {
            List<String> languages = romHandler.getMoveDescriptionLanguages();
            return languages == null ? Collections.emptyList() : Collections.unmodifiableList(languages);
        } catch (RuntimeException e) {
            return Collections.emptyList();
        }
    }

    /** The primary move description language of a loaded game, or null if it has none. */
    public static String primaryLanguageOf(RomHandler romHandler) {
        List<String> languages = languagesOf(romHandler);
        return languages.isEmpty() ? null : languages.get(0);
    }

    /** Whether the loaded game carries move descriptions in the given language. */
    public static boolean hasLanguage(RomHandler romHandler, String language) {
        return language != null && languagesOf(romHandler).contains(normalizeLanguage(language));
    }

    /** English name of a language code, for logs and user interfaces ("es" gives "Spanish"). */
    public static String displayName(String language) {
        if (language == null) {
            return "Unknown";
        }
        return switch (normalizeLanguage(language)) {
            case "en" -> "English";
            case "es" -> "Spanish";
            case "fr" -> "French";
            case "de" -> "German";
            case "it" -> "Italian";
            case "ja" -> "Japanese";
            case "ko" -> "Korean";
            case "zh-hans" -> "Chinese (Simplified)";
            case "zh-hant" -> "Chinese (Traditional)";
            default -> language;
        };
    }

    /** Lowercases and trims a language code; null stays null. */
    public static String normalizeLanguage(String language) {
        return language == null ? null : language.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Language of a GBA or DS game from its 4 character game code (the last letter is the region/language letter, for
     * example {@code BPRS} is a Spanish Fire Red). Returns null when the letter is unknown.
     */
    public static String languageFromGameCode(String gameCode) {
        if (gameCode == null || gameCode.length() < 4) {
            return null;
        }
        return switch (Character.toUpperCase(gameCode.charAt(3))) {
            case 'E', 'P', 'T', 'U', 'O' -> "en";
            case 'S' -> "es";
            case 'F' -> "fr";
            case 'D' -> "de";
            case 'I' -> "it";
            case 'J' -> "ja";
            case 'K' -> "ko";
            default -> null;
        };
    }

    // ------------------------------------------------------------------
    // Text shaping
    // ------------------------------------------------------------------

    /**
     * Collapses a stored description into flat text: every line break code becomes a space (a hyphen at the end of a
     * line followed by a lowercase letter joins the two halves of the word), runs of white space become one space,
     * and the result is trimmed. Null gives an empty string.
     */
    public static String flatten(String raw, String... lineBreakCodes) {
        if (raw == null) {
            return "";
        }
        String text = raw;
        for (String code : lineBreakCodes) {
            if (code == null || code.isEmpty()) {
                continue;
            }
            StringBuilder sb = new StringBuilder();
            int from = 0;
            int at;
            while ((at = text.indexOf(code, from)) >= 0) {
                String before = text.substring(from, at);
                int after = at + code.length();
                boolean joinHyphen = before.endsWith("-") && before.length() >= 2
                        && Character.isLetter(before.charAt(before.length() - 2))
                        && after < text.length() && Character.isLowerCase(text.charAt(after));
                if (joinHyphen) {
                    sb.append(before, 0, before.length() - 1);
                } else {
                    sb.append(before).append(' ');
                }
                from = after;
            }
            sb.append(text.substring(from));
            text = sb.toString();
        }
        return collapseSpaces(text);
    }

    /**
     * Cleans text from a caller: line breaks and tabs become spaces, spaces are collapsed, characters every game
     * parses as control syntax (backslash, square and curly brackets) are replaced by harmless ones, and typographic
     * punctuation is replaced by plain ASCII (dashes become a hyphen). Null gives an empty string.
     */
    public static String sanitize(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '\n', '\r', '\t' -> sb.append(' ');
                case '\\' -> sb.append('/');
                case '[', '{' -> sb.append('(');
                case ']', '}' -> sb.append(')');
                case '\u2018', '\u2019', '\u201A', '\u2032' -> sb.append('\'');
                case '\u201C', '\u201D', '\u201E', '\u00AB', '\u00BB' -> sb.append('"');
                case '\u2010', '\u2011', '\u2012', '\u2013', '\u2014', '\u2015', '\u2212' -> sb.append('-');
                case '\u2026' -> sb.append("...");
                case '\u00A0' -> sb.append(' ');
                default -> {
                    if (!Character.isISOControl(c)) {
                        sb.append(c);
                    }
                }
            }
        }
        return collapseSpaces(sb.toString());
    }

    /**
     * Replaces every character the game cannot encode: first by its unaccented base letter (for example an accented
     * vowel becomes the plain vowel, n with tilde becomes n), then, if that is not encodable either, it is dropped
     * (inverted question and exclamation marks are simply removed). Characters that are encodable are kept as they
     * are. Never throws.
     */
    public static String toEncodable(String text, IntPredicate canEncode) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        text.codePoints().forEach(cp -> {
            if (canEncode.test(cp)) {
                sb.appendCodePoint(cp);
                return;
            }
            String base = stripDiacritics(new String(Character.toChars(cp)));
            boolean any = false;
            for (int i = 0; i < base.length(); i++) {
                char b = base.charAt(i);
                if (b != cp && canEncode.test(b)) {
                    sb.append(b);
                    any = true;
                }
            }
            if (!any) {
                String ascii = asciiFallback(cp);
                if (ascii != null && ascii.chars().allMatch(canEncode::test)) {
                    sb.append(ascii);
                }
            }
        });
        return collapseSpaces(sb.toString());
    }

    private static String stripDiacritics(String s) {
        String decomposed = Normalizer.normalize(s, Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < decomposed.length(); i++) {
            char c = decomposed.charAt(i);
            if (Character.getType(c) != Character.NON_SPACING_MARK) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String asciiFallback(int cp) {
        return switch (cp) {
            case '\u00DF' -> "ss";
            case '\u00C6' -> "AE";
            case '\u00E6' -> "ae";
            case '\u0152' -> "OE";
            case '\u0153' -> "oe";
            case '\u00BA', '\u00B0' -> "o";
            case '\u00AA' -> "a";
            default -> null;
        };
    }

    private static String collapseSpaces(String text) {
        return text.replaceAll("[ \\t\\u00A0]+", " ").trim();
    }

    /**
     * Word-wraps flat text into at most {@code maxLines} lines of at most {@code lineWidth} units each, measuring
     * text with {@code width} (pass {@code String::length} to count characters). Returns null if the text does not
     * fit, including when a single word is wider than a line. An empty text gives one empty line.
     */
    public static List<String> wrap(String flat, int lineWidth, int maxLines, ToIntFunction<String> width) {
        List<String> lines = new ArrayList<>();
        String text = collapseSpaces(flat == null ? "" : flat);
        if (text.isEmpty()) {
            lines.add("");
            return lines;
        }
        if (lineWidth <= 0 || maxLines <= 0) {
            return null;
        }
        // keep "Sp. Atk" and "Sp. Def" (any case) together on one line, as FVX does
        List<String> words = new ArrayList<>();
        for (String word : text.split(" ")) {
            int last = words.size() - 1;
            if (last >= 0 && words.get(last).equalsIgnoreCase("Sp.")) {
                words.set(last, words.get(last) + " " + word);
            } else {
                words.add(word);
            }
        }
        StringBuilder line = new StringBuilder();
        for (String word : words) {
            if (width.applyAsInt(word) > lineWidth) {
                return null;
            }
            if (line.length() == 0) {
                line.append(word);
            } else if (width.applyAsInt(line + " " + word) <= lineWidth) {
                line.append(' ').append(word);
            } else {
                lines.add(line.toString());
                line = new StringBuilder(word);
            }
        }
        lines.add(line.toString());
        return lines.size() <= maxLines ? lines : null;
    }

    /** {@link #wrap} joined with the game's line break code, or null if the text does not fit. */
    public static String wrapJoined(String flat, int lineWidth, int maxLines, String lineBreak,
                                    ToIntFunction<String> width) {
        List<String> lines = wrap(flat, lineWidth, maxLines, width);
        return lines == null ? null : String.join(lineBreak, lines);
    }
}
