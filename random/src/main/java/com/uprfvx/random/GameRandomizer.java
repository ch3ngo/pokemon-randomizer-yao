package com.uprfvx.random;

/*----------------------------------------------------------------------------*/
/*--  Part of "Universal Pokemon Randomizer ZX" by the UPR-ZX team          --*/
/*--  Originally part of "Universal Pokemon Randomizer" by Dabomstew        --*/
/*--  Pokemon and any associated names and the like are                     --*/
/*--  trademark and (C) Nintendo 1996-2020.                                 --*/
/*--                                                                        --*/
/*--  The custom code written here is licensed under the terms of the GPL:  --*/
/*--                                                                        --*/
/*--  This program is free software: you can redistribute it and/or modify  --*/
/*--  it under the terms of the GNU General Public License as published by  --*/
/*--  the Free Software Foundation, either version 3 of the License, or     --*/
/*--  (at your option) any later version.                                   --*/
/*--                                                                        --*/
/*--  This program is distributed in the hope that it will be useful,       --*/
/*--  but WITHOUT ANY WARRANTY; without even the implied warranty of        --*/
/*--  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the          --*/
/*--  GNU General Public License for more details.                          --*/
/*--                                                                        --*/
/*--  You should have received a copy of the GNU General Public License     --*/
/*--  along with this program. If not, see <http://www.gnu.org/licenses/>.  --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.random.log.RandomizationLogger;
import com.uprfvx.random.random.RandomSource;
import com.uprfvx.random.random.SeedPicker;
import com.uprfvx.random.randomizers.*;
import com.uprfvx.random.updaters.MoveUpdater;
import com.uprfvx.random.updaters.SpeciesBaseStatUpdater;
import com.uprfvx.random.updaters.TypeEffectivenessUpdater;
import com.uprfvx.random.updaters.Updater;
import com.uprfvx.romio.MiscTweak;
import com.uprfvx.romio.gamedata.MoveLearnt;
import com.uprfvx.romio.graphics.packs.CustomPlayerGraphics;
import com.uprfvx.romio.romhandlers.Gen1RomHandler;
import com.uprfvx.romio.romhandlers.RomHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

/**
 * Coordinates the randomization of a game, via a {@link RomHandler}, and various sub-{@link Randomizer}s,
 * and {@link Updater}s.<br>
 * Also passes the results to a {@link RandomizationLogger} and a {@link CheckValueCalculator} for
 * logging/check value calculation.
 * <br><br>
 * Output varies by seed.
 */
public class GameRandomizer {

    public static class Results {

        private Exception e;
        private Exception logE;
        private int checkValue;

        private Results() {}

        public boolean wasSaveSuccessful() {
            return e == null;
        }

        public Exception getException() {
            if (wasSaveSuccessful()) {
                throw new IllegalStateException("Randomization successful; no Exception to be gotten.");
            }
            return e;
        }

        public boolean wasLogSuccessful() {
            return logE == null;
        }

        public Exception getLogException() {
            if (wasLogSuccessful()) {
                throw new IllegalStateException("Logging successful; no Exception to be gotten.");
            }
            return logE;
        }

        public int getCheckValue() {
            return checkValue;
        }
    }

    private final RandomSource randomSource = new RandomSource();

    private final Settings settings;
    private final CustomPlayerGraphics customPlayerGraphics;
    private final RomHandler romHandler;
    private final boolean saveAsDirectory;

    private final RandomizationLogger logger;

    private final SpeciesBaseStatUpdater speciesBSUpdater;
    private final MoveUpdater moveUpdater;
    private final TypeEffectivenessUpdater typeEffUpdater;

    private final IntroPokemonRandomizer introPokeRandomizer;
    private final SpeciesBaseStatRandomizer speciesBSRandomizer;
    private final SpeciesTypeRandomizer speciesTypeRandomizer;
    private final SpeciesAbilityRandomizer speciesAbilityRandomizer;
    private final EvolutionRandomizer evoRandomizer;
    private final StarterRandomizer starterRandomizer;
    private final StaticPokemonRandomizer staticPokeRandomizer;
    private final TradeRandomizer tradeRandomizer;
    private final MoveDataRandomizer moveDataRandomizer;
    private final MoveNameRandomizer moveNameRandomizer;
    private final SpeciesMovesetRandomizer speciesMovesetRandomizer;
    private final TrainerPokemonRandomizer trainerPokeRandomizer;
    private final TrainerMovesetRandomizer trainerMovesetRandomizer;
    private final TrainerNameRandomizer trainerNameRandomizer;
    private final WildEncounterRandomizer wildEncounterRandomizer;
    private final EncounterHeldItemRandomizer encHeldItemRandomizer;
    private final TMTutorMoveRandomizer tmtMoveRandomizer;
    private final TMHMTutorCompatibilityRandomizer tmhmtCompRandomizer;
    private final ItemRandomizer itemRandomizer;
    private final TypeEffectivenessRandomizer typeEffRandomizer;
    private final PaletteRandomizer paletteRandomizer;
    private final MiscTweakRandomizer miscTweakRandomizer;
    /** Added for YAO (03/12/2026): per-section RNG streams so toggling one section never shifts other sections. */
    private final java.util.Map<String, java.util.Random> sectionRandoms = new java.util.LinkedHashMap<>();

    private java.util.Random sectionRandom(String name, java.util.Random fallback) {
        if (!settings.getYaoSettings().isIndependentSectionSeeds()) {
            return fallback;
        }
        java.util.Random rng = new java.util.Random(0L);
        sectionRandoms.put(name, rng);
        return rng;
    }

