package com.uprfvx.random.yao;

import com.uprfvx.random.GameRandomizer;
import com.uprfvx.random.Settings;
import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.romhandlers.RomHandler;
import com.uprfvx.romio.romio.RomOpener;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ResourceBundle;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Added for YAO (14/10/2026). ROM based check (runs with the {@code testROMs} task, skipped when the ROM is not in
 * {@code roms/}): with abilities randomized and "follow Mega Evolutions" off, Mega formes must get abilities of
 * their own, not keep the original game ones (reported on Omega Ruby / X).
 */
public class MegaAbilitiesRomRandomizerTest {

    private static RomHandler open(File f) {
        RomOpener opener = new RomOpener();
        opener.setExtraMemoryAvailable(Runtime.getRuntime().maxMemory() >= 3_800_000_000L);
        RomOpener.Results r = opener.openRomFile(f);
        assertTrue(r.wasOpeningSuccessful(), "could not open " + f);
        return r.getRomHandler();
    }

    private static String abilities(Species s) {
        return s.getAbility1() + "/" + s.getAbility2() + "/" + s.getAbility3();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Omega Ruby (E).3ds", "X (E).3ds"})
    public void megasGetTheirOwnRandomAbilities(String romName) throws Exception {
        String romsPath = System.getProperty("romsPath");
        Assumptions.assumeTrue(romsPath != null, "no romsPath");
        File romFile = new File(romsPath, romName);
        Assumptions.assumeTrue(romFile.isFile(), romName + " is not in roms/");

        RomHandler working = open(romFile);
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("abilitiesMod", "RANDOMIZE");
        Settings s = new com.uprfvx.random.web.SettingsSchema().build(values, -1, working.getROMName());
        assertFalse(s.isAbilitiesFollowMegaEvolutions());

        Map<Integer, String> vanilla = new LinkedHashMap<>();
        for (Species sp : working.getSpeciesSetInclFormes()) {
            if (sp.isMegaEvolution()) {
                vanilla.put(sp.getNumber(), abilities(sp));
            }
        }
        assertFalse(vanilla.isEmpty(), "no Mega Evolutions found in " + romName);

        File out = Files.createTempDirectory("mega-abilities-test").toFile();
        GameRandomizer randomizer = new GameRandomizer(s, null, working,
                ResourceBundle.getBundle("com/uprfvx/random/gui/Bundle"), true);
        GameRandomizer.Results results = randomizer.randomize(out.getAbsolutePath(),
                new PrintStream(new java.io.ByteArrayOutputStream()), 1234567L);
        assertTrue(results.wasSaveSuccessful(), () -> "randomization failed: " + results.getException());

        int changed = 0;
        for (Species sp : working.getSpeciesSetInclFormes()) {
            if (sp.isMegaEvolution() && !abilities(sp).equals(vanilla.get(sp.getNumber()))) {
                changed++;
            }
        }
        // a handful may land on the same ability by chance, but not all of them
        assertTrue(changed > vanilla.size() * 0.8, romName + ": only " + changed + " of " + vanilla.size()
                + " Mega formes got new abilities");
    }
}
