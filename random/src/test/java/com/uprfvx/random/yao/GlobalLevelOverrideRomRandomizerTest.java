package com.uprfvx.random.yao;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 24/10/2026. */

import com.uprfvx.random.GameRandomizer;
import com.uprfvx.random.web.SettingsSchema;
import com.uprfvx.romio.gamedata.*;
import com.uprfvx.romio.romhandlers.RomHandler;
import com.uprfvx.romio.romio.RomOpener;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.*;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Old presets with all individual modifiers enabled must still apply the global percentage once. */
class GlobalLevelOverrideRomRandomizerTest {
    @TempDir Path temp;

    @ParameterizedTest
    @ValueSource(strings = {"pokered.gbc", "pokeblue.gbc", "Crystal (U).gbc", "Emerald (U).gba",
            "FireRed (U).gba", "FireRed (S).gba", "Diamond (E).nds", "Diamond (S).nds",
            "Platinum (U).nds", "Platinum (S).nds", "SoulSilver (U).nds", "SoulSilver (S).nds",
            "Black (U).nds", "Black (S).nds", "Black 2 (U).nds", "Black 2 (S).nds",
            "Omega Ruby (E).3ds", "X (E).3ds", "Sun (E).3ds", "Ultra Sun (E).3ds"})
    void globalPercentageOverridesAllIndividualGroupsInSavedRom(String name) throws Exception {
        String folder = System.getProperty("romsPath");
        Assumptions.assumeTrue(folder != null);
        File source = new File(folder, name);
        Assumptions.assumeTrue(source.isFile(), name);
        RomHandler rom = open(source), saved = null;
        try {
            var trainers = rom.getTrainers();
            Map<Integer,List<Integer>> beforeTrainers = new LinkedHashMap<>();
            Set<Integer> firstRivals = new HashSet<>(), fixedTournamentTeams = new HashSet<>();
            for (var t : trainers) {
                beforeTrainers.put(t.getIndex(), t.getPokemon().stream().map(TrainerPokemon::getLevel).toList());
                if (t.isFirstRivalOrFriend()) firstRivals.add(t.getIndex());
                if (rom.generationOfPokemon() == 5 && t.isRequiresUniqueHeldItems()) fixedTournamentTeams.add(t.getIndex());
            }
            List<Integer> wild = wildLevels(rom);
            var wildSpecies = wildSpecies(rom);
            List<Integer> statics = staticLevels(rom);
            List<Integer> totems = totemLevels(rom);
            var settings = new SettingsSchema().build(Map.of(
                    "trainersLevelModified", true, "trainersLevelModifier", 50,
                    "wildLevelsModified", true, "wildLevelModifier", -50,
                    "staticLevelModified", true, "staticLevelModifier", 50,
                    "totemLevelsModified", true, "totemLevelModifier", -50), -1, rom.getROMName());
            settings.getYaoSettings().setLevelModifierPercent(30);
            boolean ctr = rom.generationOfPokemon() >= 6;
            File output = temp.resolve(ctr ? "output" : "output." + rom.getDefaultExtension()).toFile();
            var result = new GameRandomizer(settings, null, rom,
                    ResourceBundle.getBundle("com/uprfvx/random/gui/Bundle"), ctr).randomize(output.getAbsolutePath(),
                    new PrintStream(new ByteArrayOutputStream()), 24102026L);
            assertTrue(result.wasSaveSuccessful(), () -> String.valueOf(result.getException()));
            saved = ctr ? rom : open(output);
            for (var t : saved.getTrainers()) {
                var before = beforeTrainers.get(t.getIndex());
                var expected = firstRivals.contains(t.getIndex()) || fixedTournamentTeams.contains(t.getIndex())
                        ? before : raised(before);
                assertEquals(expected, t.getPokemon().stream().map(TrainerPokemon::getLevel).toList(),
                        name + " trainer " + t.getIndex() + " " + t.getTag());
            }
            if (name.startsWith("Black 2")) {
                assertEquals(17, fixedTournamentTeams.size());
                assertTrue(settings.getYaoSettings().getRunNotes().stream().anyMatch(n -> n.contains("fixed-level tournament")));
            }
            assertEquals(raised(wild), wildLevels(saved), name + " wild");
            assertEquals(wildSpecies, wildSpecies(saved), name + " time/season species must remain unchanged");
            assertEquals(raised(statics), staticLevels(saved), name + " statics/gifts");
            assertEquals(raised(totems), totemLevels(saved), name + " Totems/allies");
            if (ctr) com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyTrainerTeams(rom, output.toPath());
        } finally {
            if (saved != null && saved != rom) close(saved);
            close(rom);
        }
    }

    private static List<Integer> raised(List<Integer> levels) {
        // Independent expected result: once, not (1.5 * 1.3) or (0.5 * 1.3).
        return levels.stream().map(level -> Math.min(100, Math.max(1, (int) Math.round(level * 1.3)))).toList();
    }
    private static List<Integer> wildLevels(RomHandler rom) {
        List<Integer> result = new ArrayList<>();
        for (var area : rom.getEncounters(true)) for (var enc : area) result.add(enc.getLevel());
        return result;
    }
    private static List<Integer> wildSpecies(RomHandler rom) {
        List<Integer> result = new ArrayList<>();
        for (var area : rom.getEncounters(true)) for (var enc : area) result.add(enc.getSpecies().getNumber());
        return result;
    }
    private static List<Integer> staticLevels(RomHandler rom) {
        List<Integer> result = new ArrayList<>();
        if (rom.canChangeStaticPokemon()) for (var enc : rom.getStaticPokemon()) {
            if (!enc.isEgg()) result.add(enc.getLevel());
            for (var linked : enc.getLinkedEncounters()) if (!linked.isEgg()) result.add(linked.getLevel());
        }
        return result;
    }
    private static List<Integer> totemLevels(RomHandler rom) {
        List<Integer> result = new ArrayList<>();
        if (rom.hasTotemPokemon()) for (var enc : rom.getTotemPokemon()) {
            result.add(enc.getLevel());
            for (var ally : enc.getAllies().values()) result.add(ally.getLevel());
        }
        return result;
    }
    private static RomHandler open(File source) {
        var opener = new RomOpener(); opener.setExtraMemoryAvailable(true);
        var opened = opener.openRomFile(source);
        assertTrue(opened.wasOpeningSuccessful(), source.toString());
        return opened.getRomHandler();
    }
    private static void close(RomHandler rom) throws Exception {
        if (rom.getResourceLifetime() == RomHandler.ResourceLifetime.SAME_AS_ROMHANDLER) rom.closeResources();
    }
}