    private static long deriveSectionSeed(long masterSeed, String key) {
        // Deterministic SplitMix64 hash of masterSeed + section key.
        long h = masterSeed ^ 0x9E3779B97F4A7C15L;
        for (int i = 0; i < key.length(); i++) {
            h ^= key.charAt(i);
            h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        }
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    public GameRandomizer(Settings settings, CustomPlayerGraphics customPlayerGraphics, RomHandler romHandler,
                          ResourceBundle bundle, boolean saveAsDirectory) {
        // Modified from FVX (24/10/2026): resolve global/individual conflicts for every entry point.
        com.uprfvx.random.yao.GlobalLevelModifier.resolveIndividualModifiers(settings);
        this.settings = settings;
        this.customPlayerGraphics = customPlayerGraphics;
        this.romHandler = romHandler;
        this.saveAsDirectory = saveAsDirectory;
        if (romHandler != null) {
            try {
                getVanillaHardCaps();
            } catch (RuntimeException ignored) {
                // Minimal test stubs may not expose trainers
            }
            if (settings.getYaoSettings().isGlobalLevelModifierActive()) {
                getVanillaLeagueLevel();
            }
        }

        this.speciesBSUpdater = new SpeciesBaseStatUpdater(romHandler);
        this.moveUpdater = new MoveUpdater(romHandler);
        this.typeEffUpdater = new TypeEffectivenessUpdater(romHandler);

        int starterReroll = settings.getYaoSettings().getStarterReroll();
        this.introPokeRandomizer = new IntroPokemonRandomizer(romHandler, settings, sectionRandom("intro", randomSource.getNonCosmetic()));
        this.speciesBSRandomizer = romHandler.generationOfPokemon() == 1 ?
                new Gen1SpeciesBaseStatRandomizer(romHandler, settings, sectionRandom("baseStats", randomSource.getNonCosmetic())) :
                new SpeciesBaseStatRandomizer(romHandler, settings, sectionRandom("baseStats", randomSource.getNonCosmetic()));
        this.speciesTypeRandomizer = new SpeciesTypeRandomizer(romHandler, settings, sectionRandom("types", randomSource.getNonCosmetic()));
        this.speciesAbilityRandomizer = new SpeciesAbilityRandomizer(romHandler, settings, sectionRandom("abilities", randomSource.getNonCosmetic()));
        this.evoRandomizer = new EvolutionRandomizer(romHandler, settings, sectionRandom("evolutions", randomSource.getNonCosmetic()));
        this.starterRandomizer = new StarterRandomizer(romHandler, settings, sectionRandom("starters:" + starterReroll, randomSource.getNonCosmetic()));
        this.staticPokeRandomizer = new StaticPokemonRandomizer(romHandler, settings, sectionRandom("statics", randomSource.getNonCosmetic()));
        this.tradeRandomizer = new TradeRandomizer(romHandler, settings, sectionRandom("trades", randomSource.getNonCosmetic()));
        this.moveDataRandomizer = new MoveDataRandomizer(romHandler, settings, sectionRandom("moveData", randomSource.getNonCosmetic()));
        this.moveNameRandomizer = new MoveNameRandomizer(romHandler, settings, sectionRandom("moveNames", randomSource.getCosmetic()));
        this.speciesMovesetRandomizer = new SpeciesMovesetRandomizer(romHandler, settings, sectionRandom("movesets", randomSource.getNonCosmetic()));
        this.trainerPokeRandomizer = new TrainerPokemonRandomizer(romHandler, settings, sectionRandom("trainerPokemon", randomSource.getNonCosmetic()));
        this.trainerMovesetRandomizer = new TrainerMovesetRandomizer(romHandler, settings, sectionRandom("trainerMovesets", randomSource.getNonCosmetic()));
        this.trainerNameRandomizer = new TrainerNameRandomizer(romHandler, settings, sectionRandom("trainerNames", randomSource.getCosmetic()),
                randomSource::getSeed); // modified from FVX (15/10/2026): language-aware names
        this.wildEncounterRandomizer = new WildEncounterRandomizer(romHandler, settings, sectionRandom("wild", randomSource.getNonCosmetic()));
        this.encHeldItemRandomizer = new EncounterHeldItemRandomizer(romHandler, settings, sectionRandom("heldItems", randomSource.getNonCosmetic()));
        this.tmtMoveRandomizer = new TMTutorMoveRandomizer(romHandler, settings, sectionRandom("tmTutorMoves", randomSource.getNonCosmetic()));
        this.tmhmtCompRandomizer = new TMHMTutorCompatibilityRandomizer(romHandler, settings, sectionRandom("tmTutorCompat", randomSource.getNonCosmetic()));
        this.itemRandomizer = new ItemRandomizer(romHandler, settings, sectionRandom("items", randomSource.getNonCosmetic()));
        this.typeEffRandomizer = new TypeEffectivenessRandomizer(romHandler, settings, sectionRandom("typeEff", randomSource.getNonCosmetic()));
        switch (romHandler.generationOfPokemon()) {
            case 1:
                this.paletteRandomizer = new Gen1PaletteRandomizer(romHandler, settings, sectionRandom("palettes", randomSource.getCosmetic()));
                break;
            case 2:
                this.paletteRandomizer = new Gen2PaletteRandomizer(romHandler, settings, sectionRandom("palettes", randomSource.getCosmetic()));
                break;
            case 3:
            case 4:
            case 5:
                this.paletteRandomizer = new Gen3to5PaletteRandomizer(romHandler, settings, sectionRandom("palettes", randomSource.getCosmetic()));
                break;
            default:
                this.paletteRandomizer = null;
        }
        this.miscTweakRandomizer = new MiscTweakRandomizer(romHandler, settings, sectionRandom("miscTweaks", randomSource.getNonCosmetic()));

        this.logger = new RandomizationLogger(randomSource, settings, romHandler, bundle,
                speciesBSUpdater, moveUpdater, typeEffUpdater,
                introPokeRandomizer, speciesBSRandomizer, speciesTypeRandomizer, speciesAbilityRandomizer,
                evoRandomizer, starterRandomizer, staticPokeRandomizer, tradeRandomizer, moveDataRandomizer, moveNameRandomizer,
                speciesMovesetRandomizer, trainerPokeRandomizer, trainerMovesetRandomizer, trainerNameRandomizer,
                wildEncounterRandomizer, encHeldItemRandomizer, tmtMoveRandomizer, tmhmtCompRandomizer, itemRandomizer,
                typeEffRandomizer, paletteRandomizer, miscTweakRandomizer);
    }

    public Results randomize(final String filename) {
        return randomize(filename, new PrintStream(new OutputStream() {
            @Override
            public void write(int b) {
            }
        }));
    }

    public Results randomize(final String filename, final PrintStream log) {
        long seed = SeedPicker.pickSeed();
        // long seed = 123456789;    // TESTING
        return randomize(filename, log, seed);
    }

    public Results randomize(final String filename, final PrintStream log, long seed) {
        Results results = new Results();
        try {
            final long startTime = System.currentTimeMillis();
            randomSource.seed(seed);
            for (var entry : sectionRandoms.entrySet()) {
                entry.getValue().setSeed(deriveSectionSeed(seed, entry.getKey()));
            }

            setupSpeciesRestrictions();
            // Added for YAO (24/11/2026): before the updaters, so updating base stats or moves to a later generation
            // is also skipped for an expanded layout.
            applyExpandedLayoutRestrictions();
            applyUpdaters();
            applyRandomizers();
            maybeSetCustomPlayerGraphics();

            results.checkValue = new CheckValueCalculator(romHandler, settings).calculate();
            if (romHandler.shouldWriteCheckValue()) {
                romHandler.writeCheckValue(results.checkValue);
            }

            boolean couldSave = romHandler.saveRom(filename, seed, saveAsDirectory);
            if (couldSave) {
                com.uprfvx.random.yao.SpoilerSummary.writeSidecar(romHandler, filename);
            }

            try {
                logger.logResults(log, startTime);
            } catch (Exception e) {
                results.logE = e;
            }

            if (!couldSave) {
                results.e = new IOException("Could not save ROM, reason unknown.");
            }
        } catch (Exception e) {
            results.e = e;
        }

        return results;
    }

    private void setupSpeciesRestrictions() {
        romHandler.getRestrictedSpeciesService().setRestrictions(settings.getCurrentRestrictions());
        if (settings.isLimitPokemon()) {
            romHandler.markEvolutionDataChanged();
            romHandler.removeEvosForPokemonPool();
        }
    }

    private void applyUpdaters() {
        if (settings.isUpdateTypeEffectiveness()) {
            typeEffUpdater.updateTypeEffectiveness();
        }
        if (settings.isUpdateMoves()) {
            moveUpdater.updateMoves(settings.getUpdateMovesToGeneration());
        }
        if (settings.isUpdateBaseStats()) {
            speciesBSUpdater.updateSpeciesStats(settings.getUpdateBaseStatsToGeneration());
        }
    }

    private void maybeSetCustomPlayerGraphics() {
        // This setting/feature sticks out for being atypical,
        // versus the rest of the randomizer.....
        // But if we consider the GameRandomizer to be
        // "the thing that does all the changes to the ROM, chosen through the UI",
        // then it makes sense that this should be here.
        if (customPlayerGraphics != null) {
            romHandler.setCustomPlayerGraphics(customPlayerGraphics);
        }
    }


    private void applyRandomizers() {

        maybeRandomizeTypeEffectiveness();

        maybeRandomizeMoveData();
        // Added for YAO (15/10/2026, v1.1.0): the user's own move edits, the final word for each edited move.
        maybeApplyMoveEdits();
        maybeApplyMovePpLimits();

        maybeApplyMiscTweaks();

        maybeStandardizeEXPCurves();

        // Applied before anything that can be carried up evolutions, so the new evos are used for that.
        maybeRandomizeEvolutions();

        // Modified from FVX (10/10/2026): the user's own evolution edits, applied right after the game's evolution
        // step so that everything that follows sees them.
        maybeEditEvolutionStructure();
        // Modified from FVX (23/10/2026): retain stone relationships before simplifying evolution methods.
        stoneLearnsetRoutes = com.uprfvx.random.yao.StoneEvolutionLearnsets.routes(romHandler.getSpeciesSetInclFormes());

        maybeRandomizeSpeciesBaseStatTotals();

        // Applied after both evo and BST randomization, so the right evos/BSTs are used.
        if (settings.isAdjustEvolutionLevels()) {
            romHandler.markEvolutionDataChanged();
            evoRandomizer.adjustEvolutionLevels();
        }

        maybeRandomizeSpeciesTypes();
        maybeRandomizeWildHeldItems();
        maybeRandomizeSpeciesBaseStats();
        maybeApplyStatFloor();
        // Added for YAO (11/10/2026): runs after both whole-dex base stat randomization and the automatic stat
        // floor, so a manual per-species edit is always the final word for that species.
        maybeApplyStatEdits();
        // Added for YAO (15/10/2026, v1.1.0): the user's own type edits are applied right after, for the same reason.
        maybeApplyTypeEdits();
        maybeRandomizeSpeciesAbilities();

        maybeApplyEvolutionImprovements();
        maybeEditEvolutionLevels();

        // Applied after species types both some settings and the in-game strings should depend on the new types.
        maybeRandomizeStarters();

        maybeRandomizeMovesets();

        maybeRandomizeTMMoves();
        maybeRandomizeTMHMCompatibility();

        maybeRandomizeMoveTutorMoves();
        maybeRandomizeMoveTutorCompatibility();

        // Applied before trainer randomization so "trainers use local pokémon"
        // may be based on new "local pokémon".
        maybeRandomizeWildPokemon();
        maybeApplyGlobalLevelsToWild();

        maybeRandomizeTrainerPokemon();
        maybeRandomizeTrainerMovesets();
        maybeFixTrainerZCrystals();

        maybeRandomizeTrainerHeldItems();
        maybeApplyMegaFinale();
        maybeApplyTrainerBattleItemRules();
        maybeDisableEnemyMegas();
        maybeRandomizeTrainerNames();

        // Apply metronome only mode now that trainers have been dealt with
        if (settings.getMovesetsMod() == Settings.MovesetsMod.METRONOME_ONLY) {
            speciesMovesetRandomizer.metronomeOnlyMode();
        }

        maybeRandomizeStaticPokemon();
        maybeRandomizeTotemPokemon();
        maybeApplyGlobalLevelsToStatics();

        maybeRandomizeInGameTrades();

        if (settings.getYaoSettings().isAllowBerriesInBadItems()) {
            romHandler.allowBerriesInBadItems();
        }
        maybeRandomizeFieldItems();
        maybeRandomizeShops();
        maybeRandomizePickupItems();

        maybeRandomizePokemonPalettes();

        maybeRandomizeIntroPokemon();

        maybeCheckForSoftlocks();
        maybeApplyEggBoxes();
        maybeApplyPlayerSprites();
        maybeApplyShinyChance();
        maybeApplyLocke();
        // Modified from FVX (23/10/2026): player Mega access is independent of NPC stone allocation.
        if (settings.getYaoSettings().isEarlyPlayerMega()) {
            var patch = settings.getYaoSettings().isCodePatchesAccepted()
                    ? romHandler.applyEarlyPlayerMega(settings.getYaoSettings().getEarlyPlayerMegaMilestone())
                    : com.uprfvx.romio.romhandlers.PatchResult.notApplied("Code patches were not accepted.");
            settings.getYaoSettings().addRunNote("Early player Mega: "
                    + (patch.applied() ? "applied. " : "NOT applied. ") + patch.message());
        }
        if (settings.getYaoSettings().isSpoilerFreeAbilityCapsule()) {
            if (romHandler.supportsSpoilerFreeAbilityCapsule()) {
                settings.getYaoSettings().addRunNote(romHandler.applySpoilerFreeAbilityCapsulePrompt());
            } else {
                settings.getYaoSettings().addRunNote("Spoiler-free Ability Capsule prompt: not applicable to this game.");
            }
        }
        // Modified from FVX (23/10/2026): use final boss teams and require runtime-patch consent.
        if (settings.getYaoSettings().isHardLevelCaps()) {
            var patch = settings.getYaoSettings().isCodePatchesAccepted() ? romHandler.applyHardLevelCaps()
                    : com.uprfvx.romio.romhandlers.PatchResult.notApplied("Code patches were not accepted.");
            settings.getYaoSettings().addRunNote("Hard level caps: "
                    + (patch.applied() ? "applied. " : "NOT applied. ") + patch.message());
        }
        maybeWriteMoveDescriptions();
    }

    /**
     * Added for YAO (15/10/2026, v1.1.0): the text the game shows for an edited move is rewritten, in every language
     * the game carries that has templates (English and Spanish), so it says what the move now does. Runs last, after
     * everything that could change the TM to move mapping; the handlers keep the TM and HM bag text in step.
     * <br><br>
     * Modified for YAO (24/11/2026): the generic move data options (power, accuracy, PP, type, category) now record
     * what they changed, and those moves are refreshed here too, through the existing number-preserving branch, so
     * a randomized move no longer keeps the numbers of its vanilla data. A move whose effect belongs to the ROM's
     * own table (the hack's appended moves) only ever gets the numbers added to its original text: no sentence
     * about an effect is invented for it.
     * <br><br>
     * Modified for YAO (24/11/2026): that generic refresh only runs on the expanded Gen 7 data layout (the verified
     * Nexus profile). On retail ROMs the in-game box only fits the numbers, so refreshing a generically randomized
     * move drops the flavour sentence from the 93 longer English texts. Retail therefore keeps its descriptions
     * exactly as they were before this feature, and only a move edited by hand is still rewritten there.
     */
    private void maybeWriteMoveDescriptions() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        java.util.Map<Integer, java.util.Set<String>> changedMoves = movesToRefreshDescriptions(appliedMoveEdits,
                moveDataRandomizer.getGenericChanges(), romHandler.isExpandedDataLayout());
        if (changedMoves.isEmpty()) {
            return;
        }
        try {
            java.util.List<String> languages = romHandler.getMoveDescriptionLanguages();
            if (languages.isEmpty()) {
                yao.addRunNote("This game stores no move descriptions, so the changed moves show only their new "
                        + "numbers.");
                return;
            }
            java.util.List<com.uprfvx.romio.gamedata.Move> moves = romHandler.getMoves();
            java.util.Set<Integer> romOwnEffects = new java.util.TreeSet<>();
            for (Integer number : changedMoves.keySet()) {
                if (number == null || number <= 0 || number >= moves.size()) {
                    continue;
                }
                if (!romHandler.isRetailMoveEffect(moves.get(number))) {
                    romOwnEffects.add(number);
                }
            }
            for (String language : languages) {
                if (!com.uprfvx.random.yao.MoveDescriptionText.supports(language)) {
                    yao.addRunNote("Move descriptions: \"" + language + "\" has no text templates, its original "
                            + "descriptions of the changed moves were left as they are.");
                    continue;
                }
                java.util.List<String> originals = romHandler.getMoveDescriptions(language);
                int max = romHandler.maxMoveDescriptionLength(language);
                boolean percentOk = originals != null && originals.stream().anyMatch(t -> t != null && t.contains("%"));
                java.util.Map<Integer, String> texts = new java.util.LinkedHashMap<>();
                int keptAsStored = 0;
                for (java.util.Map.Entry<Integer, java.util.Set<String>> changed : changedMoves.entrySet()) {
                    int number = changed.getKey() == null ? 0 : changed.getKey();
                    if (number <= 0 || number >= moves.size() || moves.get(number) == null) {
                        continue;
                    }
                    java.util.Set<String> keys = changed.getValue();
                    if (romOwnEffects.contains(number)) {
                        // This ROM's own effect: keep its text and only let the numbers the move screen shows be
                        // added. An edit that only touched the effect leaves the text exactly as the ROM has it.
                        java.util.Set<String> numeric = new java.util.LinkedHashSet<>();
                        for (String key : keys) {
                            if (key.equals("power") || key.equals("accuracy") || key.equals("pp")
                                    || key.equals("type") || key.equals("category")) {
                                numeric.add(key);
                            }
                        }
                        if (numeric.isEmpty()) {
                            keptAsStored++;
                            continue;
                        }
                        keys = numeric;
                    }
                    String original = originals != null && number < originals.size()
                            ? originals.get(number) : "";
                    String text = com.uprfvx.random.yao.MoveDescriptionText.generate(language,
                            moves.get(number), keys, original, max > 0 ? max : 80,
                            romHandler.getPerfectAccuracy(), percentOk);
                    if (text != null && !text.isBlank() && !text.equals(original)) {
                        texts.put(number, text);
                    }
                }
                if (keptAsStored > 0) {
                    yao.addRunNote("Move descriptions (" + language + "): " + keptAsStored + " move(s) whose "
                            + "effect belongs to this ROM's own move table keep their original text verbatim.");
                }
                if (!texts.isEmpty()) {
                    java.util.Set<Integer> written = romHandler.setMoveDescriptions(language, texts);
                    yao.addRunNote("Move descriptions (" + language + "): " + written.size() + " of " + texts.size()
                            + " changed move(s) have a new in-game description.");
                }
            }
        } catch (RuntimeException e) {
            yao.addRunNote("The move descriptions could not be rewritten (" + e + ").");
        }
    }

