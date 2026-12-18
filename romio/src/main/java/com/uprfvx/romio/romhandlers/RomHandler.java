package com.uprfvx.romio.romhandlers;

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

import com.uprfvx.romio.MiscTweak;
import com.uprfvx.romio.constants.ItemIDs;
import com.uprfvx.romio.gamedata.*;
import com.uprfvx.romio.graphics.packs.CustomPlayerGraphics;
import com.uprfvx.romio.services.RestrictedSpeciesService;
import com.uprfvx.romio.services.TypeService;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.PrintStream;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Responsible for direct handling a Rom/game file, and the data therein.
 * <br><br>
 * After a Rom has been loaded with {@link #loadRom(String)}, a number of data types reflecting the contents of the
 * Rom can be acquired through getters (e.g. {@link #getSpecies()}, {@link #getStarters()}, {@link #getTrainers()}).
 * Most of the corresponding data also have setters which update the contents of the Rom (e.g.
 * {@link #setStarters(List)}), but some (most notably the {@link Species} data from
 * {@link #getSpecies()}) are instead updated simply by editing the object returned by the setter.
 * An edited Rom can be saved with {@link #saveRom(String, long, boolean)}.
 * <br><br>
 * Some methods giving extra context to the main data are also provided (e.g. {@link #hasRivalFinalBattle()},
 * {@link #hasPhysicalSpecialSplit()}, {@link #abilitiesPerSpecies()}).
 * <br><br>
 * Though given a Rom, the RomHandler might not be able to get/set all kinds of data. Either because the Rom itself
 * does not support the data type (there are no Starter held items in Red), or because the RomHandler itself does not
 * implement it. For these non-universal data types, boolean methods are provided to report which ones are supported
 * (e.g. {@link #supportsStarterHeldItems()}, {@link #hasShopSupport()}, {@link #canChangeStaticPokemon()}).
 * <br><br>
 * Finally, the RomHandler is responsible for giving general info about the Rom (e.g. {@link #getROMName()},
 * {@link #getROMType()}, {@link #printRomDiagnostics(PrintStream)}), and the loading process (e.g.
 * {@link #loadedFilename()}, {@link #hasGameUpdateLoaded()}).
 * <br><br>
 * <b>NOTE</b>: the RomHandler may use resources, which need to be manually closed. See {@link #getResourceLifetime()}
 * and {@link #closeResources()}.
 */
public interface RomHandler {

    abstract class Factory {
        public abstract RomHandler create();

        public abstract boolean isLoadable(String filename);
    }

    // =======================
    // Basic load/save methods
    // =======================

    boolean loadRom(String filename);

    boolean saveRom(String filename, long seed, boolean saveAsDirectory);

    String loadedFilename();

    // =============================================================
    // Methods relating to game updates for the 3DS and Switch games
    // =============================================================

    boolean hasGameUpdateLoaded();

    boolean loadGameUpdate(String filename);

    void removeGameUpdate();

    String getGameUpdateVersion();

    // ========================
    // Speedchoice save methods
    // ========================

    boolean shouldWriteCheckValue();

    void writeCheckValue(int checkValue);

    // ====================================
    // Methods related to resource handling
    // ====================================

    /**
     * Represents how long the resources of this need to be open for/when to close them.
     * <dl>
     *     <dt><code>NONE</code></dt><dd>The resources do not need to be manually closed.</dd>
     *     <dt><code>LOAD_ONLY</code></dt><dd>The resources are only needed during loading, but need to be manually closed after.</dd>
     *     <dt><code>SAME_AS_ROMHANDLER</code></dt><dd>The resources need to be open as long as this RomHandler is used.</dd>
     * </dl>
     */
    // TODO: is there a reason to have LOAD_ONLY? And thus this as an enum instead of a boolean? Couldn't it just auto-close?
    enum ResourceLifetime {
        NONE, LOAD_ONLY, SAME_AS_ROMHANDLER
    }

    /**
     * Returns the {@link ResourceLifetime} which applies to this RomHandler.
     * This value should never change for a given RomHandler.<br>
     * Should be used with {@link #closeResources()}.
     */
    ResourceLifetime getResourceLifetime();

    /**
     * Closes all resources. Should be used with {@link #getResourceLifetime()};
     * @throws UnsupportedOperationException if resource lifetime is {@link ResourceLifetime#NONE}.
     * @throws IOException if closing the resources goes badly.
     */
    void closeResources() throws IOException;

    // ===========
    // Log methods
    // ===========

    void printRomDiagnostics(PrintStream logStream);

    /**
     * Returns whether the Rom is valid/has correct checksums, and logs relevant information.
     * If logStream is null, nothing is logged.
     */
    boolean isRomValid(PrintStream logStream);

    /**
     * Added for YAO (24/11/2026): ability IDs that may be written to this ROM's species records, or null to use
     * the default range 1..{@link #highestAbilityIndex()}. Expanded hacks can carry more ability names than the
     * one-byte personal field can address; this returns only IDs the ROM itself can route, with placeholder ids
     * excluded. When it is non-null it is the authoritative pool and every id in it is storable.
     */
    default java.util.List<Integer> getRandomizableAbilityIds() {
        return null;
    }

    /**
     * Added for YAO (24/11/2026): a one-line description of the ability evidence catalog for the run log, or
     * null when this ROM has no audited catalog. Naming an id or finding a native reference to it is not proof
     * that its runtime effect works; the summary says so explicitly.
     */
    default String abilityCatalogSummary() {
        return null;
    }

    /**
     * Added for YAO (24/11/2026): true when this move's effect id is one the retail move table describes, so the
     * randomizer may write the effect-dependent bytes of its record and regenerate its description. False only on
     * the verified hack, for a move whose effect the ROM carries beyond the retail range, where those bytes belong
     * to the ROM's own effect sequence.
     */
    default boolean isRetailMoveEffect(Move move) {
        return true;
    }

    /**
     * Added for YAO (24/11/2026): true when the loaded ROM keeps the retail record formats but carries more species,
     * forms or moves than the retail game, so a few layout-specific features are unsafe. Identified from the data
     * itself, never from the title ID (an expanded hack can share the retail title ID).
     */
    default boolean isExpandedDataLayout() {
        return false;
    }

    /**
     * Added for YAO (24/11/2026): true when a species' ability slots must keep their original values because the
     * game's gimmick depends on them. The default preserves every Wonder Guard holder, which is the retail rule;
     * an expanded hack that uses Wonder Guard as a placeholder can override this per species.
     */
    default boolean preserveAbilitySlots(com.uprfvx.romio.gamedata.Species species) {
        return species.getAbility1() == com.uprfvx.romio.constants.AbilityIDs.wonderGuard
                || species.getAbility2() == com.uprfvx.romio.constants.AbilityIDs.wonderGuard
                || species.getAbility3() == com.uprfvx.romio.constants.AbilityIDs.wonderGuard;
    }

    /**
     * Added for YAO (24/11/2026): tells the handler that an option changed the in-memory evolution model, so the
     * evolution archive (and any native code tied to it) has to be written. Without it a save leaves the original
     * evolution rows exactly as they are.
     */
    default void markEvolutionDataChanged() {
    }

    /**
     * Added for YAO (24/11/2026): species numbers that must never be chosen for a new slot on this ROM because the
     * game freezes with them (resolved by name from the ROM for UltraSol Nexus). Retained original slots are not
     * affected, only new random selections.
     */
    default java.util.Set<Integer> getSpeciesExcludedFromRandomization() {
        return java.util.Collections.emptySet();
    }

    /** Modified from FVX (19/10/2026): availability of accepting any non-egg species in NPC trades. */
    default FeatureAvailability checkAnySpeciesInGameTrades() {
        return FeatureAvailability.no("Accepting any species in NPC trades is not supported for this game's layout yet.");
    }

    /**
     * Added (14/12/2026): Replaces scripted NPC gift items whose item ID is in {@code targetItemIds}
     * in-place with an item ID supplied by {@code replacementSupplier}. Returns how many scripted gifts changed.
     */
    default int replaceScriptedGiftItems(java.util.Set<Integer> targetItemIds,
                                         java.util.function.IntSupplier replacementSupplier) {
        return 0;
    }

    /** Modified from FVX (23/10/2026): player access is separate from adding NPC Mega stones. */
    /** Added 23/10/2026: strict progression caps, including EXP and Rare Candy. */
    default FeatureAvailability checkHardLevelCaps() {
        return FeatureAvailability.no("Strict level-cap enforcement has not been verified for this game layout.");
    }
    default PatchResult applyHardLevelCaps() { return PatchResult.notApplied(checkHardLevelCaps().reason()); }
    default boolean isHardLevelCapsEnabled() { return false; }

    record EarlyMegaMilestone(String id, String label) {}

    default FeatureAvailability checkEarlyPlayerMega() {
        return FeatureAvailability.no("This game has no verified early player Mega patch.");
    }

    default List<EarlyMegaMilestone> getEarlyPlayerMegaMilestones() {
        return checkEarlyPlayerMega().available()
                ? List.of(new EarlyMegaMilestone("start", "From the start"))
                : List.of();
    }

    default PatchResult applyEarlyPlayerMega() {
        return PatchResult.notApplied(checkEarlyPlayerMega().reason());
    }

    default PatchResult applyEarlyPlayerMega(String milestoneId) {
        return applyEarlyPlayerMega();
    }

    /** Applies only after reward randomization. Unsupported layouts remain unchanged. */
    default PatchResult applyAnySpeciesInGameTrades() {
        return PatchResult.notApplied("Accepting any species in NPC trades is not supported for this game yet.");
    }

    /** Whether the loaded game's trade acceptance was actually changed successfully. */
    default boolean isAnySpeciesInGameTradeEnabled() { return false; }

    /**
     * Whether {@link #applyCentersSkipFainted()} can work with the loaded game. Does not change anything.
     * Modified from FVX (10/10/2026).
     */
    default FeatureAvailability checkCentersSkipFainted() {
        return FeatureAvailability.no("Pokemon Centers that do not revive fainted Pokemon are not available for this "
                + "game yet.");
    }

    /**
     * Makes healing the party (Pokemon Centers, whiting out) skip fainted Pokemon. Modified from FVX (10/10/2026).
     * Never throws because of the game's data: a game that cannot take it says why and is left unchanged.
     */
    default PatchResult applyCentersSkipFainted() {
        return PatchResult.notApplied("Pokemon Centers that do not revive fainted Pokemon are not available for this "
                + "game yet.");
    }

    /**
     * Whether {@link #applyShinyChance(double)} can work with the loaded game. Does not change anything.
     * Modified from FVX (10/10/2026).
     */
    default FeatureAvailability checkShinyChance() {
        return FeatureAvailability.no("An adjustable shiny chance is not available for this game yet.");
    }

    /**
     * Makes the given percentage (0 to 100, decimals allowed) of all Pokemon in the game shiny. Modified from FVX
     * (10/10/2026). The default does nothing and says so; games that support it override this. Never throws because
     * of the game's data: if the game cannot be patched the result explains why and the ROM is left unchanged.
     */
    default PatchResult applyShinyChance(double percent) {
        return PatchResult.unsupported();
    }

    /**
     * Whether {@link #applyEggBoxes(List)} can work with the loaded game. Does not change anything.
     * Modified from FVX (10/10/2026).
     */
    default FeatureAvailability checkEggBoxes() {
        return FeatureAvailability.no("The egg box is not available for this game yet.");
    }

    /**
     * Makes the game hand over these eggs (species of the game, in order). Modified from FVX (10/10/2026). Never throws
     * because of the game's data: a game that cannot take it says why and is left unchanged.
     */
    default PatchResult applyEggBoxes(List<Species> eggs) {
        return PatchResult.notApplied("The egg box is not available for this game yet.");
    }

    /**
     * Whether the walking sprites of the player can be exported and replaced in the loaded game. Does not change
     * anything. Modified from FVX (10/10/2026).
     */
    default FeatureAvailability checkPlayerSprites() {
        return FeatureAvailability.no("Replacing the player's sprites is not available for this game yet.");
    }

    /** The walking sprite sheet of the player (male or female character) as an image, or null if not available. */
    default java.awt.image.BufferedImage exportPlayerSprites(boolean female) {
        return null;
    }

    /**
     * Replaces the walking sprites of the player with the given sheets (a null sheet leaves that character alone).
     * Never throws because of the images: the result says what happened.
     */
    default PatchResult applyPlayerSprites(java.awt.image.BufferedImage male, java.awt.image.BufferedImage female) {
        return PatchResult.notApplied("Replacing the player's sprites is not available for this game yet.");
    }

    /**
     * Describes how this ROM differs from a retail dump, and which options that may affect.
     * Modified from FVX (10/10/2026). The default only knows whether the ROM is valid or not;
     * handlers that keep per-component checksums override it with a detailed report.
     */
    default RomIntegrityReport getIntegrityReport() {
        return isRomValid(null) ? RomIntegrityReport.clean(generationOfPokemon())
                : RomIntegrityReport.wholeRom(generationOfPokemon(), -1, 0);
    }

    // ======================================================
    // Methods for retrieving a list of Species objects.
    // Note that for many of these lists, index 0 is null.
    // Instead, you use index on the species' National Dex ID
    // ======================================================

    List<Species> getSpecies();

    /**
     * Only made public for testing. Do NOT use otherwise!
     */
    void loadSpeciesStats();

    List<Species> getSpeciesInclFormes();

    SpeciesSet getAltFormes();
    
    SpeciesSet getSpeciesSet();
    
    SpeciesSet getSpeciesSetInclFormes();

    SpeciesSet getMegaEvolutions();

    SpeciesSet getIrregularFormes();

    int getHighestEvoLvl();

    RestrictedSpeciesService getRestrictedSpeciesService();

    /**
     * Only made public for testing. Do NOT use otherwise!
     */
    void saveSpeciesStats();

    // ==================================
    // Methods to set up Gen Restrictions
    // ==================================

    /**
     * When using {@link RestrictedSpeciesService} to restrict which Pokémon
     * may appear, we want to prevent allowed Pokémon from evolving (or breeding)
     * into ones that are not. This does that.
     */
    void removeEvosForPokemonPool();

    // ===============
    // Starter Pokemon
    // ===============

    List<Species> getStarters();

    boolean setStarters(List<Species> newStarters);

    boolean hasStarterAltFormes();

    int starterCount();

    boolean hasStarterTypeTriangleSupport();

    boolean supportsStarterHeldItems();

    List<Item> getStarterHeldItems();

    void setStarterHeldItems(List<Item> items);

    /**
     * If the assigned starters have been chosen according to a new type triangle,
     * sets the types of this triangle so that other aspects of the game can be changed to match.
     * @param triangle The three types chosen, in the same order as the starters.
     */
    void setStarterTypeTriangle(List<Type> triangle);

    /**
     * Gets an unmodifiable copy of the starter type triangle in use.
     * If no type triangle has been set, returns FIRE_WATER_GRASS,
     * even if the starters have been changed from those types.
     * @return The three types chosen, in the same order as the starters.
     */
    List<Type> getStarterTypeTriangle();

    /**
     * Returns true if a custom type triangle has been set, false otherwise.
     */
    boolean isTypeTriangleChanged();

    /**
     * Returns the standard type triangle (Fire, Water, Grass) in the order used by this game.
     * @return The standard type triangle in the correct order.
     */
    List<Type> getStandardTypeTriangle();

    // =================
    // Pokemon Abilities
    // =================

    int abilitiesPerSpecies();

    /**
     * The highest ability id this ROM can hold, <em>inclusive</em>. Consumers that draw a random id must use
     * {@code nextInt(highestAbilityIndex()) + 1} or, preferably, {@link #getRandomizableAbilityIds()}; consumers
     * that enumerate ids must loop with {@code id <= highestAbilityIndex()}. The two conventions were mixed up
     * before 24/11/2026, which skipped the highest id in the log and offered one id too many on expanded layouts.
     */
    int highestAbilityIndex();

    String abilityName(int number);

    /** Added for YAO (03/12/2026): localized ability description from the ROM, or empty string if unavailable. */
    default String abilityDescription(int number) {
        return "";
    }

    Map<Integer,List<Integer>> getAbilityVariations();

    List<Integer> getUselessAbilities();

    int getAbilityForTrainerPokemon(TrainerPokemon tp);

    /**
     * Returns true if {@link TrainerPokemon} in this game always use ability 1.
     */
    boolean isTrainerPokemonAlwaysUseAbility1();

    /**
     * In some games, when alt formes are used as {@link TrainerPokemon},
     * they don't use their own abilities but those of their base forme.<br>
     * Returns true if that is the case for this game.
     */
    boolean isTrainerPokemonUseBaseFormeAbilities();

    boolean hasMegaEvolutions();

    // ============
    // Wild Pokemon
    // ============

    List<EncounterArea> getEncounters(boolean useTimeOfDay);

    /**
     * Returns a list identical to {@link #getEncounters(boolean)}, except it is sorted according to when in the game
     * the player is expected to go to the location of each {@link EncounterArea}.<br>
     * E.g. {@link EncounterArea}s at early routes come early, and victory road and post-game locations ones are at
     * the end.<br>
     * (if the order has been implemented; the default implementation does not sort)
     */
    List<EncounterArea> getSortedEncounters(boolean useTimeOfDay);

    /**
     *
     * @param useTimeOfDay
     * @return A new SpeciesSet containing all wild Species found in the main game.
     */
    SpeciesSet getMainGameWildPokemonSpecies(boolean useTimeOfDay);

    void setEncounters(boolean useTimeOfDay, List<EncounterArea> encounters);

    default boolean hasEncounterLocations() {
        return false;
    }

    default boolean hasMapIndices() {
        return false;
    }

    boolean hasTimeBasedEncounters();

    boolean hasWildAltFormes();

    SpeciesSet getBannedForWildEncounters();

    /**
     * Returns whether the game supports wild encounters having guaranteed held items.
     */
    boolean hasGuaranteedWildHeldItems();

    /**
     * Returns whether the game supports wild encounters having (rare) held items in dark grass only.
     */
    boolean hasDarkGrassHeldItems();

    void enableGuaranteedPokemonCatching();

    // ===============
    // Trainer Pokemon
    // ===============

    List<Trainer> getTrainers();

    /** Locations backed by map-event references, keyed by trainer ID. Unknown/event-only battles may be absent. */
    default Map<Integer, List<TrainerLocation>> getTrainerLocations() {
        return Map.of();
    }

    /**
     * Only made public for testing. Do NOT use otherwise!
     */
    void loadTrainers();

    List<Integer> getMainPlaythroughTrainers();

    /**
     * Returns a list of the indices (in the main trainer list via {@link #getTrainers()}) of the trainers
     * consisting of the non-rematch Elite 4 challenge, including the Champion (or Ghetsis in BW1). <br>
     * If isChallengeMode is true, it returns the indexes for the Challenge Mode e4+champion (only in BW2).
     */
    List<Integer> getEliteFourTrainers(boolean isChallengeMode);

    Map<String, Type> getGymAndEliteTypeThemes();

    /**
     * Only made public for testing. Do NOT use otherwise!
     */
    void saveTrainers();

    boolean canGiveCustomMovesetsToBossTrainers();

    boolean canGiveCustomMovesetsToImportantTrainers();

    boolean canGiveCustomMovesetsToRegularTrainers();

    boolean canAddPokemonToBossTrainers();

    boolean canAddPokemonToImportantTrainers();

    boolean canAddPokemonToRegularTrainers();

    /** Added for YAO (13/10/2026): whether {@link Trainer#getBattleItems()} is read and written for this game. */
    boolean canChangeTrainerBattleItems();

    boolean canAddHeldItemsToBossTrainers();

    boolean canAddHeldItemsToImportantTrainers();

    boolean canAddHeldItemsToRegularTrainers();

    /**
     * Returns a {@link List} of {@link Item}s that would be sensible/good for a {@link TrainerPokemon} to hold.
     * The List allows duplication of Items to make them more likely when chosen at random.
     */
    List<Item> getSensibleHeldItemsFor(TrainerPokemon tp, boolean consumableOnly, List<Move> moves, int[] pokeMoves);

    Set<Item> getAllConsumableHeldItems();

    Set<Item> getAllHeldItems();

    boolean hasRivalFinalBattle();

    void makeDoubleBattleModePossible();

    // =========
    // Move Data
    // =========

    /**
     * Only made public for testing. Do NOT use otherwise!
     */
    void loadMoves();

    /**
     * Only made public for testing. Do NOT use otherwise!
     */
    void saveMoves();

    // Modified from FVX 15/10/2026: YAO move modifier (Phase 14) persistence API.

    /**
     * Which {@link Move} fields this game's {@link #saveMoves()} can write back to the ROM.
     * Never null; {@link MoveEditCapabilities#NONE} when move editing is not supported.
     */
    MoveEditCapabilities getMoveEditCapabilities();

    /**
     * A copy of the given move exactly as it was loaded from the ROM, before any edit, or null when
     * there is no such move. Changing the returned object has no effect.
     */
    Move getMoveAsLoaded(int moveNumber);

    /**
     * Dry run of {@link #saveMoves()}: works out how every edited move would be written, without
     * touching the ROM data, and returns one human readable warning per value that was clamped, could
     * not be stored, or changed another field that shares its byte. Empty when every edit can be
     * stored exactly. Never throws.
     */
    List<String> checkMoveEdits();

    /** The warnings produced by the last {@link #saveMoves()} call (same format as {@link #checkMoveEdits()}). */
    List<String> getLastMoveSaveWarnings();

    boolean hasPhysicalSpecialSplit();

    // return all the moves valid in this game.
    List<Move> getMoves();

    int getPerfectAccuracy();

    /**
     * Returns the maximum length of a move name in this ROM.
     */
    int getMaxMoveNameLength();

    // ================
    // Pokemon Movesets
    // ================

    Map<Integer, List<MoveLearnt>> getMovesLearnt();

    void setMovesLearnt(Map<Integer, List<MoveLearnt>> movesets);

    /** Modified from FVX (23/10/2026): optional learnset expansion must fail without losing other settings. */
    default PatchResult trySetMovesLearnt(Map<Integer, List<MoveLearnt>> movesets) {
        Map<Integer, List<MoveLearnt>> before = getMovesLearnt();
        try {
            setMovesLearnt(movesets);
            return PatchResult.applied("Level-up learnsets written.");
        } catch (RuntimeException failure) {
            setMovesLearnt(before);
            return PatchResult.notApplied("Learnset expansion was rolled back: " + failure.getMessage());
        }
    }

    List<Integer> getMovesBannedFromLevelup();

    Map<Integer, List<Integer>> getEggMoves();

    void setEggMoves(Map<Integer, List<Integer>> eggMoves);

    boolean supportsFourStartingMoves();

    /**
     * Get the 4 moves known by a Species at a particular level.
     *
     * @param pkmn Species to get moves for.
     * @param movesets Map of Species indices mapped to movesets.
     * @param level Level to get at.
     * @return Array with move indices.
     */
    int[] getMovesAtLevel(Species pkmn, Map<Integer, List<MoveLearnt>> movesets, int level);


        // ==============
    // Static Pokemon
    // ==============

    List<StaticEncounter> getStaticPokemon();

    boolean setStaticPokemon(List<StaticEncounter> staticPokemon);

    boolean canChangeStaticPokemon();

    boolean hasStaticAltFormes();

    SpeciesSet getBannedForStaticPokemon();

    boolean forceSwapStaticMegaEvos();

    boolean hasMainGameLegendaries();

    List<Integer> getMainGameLegendaries();

    List<Integer> getSpecialMusicStatics();

    void applyCorrectStaticMusic(Map<Integer,Integer> specialMusicStaticChanges);

    boolean hasStaticMusicFix();

    // =============
    // Totem Pokemon
    // =============

    boolean hasTotemPokemon();

    List<TotemPokemon> getTotemPokemon();

    void setTotemPokemon(List<TotemPokemon> totemPokemon);

    // =========
    // TMs & HMs
    // =========

    List<Integer> getTMMoves();

    List<Integer> getHMMoves();

    void setTMMoves(List<Integer> moveIndexes);

    // ======================================================
    // In-game move descriptions. Modified from FVX (15/10/2026).
    // See MoveDescriptionText for the language codes and text helpers.
    // ======================================================

    /**
     * Lowercase ISO codes of the text languages this ROM carries move descriptions for, primary language first, e.g.
     * ["en"], ["es"], ["en","fr","it","de","es","ja","ko"]. Empty when the game stores none (Gen 1, Gen 2).
     */
    List<String> getMoveDescriptionLanguages();

    /**
     * Loaded (current) description of every move for one language, indexed by move number (index 0 is an empty
     * string), with in-game line breaks collapsed to single spaces. Null if the language is not available.
     */
    List<String> getMoveDescriptions(String language);

    /**
     * How many characters of flat text fit the description box of this game and language: the box width in
     * characters times its number of lines. Text this long can still fail to fit when words wrap badly, so callers
     * should check the result of {@link #setMoveDescriptions(String, Map)}. 0 if the language is not available.
     */
    int maxMoveDescriptionLength(String language);

    /**
     * Replaces the descriptions of the given moves (key = move number, value = flat text without line breaks) in
     * that language. The handler wraps the text into the game's line width and line count, applies the right control
     * codes and stores it, and also refreshes the TM/HM item descriptions that mirror those moves so the bag matches
     * (also after a later {@link #setTMMoves(List)}). Characters the game cannot encode fall back to their unaccented
     * letter or are dropped. Entries that cannot be written (too long, no free space, unknown move) are skipped,
     * never thrown. Returns the set of move numbers actually written.
     */
    Set<Integer> setMoveDescriptions(String language, Map<Integer, String> descriptionsByMoveNumber);

    int getTMCount();

    int getHMCount();

    boolean isTMsReusable();

    boolean canTMsBeHeld();

    /**
     * Get TM/HM compatibility data from this rom. The result should contain a
     * boolean array for each Species indexed as such:
     * <br>
     * 0: blank (false) / 1 - (getTMCount()) : TM compatibility /
     * (getTMCount()+1) - (getTMCount()+getHMCount()) - HM compatibility
     * 
     * @return Map of TM/HM compatibility
     */
    Map<Species, boolean[]> getTMHMCompatibility();

    void setTMHMCompatibility(Map<Species, boolean[]> compatData);

    // ===========
    // Move Tutors
    // ===========

    boolean hasMoveTutors();

    List<Integer> getMoveTutorMoves();

    void setMoveTutorMoves(List<Integer> moves);

    /**
     * Gets the Move Tutor compatibility for this game. 
     * If {@link #hasMoveTutors()}==false, there is no guarantee this method will work.
     */
    Map<Species, boolean[]> getMoveTutorCompatibility();

    void setMoveTutorCompatibility(Map<Species, boolean[]> compatData);

    // =============
    // Trainer Names
    // =============

    boolean canChangeTrainerText();

    enum TrainerNameMode {
        SAME_LENGTH, MAX_LENGTH, MAX_LENGTH_WITH_CLASS
    }

    TrainerNameMode trainerNameMode();

    // Returns this with or without the class
    int maxTrainerNameLength();

    // Only relevant for gen2, which has fluid trainer name length but
    // only a certain amount of space in the ROM bank.
    int maxSumOfTrainerNameLengths();

    // Only needed if above mode is "MAX_LENGTH_WITH_CLASS"
    List<Integer> getTCNameLengthsByTrainer();

    // ===============
    // Trainer Classes
    // ===============

    List<TrainerClass> getTrainerClasses();

    /**
     * Only made public for testing. Do NOT use otherwise!
     */
    void loadTrainerClasses();

    /**
     * Only made public for testing. Do NOT use otherwise!
     */
    void saveTrainerClasses();

    boolean fixedTrainerClassNamesLength();

    int maxTrainerClassNameLength();

    /**
     * Returns an unmodifiable {@link List} of all {@link TrainerClass}es that carry what is ostensibly
     * the trainer's name in games without trainer-specific names. <b>E.g.</b>, MISTY or LANCE in Gen 1.
     */
    List<TrainerClass> getPersonalTrainerClasses();

    List<Integer> getDoublesTrainerClasses();

    // =============================================
    // Text language (modified from FVX 15/10/2026)
    // =============================================

    /**
     * The language of the ROM's primary text, as a lower case code ("en", "es", "fr", "it", "de", "ja", "ko"),
     * or null when it cannot be told. Names written to the ROM (trainer classes, trainer names, nicknames)
     * must come from this language. For the multi-language 3DS games this is the language of the primary
     * text bank (English), the other banks are listed by {@link #getSecondaryTextLanguages()}.
     */
    default String getTextLanguage() {
        return TextLanguage.fromRomCode(getROMCode(), isEnglish());
    }

    /**
     * True when the given text can be written to the ROM's text format without losing characters
     * (accents, inverted marks...). Used to filter custom name pools for non-English games.
     */
    default boolean canEncodeText(String text) {
        return true;
    }

    /**
     * Language codes of the extra text banks carried by multi-language ROMs (3DS), other than the
     * primary one. Empty for single-language ROMs. Codes: "fr", "it", "de", "es", "ko", "ja-kana",
     * "ja-kanji", "zh-hans", "zh-hant".
     */
    default List<String> getSecondaryTextLanguages() {
        return List.of();
    }

    /**
     * Current trainer class names of an extra text bank, aligned with {@link #getTrainerClasses()}
     * (same index). Null when the bank cannot be read.
     */
    default List<String> getSecondaryTrainerClassNames(String language) {
        return null;
    }

    /**
     * Stages new trainer class names for an extra text bank (aligned with {@link #getTrainerClasses()}).
     * Only entries that differ from what the bank holds are written, and only when the classes are saved.
     */
    default void setSecondaryTrainerClassNames(String language, List<String> names) {
    }

    /**
     * Current trainer names of an extra text bank, aligned with {@link #getTrainers()} (same index).
     * Null when the bank cannot be read.
     */
    default List<String> getSecondaryTrainerNames(String language) {
        return null;
    }

    /**
     * Stages new trainer names for an extra text bank (aligned with {@link #getTrainers()}).
     * Only entries that differ from what the bank holds are written, and only when the trainers are saved.
     */
    default void setSecondaryTrainerNames(String language, List<String> names) {
    }

    // =====
    // Items
    // =====

    /**
     * Returns a {@link List} of all {@link Item}s in the game,
     * ordered according to {@link ItemIDs}. Some of these may be
     * unused/bug items. The first element is always null, to represent
     * the "nothing" item. Other elements can also be null, for items
     * that don't exist in the given game.
     */
    List<Item> getItems();

    Set<Item> getAllowedItems();

    Set<Item> getNonBadItems();

    Set<Item> getEvolutionItems();

    Set<Item> getXItems();

    Set<Item> getMegaStones();

    Set<Item> getRegularShopItems();

    Set<Item> getOPShopItems();

    // ===========
    // Field Items
    // ===========

    // "Required" seems to mean that you can only get the TM as a field item in vanilla.
    // Thus, when randomizing field items they must be included, or otherwise become unavailable.
    Set<Item> getRequiredFieldTMs();

    List<Item> getFieldItems();

    /**
     * Sets field items. Due to an old requirement from the Randomizer (unclear where it comes from, might be a design
     * decision, might be necessary for some Gens to work), TMs must be replaced by TMs, and non-TMs by non-TMs.
     * This means the TM-ness at each given index, must be the same as in the returned value of {@link #getFieldItems()}.
     * If not followed, this will throw an {@link IllegalArgumentException}.
     */
    void setFieldItems(List<Item> items);

    // ============
    // Special Shops
    // =============

    boolean hasShopSupport();

    /**
     * Returns {@code true} if, relative to their contents gotten through {@link #getShops()},
     * the number of {@link Item Items} in {@link Shop Shops} may be changed before setting them with
     * {@link #setShops(List)}.<br>
     * More precisely, returns {@code true} if any amount of Items may be removed,
     * and up to 1 Item may be added per Shop.
     */
    boolean canChangeShopSizes();

    /** Added 24/10/2026: secondary-shop resizing can have a bounded budget even when regular marts cannot grow. */
    default int getRandomShopSizeLimit() { return canChangeShopSizes() ? 30 : 0; }

    List<Shop> getShops();

    void setShops(List<Shop> shops);

    List<Integer> getShopPrices();

    void setShopPrices(List<Integer> prices);

    void setBalancedShopPrices();

    // ============
    // Pickup Items
    // ============

    List<PickupItem> getPickupItems();

    void setPickupItems(List<PickupItem> pickupItems);

    // ==============
    // In-Game Trades
    // ==============

    List<InGameTrade> getInGameTrades();

    void setInGameTrades(List<InGameTrade> trades);

    boolean hasDVs();

    int maxTradeNicknameLength();

    int maxTradeOTNameLength();

    // ==================
    // Pokemon Evolutions
    // ==================

    /**
     * Recalculates and sets the estimated evo level of all {@link Evolution}s,
     * using the current from/to BSTs of each Evolution, but based on the original distribution of evo levels.<br>
     * Evolutions that use a level threshold also have their extra info updated,
     * to match the new estimated evo level.
     * <br><br>
     * Assumes estimated evo levels have already been calculated once.
     */
    void adjustEvolutionLevels();

    void removeImpossibleEvolutions(boolean changeMoveEvos, boolean useEstimatedLevels);

    void condenseLevelEvolutions(int maxLevel);

    void makeEvolutionsEasier(boolean changeWithOtherEvos, boolean useEstimatedLevels);

    boolean hasTimeBasedEvolutions();

    void removeTimeBasedEvolutions();

    /**
     * Some {@link EvolutionType}s only allow evolution in specific locations.
     * This method gets the name of said location(s), given an EvolutionType.
     */
    List<String> getLocationNamesForEvolution(EvolutionType et);

    /**
     * Returns a {@link Map} containing all Species whose
     * {@link Evolution}s were changed using {@link #removeImpossibleEvolutions(boolean, boolean)},
     * {@link #makeEvolutionsEasier(boolean, boolean)}, or {@link #removeTimeBasedEvolutions()},
     * and a {@link List} of all their Evolutions <b>pre-</b>change.<br>
     * If those methods have not been called, this Set is empty.
     */
    Map<Species, List<Evolution>> getPreImprovedEvolutions();

    // In the earlier games, alt formes use the same evolutions as the base forme.
    // In later games, this was changed so that alt formes can have unique evolutions
    // compared to the base forme.
    boolean altFormesCanHaveDifferentEvolutions();

    /**
     * Returns whether it is possible to give every {@link Species} <i>exactly</i>
     * one {@link Evolution} each, and successfully save the ROM.
     */
    boolean canGiveEverySpeciesOneEvolutionEach();

    // ==================================
    // (Mostly) unchanging lists of moves
    // ==================================

    List<Integer> getGameBreakingMoves();

    List<Integer> getIllegalMoves();

    // includes game or gen-specific moves like Secret Power
    // but NOT healing moves (Softboiled, Milk Drink)
    List<Integer> getFieldMoves();

    // any HMs required to obtain 4 badges
    // (excluding Gameshark codes or early drink in RBY)
    List<Integer> getEarlyRequiredHMMoves();

    // ====
    // Misc
    // ====

    ExpCurve[] getExpCurves();

    boolean isYellow();

    boolean isORAS();

    boolean isUSUM();

    /**
     * Returns whether or not the ROM is English
     * Used for move name randomization, likely becomes obsolete when we introduce multilingual support
     */
    boolean isEnglish();

    boolean hasMultiplePlayerCharacters();

    String getROMName();

    String getROMCode();

    int getROMType();

    String getSupportLevel();

    String getDefaultExtension();

    int internalStringLength(String string);

    boolean canSetIntroPokemon();

    /**
     * Sets the {@link Species} shown in the intro. Returns false if pk is not a valid intro Species.
     * Throws {@link UnsupportedOperationException} if {@link #canSetIntroPokemon()} is not true.
     */
    boolean setIntroPokemon(Species pk);

    int generationOfPokemon();

    // ===========
    // code tweaks
    // ===========

    int miscTweaksAvailable();

    void applyMiscTweak(MiscTweak tweak);

    /**
     * Sets the Species shown in the catching tutorial. Returns false if the Species are not valid catching tutorial Species.
     */
    boolean setCatchingTutorial(Species opponent, Species player);

    void setPCPotionItem(Item item);

    // ==========================
    // Misc forme-related methods
    // ==========================

    boolean hasFunctionalFormes();

    SpeciesSet getBannedFormesForTrainerPokemon();
    
    // ========
    // Graphics
    // ========

    /**
     * Only made public for testing. Do NOT use otherwise!
     */
    void loadPokemonPalettes();

    /**
     * Only made public for testing. Do NOT use otherwise!
     */
    void savePokemonPalettes();

    boolean hasPokemonPaletteSupport();

    boolean pokemonPaletteSupportIsPartial();

    boolean hasCustomPlayerGraphicsSupport();

    void setCustomPlayerGraphics(CustomPlayerGraphics customPlayerGraphics);

    /**
     * Returns whether {@link #createPokemonImageGetter(Species)} is implemented or not.
     */
    boolean hasPokemonImageGetter();

    PokemonImageGetter createPokemonImageGetter(Species pk);

    // Kind of strange this is a responsibility for the romHandler, when the resources are so specific to the
    // randomizer parts, and the goal is to keep those separate. Still, it works for now.
    /**
     * Returns an identifier for resource files related to this ROM, used when randomizing palettes.
     */
    String getPaletteFilesID();

    void dumpAllPokemonImages();

    List<BufferedImage> getAllPokemonImages();

    // ======
    // Types
    // ======

    TypeService getTypeService();

    TypeTable getTypeTable();

    void setTypeTable(TypeTable typeTable);

    boolean hasTypeEffectivenessSupport();

    /** Added for YAO (28/11/2026, Phase 23): optional spoiler-free Ability Capsule confirmation prompt (Gen 6 and 7). */
    default boolean supportsSpoilerFreeAbilityCapsule() {
        return false;
    }

    default String applySpoilerFreeAbilityCapsulePrompt() {
        return "Spoiler-free Ability Capsule prompt is not supported for this game.";
    }

    /**
     * Added for YAO (16/12/2026): scales built-in in-game hard level cap tables (such as Boundless Black 2's
     * native ARM9 level cap table) when trainer/global level modifiers are active so the player is not stuck
     * below scaled boss levels. Returns a human-readable run note when applied, or null if not applicable.
     */
    default String scaleNativeLevelCaps(int levelModifierPercent) {
        if (levelModifierPercent == 0) return null;
        String label = (levelModifierPercent > 0 ? "+" : "") + levelModifierPercent + "%";
        return scaleNativeLevelCaps(lv -> (int) Math.round(lv * (1.0 + levelModifierPercent / 100.0)), label);
    }

    /**
     * Added for YAO (18/12/2026): scales hardcoded in-game EXP level caps using an arbitrary level curve
     * (percentage, target League level, or flat delta) so hard caps match the exact scaled Gym and League levels.
     */
    default String scaleNativeLevelCaps(java.util.function.IntUnaryOperator scaler, String label) {
        return null;
    }

    /**
     * Added for YAO (17/12/2026): controls which scripted NPC item gifts are randomized when field items are
     * randomized: "tms_only" (default), "all", "items_only", or "off".
     */
    default void setNpcGiftItemsMode(String mode) {
    }

    default String getNpcGiftItemsMode() {
        return "tms_only";
    }

    /** Added for YAO (18/12/2026): clears the "bad" flag on berries while keeping mail/junk banned. */
    default void allowBerriesInBadItems() {
    }

    /** Added for YAO (18/12/2026): optional item ID -> description map read from the ROM for the guide Item Dex. */
    default java.util.Map<Integer, String> getItemDescriptions() {
        return java.util.Collections.emptyMap();
    }

}
