package com.uprfvx.random.yao;

import com.uprfvx.random.GameRandomizer;
import com.uprfvx.random.Settings;
import com.uprfvx.random.web.SettingsSchema;
import com.uprfvx.romio.gamedata.InGameTrade;
import com.uprfvx.romio.gamedata.StaticEncounter;
import com.uprfvx.romio.romhandlers.RomHandler;
import com.uprfvx.romio.romio.RomOpener;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.Map;
import java.util.ResourceBundle;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ROM-backed verification of Phase 18 (excluding legendaries, mythicals and Ultra Beasts from
 * randomized static/gift Pokemon and in-game trades) across Gen 2 to 7 in English and Spanish.
 */
public class StaticAndTradeNoLegendariesRomRandomizerTest {

    private static RomHandler open(File f) {
        RomOpener opener = new RomOpener();
        opener.setExtraMemoryAvailable(Runtime.getRuntime().maxMemory() >= 3_800_000_000L);
        RomOpener.Results r = opener.openRomFile(f);
        assertTrue(r.wasOpeningSuccessful(), "could not open " + f);
        return r.getRomHandler();
    }

    private static File romFile(String name) {
        String romsPath = System.getProperty("romsPath");
        Assumptions.assumeTrue(romsPath != null, "no romsPath");
        File f = new File(romsPath, name);
        Assumptions.assumeTrue(f.isFile(), name + " is not in roms/");
        return f;
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Crystal (U).gbc",
            "Emerald (U).gba",
            "FireRed (S).gba",
            "SoulSilver (S).nds",
            "Black 2 (U).nds",
            "Black 2 (S).nds",
            "X (E).3ds",
            "Ultra Sun (E).3ds"
    })
    public void excludesLegendariesAndUltraBeastsInStaticsAndTrades(String romName) throws Exception {
        File romFile = romFile(romName);
        RomHandler working = open(romFile);
        boolean is3ds = working.generationOfPokemon() >= 6;

        Settings settings = new SettingsSchema().build(Map.of(
                "staticPokemonMod", Settings.StaticPokemonMod.COMPLETELY_RANDOM.name(),
                "inGameTradesMod", Settings.InGameTradesMod.RANDOMIZE_GIVEN_AND_REQUESTED.name()
        ), -1, working.getROMName());
        YaoSettings yao = settings.getYaoSettings();
        yao.setStaticNoLegendaries(true);
        yao.setStaticNoUltraBeasts(true);
        yao.setTradeNoLegendaries(true);
        yao.setTradeNoUltraBeasts(true);

        File dir = Files.createTempDirectory("yao-phase18").toFile();
        File out = is3ds ? dir : new File(dir, "out." + working.getDefaultExtension());
        GameRandomizer randomizer = new GameRandomizer(settings, null, working,
                ResourceBundle.getBundle("com/uprfvx/random/gui/Bundle"), is3ds);
        GameRandomizer.Results results = randomizer.randomize(out.getAbsolutePath(),
                new PrintStream(new java.io.ByteArrayOutputStream()), 181818L);
        assertTrue(results.wasSaveSuccessful(), () -> romName + " failed: " + results.getException());

        RomHandler verify = is3ds ? working : open(out);
        for (StaticEncounter se : verify.getStaticPokemon()) {
            assertFalse(se.getSpecies().isLegendary(),
                    romName + " static/gift picked legendary " + se.getSpecies().getFullName());
            assertFalse(se.getSpecies().isUltraBeast(),
                    romName + " static/gift picked Ultra Beast " + se.getSpecies().getFullName());
        }
        for (InGameTrade t : verify.getInGameTrades()) {
            assertFalse(t.getGivenSpecies().isLegendary(),
                    romName + " trade given picked legendary " + t.getGivenSpecies().getFullName());
            assertFalse(t.getGivenSpecies().isUltraBeast(),
                    romName + " trade given picked Ultra Beast " + t.getGivenSpecies().getFullName());
            if (t.getRequestedSpecies() != null) {
                assertFalse(t.getRequestedSpecies().isLegendary(),
                        romName + " trade requested picked legendary " + t.getRequestedSpecies().getFullName());
                assertFalse(t.getRequestedSpecies().isUltraBeast(),
                        romName + " trade requested picked Ultra Beast " + t.getRequestedSpecies().getFullName());
            }
        }
    }
}
