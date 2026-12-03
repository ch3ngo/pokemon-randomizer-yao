package com.uprfvx.random.yao;

import com.uprfvx.random.GameRandomizer;
import com.uprfvx.random.Settings;
import com.uprfvx.random.web.SettingsSchema;
import com.uprfvx.romio.constants.MoveIDs;
import com.uprfvx.romio.gamedata.*;
import com.uprfvx.romio.romhandlers.RomHandler;
import com.uprfvx.romio.romio.RomOpener;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import static org.junit.jupiter.api.Assertions.*;

/** Regression coverage for the 19/10/2026 feedback. Run with :random:testROMs. */
class YaoFeedbackRomRandomizerTest {
    @TempDir Path temp;

    // Added 24/10/2026: distinguish the League Champion from Steven's level-35 story appearance.
    @ParameterizedTest
    @ValueSource(ints = {0, 30})
    void omegaRubyChampionAndDrakeUseFinalScaledLevelsInRomAndGuide(int trainerPercent) throws Exception {
        RomHandler rom = open(input("Omega Ruby (E).3ds"));
        try {
            Settings settings = new SettingsSchema().build(Map.of("trainersLevelModified", trainerPercent != 0,
                    "trainersLevelModifier", trainerPercent,
                    "trainersMod", trainerPercent == 0 ? "UNCHANGED" : "RANDOM"), -1, rom.getROMName());
            settings.getYaoSettings().setLevelModifierPercent(30);
            File output = randomize(rom, settings);
            int drake = 72;
            int champion = 77;
            int storySteven = 46;
            assertEquals(drake, rom.getTrainers().stream().filter(t -> t.getIndex() == 556).findFirst().orElseThrow().getHighestLevel());
            assertEquals(champion, rom.getTrainers().stream().filter(t -> t.getIndex() == 557).findFirst().orElseThrow().getHighestLevel());
            assertEquals(storySteven, rom.getTrainers().stream().filter(t -> t.getIndex() == 680).findFirst().orElseThrow().getHighestLevel());
            var guide = com.uprfvx.random.yao.guide.GuideDataCollector.collect(rom);
            var trainers = (List<?>) guide.get("trainers");
            for (var expected : Map.of(556, drake, 557, champion, 680, storySteven).entrySet()) {
                Map<?, ?> row = trainers.stream().map(x -> (Map<?, ?>) x)
                        .filter(x -> expected.getKey().equals(x.get("id"))).findFirst().orElseThrow();
                assertEquals(expected.getValue(), row.get("lv"));
            }
            var checkpoints = (List<?>) guide.get("checkpoints");
            Map<?, ?> firstChampion = checkpoints.stream().map(x -> (Map<?, ?>) x)
                    .filter(x -> "champion".equals(x.get("key"))).findFirst().orElseThrow();
            assertEquals(List.of(557), firstChampion.get("trainers"));
            assertEquals(champion, firstChampion.get("level"));
            com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyTrainerTeams(rom, output.toPath());
            System.out.println("ORAS scaling: trainer=" + trainerPercent + "%, global=30%, Drake=" + drake
                    + ", League Steven=" + champion + ", story Steven=" + storySteven);
        } finally { close(rom); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Omega Ruby (E).3ds", "X (E).3ds", "Sun (E).3ds", "Ultra Sun (E).3ds"})
    void normalMegaPointUsesScaledLevelsAndRemainsIndependentOfEarlyPlayerAccess(String name) throws Exception {
        RomHandler working = open(input(name));
        try {
            // Sun's ordinary save normalizes the Battle CRO type chart. Compare the Mega
            // patch against that serialization baseline, as in the focused early-access test.
            if (working.generationOfPokemon() == 7 && working.getROMType() == com.uprfvx.romio.constants.N3DSConstants.Type_SM)
                randomize(working,new SettingsSchema().build(Map.of(),-1,working.getROMName()));
            var original = working.getTrainers().stream().collect(java.util.stream.Collectors.toMap(
                    t -> t.getIndex(),t -> t.getPokemon().stream().anyMatch(p -> p.hasMegaStone() || p.canMegaEvolve())));
            byte[] expectedBattle = com.uprfvx.romio.romhandlers.CtrFeedbackReadback.earlyMegaExpected(working);
            var settings = new SettingsSchema().build(Map.of("trainersLevelModified",true,"trainersLevelModifier",20),-1,working.getROMName());
            var yao = settings.getYaoSettings();
            yao.setLevelModifierPercent(20);yao.setMegaNormalPoint(true);
            yao.setMegaFinaleTiers(false,false,false,false,true,100);yao.setMegaFinaleReplace(true);
            yao.setEarlyPlayerMega(true);yao.setCodePatchesAccepted(true);
            int threshold = NormalMegaPoint.level(working.generationOfPokemon(),working.getROMType(),settings);
            var output = randomize(working,settings);
            int added = 0, skipped = 0;
            for (var trainer : working.getTrainers()) {
                if (original.get(trainer.getIndex())) continue;
                boolean hasMega = trainer.getPokemon().stream().anyMatch(p -> p.hasMegaStone() || p.canMegaEvolve());
                if (trainer.getHighestLevel() < threshold) { assertFalse(hasMega);skipped++; }
                else if (!trainer.getPokemon().isEmpty()) { assertTrue(hasMega,"Qualified trainer " + trainer.getIndex());added++; }
            }
            assertTrue(added>0);assertTrue(skipped>0);
            assertTrue(yao.getRunNotes().stream().anyMatch(n -> n.contains("normal point (Lv " + threshold + ")")));
            com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyTrainerTeams(working,output.toPath());
            com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyEarlyMega(working,output.toPath(),expectedBattle);
        } finally { close(working); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Sun (E).3ds", "Ultra Sun (E).3ds"})
    void gen7AnyOfferedPokemonPreservesTradeRewardsAndEggChecks(String name) throws Exception {
        RomHandler working = open(input(name));
        try {
            assertTrue(working.checkAnySpeciesInGameTrades().available(), working.checkAnySpeciesInGameTrades().reason());
            byte[][] before = com.uprfvx.romio.romhandlers.CtrFeedbackReadback.gen7TradeOriginals(working);
            var rewards = working.getInGameTrades().stream().map(t -> t.getGivenSpecies().getNumber()).toList();
            Settings settings = new SettingsSchema().build(Map.of(), -1, working.getROMName());
            settings.getYaoSettings().setTradeAnyPokemon(true);
            File output = randomize(working, settings);
            assertTrue(working.isAnySpeciesInGameTradeEnabled());
            assertTrue(working.getInGameTrades().stream().allMatch(t -> t.getRequestedSpecies() == null));
            assertEquals(rewards, working.getInGameTrades().stream().map(t -> t.getGivenSpecies().getNumber()).toList());
            com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyGen7AnySpeciesTrades(working, output.toPath(), before);
            assertTrue(working.applyAnySpeciesInGameTrades().applied());
        } finally { close(working); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Omega Ruby (E).3ds", "X (E).3ds", "Sun (E).3ds", "Ultra Sun (E).3ds"})
    void earlyPlayerMegaChangesOnlyTheVerifiedBattleQueries(String name) throws Exception {
        RomHandler working = open(input(name));
        try {
            assertTrue(working.checkEarlyPlayerMega().available(), working.checkEarlyPlayerMega().reason());
            Settings settings = new SettingsSchema().build(Map.of(), -1, working.getROMName());
            // Establish the normal serializer's output first (Sun normalizes its type chart during save).
            randomize(working, settings);
            byte[] expected = com.uprfvx.romio.romhandlers.CtrFeedbackReadback.earlyMegaExpected(working);
            settings.getYaoSettings().setEarlyPlayerMega(true);
            settings.getYaoSettings().setCodePatchesAccepted(true);
            File output = randomize(working, settings);
            assertTrue(working.checkEarlyPlayerMega().available());
            com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyEarlyMega(working, output.toPath(), expected);
            assertTrue(working.applyEarlyPlayerMega().applied(), "Applying twice is harmless");
        } finally { close(working); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Crystal (U).gbc", "Emerald (U).gba", "FireRed (U).gba", "FireRed (S).gba",
            "Diamond (E).nds", "Diamond (S).nds", "Platinum (U).nds", "Platinum (S).nds",
            "SoulSilver (U).nds", "SoulSilver (S).nds", "Black (U).nds", "Black (S).nds",
            "Black 2 (U).nds", "Black 2 (S).nds", "Omega Ruby (E).3ds", "X (E).3ds",
            "Sun (E).3ds", "Ultra Sun (E).3ds"})
    void stoneEvolutionLearnsetsSurviveSave(String name) throws Exception {
        RomHandler working = open(input(name));
        RomHandler check = null;
        try {
            var original = working.getMovesLearnt();
            var routes = StoneEvolutionLearnsets.routes(working.getSpeciesSetInclFormes());
            var shopsBefore=working.getShops();
            Settings settings = new SettingsSchema().build(Map.of("shopItemsMod","RANDOM"), -1, working.getROMName());
            settings.getYaoSettings().setShopItemCount(5);
            settings.getYaoSettings().setTmScope(YaoSettings.TmScope.NONE);
            settings.getYaoSettings().setStoneEvolutionLearnsets(true);
            File output = randomize(working, settings);
            check = working.generationOfPokemon() >= 6 ? working : open(output);
            var expected = working.getMovesLearnt();
            StoneLearnsetAssertions.verify(original,expected,routes);
            assertTrue(expected.entrySet().stream().anyMatch(e -> !e.getValue().equals(original.get(e.getKey()))));
            assertEquals(expected, check.getMovesLearnt());
            var shopsAfter=check.getShops();
            for(int i=0;i<shopsBefore.size();i++) {
                if(shopsBefore.get(i).isSpecialShop())assertEquals(Math.min(5,working.getRandomShopSizeLimit()),shopsAfter.get(i).getItems().size(),"Secondary shop "+i);
                else assertEquals(shopsBefore.get(i).getItems(),shopsAfter.get(i).getItems(),"Regular/TM shop "+i);
            }
            if (working.generationOfPokemon() >= 6) {
                com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyShops(working,output.toPath());
                com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyLearnsets(working, output.toPath(), expected);
            }
        } finally {
            if (check != null && check != working) close(check);
            close(working);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Sun (E).3ds", "Ultra Sun (E).3ds"})
    void gen7TrainerLocationsFollowEntitiesAndGlobalStoryCalls(String name) throws Exception {
        RomHandler rom = open(input(name));
        try {
            var locations = rom.getTrainerLocations();
            assertTrue(locations.size() >= 200, "Direct trainer entities should cover ordinary routes");
            assertTrue(locations.keySet().stream().allMatch(id -> id > 0 && id <= rom.getTrainers().size()));
            assertEquals("Iki Town", locations.get(23).getFirst().name(), "Hala's story battle is linked through GlobalCall");
            assertEquals("Pueblo Lilii", locations.get(23).getFirst().spanishName());
            assertTrue(locations.get(1).getFirst().name().contains("Route 1"));
        } finally { close(rom); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Omega Ruby (E).3ds", "X (E).3ds", "Sun (E).3ds", "Ultra Sun (E).3ds"})
    void newOptionsSurviveTogetherWithRandomizedLearnsetsAndEasierEvolutions(String name) throws Exception {
        RomHandler working = open(input(name));
        try {
            var routes = StoneEvolutionLearnsets.routes(working.getSpeciesSetInclFormes());
            int shopLimit=working.getRandomShopSizeLimit();assertTrue(shopLimit>0);
            Settings baseline = new SettingsSchema().build(Map.of(), -1, working.getROMName());
            randomize(working, baseline);
            byte[] expectedMega = com.uprfvx.romio.romhandlers.CtrFeedbackReadback.earlyMegaExpected(working);
            byte[][] originalTrade = working.generationOfPokemon() == 7
                    ? com.uprfvx.romio.romhandlers.CtrFeedbackReadback.gen7TradeOriginals(working) : null;
            var rewards = working.getInGameTrades().stream().map(t -> t.getGivenSpecies().getNumber()).toList();
            Settings settings = new SettingsSchema().build(Map.of("shopItemsMod","RANDOM","movesetsMod", "COMPLETELY_RANDOM",
                    "makeEvolutionsEasier", true, "betterBossTrainerMovesets", true,
                    "betterImportantTrainerMovesets", true, "betterRegularTrainerMovesets", true), -1, working.getROMName());
            settings.getYaoSettings().setEarlyPlayerMega(true);
            settings.getYaoSettings().setCodePatchesAccepted(true);
            settings.getYaoSettings().setShopItemCount(30);
            settings.getYaoSettings().setTmScope(YaoSettings.TmScope.NONE);
            settings.getYaoSettings().setStoneEvolutionLearnsets(true);
            settings.getYaoSettings().setTradeAnyPokemon(true);
            File output = randomize(working, settings);
            for(var route:routes) {
                var parent=working.getMovesLearnt().get(route.from());var child=working.getMovesLearnt().get(route.to());
                if(parent!=null&&child!=null) for(var move:parent) if(move.level>1)
                    assertTrue(child.stream().anyMatch(m->m.level==move.level),"Missing stone learning level: "+route);
            }
            assertEquals(shopLimit,settings.getYaoSettings().getShopItemCount());
            for(var shop:working.getShops())if(shop.isSpecialShop())assertEquals(shopLimit,shop.getItems().size());
            com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyShops(working,output.toPath());
            com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyLearnsets(working, output.toPath(), working.getMovesLearnt());
            com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyEarlyMega(working, output.toPath(), expectedMega);
            if (originalTrade != null) com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyGen7AnySpeciesTrades(
                    working, output.toPath(), originalTrade);
            else com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyGen6AnySpeciesTrades(working, output.toPath(), rewards);
        } finally { close(working); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Emerald (U).gba", "FireRed (U).gba", "FireRed (S).gba"})
    void strictCapsRespectConsentUseFinalBossLevelsAndSurviveSave(String name) throws Exception {
        RomHandler rom = open(input(name));
        int firstBoss = name.startsWith("Emerald") ? 265 : 414;
        int expectedBossLevel = name.startsWith("Emerald") ? 18 : 17;
        try {
            assertTrue(rom.checkHardLevelCaps().available(), rom.checkHardLevelCaps().reason());
            Settings settings = new SettingsSchema().build(Map.of(), -1, rom.getROMName());
            settings.getYaoSettings().setHardLevelCaps(true);
            File declined = randomize(rom, settings);
            assertFalse(rom.isHardLevelCapsEnabled());
            com.uprfvx.romio.romhandlers.Gen3CapReadback.verifyUnpatched(declined.toPath());
            settings.getYaoSettings().setCodePatchesAccepted(true);
            settings.getYaoSettings().setLevelModifierPercent(20);
            File output = randomize(rom, settings);
            assertTrue(rom.isHardLevelCapsEnabled());
            assertEquals(expectedBossLevel, rom.getTrainers().stream().filter(t -> t.getIndex() == firstBoss).findFirst().orElseThrow().getHighestLevel());
            com.uprfvx.romio.romhandlers.Gen3CapReadback.verify(rom, output.toPath());
            assertTrue(rom.applyHardLevelCaps().applied());
        } finally { close(rom); }
    }

    private RomHandler open(File path) {
        var opener = new RomOpener();
        opener.setExtraMemoryAvailable(true);
        var result = opener.openRomFile(path);
        assertTrue(result.wasOpeningSuccessful(), "Opening failed: " + path.getName());
        return result.getRomHandler();
    }

    private void close(RomHandler rom) throws Exception {
        if (rom.getResourceLifetime() == RomHandler.ResourceLifetime.SAME_AS_ROMHANDLER) rom.closeResources();
    }

    private File input(String name) {
        String folder = System.getProperty("romsPath");
        Assumptions.assumeTrue(folder != null);
        File path = new File(folder, name);
        Assumptions.assumeTrue(path.isFile(), name + " unavailable");
        return path;
    }

    private File randomize(RomHandler rom, Settings settings) {
        boolean folder = rom.generationOfPokemon() >= 6;
        File output = folder ? temp.resolve("patch").toFile() : temp.resolve("out." + rom.getDefaultExtension()).toFile();
        var result = new GameRandomizer(settings, null, rom,
                ResourceBundle.getBundle("com/uprfvx/random/gui/Bundle"), folder).randomize(output.getAbsolutePath(),
                new PrintStream(new ByteArrayOutputStream()), 19102026L);
        assertTrue(result.wasSaveSuccessful(), () -> "Randomization failed: " + result.getException());
        return output;
    }

    @ParameterizedTest
    @ValueSource(strings = {"Crystal (U).gbc", "Emerald (U).gba", "FireRed (U).gba", "FireRed (S).gba",
            "Diamond (E).nds", "Diamond (S).nds", "Platinum (U).nds", "Platinum (S).nds",
            "SoulSilver (U).nds", "SoulSilver (S).nds", "Black (U).nds", "Black (S).nds",
            "Black 2 (U).nds", "Black 2 (S).nds", "Omega Ruby (E).3ds", "X (E).3ds",
            "Sun (E).3ds", "Ultra Sun (E).3ds"})
    void recoveryPpMegaSlotsAndUnchangedSpanishBanks(String name) throws Exception {
        RomHandler working = open(input(name));
        RomHandler check = null;
        try {
            List<String> spanishNames = working.getSecondaryTrainerNames("es");
            List<String> spanishClasses = working.getSecondaryTrainerClassNames("es");
            Settings settings = new SettingsSchema().build(Map.of("abilitiesMod", "RANDOMIZE",
                    "ensureTwoAbilities", true), -1, working.getROMName());
            settings.getYaoSettings().setHealingMovePp(5);
            settings.getYaoSettings().setBoostingMovePp(3);
            var output = randomize(working, settings);
            // For DS/GBA/GB, reopen the saved file. For 3DS, also inspect physical patch files below.
            check = working.generationOfPokemon() >= 6 ? working : open(output);
            assertEquals(5, check.getMoves().get(MoveIDs.recover).pp);
            assertEquals(3, check.getMoves().get(MoveIDs.swordsDance).pp);
            for (Species mega : check.getMegaEvolutions()) {
                assertEquals(mega.getAbility1(), mega.getAbility2(), mega.getFullName());
                assertEquals(mega.getAbility1(), mega.getAbility3(), mega.getFullName());
            }
            assertEquals(spanishNames, check.getSecondaryTrainerNames("es"));
            assertEquals(spanishClasses, check.getSecondaryTrainerClassNames("es"));
            if (working.generationOfPokemon() >= 6) {
                com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyMovePpAndMegaSlots(working, output.toPath());
            }
        } finally {
            if (check != null && check != working) close(check);
            close(working);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Crystal (U).gbc", "Emerald (U).gba", "FireRed (U).gba", "FireRed (S).gba",
            "Diamond (E).nds", "Diamond (S).nds", "Platinum (U).nds", "Platinum (S).nds",
            "SoulSilver (U).nds", "SoulSilver (S).nds", "Black (U).nds", "Black (S).nds",
            "Black 2 (U).nds", "Black 2 (S).nds", "Omega Ruby (E).3ds", "X (E).3ds",
            "Sun (E).3ds", "Ultra Sun (E).3ds"})
    void easierEvolutionRequirementsSurviveWrite(String name) throws Exception {
        RomHandler working = open(input(name));
        RomHandler check = null;
        try {
            Settings settings = new SettingsSchema().build(Map.of("makeEvolutionsEasier", true), -1, working.getROMName());
            settings.getYaoSettings().setFullyEvolvedByLevel(40);
            File output = randomize(working, settings);
            check = working.generationOfPokemon() >= 6 ? working : open(output);
            for (Species species : check.getSpeciesSetInclFormes()) {
                for (Evolution e : species.getEvolutionsFrom()) {
                    EvolutionType type = e.getType();
                    assertFalse(type.usesLocation() || type.usesTime() || type.isGameSpecific()
                                    || type == EvolutionType.LEVEL_RAIN || type == EvolutionType.LEVEL_WITH_DARK
                                    || type == EvolutionType.LEVEL_UPSIDE_DOWN || type == EvolutionType.WITH_MOVE
                                    || type == EvolutionType.WITH_OTHER || type == EvolutionType.FAIRY_AFFECTION
                                    || type == EvolutionType.HIGH_BEAUTY || type == EvolutionType.LEVEL_ULTRA
                                    || type == EvolutionType.STONE_ULTRA,
                            species.getFullName() + " still requires " + type);
                }
            }
            if (working.generationOfPokemon() >= 6) {
                com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifySliggooWithoutRain(working, output.toPath());
            }
        } finally {
            if (check != null && check != working) close(check);
            close(working);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Omega Ruby (E).3ds", "X (E).3ds"})
    void gen6AnyOfferedSpeciesPreservesTradeRewards(String name) throws Exception {
        RomHandler working = open(input(name));
        try {
            assertTrue(working.checkAnySpeciesInGameTrades().available(), name);
            List<Integer> rewards = working.getInGameTrades().stream()
                    .map(t -> t.getGivenSpecies().getNumber()).toList();
            Settings settings = new SettingsSchema().build(Map.of(), -1, working.getROMName());
            settings.getYaoSettings().setTradeAnyPokemon(true);
            File output = randomize(working, settings);
            assertTrue(working.isAnySpeciesInGameTradeEnabled());
            com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyGen6AnySpeciesTrades(
                    working, output.toPath(), rewards);
        } finally {
            close(working);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Crystal (U).gbc", "Emerald (U).gba", "FireRed (S).gba",
            "Platinum (S).nds", "SoulSilver (S).nds", "Black (S).nds", "Black 2 (S).nds"})
    void anyOfferedSpeciesSurvivesGbGbaDsSave(String name) throws Exception {
        RomHandler working = open(input(name));
        RomHandler saved = null;
        try {
            assertTrue(working.checkAnySpeciesInGameTrades().available(), name);
            List<Integer> rewards = working.getInGameTrades().stream()
                    .map(t -> t.getGivenSpecies().getNumber()).toList();
            Settings settings = new SettingsSchema().build(Map.of(), -1, working.getROMName());
            settings.getYaoSettings().setTradeAnyPokemon(true);
            File output = randomize(working, settings);
            assertTrue(working.isAnySpeciesInGameTradeEnabled());
            saved = open(output);
            assertEquals(rewards, saved.getInGameTrades().stream()
                    .map(t -> t.getGivenSpecies().getNumber()).toList());
            assertFalse(saved.checkAnySpeciesInGameTrades().available(),
                    "The original species-validation signature should have been replaced in the saved ROM");
        } finally {
            if (saved != null) close(saved);
            close(working);
        }
    }

    @org.junit.jupiter.api.Test
    void omegaRubyAnyOfferAlsoWorksWithRandomizedTradeRewards() throws Exception {
        RomHandler working = open(input("Omega Ruby (E).3ds"));
        try {
            List<Integer> original = working.getInGameTrades().stream()
                    .map(t -> t.getGivenSpecies().getNumber()).toList();
            Settings settings = new SettingsSchema().build(
                    Map.of("inGameTradesMod", "RANDOMIZE_GIVEN_AND_REQUESTED"), -1, working.getROMName());
            settings.getYaoSettings().setTradeAnyPokemon(true);
            File output = randomize(working, settings);
            List<Integer> randomized = working.getInGameTrades().stream()
                    .map(t -> t.getGivenSpecies().getNumber()).toList();
            assertNotEquals(original, randomized);
            com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifyGen6AnySpeciesTrades(
                    working, output.toPath(), randomized);
        } finally {
            close(working);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Omega Ruby (E).3ds", "X (E).3ds", "Sun (E).3ds", "Ultra Sun (E).3ds"})
    void megaStatsAndTypesStayIndependentOfTheirBaseForm(String name) throws Exception {
        RomHandler working = open(input(name));
        try {
            Species mega = working.getMegaEvolutions().iterator().next();
            Species base = mega.getBaseForme();
            int baseHp = base.getBaseStats().getHp();
            Type basePrimary = base.getPrimaryType(false), baseSecondary = base.getSecondaryType(false);
            Settings settings = new SettingsSchema().build(Map.of(), -1, working.getROMName());
            settings.getYaoSettings().addFineTuneStatEdit(mega.getNumber(), 111, 112, 113, 114, 115, 116);
            settings.getYaoSettings().addTypeEdit(mega.getNumber(), "WATER", "ICE");
            File output = randomize(working, settings);
            assertEquals(111, mega.getBaseStats().getHp());
            assertEquals(Type.WATER, mega.getPrimaryType(false));
            assertEquals(Type.ICE, mega.getSecondaryType(false));
            assertEquals(baseHp, base.getBaseStats().getHp());
            assertEquals(basePrimary, base.getPrimaryType(false));
            assertEquals(baseSecondary, base.getSecondaryType(false));
            com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifySpeciesStatsAndTypes(working, output.toPath(), mega);
            com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifySpeciesStatsAndTypes(working, output.toPath(), base);
        } finally {
            close(working);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"FireRed (S).gba", "Diamond (S).nds", "Platinum (S).nds", "SoulSilver (S).nds",
            "Black (S).nds", "Black 2 (S).nds", "Omega Ruby (E).3ds", "X (E).3ds",
            "Sun (E).3ds", "Ultra Sun (E).3ds"})
    void spanishNameRandomizationUsesItsOwnLists(String name) throws Exception {
        RomHandler working = open(input(name));
        try {
            List<String> before = working.generationOfPokemon() >= 6 ? working.getSecondaryTrainerNames("es")
                    : working.getTrainers().stream().map(Trainer::getName).toList();
            Settings settings = new SettingsSchema().build(Map.of("randomizeTrainerNames", true,
                    "randomizeTrainerClassNames", true), -1, working.getROMName());
            File output = randomize(working, settings);
            List<String> after = working.generationOfPokemon() >= 6 ? working.getSecondaryTrainerNames("es")
                    : working.getTrainers().stream().map(Trainer::getName).toList();
            assertNotNull(after);
            assertNotEquals(before, after, "Spanish names must actually randomize, not silently skip a missing list");
            if (working.generationOfPokemon() >= 6) {
                assertNotEquals(working.getTrainerClasses().stream().map(TrainerClass::getName).toList(),
                        working.getSecondaryTrainerClassNames("es"), "Spanish classes must not be the English bank");
                com.uprfvx.romio.romhandlers.CtrFeedbackReadback.verifySpanishNames(working, output.toPath());
            } else {
                assertEquals("es", working.getTextLanguage());
            }
        } finally {
            close(working);
        }
    }
}
