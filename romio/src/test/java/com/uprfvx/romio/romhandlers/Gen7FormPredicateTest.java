package com.uprfvx.romio.romhandlers;

import com.uprfvx.romio.gamedata.Species;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Added for YAO (24/11/2026): the conservative transform-only form predicate and the separate content generation.
 * No ROM data is used; the shapes mirror what the expanded archive produces.
 */
public class Gen7FormPredicateTest {

    private static Species form(int number, String suffix) {
        Species sp = new Species(number);
        sp.setFormeSuffix(suffix);
        return sp;
    }

    @Test
    public void battleTransformFamiliesAreMatched() {
        for (String suffix : new String[]{"-Mega", "-Mega-X", "-Mega-Y", "-Primal", "-Ultra", "-Complete", "-10p",
                "-PowerConstruct", "-School", "-Blade", "-Zen", "-Pirouette", "-Tera", "-Terastal",
                "-ZeroToHero", "-GulpMissile"}) {
            assertTrue(Gen7RomHandler.isTransformOnlyForme(form(1026, suffix)),
                    suffix + " must be treated as a battle transform");
        }
    }

    @Test
    public void ordinaryFormsStayEligible() {
        for (String suffix : new String[]{"", "-Alolan", "-Totem", "-Attack", "-Origin", "-Therian", "-Dusk",
                "-Unbound", "-Sky", "-Totem-Alolan"}) {
            assertFalse(Gen7RomHandler.isTransformOnlyForme(form(1032, suffix)),
                    "'" + suffix + "' is not a battle transform and must stay eligible");
        }
    }

    @Test
    public void contentGenerationIsSeparateFromTheEngineGeneration() {
        Species sp = new Species(1025);
        sp.setGeneration(7);
        sp.setContentGeneration(9);
        assertEquals(7, sp.getGeneration(), "the engine generation must stay 7");
        assertEquals(9, sp.getContentGeneration());
        Species copy = new Species(sp.getNumber());
        java.util.Map<Species, Species> copies = new java.util.HashMap<>();
        copies.put(sp, copy);
        Species.transferAttributesToCopy(sp, copies);
        assertEquals(9, copy.getContentGeneration(), "a copy keeps the content generation");

        Species plain = new Species(25);
        assertEquals(-1, plain.getContentGeneration(), "an unset value is -1 like the engine generation");
        plain.setGeneration(7);
        assertEquals(7, plain.getContentGeneration(), "an unset content generation falls back to the engine one");
    }
}