    /**
     * Added for YAO (24/11/2026): the moves whose in-game description has to be rewritten, and only those. A move
     * edited by hand is always included, on every ROM, exactly as the description writer worked before the generic
     * refresh existed. The moves the generic data options changed are included only on the expanded Gen 7 data layout
     * (the verified Nexus profile, the same gate the other Nexus-only changes use), because on retail the in-game
     * box only fits the numbers and the longer texts lose their flavour sentence there.
     */
    static java.util.Map<Integer, java.util.Set<String>> movesToRefreshDescriptions(
            java.util.List<com.uprfvx.random.yao.MoveEditor.Applied> manualEdits,
            java.util.Map<Integer, java.util.Set<String>> genericChanges,
            boolean expandedDataLayout) {
        java.util.Map<Integer, java.util.Set<String>> changedMoves = new java.util.LinkedHashMap<>();
        for (com.uprfvx.random.yao.MoveEditor.Applied applied : manualEdits) {
            changedMoves.computeIfAbsent(applied.moveNumber(), k -> new java.util.LinkedHashSet<>())
                    .addAll(applied.keys());
        }
        if (expandedDataLayout) {
            for (java.util.Map.Entry<Integer, java.util.Set<String>> generic : genericChanges.entrySet()) {
                changedMoves.computeIfAbsent(generic.getKey(), k -> new java.util.LinkedHashSet<>())
                        .addAll(generic.getValue());
            }
        }
        return changedMoves;
    }

    // ---- Modified from FVX (10/10/2026): stat floor and custom evolutions ----

    /**
     * Added for YAO (24/11/2026): an expanded ROM hack keeps the retail record formats but adds species, forms and
     * moves, and repurposes parts of the evolution table. The features that would rewrite those tables are switched
     * off here with an explicit note, instead of silently producing a ROM with the wrong data.
     */
    private boolean expandedLayout;

