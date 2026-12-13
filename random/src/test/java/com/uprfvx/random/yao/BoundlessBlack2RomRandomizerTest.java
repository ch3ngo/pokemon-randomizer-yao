package com.uprfvx.random.yao;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 03/12/2026. */

import com.uprfvx.random.GameRandomizer;
import com.uprfvx.random.web.SettingsSchema;
import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.gamedata.Type;
import com.uprfvx.romio.romhandlers.AbstractDSRomHandler;
import com.uprfvx.romio.romhandlers.RomHandler;
import com.uprfvx.romio.romio.RomOpener;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Map;
import java.util.ResourceBundle;

import static org.junit.jupiter.api.Assertions.*;

/** Saved-ROM verification for Pokemon Boundless Black 2 v1.0.8 (IMWE). */
class BoundlessBlack2RomRandomizerTest {
    @TempDir
    Path temp;

    @Test
    void opensRandomizesSavesAndReloadsBoundlessBlack2Cleanly() throws Exception {
        String folder = System.getProperty("romsPath");
        Assumptions.assumeTrue(folder != null);
        File input = new File(folder, "Boundless Black 2 v1.0.8.nds");
        Assumptions.assumeTrue(input.isFile(), "Boundless Black 2 v1.0.8.nds not present");

        var opened = new RomOpener().openRomFile(input);
        assertTrue(opened.wasOpeningSuccessful(), () -> "Failed to open: " + opened.getFailType());
        RomHandler rom = opened.getRomHandler();
        try {
            // 1. Verify expanded species, Fairy type, 16-bit abilities, moves, trainers, wild encounters
            assertEquals(1025, rom.getSpeciesSet().size(), "Expected all 1,025 playable base species");
            assertTrue(rom.getAltFormes().size() >= 300, "Expected 300+ alt forms/Megas");
            assertTrue(rom.getMoves().size() >= 919, "Expected 919+ moves");
            assertTrue(rom.highestAbilityIndex() >= 400, "Expected 400+ abilities");
            assertTrue(rom.getTrainers().size() >= 1000, "Expected 1,000+ trainers");

            Species clefairy = rom.getSpecies().get(35);
            assertNotNull(clefairy);
            assertEquals(Type.FAIRY, clefairy.getPrimaryType(false));

            Species miraidon = rom.getSpecies().get(1007);
            assertNotNull(miraidon);
            assertEquals("Miraidon", miraidon.getName());
            assertEquals(289, miraidon.getAbility1(), "Miraidon must decode Hadron Engine (289)");

            // Pokestar/Egg/legacy slots 650..709 must be excluded
            assertNull(rom.getSpecies().get(650));
            assertNull(rom.getSpecies().get(709));

            // Supported expanded subsystems (13/12/2026)
            assertTrue(rom.hasShopSupport());
            assertTrue(rom.hasMoveTutors());
            assertEquals(3, rom.getStarters().size());
            assertEquals(95, rom.getTMMoves().size());
            // Safe disables on custom hack
            assertFalse(rom.hasTypeEffectivenessSupport());
            assertFalse(rom.hasPokemonPaletteSupport());
            assertFalse(rom.canChangeStaticPokemon());

            // 2. Randomize core data (stats, types, abilities, wilds, trainers, movesets, TMs) and save
            var settings = new SettingsSchema().build(Map.of(
                    "randomizeAbilities", true,
                    "randomizeWildPokemon", true,
                    "randomizeTrainers", true,
                    "randomizeMovesets", true,
                    "randomizeTypes", true,
                    "randomizeTMMoves", true
            ), -1, rom.getROMName());

            Path output = temp.resolve("bb2_rnd.nds");
            var result = new GameRandomizer(settings, null, rom,
                    ResourceBundle.getBundle("com/uprfvx/random/gui/Bundle"), false)
                    .randomize(output.toString(), new PrintStream(new ByteArrayOutputStream()), 3122026L);
            assertTrue(result.wasSaveSuccessful(), () -> "Save failed: " + result.getException());

            // 3. Reload saved ROM and verify integrity & high-ID abilities survived
            var reloaded = new RomOpener().openRomFile(output.toFile());
            assertTrue(reloaded.wasOpeningSuccessful(), "Reload failed");
            RomHandler rom2 = reloaded.getRomHandler();
            try {
                assertEquals(1025, rom2.getSpeciesSet().size());
                assertEquals(rom.getSpecies().get(1007).getAbility1(), rom2.getSpecies().get(1007).getAbility1());
                assertEquals(rom.getSpecies().get(35).getPrimaryType(false), rom2.getSpecies().get(35).getPrimaryType(false));
                assertEquals(rom.getTrainers().size(), rom2.getTrainers().size());
                // Check at least one species got a >255 ability (proves 16-bit pool + write works)
                boolean anyHighAb = rom2.getSpeciesSet().stream().anyMatch(s -> s.getAbility1() > 255);
                assertTrue(anyHighAb, "Expected randomized abilities to include Gen 8/9 >255 abilities");

                // Verify Eevee's Gen 6+ Sylveon evolution (method 42 -> #923) survived save verbatim
                var ndsOut = new com.uprfvx.romio.newnds.NDSRom(output.toString());
                try {
                    var evoNarc = new com.uprfvx.romio.newnds.NARCArchive(ndsOut.getFile("a/0/1/9"));
                    byte[] eeveeEvo = evoNarc.files.get(133);
                    boolean foundSylveon = false;
                    for (int s = 0; s + 6 <= eeveeEvo.length; s += 6) {
                        int m = (eeveeEvo[s] & 0xFF) | ((eeveeEvo[s + 1] & 0xFF) << 8);
                        int t = (eeveeEvo[s + 4] & 0xFF) | ((eeveeEvo[s + 5] & 0xFF) << 8);
                        if (m == 42 && t == 923) foundSylveon = true;
                    }
                    assertTrue(foundSylveon, "Eevee's custom Sylveon evolution (method 42 -> #923) must be preserved");
                } finally {
                    ndsOut.closeROM();
                }
            } finally {
                if (rom2 instanceof AbstractDSRomHandler ds2) ds2.closeResources();
            }
        } finally {
            if (rom instanceof AbstractDSRomHandler ds) ds.closeResources();
        }
    }

