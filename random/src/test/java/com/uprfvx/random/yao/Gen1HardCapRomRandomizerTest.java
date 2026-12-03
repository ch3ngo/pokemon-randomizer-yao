package com.uprfvx.random.yao;

import com.uprfvx.random.*;
import com.uprfvx.random.web.SettingsSchema;
import com.uprfvx.romio.romhandlers.*;
import com.uprfvx.romio.romio.RomOpener;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Optional source-build/retail fixtures. Use -PromsPath to point at the user's ROMs or canonical build outputs. */
class Gen1HardCapRomRandomizerTest {
    @TempDir Path temp;
    @ParameterizedTest
    @ValueSource(strings = {"pokered.gbc", "pokeblue.gbc"})
    void capsStoneLearnsetsAndAnySpeciesTradesSurviveSaveWithFinalBossLevels(String name) throws Exception {
        String folder = System.getProperty("romsPath");
        Assumptions.assumeTrue(folder != null);
        File input = new File(folder,name); Assumptions.assumeTrue(input.isFile(),name);
        var opened = new RomOpener().openRomFile(input);
        assertTrue(opened.wasOpeningSuccessful());
        RomHandler rom = opened.getRomHandler();
        assertTrue(rom.checkHardLevelCaps().available(),rom.checkHardLevelCaps().reason());
        assertTrue(rom.checkAnySpeciesInGameTrades().available());
        var rewards = rom.getInGameTrades().stream().map(t -> t.getGivenSpecies().getNumber()).toList();
        var originalLearnsets = rom.getMovesLearnt();
        var stoneRoutes = StoneEvolutionLearnsets.routes(rom.getSpeciesSetInclFormes());
        var settings = new SettingsSchema().build(Map.of(),-1,rom.getROMName());
        settings.getYaoSettings().setHardLevelCaps(true);
        settings.getYaoSettings().setTradeAnyPokemon(true);
        settings.getYaoSettings().setCodePatchesAccepted(true);
        settings.getYaoSettings().setStoneEvolutionLearnsets(true);
        settings.getYaoSettings().setLevelModifierPercent(20);
        Path output = temp.resolve("caps.gb");
        var result = new GameRandomizer(settings,null,rom,ResourceBundle.getBundle("com/uprfvx/random/gui/Bundle"),false)
                .randomize(output.toString(),new PrintStream(new ByteArrayOutputStream()),23102026L);
        assertTrue(result.wasSaveSuccessful(),() -> String.valueOf(result.getException()));
        assertTrue(rom.isHardLevelCapsEnabled(),settings.getYaoSettings().getRunNotes().toString());
        Gen1CapReadback.verify(rom,output);
        Gen1CapReadback.verifyTrades(input.toPath(),output);
        assertTrue(rom.isAnySpeciesInGameTradeEnabled());
        assertEquals(17,rom.getTrainers().stream().filter(t -> "GYM1-LEADER".equals(t.getTag())).findFirst().orElseThrow().getHighestLevel());
        var saved = new RomOpener().openRomFile(output.toFile());
        assertTrue(saved.wasOpeningSuccessful());
        StoneLearnsetAssertions.verify(originalLearnsets,rom.getMovesLearnt(),stoneRoutes);
        assertEquals(rom.getMovesLearnt(),saved.getRomHandler().getMovesLearnt());
        assertEquals(rewards,saved.getRomHandler().getInGameTrades().stream().map(t -> t.getGivenSpecies().getNumber()).toList());
        assertFalse(saved.getRomHandler().checkAnySpeciesInGameTrades().available());
        assertTrue(rom.applyHardLevelCaps().applied());
    }
}