    private void applyExpandedLayoutRestrictions() {
        expandedLayout = romHandler.isExpandedDataLayout();
        if (!expandedLayout) {
            return;
        }
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        // Modified for YAO (24/11/2026): the expanded layout now supports the species, move, ability, tutor, type,
        // evolution and code-patch features. Ability ids are written as the two bytes the game itself reads, so
        // an id above 255 is stored and reloaded correctly on a layout that has the second byte; what remains
        // limited is named here instead of disabling anything silently.
        String abilityEvidence = romHandler.abilityCatalogSummary();
        yao.addRunNote("This ROM uses an expanded Gen 7 data layout. Species, forms, moves and evolution methods are "
                + "read from the ROM itself. Each ability slot is written as both halves of the value the game "
                + "reads (record offsets 0x18 and 0x48), so a save does not leave a stale high byte behind. "
                + (abilityEvidence != null ? "Ability ids: " + abilityEvidence
                : "Ability ids are limited to the range this layout can store; ids without a real name and "
                + "placeholder records are not offered."));
        if (!yao.getMoveEdits().isEmpty()) {
            yao.addRunNote("Move edits: the edited move's own description is regenerated in the game's languages; "
                    + "descriptions of moves that were not edited are left untouched.");
        }
        yao.addRunNote("Move descriptions (modified for YAO, 24/11/2026): the description of a move whose power, "
                + "accuracy, PP, type or category changed, by the generic move options or by the move modifier, is "
                + "regenerated in the languages that have templates. A move whose effect belongs to this ROM's own "
                + "move table only gets the numbers the move screen shows updated; no effect sentence is invented "
                + "for it.");
    }

    private com.uprfvx.random.yao.EvolutionEditor evolutionEditor;

    private com.uprfvx.random.yao.EvolutionEditor evolutionEditor() {
        if (evolutionEditor == null) {
            final java.util.Map<Integer, com.uprfvx.romio.gamedata.Species> byNumber = new java.util.HashMap<>();
            for (com.uprfvx.romio.gamedata.Species sp : romHandler.getSpeciesSetInclFormes()) {
                if (sp != null && (!byNumber.containsKey(sp.getNumber()) || sp.isBaseForme())) {
                    byNumber.put(sp.getNumber(), sp);
                }
            }
            final java.util.List<com.uprfvx.romio.gamedata.Item> items = romHandler.getItems();
            final java.util.List<com.uprfvx.romio.gamedata.Move> moves = romHandler.getMoves();
            evolutionEditor = new com.uprfvx.random.yao.EvolutionEditor(new com.uprfvx.random.yao.EvolutionEditor.World() {
                @Override
                public int generation() {
                    return romHandler.generationOfPokemon();
                }

                @Override
                public java.util.Collection<com.uprfvx.romio.gamedata.Species> allSpecies() {
                    return romHandler.getSpeciesSetInclFormes();
                }

                @Override
                public com.uprfvx.romio.gamedata.Species species(int number) {
                    return byNumber.get(number);
                }

                @Override
                public boolean itemExists(int id) {
                    return id > 0 && id < items.size() && items.get(id) != null;
                }

                @Override
                public boolean moveExists(int id) {
                    return id > 0 && id < moves.size() && moves.get(id) != null;
                }
            }, settings.getYaoSettings());
        }
        return evolutionEditor;
    }

