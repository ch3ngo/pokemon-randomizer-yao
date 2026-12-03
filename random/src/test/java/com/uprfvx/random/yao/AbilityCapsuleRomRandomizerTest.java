package com.uprfvx.random.yao;

import com.uprfvx.romio.romhandlers.RomHandler;
import com.uprfvx.romio.romio.RomOpener;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ROM-backed verification of Phase 23 (spoiler-free Ability Capsule confirmation prompt)
 * on Gen 6 (X, Omega Ruby) and Gen 7 (Sun, Ultra Sun) in English and Spanish.
 */
public class AbilityCapsuleRomRandomizerTest {

    @ParameterizedTest
    @ValueSource(strings = {"X (E).3ds", "Omega Ruby (E).3ds", "Sun (E).3ds", "Ultra Sun (E).3ds"})
    public void updatesEnglishAndSpanishAbilityCapsulePrompts(String romName) {
        String romsPath = System.getProperty("romsPath");
        Assumptions.assumeTrue(romsPath != null, "no romsPath");
        File f = new File(romsPath, romName);
        Assumptions.assumeTrue(f.isFile(), romName + " is not in roms/");

        RomOpener opener = new RomOpener();
        opener.setExtraMemoryAvailable(Runtime.getRuntime().maxMemory() >= 3_800_000_000L);
        RomOpener.Results r = opener.openRomFile(f);
        assertTrue(r.wasOpeningSuccessful(), "could not open " + f);
        RomHandler rom = r.getRomHandler();

        assertTrue(rom.supportsSpoilerFreeAbilityCapsule(), romName + " should support Ability Capsule prompt");
        String note = rom.applySpoilerFreeAbilityCapsulePrompt();
        assertTrue(note.contains("English") && note.contains("Spanish"), romName + ": " + note);
        assertFalse(note.contains("Skipped"), romName + ": " + note);
    }
}
