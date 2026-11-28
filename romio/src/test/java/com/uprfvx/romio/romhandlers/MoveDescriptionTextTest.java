package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  MoveDescriptionTextTest.java - pure text logic of move descriptions   --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.*;

public class MoveDescriptionTextTest {

    @Test
    public void flattenCollapsesLineBreaksAndSpaces() {
        assertEquals("The foe is cut with a scythe or a claw.",
                MoveDescriptionText.flatten("The foe is cut with a\\nscythe or a claw.\\n\\n", "\\n"));
        assertEquals("Corta con garras, guadañas, etc. También sirve para cortar árboles finos.",
                MoveDescriptionText.flatten("Corta con garras, guadañas, etc. También sirve para \\ncortar árboles finos.",
                        "\\n"));
        assertEquals("Gen 5 break here", MoveDescriptionText.flatten("Gen 5\\xFFFEbreak here", "\\xFFFE"));
        assertEquals("", MoveDescriptionText.flatten(null, "\\n"));
    }

    @Test
    public void flattenJoinsHyphenatedWordsOnlyBeforeLowercase() {
        assertEquals("syllable", MoveDescriptionText.flatten("sylla-\\nble", "\\n"));
        assertEquals("rock crushing", MoveDescriptionText.flatten("rock\\ncrushing", "\\n"));
        assertEquals("Sp. Atk- Down", MoveDescriptionText.flatten("Sp. Atk-\\nDown", "\\n"));
    }

    @Test
    public void wrapRespectsWidthAndLines() {
        List<String> lines = MoveDescriptionText.wrap("aaa bbb ccc ddd", 7, 2, String::length);
        assertEquals(List.of("aaa bbb", "ccc ddd"), lines);
        assertNull(MoveDescriptionText.wrap("aaa bbb ccc ddd e", 7, 2, String::length));
        assertNull(MoveDescriptionText.wrap("aaaaaaaa", 7, 3, String::length), "word wider than a line");
        assertEquals(List.of(""), MoveDescriptionText.wrap("", 7, 1, String::length));
        assertEquals("aaa bbb\\nccc", MoveDescriptionText.wrapJoined("aaa  bbb ccc", 7, 2, "\\n", String::length));
    }

    @Test
    public void wrapKeepsSpAtkTogether() {
        List<String> lines = MoveDescriptionText.wrap("Raises the Sp. Atk stat", 12, 3, String::length);
        assertNotNull(lines);
        assertTrue(lines.stream().anyMatch(l -> l.contains("Sp. Atk")), lines.toString());
    }

    @Test
    public void sanitizeRemovesControlSyntaxAndTypography() {
        assertEquals("a (b) /c d - e 'f' \"g\"...",
                MoveDescriptionText.sanitize("a [b] \\c\nd \u2014 e \u2018f\u2019 \u201Cg\u201D\u2026"));
        assertEquals("", MoveDescriptionText.sanitize(null));
    }

    @Test
    public void encodingFallsBackToPlainLetters() {
        IntPredicate asciiOnly = cp -> cp >= 0x20 && cp < 0x7F;
        assertEquals("Prueba: dano? Si! Nandu, accion.",
                MoveDescriptionText.toEncodable("Prueba: ¿daño? ¡Sí! Ñandú, acción.", asciiOnly));
        IntPredicate spanish = cp -> asciiOnly.test(cp) || "áéíóúñÑ¿¡".indexOf(cp) >= 0;
        assertEquals("¿daño? ¡Sí! Ñandú", MoveDescriptionText.toEncodable("¿daño? ¡Sí! Ñandú", spanish));
        assertEquals("Strasse", MoveDescriptionText.toEncodable("Straße", asciiOnly));
        assertEquals("ab", MoveDescriptionText.toEncodable("a\u4E00b", asciiOnly));
    }

    @Test
    public void languageHelpers() {
        assertEquals("es", MoveDescriptionText.languageFromGameCode("BPRS"));
        assertEquals("en", MoveDescriptionText.languageFromGameCode("IRBO"));
        assertEquals("en", MoveDescriptionText.languageFromGameCode("ADAE"));
        assertEquals("de", MoveDescriptionText.languageFromGameCode("BPED"));
        assertNull(MoveDescriptionText.languageFromGameCode("AB"));
        assertEquals("Spanish", MoveDescriptionText.displayName("ES"));
        assertTrue(MoveDescriptionText.languagesOf(null).isEmpty());
        assertNull(MoveDescriptionText.primaryLanguageOf(null));
    }

    @Test
    public void percentileIgnoresOutliers() {
        List<Integer> values = new java.util.ArrayList<>();
        for (int i = 0; i < 99; i++) {
            values.add(20);
        }
        values.add(60);
        assertEquals(20, MoveDescriptionBanks.percentile(values, 0.98));
        assertEquals(0, MoveDescriptionBanks.percentile(List.of(), 0.98));
    }
}