    private void maybeEditEvolutionStructure() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (yao.getEvolutionEdits().isEmpty() && yao.getEvolutionRemovals().isEmpty()) {
            return;
        }
        romHandler.markEvolutionDataChanged();
        try {
            yao.getEvolutionEdits(); // nothing else to prepare
            evolutionEditor().applyStructural().forEach(yao::addRunNote);
        } catch (RuntimeException e) {
            yao.addRunNote("Custom evolutions could not be applied (" + e + ").");
        }
    }

    private void maybeEditEvolutionLevels() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        int fullyEvolvedLevel = yao.getFullyEvolvedByLevel();
        int cap = fullyEvolvedLevel > 0 ? fullyEvolvedLevel
                : settings.isMakeEvolutionsEasier() ? settings.getMakeEvolutionsEasierLvl() : 0;
        boolean hasScaleOrEdits = !yao.getEvolutionEdits().isEmpty()
                || yao.getEvolutionScalePercent() > 0
                || yao.isStoneEvolutionsAlsoLevel();
        if (!hasScaleOrEdits && cap <= 0) {
            return;
        }
        romHandler.markEvolutionDataChanged();
        try {
            if (yao.isStoneEvolutionsAlsoLevel()) {
                evolutionEditor().addLevelRoutesToStoneEvolutions(cap).forEach(yao::addRunNote);
            }
            // Modified (19/12/2026): run percentage scale FIRST, then apply Fully evolved by level / Make Evolutions
            // Easier level cap SECOND as a true ceiling so capped evolutions (e.g. Lv 40) are never double-reduced.
            if (hasScaleOrEdits) {
                evolutionEditor().applyLevels().forEach(yao::addRunNote);
            }
            if (fullyEvolvedLevel > 0) {
                romHandler.condenseLevelEvolutions(fullyEvolvedLevel);
                yao.addRunNote("Fully evolved by level " + fullyEvolvedLevel
                        + ": level evolutions above that level were brought down to it (middle stages by 75% of it).");
            } else if (settings.isMakeEvolutionsEasier()) {
                romHandler.condenseLevelEvolutions(settings.getMakeEvolutionsEasierLvl());
            }
            if (!yao.getEvolutionEdits().isEmpty()) {
                evolutionEditor().reapplyManualLevels();
            }
        } catch (RuntimeException e) {
            yao.addRunNote("Evolution levels could not be adjusted (" + e + ").");
        }
    }

    private void maybeApplyStatFloor() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (yao.getBoostFloorBst() == 0) {
            return;
        }
        try {
            com.uprfvx.random.yao.StatFloorApplier.apply(romHandler.getSpeciesSetInclFormes(), yao)
                    .forEach(yao::addRunNote);
        } catch (RuntimeException e) {
            yao.addRunNote("The stat floor could not be applied (" + e + ").");
        }
    }

    /** Added for YAO (11/10/2026): the precise, single-Pokemon stat editor, see {@link com.uprfvx.random.yao.PerSpeciesStatEditor}. */
    private void maybeApplyStatEdits() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (yao.getStatEdits().isEmpty()) {
            return;
        }
        try {
            com.uprfvx.random.yao.PerSpeciesStatEditor.apply(romHandler.getSpeciesSetInclFormes(), yao)
                    .forEach(yao::addRunNote);
        } catch (RuntimeException e) {
            yao.addRunNote("The stat edits could not be applied (" + e + ").");
        }
    }

    // ---- Added for YAO (15/10/2026, v1.1.0; expanded 18/12/2026): global level modifier, see GlobalLevelModifier ----

    private int cachedVanillaLeagueLevel = -1;
    private java.util.List<Integer> cachedVanillaHardCaps = null;

    private int getVanillaLeagueLevel() {
        if (cachedVanillaLeagueLevel <= 0) {
            cachedVanillaLeagueLevel = com.uprfvx.random.yao.GlobalLevelModifier.detectVanillaLeagueLevel(romHandler);
            settings.getYaoSettings().setRuntimeVanillaLeagueLevel(cachedVanillaLeagueLevel);
        }
        return cachedVanillaLeagueLevel;
    }

    private java.util.List<Integer> getVanillaHardCaps() {
        if (cachedVanillaHardCaps == null) {
            cachedVanillaHardCaps = com.uprfvx.random.yao.GlobalLevelModifier.detectVanillaHardCaps(romHandler);
            settings.getYaoSettings().setRuntimeVanillaHardCaps(cachedVanillaHardCaps);
        }
        return cachedVanillaHardCaps;
    }

    private void maybeApplyGlobalLevelsToTrainers() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        boolean scaleActive = yao.isGlobalLevelModifierActive();
        boolean spreadActive = yao.getTrainerMaxLevelSpread() >= 0;
        boolean removeCaps = yao.isRemoveNativeLevelCaps();
        if (!scaleActive && !spreadActive && !removeCaps) {
            return;
        }
        try {
            int anchor = getVanillaLeagueLevel();
            java.util.List<Integer> hardCaps = getVanillaHardCaps();
            if (scaleActive || spreadActive) {
                String note = com.uprfvx.random.yao.GlobalLevelModifier.applyToTrainers(romHandler, yao, anchor, hardCaps);
                if (note != null && !note.isBlank()) {
                    yao.addRunNote(note);
                }
            }
            if (removeCaps) {
                String capNote = romHandler.scaleNativeLevelCaps(lv -> 100, "removed -> Lv 100");
                if (capNote != null && !capNote.isBlank()) {
                    yao.addRunNote(capNote);
                }
            } else if (scaleActive) {
                String capNote = romHandler.scaleNativeLevelCaps(
                        com.uprfvx.random.yao.GlobalLevelModifier.scaler(yao, anchor, hardCaps),
                        com.uprfvx.random.yao.GlobalLevelModifier.describe(yao));
                if (capNote != null && !capNote.isBlank()) {
                    yao.addRunNote(capNote);
                }
            }
        } catch (RuntimeException e) {
            yao.addRunNote("The level modifier could not be applied to trainers (" + e + ").");
        }
    }

    private void maybeApplyGlobalLevelsToWild() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (!yao.isGlobalLevelModifierActive() || !yao.isLevelScaleWildAndStatic()) {
            return;
        }
        try {
            yao.addRunNote(com.uprfvx.random.yao.GlobalLevelModifier.applyToWild(romHandler,
                    // Preserve every native time/season table when changing levels without species randomization.
                    settings.isUseTimeBasedEncounters() || !settings.isRandomizeWildPokemon(),
                    yao, getVanillaLeagueLevel(), getVanillaHardCaps()));
        } catch (RuntimeException e) {
            yao.addRunNote("The level modifier could not be applied to wild Pokemon (" + e + ").");
        }
    }

    private void maybeApplyGlobalLevelsToStatics() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (!yao.isGlobalLevelModifierActive() || !yao.isLevelScaleWildAndStatic()) {
            return;
        }
        try {
            yao.addRunNote(com.uprfvx.random.yao.GlobalLevelModifier.applyToStatics(
                    romHandler, yao, getVanillaLeagueLevel(), getVanillaHardCaps()));
        } catch (RuntimeException e) {
            yao.addRunNote("The level modifier could not be applied to static Pokemon (" + e + ").");
        }
    }

    private final java.util.List<com.uprfvx.random.yao.MoveEditor.Applied> appliedMoveEdits = new java.util.ArrayList<>();

    private void maybeApplyMovePpLimits() {
        var yao = settings.getYaoSettings();
        if (yao.getHealingMovePp() == 0 && yao.getBoostingMovePp() == 0) return;
        try {
            if (!romHandler.getMoveEditCapabilities().pp()) {
                yao.addRunNote("Move group PP: this game cannot store PP changes; skipped.");
                return;
            }
            com.uprfvx.random.yao.MovePpLimits.apply(romHandler.getMoves(), yao).forEach(yao::addRunNote);
        } catch (RuntimeException e) {
            yao.addRunNote("Move group PP could not be fully applied: " + e.getMessage());
        }
    }

    /** Added for YAO (15/10/2026, v1.1.0): the move modifier, see {@link com.uprfvx.random.yao.MoveEditor}. */
    private void maybeApplyMoveEdits() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (yao.getMoveEdits().isEmpty()) {
            return;
        }
        try {
            com.uprfvx.random.yao.MoveEditor.apply(romHandler, yao, appliedMoveEdits).forEach(yao::addRunNote);
        } catch (RuntimeException e) {
            yao.addRunNote("The move edits could not be applied (" + e + ").");
        }
    }

    /** Added for YAO (15/10/2026, v1.1.0): single-Pokemon type edits, see {@link com.uprfvx.random.yao.PerSpeciesTypeEditor}. */
    private void maybeApplyTypeEdits() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (yao.getTypeEdits().isEmpty()) {
            return;
        }
        try {
            com.uprfvx.random.yao.PerSpeciesTypeEditor.apply(romHandler.getSpeciesSetInclFormes(),
                    romHandler.getTypeTable().getTypes(), yao).forEach(yao::addRunNote);
        } catch (RuntimeException e) {
            yao.addRunNote("The type edits could not be applied (" + e + ").");
        }
    }

    /**
     * Modified from FVX (10/10/2026): Locke and Soft-locke modes. Never fails the randomization, each part
     * reports what it did.
     */
    private void maybeApplyLocke() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (yao.getLockeMode() == com.uprfvx.random.yao.YaoSettings.LockeMode.NONE) {
            return;
        }
        try {
            boolean randomItemsOn = settings.getFieldItemsMod() != Settings.FieldItemsMod.UNCHANGED;
            for (String note : com.uprfvx.random.yao.LockeModeApplier.apply(romHandler, yao.getLockeMode(),
                    yao.isCodePatchesAccepted(), randomItemsOn, yao.getLockeReviveReplacements(),
                    randomSource.getNonCosmetic())) {
                yao.addRunNote(note);
            }
        } catch (RuntimeException e) {
            yao.addRunNote("Locke mode could not be applied (" + e + ").");
        }
    }

    /**
     * Modified from FVX (10/10/2026): the adjustable shiny chance. Applied last, and it never fails the
     * randomization: if the game cannot take it, a note explains why and the ROM is left as it was.
     */
    /** Modified from YAO (10/10/2026): replaces the player's walking sprites with the sheets the user chose. */
    private void maybeApplyPlayerSprites() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (yao.getPlayerSpriteMale().isEmpty() && yao.getPlayerSpriteFemale().isEmpty()) {
            return;
        }
        com.uprfvx.romio.romhandlers.FeatureAvailability availability = romHandler.checkPlayerSprites();
        if (!availability.available()) {
            yao.addRunNote("Player sprites: NOT applied. " + availability.reason());
            return;
        }
        java.awt.image.BufferedImage male = readSheet(yao.getPlayerSpriteMale(), "boy");
        java.awt.image.BufferedImage female = readSheet(yao.getPlayerSpriteFemale(), "girl");
        if (male == null && female == null) {
            return;
        }
        com.uprfvx.romio.romhandlers.PatchResult result;
        try {
            result = romHandler.applyPlayerSprites(male, female);
        } catch (RuntimeException e) {
            result = com.uprfvx.romio.romhandlers.PatchResult.notApplied("The player's sprites could not be replaced (" + e + ").");
        }
        yao.addRunNote("Player sprites: " + (result.applied() ? "applied. " : "NOT applied. ") + result.message());
    }

    private java.awt.image.BufferedImage readSheet(String path, String who) {
        if (path == null || path.isEmpty()) {
            return null;
        }
        try {
            java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new java.io.File(path));
            if (image == null) {
                settings.getYaoSettings().addRunNote("Player sprites: the file for the " + who + " is not an image: " + path);
            }
            return image;
        } catch (java.io.IOException | RuntimeException e) {
            settings.getYaoSettings().addRunNote("Player sprites: the file for the " + who + " could not be read (" + e.getMessage() + ").");
            return null;
        }
    }

    /** Modified from YAO (10/10/2026): reports randomizations that may block the game, see {@link com.uprfvx.random.yao.SoftlockValidator}. */
    private void maybeCheckForSoftlocks() {
        try {
            java.util.List<String> problems = new java.util.ArrayList<>(com.uprfvx.random.yao.SoftlockValidator.check(
                    com.uprfvx.random.yao.SoftlockValidator.of(romHandler)));
            problems.addAll(com.uprfvx.random.yao.GauntletRules.checkOversizedGauntlets(romHandler.getTrainers()));
            for (String problem : problems) {
                settings.getYaoSettings().addRunNote("Softlock warning: " + problem);
            }
            if (problems.isEmpty()) {
                settings.getYaoSettings().addRunNote("Softlock check: no problem found with the field moves the game needs early on.");
            }
        } catch (RuntimeException e) {
            settings.getYaoSettings().addRunNote("Softlock check could not run (" + e + ").");
        }
    }

    /**
     * Modified from YAO (10/10/2026): the egg box. The species are picked after everything else that can change the
     * Pokemon of the game (so evolution lines and legendary status are final), with the same seeded generator.
     */
    private void maybeApplyEggBoxes() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (yao.getEggBoxCount() <= 0) {
            return;
        }
        com.uprfvx.romio.romhandlers.FeatureAvailability availability = romHandler.checkEggBoxes();
        if (!availability.available()) {
            yao.addRunNote("Egg box (" + yao.getEggBoxCount() + " eggs): NOT applied. " + availability.reason());
            return;
        }
        com.uprfvx.random.yao.EggBoxSelector.Result picked = com.uprfvx.random.yao.EggBoxSelector.pick(
                romHandler.getSpeciesSet(), yao, randomSource.getNonCosmetic());
        for (String note : picked.notes()) {
            yao.addRunNote("Egg box: " + note);
        }
        if (picked.eggs().isEmpty()) {
            return;
        }
        com.uprfvx.romio.romhandlers.PatchResult result;
        try {
            result = romHandler.applyEggBoxes(picked.eggs());
        } catch (RuntimeException e) {
            result = com.uprfvx.romio.romhandlers.PatchResult.notApplied("The egg box could not be applied (" + e + ").");
        }
        StringBuilder names = new StringBuilder();
        for (com.uprfvx.romio.gamedata.Species egg : picked.eggs()) {
            names.append(names.length() == 0 ? "" : ", ").append(egg.getFullName());
        }
        yao.addRunNote("Egg box: " + (result.applied() ? "applied. " : "NOT applied. ") + result.message()
                + (result.applied() ? " Eggs: " + names + "." : ""));
    }

    private void maybeApplyShinyChance() {
        double percent = settings.getYaoSettings().getShinyChancePercent();
        if (percent <= 0) {
            return;
        }
        if (!settings.getYaoSettings().isCodePatchesAccepted()) {
            settings.getYaoSettings().addRunNote("Shiny chance " + String.format(java.util.Locale.ROOT, "%.1f", percent)
                    + " percent: NOT applied. It changes the game's program code and the notice about that was not "
                    + "accepted.");
            return;
        }
        com.uprfvx.romio.romhandlers.PatchResult result;
        try {
            result = romHandler.applyShinyChance(percent);
        } catch (RuntimeException e) {
            result = com.uprfvx.romio.romhandlers.PatchResult.notApplied(
                    "The shiny chance could not be applied (" + e + ").");
        }
        settings.getYaoSettings().addRunNote("Shiny chance " + String.format(java.util.Locale.ROOT, "%.1f", percent) + " percent: "
                + (result.applied() ? "applied. " : "NOT applied. ") + result.message());
    }

    private void maybeRandomizeTypeEffectiveness() {
        if (settings.getTypeEffectivenessMod() != Settings.TypeEffectivenessMod.UNCHANGED) {
            switch (settings.getTypeEffectivenessMod()) {
                case RANDOM:
                    typeEffRandomizer.randomizeTypeEffectiveness(false);
                    break;
                case RANDOM_BALANCED:
                    typeEffRandomizer.randomizeTypeEffectiveness(true);
                    break;
                case KEEP_IDENTITIES:
                    typeEffRandomizer.randomizeTypeEffectivenessKeepIdentities();
                    break;
                case INVERSE:
                    typeEffRandomizer.invertTypeEffectiveness(settings.isInverseTypesRandomImmunities());
            }
        }
    }

    private void maybeRandomizeMoveData() {
        if (settings.isRandomizeMovePowers()) {
            moveDataRandomizer.randomizeMovePowers();
        }

        if (settings.isRandomizeMoveAccuracies()) {
            moveDataRandomizer.randomizeMoveAccuracies();
        }

        if (settings.isRandomizeMovePPs()) {
            moveDataRandomizer.randomizeMovePPs();
        }

        if (settings.isRandomizeMoveTypes()) {
            moveDataRandomizer.randomizeMoveTypes();
        }

        if (settings.isRandomizeMoveNames()) {
            moveNameRandomizer.randomizeMoveNames();
        }

        if (settings.isRandomizeMoveCategory() && romHandler.hasPhysicalSpecialSplit()) {
            moveDataRandomizer.randomizeMoveCategory();
        }
    }

    private void maybeApplyMiscTweaks() {
        if (settings.getCurrentMiscTweaks() != MiscTweak.NO_MISC_TWEAKS) {
            miscTweakRandomizer.applyMiscTweaks();
        }
    }

    private void maybeStandardizeEXPCurves() {
        if (settings.isStandardizeEXPCurves()) {
            speciesBSRandomizer.standardizeEXPCurves();
        }
    }

    private void maybeRandomizeSpeciesTypes() {
        if (settings.getSpeciesTypesMod() != Settings.SpeciesTypesMod.UNCHANGED) {
            speciesTypeRandomizer.randomizeSpeciesTypes();
        }
    }

    private void maybeRandomizeWildHeldItems() {
        if (settings.isRandomizeWildPokemonHeldItems()) {
            encHeldItemRandomizer.randomizeWildHeldItems();
        }
    }

    private void maybeRandomizeEvolutions() {
        if (settings.getEvolutionsMod() != Settings.EvolutionsMod.UNCHANGED) {
            romHandler.markEvolutionDataChanged();
            evoRandomizer.randomizeEvolutions();
        }
    }

    private void maybeRandomizeSpeciesBaseStatTotals() {
        if (settings.getBSTMod() != Settings.BSTMod.UNCHANGED) {
            speciesBSRandomizer.randomizeBSTs();
        }
    }

    private void maybeRandomizeSpeciesBaseStats() {
        switch (settings.getBaseStatisticsMod()) {
            case SHUFFLE:
                speciesBSRandomizer.shuffleSpeciesStats();
                break;
            case RANDOM:
                speciesBSRandomizer.randomizeSpeciesStats();
        }
    }

    private void maybeRandomizeSpeciesAbilities() {
        if (settings.getAbilitiesMod() == Settings.AbilitiesMod.RANDOMIZE) {
            speciesAbilityRandomizer.randomizeAbilities();
        }
    }

    private void maybeApplyEvolutionImprovements() {
        boolean useEstimatedLevels = settings.useEstimatedLevelsForEvolutionImprovements();
        if (!settings.isChangeImpossibleEvolutions() && !settings.isMakeEvolutionsEasier()
                && settings.getYaoSettings().getFullyEvolvedByLevel() == 0
                && !settings.isRemoveTimeBasedEvolutions()) {
            return;
        }
        romHandler.markEvolutionDataChanged();

        // Trade evolutions (etc.) removal
        if (settings.isChangeImpossibleEvolutions()) {
            boolean changeMoveEvos = settings.getMovesetsMod() != Settings.MovesetsMod.UNCHANGED;
            romHandler.removeImpossibleEvolutions(changeMoveEvos, useEstimatedLevels);
        }

        // Easier evolutions (non-level conversions run here; condenseLevelEvolutions runs in maybeEditEvolutionLevels
        // AFTER percentage scaling so the level cap acts as a true ceiling without double-reducing).
        if (settings.isMakeEvolutionsEasier()) {
            boolean wildsRandomizer = settings.isRandomizeWildPokemon();
            romHandler.makeEvolutionsEasier(wildsRandomizer, useEstimatedLevels);
        }

        // Remove time-based evolutions
        if (settings.isRemoveTimeBasedEvolutions()) {
            romHandler.removeTimeBasedEvolutions();
        }
    }

    private void maybeRandomizeStarters() {
        if (settings.getStartersMod() != Settings.StartersMod.UNCHANGED) {
            starterRandomizer.randomizeStarters();
        }
        if (settings.isRandomizeStartersHeldItems() && !(romHandler instanceof Gen1RomHandler)) {
            starterRandomizer.randomizeStarterHeldItems();
        }
    }

    private void maybeRandomizeMovesets() {
        // Movesets
        // 1. Randomize movesets
        // 2. Reorder moves by damage
        // Note: "Metronome only" is handled after trainers instead

        boolean randomizeLearnsets = settings.getMovesetsMod() != Settings.MovesetsMod.UNCHANGED &&
                settings.getMovesetsMod() != Settings.MovesetsMod.METRONOME_ONLY;

        // Added for YAO (14/10/2026): with better trainer movesets on, the trainers get their own, separately
        // randomized learnsets (their pool is then narrowed by the trainer moveset rules), while the Pokemon the
        // player gets keep one randomized set. The trainer set is made first from the original data, then the
        // player's set is made and written to the ROM.
        boolean separateTrainerLearnsets = randomizeLearnsets
                && (settings.isBetterBossTrainerMovesets() || settings.isBetterImportantTrainerMovesets()
                || settings.isBetterRegularTrainerMovesets());
        if (separateTrainerLearnsets) {
            Map<Integer, List<MoveLearnt>> originalLearnt = copyLearnsets(romHandler.getMovesLearnt());
            Map<Integer, List<Integer>> originalEggs = copyEggMoves(romHandler.getEggMoves());

            speciesMovesetRandomizer.randomizeMovesLearnt();
            speciesMovesetRandomizer.randomizeEggMoves();
            if (settings.isReorderDamagingMoves()) {
                speciesMovesetRandomizer.orderDamagingMovesByDamage();
            }
            var trainerLearnt = copyLearnsets(romHandler.getMovesLearnt());
            if (settings.getYaoSettings().isStoneEvolutionLearnsets()) {
                var expansion = speciesMovesetRandomizer.expandStoneEvolutionLearnsets(trainerLearnt, stoneLearnsetRoutes);
                trainerLearnt = expansion.learnsets();
                expansion.notes().forEach(settings.getYaoSettings()::addRunNote);
            }
            trainerMovesetRandomizer.setLearnsets(trainerLearnt,
                    copyEggMoves(romHandler.getEggMoves()));

            romHandler.setMovesLearnt(originalLearnt);
            romHandler.setEggMoves(originalEggs);
        }

        if (randomizeLearnsets) {
            speciesMovesetRandomizer.randomizeMovesLearnt();
            speciesMovesetRandomizer.randomizeEggMoves();
        }

        if (settings.isReorderDamagingMoves()) {
            speciesMovesetRandomizer.orderDamagingMovesByDamage();
        }
        if (settings.getYaoSettings().isStoneEvolutionLearnsets()
                && settings.getMovesetsMod() != Settings.MovesetsMod.METRONOME_ONLY) {
            com.uprfvx.random.yao.StoneEvolutionLearnsets.apply(romHandler,
                    speciesMovesetRandomizer.expandStoneEvolutionLearnsets(romHandler.getMovesLearnt(), stoneLearnsetRoutes))
                    .forEach(settings.getYaoSettings()::addRunNote);
        } else if (settings.getYaoSettings().isStoneEvolutionLearnsets()) {
            settings.getYaoSettings().addRunNote("Stone-evolution learnsets: skipped because Metronome-only mode takes priority.");
        }
    }

    private java.util.List<com.uprfvx.random.yao.StoneEvolutionLearnsets.Route> stoneLearnsetRoutes = java.util.List.of();

    private static Map<Integer, List<MoveLearnt>> copyLearnsets(Map<Integer, List<MoveLearnt>> source) {
        Map<Integer, List<MoveLearnt>> copy = new HashMap<>();
        for (Map.Entry<Integer, List<MoveLearnt>> e : source.entrySet()) {
            List<MoveLearnt> list = new ArrayList<>();
            for (MoveLearnt ml : e.getValue()) {
                list.add(new MoveLearnt(ml));
            }
            copy.put(e.getKey(), list);
        }
        return copy;
    }

    private static Map<Integer, List<Integer>> copyEggMoves(Map<Integer, List<Integer>> source) {
        if (source == null) {
            return null;
        }
        Map<Integer, List<Integer>> copy = new HashMap<>();
        for (Map.Entry<Integer, List<Integer>> e : source.entrySet()) {
            copy.put(e.getKey(), new ArrayList<>(e.getValue()));
        }
        return copy;
    }

    private void maybeRandomizeTMMoves() {
        if (!(settings.getMovesetsMod() == Settings.MovesetsMod.METRONOME_ONLY)
                && settings.getTmsMod() == Settings.TMsMod.RANDOM) {
            tmtMoveRandomizer.randomizeTMMoves();
        }
    }

    private void maybeRandomizeTMHMCompatibility() {
        // TM/HM compatibility
        // 1. Randomize TM/HM compatibility
        // 2. Ensure levelup move sanity
        // 3. Follow evolutions
        // 4. Full HM compatibility
        // 5. Copy to cosmetic forms

        switch (settings.getTmsHmsCompatibilityMod()) {
            case COMPLETELY_RANDOM:
            case RANDOM_PREFER_TYPE:
                tmhmtCompRandomizer.randomizeTMHMCompatibility();
                break;
            case FULL:
                tmhmtCompRandomizer.fullTMHMCompatibility();
        }

        if (settings.isTmLevelUpMoveSanity()) {
            tmhmtCompRandomizer.ensureTMCompatSanity();
            if (settings.isTmsFollowEvolutions()) {
                tmhmtCompRandomizer.ensureTMEvolutionSanity();
            }
        }

        if (settings.isFullHMCompat()) {
            tmhmtCompRandomizer.fullHMCompatibility();
        }

        // Copy TM/HM compatibility to cosmetic formes if it was changed at all
        if (tmhmtCompRandomizer.isTMHMChangesMade()) {
            tmhmtCompRandomizer.copyTMCompatibilityToCosmeticFormes();
        }
    }

    private void maybeRandomizeMoveTutorMoves() {
        if (romHandler.hasMoveTutors()) {
            if (!(settings.getMovesetsMod() == Settings.MovesetsMod.METRONOME_ONLY)
                    && settings.getMoveTutorMovesMod() == Settings.MoveTutorMovesMod.RANDOM) {
                tmtMoveRandomizer.randomizeMoveTutorMoves();
            }
        }
    }

    private void maybeRandomizeMoveTutorCompatibility() {
        if (romHandler.hasMoveTutors()) {
            // Move Tutor Compatibility
            // 1. Randomize MT compatibility
            // 2. Ensure levelup move sanity
            // 3. Follow evolutions
            // 4. Copy to cosmetic forms

            switch (settings.getMoveTutorsCompatibilityMod()) {
                case COMPLETELY_RANDOM:
                case RANDOM_PREFER_TYPE:
                    tmhmtCompRandomizer.randomizeMoveTutorCompatibility();
                    break;
                case FULL:
                    tmhmtCompRandomizer.fullMoveTutorCompatibility();
            }

            if (settings.isTutorLevelUpMoveSanity()) {
                tmhmtCompRandomizer.ensureMoveTutorCompatSanity();
                if (settings.isTutorFollowEvolutions()) {
                    tmhmtCompRandomizer.ensureMoveTutorEvolutionSanity();
                }
            }

            // Copy move tutor compatibility to cosmetic formes if it was changed at all
            if (tmhmtCompRandomizer.isTutorChangesMade()) {
                tmhmtCompRandomizer.copyMoveTutorCompatibilityToCosmeticFormes();
            }
        }
    }

    private void maybeRandomizeTrainerPokemon() {
        // Trainer Pokemon
        // 1. Modify levels first to get larger level variety if additional Pokemon are added in the next step
        // 2. Add extra Trainer Pokemon with level between lowest and highest original trainer Pokemon
        // 3. Set trainers to be double battles and add extra Pokemon if necessary
        // 4. Modify rivals to carry starters
        // 5. Randomize Trainer Pokemon (or evolve if not randomizing, i.e., UNCHANGED and no additional Pkmn)

        if (settings.isTrainersLevelModified()) {
            trainerPokeRandomizer.applyTrainerLevelModifier();
        }
        // Modified from FVX (24/10/2026): individual modifiers yield to the global percentage.
        maybeApplyGlobalLevelsToTrainers();

        boolean additionalPokemonAdded = settings.getAdditionalRegularTrainerPokemon() > 0
                || settings.getAdditionalImportantTrainerPokemon() > 0
                || settings.getAdditionalBossTrainerPokemon() > 0;
        if (additionalPokemonAdded) {
            trainerPokeRandomizer.addTrainerPokemon();
        }

        if (settings.getBattleStyle().isBattleStyleChanged()) {
            trainerPokeRandomizer.modifyBattleStyle();
        }
        maybeApplyBattleStyleRules();

        if ((settings.getTrainersMod() != Settings.TrainersMod.UNCHANGED
                || settings.getStartersMod() != Settings.StartersMod.UNCHANGED)
                && settings.isRivalCarriesStarterThroughout()) {
            trainerPokeRandomizer.makeRivalCarryStarter();
        }

        if (settings.getTrainersMod() != Settings.TrainersMod.UNCHANGED || additionalPokemonAdded) {
            trainerPokeRandomizer.randomizeTrainerPokes();
        }
        // modified from FVX (19/10/2026): validate final teams, including preserved rival and extra slots.
        if (settings.isTrainersEvolveTheirPokemon()) {
            trainerPokeRandomizer.evolveTrainerPokemonAsFarAsLegal();
        }
    }

    private void maybeRandomizeTrainerMovesets() {
        if (settings.isBetterBossTrainerMovesets()
                || settings.isBetterImportantTrainerMovesets()
                || settings.isBetterRegularTrainerMovesets()) {
            trainerMovesetRandomizer.randomizeTrainerMovesets();
        }
    }

    private void maybeFixTrainerZCrystals() {
        // if earlier randomization could have led to unusable Z-crystals, fix them to something usable here
        if (speciesMovesetRandomizer.isChangesMade() || trainerPokeRandomizer.isChangesMade()
                || trainerMovesetRandomizer.isChangesMade()) {
            trainerPokeRandomizer.randomUsableZCrystals();
        }
    }

    private void maybeRandomizeTrainerHeldItems() {
        if (settings.isRandomizeHeldItemsForBossTrainerPokemon()
                || settings.isRandomizeHeldItemsForImportantTrainerPokemon()
                || settings.isRandomizeHeldItemsForRegularTrainerPokemon()) {
            trainerPokeRandomizer.randomizeTrainerHeldItems();
        }
    }

    /** Added for YAO (13/10/2026): limits the battle items trainers carry, see {@link com.uprfvx.random.yao.TrainerBattleItemRules}. */
    private void maybeApplyTrainerBattleItemRules() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (yao.getTrainerItemMode() != com.uprfvx.random.yao.YaoSettings.TrainerItemMode.TIERED) {
            return;
        }
        if (!romHandler.canChangeTrainerBattleItems()) {
            return; // Gen 1 and 2 keep the game's own item logic, nothing to note
        }
        try {
            for (String note : com.uprfvx.random.yao.TrainerBattleItemRules.apply(romHandler.getTrainers(),
                    yao.isRegularTrainersKeepItems(), romHandler.generationOfPokemon(), romHandler.getROMType())) {
                yao.addRunNote(note);
            }
        } catch (RuntimeException e) {
            yao.addRunNote("Trainer battle item rules could not be applied (" + e + ").");
        }
    }

    /** Modified from YAO (12/10/2026): chance-based double/triple/rotation battles, see {@link com.uprfvx.random.yao.BattleStyleRules}. */
    private void maybeApplyBattleStyleRules() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (yao.getBattleStyleRules().isEmpty()) {
            return;
        }
        try {
            boolean protectGauntlets = yao.getGauntletMode() != com.uprfvx.random.yao.YaoSettings.GauntletMode.OFF;
            for (String note : com.uprfvx.random.yao.BattleStyleRules.apply(romHandler.getTrainers(),
                    yao.getBattleStyleRules(), romHandler.generationOfPokemon(), romHandler.getROMType(),
                    randomSource.getNonCosmetic(), protectGauntlets)) {
                yao.addRunNote(note);
            }
            romHandler.makeDoubleBattleModePossible();
        } catch (RuntimeException e) {
            yao.addRunNote("Battle style rules could not be applied (" + e + ").");
        }
    }

    /** Modified from YAO (10/10/2026): the last Pokemon of trainers is a Mega, see {@link com.uprfvx.random.yao.MegaFinaleApplier}. */
    private void maybeApplyMegaFinale() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (yao.isDisableEnemyMegas()) {
            if (yao.isMegaFinaleOn()) {
                yao.addRunNote("Mega finale: skipped because enemy Mega Evolutions are disabled.");
            }
            return;
        }
        if (!yao.isMegaFinaleOn()) {
            return;
        }
        if (!romHandler.hasMegaEvolutions()) {
            yao.addRunNote("Mega finale: NOT applied. This game has no Mega Evolutions for trainers to use.");
            return;
        }
        try {
            var selection = yao.getMegaFinaleSelection();
            if (yao.isMegaNormalPoint()) {
                int threshold = com.uprfvx.random.yao.NormalMegaPoint.level(romHandler.generationOfPokemon(),
                        romHandler.getROMType(),settings);
                if (threshold == 0) {
                    yao.addRunNote("Mega finale: NOT applied. No normal-point level is defined for this game.");
                    return;
                }
                selection = new com.uprfvx.random.yao.MegaFinaleApplier.Selection(selection.gymLeaders(),
                        selection.league(),selection.evilBosses(),selection.otherBosses(),selection.everyone(),threshold);
                yao.addRunNote("NPC Mega start: normal point (Lv " + threshold + "), using current trainer/global level modifiers.");
            }
            for (String note : com.uprfvx.random.yao.MegaFinaleApplier.apply(romHandler.getTrainers(),
                    romHandler.getMegaEvolutions(), selection, yao.isMegaFinaleReplace(),
                    romHandler.generationOfPokemon(), romHandler.getROMType(),
                    randomSource.getNonCosmetic())) {
                yao.addRunNote(note);
            }
        } catch (RuntimeException e) {
            yao.addRunNote("Mega finale could not be applied (" + e + ").");
        }
    }

    /** Added (13/12/2026): strips all Mega Stones from enemy trainers when disableEnemyMegas is enabled. */
    private void maybeDisableEnemyMegas() {
        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        if (!yao.isDisableEnemyMegas() || !romHandler.hasMegaEvolutions()) {
            return;
        }
        try {
            yao.addRunNote(com.uprfvx.random.yao.MegaFinaleApplier.disableAll(
                    romHandler.getTrainers(), romHandler.getMegaEvolutions()));
        } catch (RuntimeException e) {
            yao.addRunNote("Could not disable enemy Mega Evolutions (" + e + ").");
        }
    }

    private void maybeRandomizeTrainerNames() {
        if (romHandler.canChangeTrainerText()) {
            if (settings.isRandomizeTrainerClassNames()) {
                trainerNameRandomizer.randomizeTrainerClassNames();
            }

            if (settings.isRandomizeTrainerNames()) {
                trainerNameRandomizer.randomizeTrainerNames();
            }
            // modified from FVX (15/10/2026): name warnings (missing lists for the game language...) go to the log
            for (String warning : trainerNameRandomizer.getWarnings()) {
                settings.getYaoSettings().addRunNote(warning);
            }
        }
    }

    private void maybeRandomizeStaticPokemon() {
        if (romHandler.canChangeStaticPokemon()) {
            if (settings.getStaticPokemonMod() != Settings.StaticPokemonMod.UNCHANGED) { // Legendary for L
                staticPokeRandomizer.randomizeStaticPokemon();
            } else if (settings.isStaticLevelModified()) {
                staticPokeRandomizer.onlyChangeStaticLevels();
            }
        }
    }

    private void maybeRandomizeTotemPokemon() {
        if (romHandler.hasTotemPokemon()) {
            if (settings.getTotemPokemonMod() != Settings.TotemPokemonMod.UNCHANGED ||
                    settings.getAllyPokemonMod() != Settings.AllyPokemonMod.UNCHANGED ||
                    settings.getAuraMod() != Settings.AuraMod.UNCHANGED ||
                    settings.isRandomizeTotemHeldItems() ||
                    settings.isTotemLevelsModified()) {

                staticPokeRandomizer.randomizeTotemPokemon();
            }
        }
    }

    private void maybeRandomizeWildPokemon() {
        if (settings.isUseMinimumCatchRate()) {
            wildEncounterRandomizer.changeCatchRates();
        }

        if (settings.isRandomizeWildPokemon() || settings.isWildLevelsModified()) {
            wildEncounterRandomizer.randomizeEncounters();
        }
    }

    private void maybeRandomizeInGameTrades() {
        switch (settings.getInGameTradesMod()) {
            case RANDOMIZE_GIVEN:
            case RANDOMIZE_GIVEN_AND_REQUESTED:
                tradeRandomizer.randomizeIngameTrades();
        }
        // modified from FVX (19/10/2026): offer requirements are independent of reward randomization.
        if (settings.getYaoSettings().isTradeAnyPokemon()) {
            try {
                var result = romHandler.applyAnySpeciesInGameTrades();
                if (result.applied()) settings.getYaoSettings().addRunNote(result.message());
                else settings.getYaoSettings().addWarning(result.message());
            } catch (RuntimeException e) {
                settings.getYaoSettings().addWarning("Any-Pokemon in-game trades could not be applied: " + e.getMessage());
            }
        }
    }

    private void maybeRandomizeFieldItems() {
        switch (settings.getFieldItemsMod()) {
            case SHUFFLE:
            case RANDOM:
            case RANDOM_EVEN:
                itemRandomizer.randomizeFieldItems();
                break;
            default:
                // Added for YAO (15/10/2026, Phase 21): the TM scope can randomize the TMs on the floor even
                // when the field item setting leaves everything else unchanged.
                if (settings.getYaoSettings().getTmScope().randomizesFloor()) {
                    itemRandomizer.randomizeFieldItems();
                }
        }
    }

    private void maybeRandomizeShops() {
        // Modified from FVX (10/10/2026): protected items (the basics and any chosen) keep their original slots.
        java.util.Set<Integer> protectedIds = settings.getYaoSettings().effectiveProtectedShopItems();
        boolean randomizing = settings.getShopItemsMod() != Settings.ShopItemsMod.UNCHANGED;
        java.util.List<com.uprfvx.romio.gamedata.Shop> shopsBefore = null;
        if (randomizing && !protectedIds.isEmpty()) {
            try {
                shopsBefore = itemRandomizer.snapshotShops();
            } catch (RuntimeException e) {
                settings.getYaoSettings().addRunNote("Protected shop items could not be applied (" + e + ").");
            }
        }
        if (randomizing && !itemRandomizer.hasRandomizableShops()) {
            settings.getYaoSettings().addRunNote("This game has no shop that shop randomization may change (the regular shops are never "
                    + "randomized), so the shop randomization option did nothing.");
        }
        switch (settings.getShopItemsMod()) {
            case SHUFFLE:
                itemRandomizer.shuffleShopItems();
                break;
            case RANDOM:
                itemRandomizer.randomizeShopItems();
                break;
            default:
                // Added for YAO (15/10/2026, Phase 21): TMs sold in shops, whatever the shop setting says.
                if (settings.getYaoSettings().getTmScope().randomizesShops()) {
                    itemRandomizer.randomizeShopTMsOnly();
                }
        }
        if (shopsBefore != null) {
            try {
                int restored = itemRandomizer.restoreProtectedShopItems(shopsBefore, protectedIds);
                settings.getYaoSettings().addRunNote("Protected shop items: " + restored
                        + " shop slot(s) kept their original item (" + protectedIds.size() + " protected item types).");
            } catch (RuntimeException e) {
                settings.getYaoSettings().addRunNote("Protected shop items could not be applied (" + e + ").");
            }
        }
        if (settings.isBalanceShopPrices()) {
            romHandler.setBalancedShopPrices();
        }
        if (settings.isAddCheapRareCandiesToShops()) {
            itemRandomizer.addCheapRareCandiesToShops();
        }
        // Modified from FVX (10/10/2026): custom shop items are added last so that shop randomization cannot remove them.
        if (!settings.getYaoSettings().getCustomShopItems().isEmpty()) {
            itemRandomizer.addCustomItemsToShops(settings.getYaoSettings().getCustomShopItems());
        }
    }

    private void maybeRandomizePickupItems() {
        if (settings.getPickupItemsMod() == Settings.PickupItemsMod.RANDOM) {
            itemRandomizer.randomizePickupItems();
        }
    }

    private void maybeRandomizePokemonPalettes() {
        if (settings.getPokemonPalettesMod() == Settings.PokemonPalettesMod.RANDOM) {
            // Modified from FVX (10/10/2026): games without palette support have no palette randomizer. The option
            // can still arrive through a settings file or string, and used to crash the randomization.
            if (paletteRandomizer == null) {
                settings.getYaoSettings().addRunNote("Pokemon palette randomization is not available for this game "
                        + "and was skipped.");
                return;
            }
            paletteRandomizer.randomizePokemonPalettes();
        }
    }

    private void maybeRandomizeIntroPokemon() {
        if (settings.isRandomizeIntroMon()) {
            introPokeRandomizer.randomizeIntroPokemon();
        }
    }
}