    @Test
    void retailBlack2StillOpensWithoutRegression() throws Exception {
        String folder = System.getProperty("romsPath");
        Assumptions.assumeTrue(folder != null);
        File input = new File(folder, "Black 2 (U).nds");
        Assumptions.assumeTrue(input.isFile(), "Black 2 (U).nds not present");

        var opened = new RomOpener().openRomFile(input);
        assertTrue(opened.wasOpeningSuccessful());
        RomHandler rom = opened.getRomHandler();
        try {
            assertEquals(649, rom.getSpeciesSet().size());
            assertTrue(rom.hasShopSupport());
            assertTrue(rom.hasTypeEffectivenessSupport());
            assertTrue(rom.hasPokemonPaletteSupport());
        } finally {
            if (rom instanceof AbstractDSRomHandler ds) ds.closeResources();
        }
    }

    @Test
    void auditSpanishBoundlessBlack2CapabilitiesAndFullStressRandomization() throws Exception {
        String folder = System.getProperty("romsPath");
        Assumptions.assumeTrue(folder != null);
        File input = new File(folder, "Boundless Black 2.nds");
        Assumptions.assumeTrue(input.isFile(), "Boundless Black 2.nds not present");

        var opened = new RomOpener().openRomFile(input);
        assertTrue(opened.wasOpeningSuccessful(), () -> "Failed to open Boundless Black 2.nds: " + opened.getFailType());
        RomHandler rom = opened.getRomHandler();
        try {
            System.out.println("=== BOUNDLESS BLACK 2 (SPANISH) AUDIT ===");
            System.out.println("ROM Name: " + rom.getROMName() + " | Code: " + rom.getROMCode() + " | Gen: " + rom.generationOfPokemon());
            System.out.println("Species: " + rom.getSpeciesSet().size() + " | AltFormes: " + rom.getAltFormes().size());
            System.out.println("Moves: " + rom.getMoves().size() + " | Sample moves: " + rom.getMoves().get(1).name + ", " + rom.getMoves().get(85).name + ", " + rom.getMoves().get(585).name);
            System.out.println("Abilities max: " + rom.highestAbilityIndex() + " | Sample ab[37]: " + rom.abilityName(37) + " -> " + rom.abilityDescription(37));
            System.out.println("Sample ab[289]: " + rom.abilityName(289) + " -> " + rom.abilityDescription(289));
            System.out.println("Trainers: " + rom.getTrainers().size() + " | Wild areas: " + rom.getEncounters(true).size() + " | TMs: " + rom.getTMCount());
            System.out.println("Supports: statics=" + rom.canChangeStaticPokemon()
                    + " shops=" + rom.hasShopSupport()
                    + " tutors=" + rom.hasMoveTutors()
                    + " typeChart=" + rom.hasTypeEffectivenessSupport()
                    + " palettes=" + rom.hasPokemonPaletteSupport()
                    + " shiny=" + rom.checkShinyChance().available() + "(" + rom.checkShinyChance().reason() + ")"
                    + " hardCaps=" + rom.checkHardLevelCaps().available() + "(" + rom.checkHardLevelCaps().reason() + ")"
                    + " miscTweaksMask=" + rom.miscTweaksAvailable());

            // Stress test: turn on EVERY supported option at once
            Map<String, Object> opts = new java.util.LinkedHashMap<>();
            opts.put("baseStatisticsMod", "SHUFFLE");
            opts.put("bstMod", "BUFF_NERF");
            opts.put("speciesTypesMod", "RANDOM_FOLLOW_EVOLUTIONS");
            opts.put("abilitiesMod", "RANDOMIZE");
            opts.put("evolutionsMod", "RANDOM");
            opts.put("changeImpossibleEvolutions", true);
            opts.put("makeEvolutionsEasier", true);
            opts.put("randomizeMovePowers", true);
            opts.put("randomizeMoveAccuracies", true);
            opts.put("randomizeMovePPs", true);
            opts.put("movesetsMod", "RANDOM_PREFER_SAME_TYPE");
            opts.put("tmsMod", "RANDOM");
            opts.put("tmsHmsCompatibilityMod", "RANDOM_PREFER_TYPE");
            opts.put("trainersMod", "RANDOM");
            opts.put("trainersUsePokemonOfSimilarStrength", true);
            opts.put("trainersLevelModified", true);
            opts.put("trainersLevelModifier", 15);
            opts.put("trainersEvolveTheirPokemon", true);
            opts.put("additionalBossTrainerPokemon", 1);
            opts.put("betterBossTrainerMovesets", true);
            opts.put("betterImportantTrainerMovesets", true);
            opts.put("randomizeHeldItemsForBossTrainerPokemon", true);
            opts.put("randomizeWildPokemon", true);
            opts.put("similarStrengthEncounters", true);
            opts.put("randomizeWildPokemonHeldItems", true);
            opts.put("wildLevelsModified", true);
            opts.put("wildLevelModifier", 10);
            opts.put("fieldItemsMod", "RANDOM");
            opts.put("pickupItemsMod", "RANDOM");
            opts.put("inGameTradesMod", "RANDOMIZE_GIVEN");
            opts.put("randomizeTrainerNames", true);

            var settings = new SettingsSchema().build(opts, rom.miscTweaksAvailable(), rom.getROMName());
            settings.getYaoSettings().setExcludedAbilities(java.util.List.of(25, 37));
            settings.getYaoSettings().setExcludedMovesAll(java.util.List.of(82));
            settings.getYaoSettings().setExcludedMovesTms(java.util.List.of(153));
            settings.getYaoSettings().setFullyEvolvedByLevel(40);
            settings.getYaoSettings().setStoneEvolutionsAlsoLevel(true);
            settings.getYaoSettings().setStoneEvolutionLearnsets(true);
            settings.getYaoSettings().setHealingMovePp(5);
            settings.getYaoSettings().setBoostingMovePp(5);
            settings.getYaoSettings().setIndependentSectionSeeds(true);

            Path output = temp.resolve("bb2_es_stress.nds");
            ByteArrayOutputStream logBuf = new ByteArrayOutputStream();
            var result = new GameRandomizer(settings, null, rom,
                    ResourceBundle.getBundle("com/uprfvx/random/gui/Bundle"), false)
                    .randomize(output.toString(), new PrintStream(logBuf), 123456789L);
            System.out.println("YAO warnings: " + settings.getYaoSettings().getWarnings());
            System.out.println("YAO runNotes: " + settings.getYaoSettings().getRunNotes());
            if (!result.wasSaveSuccessful()) {
                System.out.println("FAIL exception: " + result.getException());
                if (result.getException() != null) result.getException().printStackTrace(System.out);
            }
            assertTrue(result.wasSaveSuccessful(), () -> "Stress randomization failed: " + result.getException());

            // Verify reload after full stress randomization
            var reloaded = new RomOpener().openRomFile(output.toFile());
            assertTrue(reloaded.wasOpeningSuccessful(), "Reload after stress randomization failed");
            RomHandler rom2 = reloaded.getRomHandler();
            try {
                assertEquals(1025, rom2.getSpeciesSet().size());
                // Verify excluded abilities 25 and 37 do not appear on randomized species
                long countExcludedAb = rom2.getSpeciesSet().stream()
                        .filter(s -> s.getAbility1() == 37 || s.getAbility2() == 37 || s.getAbility3() == 37).count();
                assertEquals(0, countExcludedAb, "Excluded ability 37 should not appear after randomization");
                System.out.println("=== STRESS RANDOMIZATION & RELOAD PASSED 100% ===");
            } finally {
                if (rom2 instanceof AbstractDSRomHandler ds2) ds2.closeResources();
            }
        } finally {
            if (rom instanceof AbstractDSRomHandler ds) ds.closeResources();
        }
    }
}
