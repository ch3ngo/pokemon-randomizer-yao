package com.uprfvx.romio.romhandlers;

/**
 * Added 15/10/2026 (YAO): maps ROM identifiers to the language of the game text.
 */
public final class TextLanguage {

    private TextLanguage() {
    }

    /**
     * Language code from a four letter game code (Gen 3 to 5) whose last letter is the region/language:
     * E, O and P are English (US, or European English), S Spanish, F French, I Italian, D German,
     * J Japanese, K Korean. Returns null when it cannot be told.
     */
    public static String fromRomCode(String romCode, boolean english) {
        if (english) {
            return "en";
        }
        if (romCode == null || romCode.length() < 4) {
            return null;
        }
        return fromLetter(romCode.charAt(3));
    }

    public static String fromLetter(char letter) {
        switch (Character.toUpperCase(letter)) {
            case 'E':
            case 'O':
            case 'P':
            case 'U':
                return "en";
            case 'S':
                return "es";
            case 'F':
                return "fr";
            case 'I':
                return "it";
            case 'D':
                return "de";
            case 'J':
                return "ja";
            case 'K':
                return "ko";
            default:
                return null;
        }
    }
}
