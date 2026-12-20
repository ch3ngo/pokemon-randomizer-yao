package com.uprfvx.random.yao;

/*----------------------------------------------------------------------------*/
/*--  YaoSettings.java - settings that only exist in Pokemon Randomizer YAO. --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), itself built on         --*/
/*--  "Universal Pokemon Randomizer ZX" and "Universal Pokemon Randomizer"  --*/
/*--  by Dabomstew.                                                         --*/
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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Settings added by this fork. They are kept out of the upstream settings string and file layout on
 * purpose: upstream's format is fixed-length and checksummed, so extending it would break compatibility
 * and make every rebase onto upstream painful. Instead these settings are serialized as a small
 * text block that is appended after the upstream data, which older parsers simply ignore.
 *
 * <p>Text format, one {@code key=value} per line: {@code yao.format=1}, and
 * {@code shop.<n>=<itemId>:<price>} for each extra shop item. Unknown keys are ignored, so
 * later versions can add settings without breaking this reader.
 *
 * <p><b>Nothing here ever throws because of a bad value.</b> A value that can be repaired is repaired
 * to the closest valid one, a value that cannot is dropped, and either way a message is added to
 * {@link #getWarnings()} so the user can be told. A damaged YAO block must never stop the rest of the
 * settings from loading, nor stop a randomization.
 */
public class YaoSettings {

    /** Marker that starts the extension block inside a settings file (after the upstream data). */
    public static final byte[] FILE_MAGIC = "YAO1".getBytes(StandardCharsets.US_ASCII);

    /** Separator between the upstream settings string and the YAO block in a settings string. */
    public static final char STRING_SEPARATOR = '~';

    public static final int MAX_CUSTOM_SHOP_ITEMS = 64;

    /** Prices above this are clamped when read. The per-generation limit is applied later. */
    public static final int MAX_REASONABLE_PRICE = 10_000_000;

    private static final int FORMAT = 1;

    /**
     * Challenge run rules. NONE changes nothing. SOFT keeps revive items but stops Pokemon Centers from reviving
     * fainted Pokemon. FULL also removes the revive items (Revive, Max Revive, Revival Herb, Sacred Ash) from
     * shops, field items and pickup, so a fainted Pokemon stays fainted.
     */
    public enum LockeMode { NONE, SOFT, FULL }

    /**
     * An item to add to the regular shops, and the price it should have.
     * The item id is FVX's cross-generation item id (see {@code ItemIDs}).
     * Always valid: use {@link YaoSettings#addCustomShopItem} to build one from untrusted input.
     */
    public record CustomShopItem(int itemId, int price) {
        public CustomShopItem {
            if (itemId <= 0 || price <= 0) {
                throw new IllegalArgumentException("Invalid custom shop item: " + itemId + ":" + price);
            }
        }
    }

    // keyed by item id so that an item can only be listed once; the last one set wins
    private final Map<Integer, CustomShopItem> customShopItems = new LinkedHashMap<>();

    private LockeMode lockeMode = LockeMode.NONE;

    // ---- Stat floor: raise every fully evolved Pokemon below a base stat total up to it ----
    public static final int MAX_BASE_STAT_TOTAL = 1530; // 255 in each of the six stats
    private int boostFloorBst = 0; // 0 = off
    // Added for YAO (13/10/2026, user): raise every fully evolved Pokemon's base stat total by this percent. 0 = off.
    private int boostPercent = 0;
    public static final int MAX_BOOST_PERCENT = 100;

    // ---- Egg boxes: the game hands over a number of randomized eggs ----
    public enum EggLegendary { ANY, NONE, ONLY }
    public static final int MAX_EGG_BOX = 90;
    private int eggBoxCount = 0; // 0 = off
    private EggLegendary eggBoxLegendary = EggLegendary.ANY;
    private final java.util.TreeSet<Integer> eggBoxStages = new java.util.TreeSet<>(); // evolution line lengths, empty = any
    private boolean eggBoxBasicOnly = false;
    private boolean eggBoxDuplicates = false;

    // ---- Player sprites: paths of the sprite sheets that replace the player's walking sprites ----
    private String playerSpriteMale = "";
    private String playerSpriteFemale = "";

    // ---- Mega finale: the last Pokemon of trainers is a Mega Evolution ----
    // Modified (12/10/2026): independent tiers instead of one scope, plus a "from this level onward" threshold.
    private boolean megaGymLeaders = false;
    private boolean megaLeague = false;
    private boolean megaEvilBosses = false;
    private boolean megaOtherBosses = false;
    private boolean megaEveryone = false;
    private boolean megaFinaleReplace = false;
    private boolean megaNormalPoint = false;
    private int megaFromLevel = 0; // 0 = from the start

    // ---- Battle style rules (12/10/2026): a chance that a trainer group fights as a double, triple or rotation battle ----
    public static final int MAX_BATTLE_STYLE_RULES = 8;
    public enum RuleStyle { DOUBLE, TRIPLE, ROTATION }

    public record BattleStyleRule(TrainerGroups.Group group, RuleStyle style, int chance) {
    }

    private final List<BattleStyleRule> battleStyleRules = new ArrayList<>();

    // ---- Fully evolved by level (12/10/2026): independent of "Make Evolutions Easier"; 0 = off ----
    public static final int MIN_FULLY_EVOLVED_LEVEL = 15;
    public static final int MAX_FULLY_EVOLVED_LEVEL = 100;
    private int fullyEvolvedByLevel = 0;

    // ---- Stone evolutions also by level (13/10/2026, Phase 19) ----
    /** Single-evolution Pokemon that evolve by stone can also evolve by leveling. Off by default. */
    private boolean stoneEvolutionsAlsoLevel = false;
    // Added 23/10/2026: independent of adding level-based evolution routes.
    private boolean stoneEvolutionLearnsets = false;
    private boolean hardLevelCaps = false;
    public boolean isHardLevelCaps() { return hardLevelCaps; }
    public void setHardLevelCaps(boolean value) { hardLevelCaps = value; }
    public enum IncrementalDifficultyMode {
        OFF, GENTLE, STANDARD, HARD, CUSTOM
    }

    public record IncrementalBand(int maxLevel, int minBst, int maxBst, String legendaries) {
        public static String normalizeLegendaries(String v) {
            if (v == null) return "none";
            return switch (v.trim().toLowerCase(java.util.Locale.ROOT)) {
                case "all", "allow", "any" -> "all";
                case "no_strong", "nostrong", "regular", "normal" -> "no_strong";
                default -> "none";
            };
        }

        public static IncrementalBand sanitize(int maxLevel, int minBst, int maxBst, String legendaries) {
            int lvl = Math.max(1, Math.min(100, maxLevel));
            int min = Math.max(0, Math.min(999, minBst));
            int max = (maxBst <= 0 || maxBst >= 9999) ? 9999 : Math.max(min, Math.min(9999, maxBst));
            return new IncrementalBand(lvl, min, max, normalizeLegendaries(legendaries));
        }
    }

    public static List<IncrementalBand> defaultIncrementalBands() {
        return List.of(
                new IncrementalBand(12, 0, 420, "none"),
                new IncrementalBand(22, 0, 490, "none"),
                new IncrementalBand(32, 0, 555, "none"),
                new IncrementalBand(42, 0, 610, "no_strong"),
                new IncrementalBand(100, 0, 9999, "all")
        );
    }

    public enum EarlyGameTeamCapMode {
        SAFE, CUSTOM, YOLO
    }

    private EarlyGameTeamCapMode earlyGameTeamCapMode = EarlyGameTeamCapMode.SAFE;
    private boolean earlyGameProtectRival1 = true;
    private boolean earlyGameTrimOversized = true;
    private List<GauntletRules.ProgressionStep> earlyGameCustomSteps = new ArrayList<>();

    public EarlyGameTeamCapMode getEarlyGameTeamCapMode() { return earlyGameTeamCapMode; }
    public void setEarlyGameTeamCapMode(EarlyGameTeamCapMode mode) {
        earlyGameTeamCapMode = mode == null ? EarlyGameTeamCapMode.SAFE : mode;
    }
    public void setEarlyGameTeamCapMode(String mode) {
        if (mode == null || mode.isBlank()) { earlyGameTeamCapMode = EarlyGameTeamCapMode.SAFE; return; }
        switch (mode.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "safe", "default", "true", "1" -> earlyGameTeamCapMode = EarlyGameTeamCapMode.SAFE;
            case "custom" -> earlyGameTeamCapMode = EarlyGameTeamCapMode.CUSTOM;
            case "yolo", "off", "none", "false", "0" -> earlyGameTeamCapMode = EarlyGameTeamCapMode.YOLO;
            default -> {
                warnings.add("Invalid early-game team cap mode \"" + mode + "\"; using safe instead.");
                earlyGameTeamCapMode = EarlyGameTeamCapMode.SAFE;
            }
        }
    }
    public boolean isEarlyGameTeamCap() { return earlyGameTeamCapMode != EarlyGameTeamCapMode.YOLO; }
    public void setEarlyGameTeamCap(boolean v) {
        earlyGameTeamCapMode = v ? EarlyGameTeamCapMode.SAFE : EarlyGameTeamCapMode.YOLO;
    }
    public boolean isEarlyGameProtectRival1() { return earlyGameProtectRival1; }
    public void setEarlyGameProtectRival1(boolean v) { earlyGameProtectRival1 = v; }
    public boolean isEarlyGameTrimOversized() { return earlyGameTrimOversized; }
    public void setEarlyGameTrimOversized(boolean v) { earlyGameTrimOversized = v; }
    public List<GauntletRules.ProgressionStep> getEarlyGameCustomSteps() {
        return Collections.unmodifiableList(earlyGameCustomSteps);
    }
    public void setEarlyGameCustomSteps(List<GauntletRules.ProgressionStep> steps) {
        earlyGameCustomSteps.clear();
        if (steps == null || steps.isEmpty()) return;
        List<GauntletRules.ProgressionStep> clean = new ArrayList<>();
        for (GauntletRules.ProgressionStep s : steps) {
            if (s == null) continue;
            int lvl = Math.max(1, Math.min(100, s.maxBaseLevel()));
            int cap = Math.max(1, Math.min(6, s.maxPokemon()));
            clean.add(new GauntletRules.ProgressionStep(lvl, cap));
            if (clean.size() >= 8) break;
        }
        clean.sort(java.util.Comparator.comparingInt(GauntletRules.ProgressionStep::maxBaseLevel));
        earlyGameCustomSteps.addAll(clean);
    }

    private IncrementalDifficultyMode incrementalDifficulty = IncrementalDifficultyMode.OFF;
    private boolean incrementalDifficultyWild = true;
    private boolean incrementalDifficultyRegularTrainers = true;
    private boolean incrementalDifficultyBossTrainers = true;
    private boolean incrementalDifficultyStatic = false;
    private List<IncrementalBand> incrementalDifficultyBands = new ArrayList<>();
    public IncrementalDifficultyMode getIncrementalDifficulty() { return incrementalDifficulty; }
    public void setIncrementalDifficulty(IncrementalDifficultyMode mode) {
        incrementalDifficulty = mode == null ? IncrementalDifficultyMode.OFF : mode;
    }
    public void setIncrementalDifficulty(String mode) {
        if (mode == null || mode.isBlank()) { incrementalDifficulty = IncrementalDifficultyMode.OFF; return; }
        switch (mode.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "off", "none" -> incrementalDifficulty = IncrementalDifficultyMode.OFF;
            case "gentle", "easy" -> incrementalDifficulty = IncrementalDifficultyMode.GENTLE;
            case "standard", "balanced", "normal" -> incrementalDifficulty = IncrementalDifficultyMode.STANDARD;
            case "hard", "challenging" -> incrementalDifficulty = IncrementalDifficultyMode.HARD;
            case "custom" -> incrementalDifficulty = IncrementalDifficultyMode.CUSTOM;
            default -> {
                warnings.add("Invalid incremental difficulty \"" + mode + "\"; using off instead.");
                incrementalDifficulty = IncrementalDifficultyMode.OFF;
            }
        }
    }
    public boolean isIncrementalDifficultyWild() { return incrementalDifficultyWild; }
    public void setIncrementalDifficultyWild(boolean v) { incrementalDifficultyWild = v; }
    public boolean isIncrementalDifficultyRegularTrainers() { return incrementalDifficultyRegularTrainers; }
    public void setIncrementalDifficultyRegularTrainers(boolean v) { incrementalDifficultyRegularTrainers = v; }
    public boolean isIncrementalDifficultyBossTrainers() { return incrementalDifficultyBossTrainers; }
    public void setIncrementalDifficultyBossTrainers(boolean v) { incrementalDifficultyBossTrainers = v; }
    public boolean isIncrementalDifficultyStatic() { return incrementalDifficultyStatic; }
    public void setIncrementalDifficultyStatic(boolean v) { incrementalDifficultyStatic = v; }
    public List<IncrementalBand> getIncrementalDifficultyBands() {
        return incrementalDifficultyBands.isEmpty() ? defaultIncrementalBands() : Collections.unmodifiableList(incrementalDifficultyBands);
    }
    public boolean hasCustomIncrementalDifficultyBands() { return !incrementalDifficultyBands.isEmpty(); }
    public void setIncrementalDifficultyBands(List<IncrementalBand> bands) {
        incrementalDifficultyBands.clear();
        if (bands == null || bands.isEmpty()) return;
        List<IncrementalBand> clean = new ArrayList<>();
        for (IncrementalBand b : bands) {
            if (b == null) continue;
            clean.add(IncrementalBand.sanitize(b.maxLevel(), b.minBst(), b.maxBst(), b.legendaries()));
            if (clean.size() >= 12) break;
        }
        clean.sort(java.util.Comparator.comparingInt(IncrementalBand::maxLevel));
        incrementalDifficultyBands.addAll(clean);
    }

    private boolean noPrematureEvosCustom = false;
    private boolean noPrematureEvosWild = true;
    private boolean noPrematureEvosRegularTrainers = true;
    private boolean noPrematureEvosBossTrainers = true;
    private boolean noPrematureEvosStatic = false;
    public boolean isNoPrematureEvosCustom() { return noPrematureEvosCustom; }
    public boolean isNoPrematureEvosWild() { return noPrematureEvosWild; }
    public void setNoPrematureEvosWild(boolean v) { noPrematureEvosCustom = true; noPrematureEvosWild = v; }
    public boolean isNoPrematureEvosRegularTrainers() { return noPrematureEvosRegularTrainers; }
    public void setNoPrematureEvosRegularTrainers(boolean v) { noPrematureEvosCustom = true; noPrematureEvosRegularTrainers = v; }
    public boolean isNoPrematureEvosBossTrainers() { return noPrematureEvosBossTrainers; }
    public void setNoPrematureEvosBossTrainers(boolean v) { noPrematureEvosCustom = true; noPrematureEvosBossTrainers = v; }
    public boolean isNoPrematureEvosStatic() { return noPrematureEvosStatic; }
    public void setNoPrematureEvosStatic(boolean v) { noPrematureEvosCustom = true; noPrematureEvosStatic = v; }
    public boolean noPrematureForWild(boolean nativeFlag) { return noPrematureEvosCustom ? noPrematureEvosWild : nativeFlag; }
    public boolean noPrematureForRegularTrainers(boolean nativeFlag) { return noPrematureEvosCustom ? noPrematureEvosRegularTrainers : nativeFlag; }
    public boolean noPrematureForBossTrainers(boolean nativeFlag) { return noPrematureEvosCustom ? noPrematureEvosBossTrainers : nativeFlag; }
    public boolean noPrematureForStatic() { return noPrematureEvosCustom && noPrematureEvosStatic; }

    private final List<Integer> lockeReviveReplacements = new ArrayList<>();
    public List<Integer> getLockeReviveReplacements() { return Collections.unmodifiableList(lockeReviveReplacements); }
    public void clearLockeReviveReplacements() { lockeReviveReplacements.clear(); }
    public void addLockeReviveReplacement(int itemId) {
        if (itemId > 0 && !lockeReviveReplacements.contains(itemId)) {
            lockeReviveReplacements.add(itemId);
        }
    }

    private boolean earlyPlayerMega = false;
    private String earlyPlayerMegaMilestone = "start";
    private boolean disableEnemyMegas = false;
    public boolean isEarlyPlayerMega() { return earlyPlayerMega; }
    public void setEarlyPlayerMega(boolean value) { earlyPlayerMega = value; }
    public boolean isDisableEnemyMegas() { return disableEnemyMegas; }
    public void setDisableEnemyMegas(boolean value) { disableEnemyMegas = value; }
    public String getEarlyPlayerMegaMilestone() { return earlyPlayerMegaMilestone; }
    public void setEarlyPlayerMegaMilestone(String value) {
        if (value == null || value.isBlank()) {
            earlyPlayerMegaMilestone = "start";
            return;
        }
        String clean = value.trim().toLowerCase(java.util.Locale.ROOT);
        if (!clean.matches("[a-z0-9_-]{1,32}")) {
            warnings.add("Invalid early Mega milestone \"" + value + "\"; using start instead.");
            earlyPlayerMegaMilestone = "start";
            return;
        }
        earlyPlayerMegaMilestone = clean;
    }
    // Added 17/12/2026: controls whether scripted NPC gifts randomize only TMs ("tms_only", default),
    // all safe gifts ("all"), only non-TM items ("items_only"), or none ("off").
    private String npcGiftItemsMode = "tms_only";
    private boolean allowBerriesInBadItems = false;
    public boolean isAllowBerriesInBadItems() { return allowBerriesInBadItems; }
    public void setAllowBerriesInBadItems(boolean value) { allowBerriesInBadItems = value; }
    public String getNpcGiftItemsMode() { return npcGiftItemsMode; }
    public void setNpcGiftItemsMode(String value) {
        if (value == null || value.isBlank()) {
            npcGiftItemsMode = "tms_only";
            return;
        }
        String clean = value.trim().toLowerCase(java.util.Locale.ROOT);
        switch (clean) {
            case "tms_only", "all", "items_only", "off" -> npcGiftItemsMode = clean;
            default -> {
                warnings.add("Invalid NPC gift items mode \"" + value + "\"; using tms_only instead.");
                npcGiftItemsMode = "tms_only";
            }
        }
    }

    // Added 28/11/2026 (Phase 23): optional Gen 6/7 text patch hiding target ability name in Ability Capsule prompt.
    private boolean spoilerFreeAbilityCapsule = false;
    public boolean isSpoilerFreeAbilityCapsule() { return spoilerFreeAbilityCapsule; }
    public void setSpoilerFreeAbilityCapsule(boolean value) { spoilerFreeAbilityCapsule = value; }

    // Added (03/12/2026): user-configured pool exclusions, per-section RNG seeding, and starter reroll nonce.
    private final java.util.TreeSet<Integer> excludedAbilities = new java.util.TreeSet<>();
    private final java.util.TreeSet<Integer> excludedMovesAll = new java.util.TreeSet<>();
    private final java.util.TreeSet<Integer> excludedMovesTms = new java.util.TreeSet<>();
    private final java.util.TreeSet<Integer> excludedMovesTutors = new java.util.TreeSet<>();
    private final java.util.TreeSet<Integer> excludedMovesLearnsets = new java.util.TreeSet<>();
    private boolean independentSectionSeeds = true;
    private int starterReroll = 0;
    private boolean movesetsMatchStats = true;
    /** 0 = auto (scaled Gym 3 / base Lv 26); 1..100 = exact battle level where stat-category matching starts. */
    private int movesetsMatchStatsStartLevel = 0;
    private boolean movesetsDropWeakLate = true;
    /** 0 = auto (scaled Gym 3 / base Lv 26); 1..100 = exact battle level where weak-move filtering starts. */
    private int movesetsDropWeakStartLevel = 0;
    private boolean movesetsAllowStatus = true;

    public boolean isMovesetsMatchStats() { return movesetsMatchStats; }
    public void setMovesetsMatchStats(boolean value) { movesetsMatchStats = value; }
    public int getMovesetsMatchStatsStartLevel() { return movesetsMatchStatsStartLevel; }
    public void setMovesetsMatchStatsStartLevel(int lv) { movesetsMatchStatsStartLevel = Math.max(0, Math.min(100, lv)); }
    public boolean isMovesetsDropWeakLate() { return movesetsDropWeakLate; }
    public void setMovesetsDropWeakLate(boolean value) { movesetsDropWeakLate = value; }
    public int getMovesetsDropWeakStartLevel() { return movesetsDropWeakStartLevel; }
    public void setMovesetsDropWeakStartLevel(int lv) { movesetsDropWeakStartLevel = Math.max(0, Math.min(100, lv)); }
    public boolean isMovesetsAllowStatus() { return movesetsAllowStatus; }
    public void setMovesetsAllowStatus(boolean value) { movesetsAllowStatus = value; }

    public java.util.Set<Integer> getExcludedAbilities() { return java.util.Collections.unmodifiableSet(excludedAbilities); }
    public void addExcludedAbility(int id) { if (id > 0) excludedAbilities.add(id); else warnings.add("Invalid excluded ability id " + id + " was ignored."); }
    public void setExcludedAbilities(java.util.Collection<Integer> ids) { excludedAbilities.clear(); if (ids != null) for (Integer id : ids) if (id != null) addExcludedAbility(id); }

    public java.util.Set<Integer> getExcludedMovesAll() { return java.util.Collections.unmodifiableSet(excludedMovesAll); }
    public void addExcludedMoveAll(int id) { if (id > 0) excludedMovesAll.add(id); else warnings.add("Invalid excluded move id " + id + " was ignored."); }
    public void setExcludedMovesAll(java.util.Collection<Integer> ids) { excludedMovesAll.clear(); if (ids != null) for (Integer id : ids) if (id != null) addExcludedMoveAll(id); }

    public java.util.Set<Integer> getExcludedMovesTms() { return java.util.Collections.unmodifiableSet(excludedMovesTms); }
    public void addExcludedMoveTm(int id) { if (id > 0) excludedMovesTms.add(id); else warnings.add("Invalid excluded TM move id " + id + " was ignored."); }
    public void setExcludedMovesTms(java.util.Collection<Integer> ids) { excludedMovesTms.clear(); if (ids != null) for (Integer id : ids) if (id != null) addExcludedMoveTm(id); }

    public java.util.Set<Integer> getExcludedMovesTutors() { return java.util.Collections.unmodifiableSet(excludedMovesTutors); }
    public void addExcludedMoveTutor(int id) { if (id > 0) excludedMovesTutors.add(id); else warnings.add("Invalid excluded tutor move id " + id + " was ignored."); }
    public void setExcludedMovesTutors(java.util.Collection<Integer> ids) { excludedMovesTutors.clear(); if (ids != null) for (Integer id : ids) if (id != null) addExcludedMoveTutor(id); }

    public java.util.Set<Integer> getExcludedMovesLearnsets() { return java.util.Collections.unmodifiableSet(excludedMovesLearnsets); }
    public void addExcludedMoveLearnset(int id) { if (id > 0) excludedMovesLearnsets.add(id); else warnings.add("Invalid excluded learnset move id " + id + " was ignored."); }
    public void setExcludedMovesLearnsets(java.util.Collection<Integer> ids) { excludedMovesLearnsets.clear(); if (ids != null) for (Integer id : ids) if (id != null) addExcludedMoveLearnset(id); }

    public boolean isIndependentSectionSeeds() { return independentSectionSeeds; }
    public void setIndependentSectionSeeds(boolean value) { independentSectionSeeds = value; }

    public int getStarterReroll() { return starterReroll; }
    public void setStarterReroll(int value) {
        if (value < 0) {
            warnings.add("Starter reroll count " + value + " is not valid; using 0 instead.");
            starterReroll = 0;
        } else {
            starterReroll = Math.min(value, 10000);
        }
    }
    public boolean isStoneEvolutionLearnsets() { return stoneEvolutionLearnsets; }
    public void setStoneEvolutionLearnsets(boolean value) { stoneEvolutionLearnsets = value; }
    private int healingMovePp = 0;
    private boolean tradeAnyPokemon = false;
    public boolean isTradeAnyPokemon() { return tradeAnyPokemon; }
    public void setTradeAnyPokemon(boolean value) { tradeAnyPokemon = value; }
    // Added 28/11/2026 (Phase 18): exclude legendaries/mythicals (and optionally Ultra Beasts) from static/gift and trade pools.
    private boolean staticNoLegendaries = false;
    private boolean staticNoUltraBeasts = false;
    private boolean tradeNoLegendaries = false;
    private boolean tradeNoUltraBeasts = false;
    public boolean isStaticNoLegendaries() { return staticNoLegendaries; }
    public void setStaticNoLegendaries(boolean value) { staticNoLegendaries = value; }
    public boolean isStaticNoUltraBeasts() { return staticNoUltraBeasts; }
    public void setStaticNoUltraBeasts(boolean value) { staticNoUltraBeasts = value; }
    public boolean isTradeNoLegendaries() { return tradeNoLegendaries; }
    public void setTradeNoLegendaries(boolean value) { tradeNoLegendaries = value; }
    public boolean isTradeNoUltraBeasts() { return tradeNoUltraBeasts; }
    public void setTradeNoUltraBeasts(boolean value) { tradeNoUltraBeasts = value; }

    // Added 28/11/2026 (Phase 17): gauntlet-safe extra Pokemon, enabled (CAP at 3) by default, user-configurable.
    public enum GauntletMode { CAP, SKIP, LAST_ONLY, OFF }
    private GauntletMode gauntletMode = GauntletMode.CAP;
    private int gauntletCap = GauntletRules.DEFAULT_CAP;

    public GauntletMode getGauntletMode() { return gauntletMode; }
    public void setGauntletMode(GauntletMode mode) { this.gauntletMode = mode == null ? GauntletMode.CAP : mode; }
    public void setGauntletMode(String text) {
        GauntletMode parsed = parseGauntletMode(text);
        if (parsed == null) {
            warnings.add("Unknown gauntlet extras mode \"" + abbreviate(text == null ? "" : text) + "\" skipped (cap, skip, last_only or off).");
        } else {
            this.gauntletMode = parsed;
        }
    }
    public int getGauntletCap() { return gauntletCap; }
    public void setGauntletCap(int cap) {
        int fixed = Math.max(GauntletRules.MIN_CAP, Math.min(GauntletRules.MAX_CAP, cap));
        if (fixed != cap) {
            warnings.add("Gauntlet team cap " + cap + " was adjusted to " + fixed + " (valid range 1 to 6).");
        }
        this.gauntletCap = fixed;
    }

    public static GauntletMode parseGauntletMode(String text) {
        if (text == null) return null;
        return switch (text.strip().toLowerCase(java.util.Locale.ROOT)) {
            case "cap" -> GauntletMode.CAP;
            case "skip", "none" -> GauntletMode.SKIP;
            case "last", "last_only", "last-only", "lastonly" -> GauntletMode.LAST_ONLY;
            case "off", "disabled", "false" -> GauntletMode.OFF;
            default -> null;
        };
    }
    private int boostingMovePp = 0;
    private int protectingMovePp = 0;

    public int getHealingMovePp() { return healingMovePp; }
    public int getBoostingMovePp() { return boostingMovePp; }
    public int getProtectingMovePp() { return protectingMovePp; }
    public void setHealingMovePp(int value) { healingMovePp = repairPp(value); }
    public void setBoostingMovePp(int value) { boostingMovePp = repairPp(value); }
    public void setProtectingMovePp(int value) { protectingMovePp = repairPp(value); }

    private int repairPp(int value) {
        int fixed = Math.max(0, Math.min(63, value));
        if (value != fixed) warnings.add("Move group PP " + value + " was adjusted to " + fixed + " (0 disables the option).");
        return fixed;
    }

    public boolean isStoneEvolutionsAlsoLevel() {
        return stoneEvolutionsAlsoLevel;
    }

    public void setStoneEvolutionsAlsoLevel(boolean on) {
        stoneEvolutionsAlsoLevel = on;
    }

    // ---- Custom evolutions ----
    public static final int MAX_EVOLUTION_EDITS = 256;

    /** Makes {@code from} evolve into {@code to} by {@code type} (the number is the level, item, move, species...). */
    public record EvolutionEdit(int fromSpecies, int toSpecies, com.uprfvx.romio.gamedata.EvolutionType type, int extra) {
    }

    /** Takes away the evolution of {@code from} into {@code to}. */
    public record EvolutionRemoval(int fromSpecies, int toSpecies) {
    }

    private final List<EvolutionEdit> evolutionEdits = new ArrayList<>();
    private final List<EvolutionRemoval> evolutionRemovals = new ArrayList<>();
    /** Added 19/12/2026: which evolution stages the percentage scale applies to. */
    public enum EvolutionScaleScope {
        ALL, NON_FINAL, FINAL_ONLY
    }

    private int evolutionScaleMinLevel = 0;  // level evolutions at or above this level are lowered...
    private int evolutionScalePercent = 0;   // ...by this percentage; 0 = off
    private EvolutionScaleScope evolutionScaleScope = EvolutionScaleScope.ALL;
    private int evolutionScaleMinGap = 10;   // minimum level gap kept between consecutive stages (0 = off)
    private int evolutionScaleSingleFloor = 30; // minimum level floor for strong 2-stage lines (BST >= 480; 0 = off)

    // Shop randomization leaves these alone: the everyday supplies when keepBasicShopItems is on, plus any
    // items listed explicitly (see ProtectedShopItems).
    private boolean keepBasicShopItems = false;
    private final java.util.Set<Integer> protectedShopItems = new java.util.LinkedHashSet<>();

    // 0 to 1000, in tenths of a percent (so 1000 = 100.0 percent): how many Pokemon should be shiny; 0 leaves the game unchanged
    private int shinyChancePermille = 0;

    // Per run only, never serialized: whether the user accepted the code patch notice (see CodePatchDisclaimer).
    // Keeping it out of the settings file means a shared file or string cannot accept the notice for someone else.
    private boolean codePatchesAccepted = false;

    // what had to be repaired or dropped while reading; never serialized
    private final List<String> warnings = new ArrayList<>();

    // what the randomization actually did with these settings, for the log; never serialized
    private final List<String> runNotes = new ArrayList<>();

    public List<CustomShopItem> getCustomShopItems() {
        return Collections.unmodifiableList(new ArrayList<>(customShopItems.values()));
    }

    public boolean isKeepBasicShopItems() {
        return keepBasicShopItems;
    }

    public void setKeepBasicShopItems(boolean keep) {
        this.keepBasicShopItems = keep;
    }

    public java.util.Set<Integer> getProtectedShopItems() {
        return Collections.unmodifiableSet(protectedShopItems);
    }

    /** Adds an item that shop randomization must leave in place. An invalid id is dropped with a warning. */
    public boolean addProtectedShopItem(int itemId) {
        if (itemId <= 0) {
            warnings.add("Protected shop item with invalid id " + itemId + " was ignored.");
            return false;
        }
        if (protectedShopItems.size() >= MAX_CUSTOM_SHOP_ITEMS && !protectedShopItems.contains(itemId)) {
            warnings.add("Only " + MAX_CUSTOM_SHOP_ITEMS + " protected shop items are supported; item #" + itemId
                    + " was ignored.");
            return false;
        }
        protectedShopItems.add(itemId);
        return true;
    }

    /** Everything shop randomization must leave in place: the basics if switched on, plus the explicit items. */
    public java.util.Set<Integer> effectiveProtectedShopItems() {
        java.util.Set<Integer> all = new java.util.LinkedHashSet<>(protectedShopItems);
        if (keepBasicShopItems) {
            all.addAll(ProtectedShopItems.BASICS);
        }
        return all;
    }

    // ---------------- player sprites ----------------

    public String getPlayerSpriteMale() {
        return playerSpriteMale;
    }

    public String getPlayerSpriteFemale() {
        return playerSpriteFemale;
    }

    /** Paths of the sprite sheets (PNG) for the boy and the girl; empty keeps the game's own. */
    public void setPlayerSprites(String male, String female) {
        playerSpriteMale = clean(male);
        playerSpriteFemale = clean(female);
    }

    private static String clean(String path) {
        return path == null ? "" : path.replace('\n', ' ').replace('\r', ' ').strip();
    }

    // ---------------- mega finale ----------------

    public boolean isMegaGymLeaders() {
        return megaGymLeaders;
    }

    public boolean isMegaLeague() {
        return megaLeague;
    }

    public boolean isMegaEvilBosses() {
        return megaEvilBosses;
    }

    public boolean isMegaOtherBosses() {
        return megaOtherBosses;
    }

    public boolean isMegaEveryone() {
        return megaEveryone;
    }

    public boolean isMegaNormalPoint() { return megaNormalPoint; }
    public void setMegaNormalPoint(boolean enabled) { megaNormalPoint = enabled; }

    public int getMegaFromLevel() {
        return megaFromLevel;
    }

    /** Which trainers get the mega finale. {@code fromLevel} outside 0 to 100 is clamped, with a warning. */
    public void setMegaFinaleTiers(boolean gymLeaders, boolean league, boolean evilBosses, boolean otherBosses,
                                   boolean everyone, int fromLevel) {
        megaGymLeaders = gymLeaders;
        megaLeague = league;
        megaEvilBosses = evilBosses;
        megaOtherBosses = otherBosses;
        megaEveryone = everyone;
        int fixed = Math.max(0, Math.min(100, fromLevel));
        if (fixed != fromLevel) {
            warnings.add("Mega finale start level " + fromLevel + " is not valid; using " + fixed + " instead.");
        }
        megaFromLevel = fixed;
    }

    /** True if the mega finale is on for at least one tier. */
    public boolean isMegaFinaleOn() {
        return megaGymLeaders || megaLeague || megaEvilBosses || megaOtherBosses || megaEveryone;
    }

    public MegaFinaleApplier.Selection getMegaFinaleSelection() {
        return new MegaFinaleApplier.Selection(megaGymLeaders, megaLeague, megaEvilBosses, megaOtherBosses,
                megaEveryone, megaFromLevel);
    }

    public boolean isMegaFinaleReplace() {
        return megaFinaleReplace;
    }

    /** Replace a last Pokemon that has no Mega Evolution by one that has. */
    public void setMegaFinaleReplace(boolean replace) {
        megaFinaleReplace = replace;
    }

    /**
     * Converts the single-choice mega finale scope of the older settings format ("none", "leaders", "boss", "all")
     * into tiers, adding to whatever is already set. Returns false if the text is not a known scope. "boss" kept its
     * old meaning (gym leaders, league and evil-team bosses; it never covered rivals).
     */
    static boolean applyOldMegaFinaleScope(YaoSettings settings, String text) {
        if (text == null) {
            return false;
        }
        switch (text.strip().toLowerCase(java.util.Locale.ROOT)) {
            case "none", "off" -> {
            }
            case "leaders", "leader", "leaders-league", "leaders_and_league", "gymleaders" -> {
                settings.megaGymLeaders = true;
                settings.megaLeague = true;
            }
            case "boss", "bosses" -> {
                settings.megaGymLeaders = true;
                settings.megaLeague = true;
                settings.megaEvilBosses = true;
            }
            case "all" -> settings.megaEveryone = true;
            default -> {
                return false;
            }
        }
        return true;
    }

    // ---------------- battle style rules ----------------

    public List<BattleStyleRule> getBattleStyleRules() {
        return java.util.Collections.unmodifiableList(battleStyleRules);
    }

    /**
     * Adds a rule. A chance outside 1 to 100 is clamped with a warning, a null group or style is dropped with a
     * warning, and rules beyond {@link #MAX_BATTLE_STYLE_RULES} are dropped with a warning. Returns true if added.
     */
    public boolean addBattleStyleRule(TrainerGroups.Group group, RuleStyle style, int chance) {
        if (group == null || style == null) {
            warnings.add("A battle style rule with an unknown trainer group or style was ignored.");
            return false;
        }
        if (battleStyleRules.size() >= MAX_BATTLE_STYLE_RULES) {
            warnings.add("Only " + MAX_BATTLE_STYLE_RULES + " battle style rules are used; the extra ones were ignored.");
            return false;
        }
        int fixed = Math.max(1, Math.min(100, chance));
        if (fixed != chance) {
            warnings.add("Battle style chance " + chance + " is not valid; using " + fixed + " instead.");
        }
        battleStyleRules.add(new BattleStyleRule(group, style, fixed));
        return true;
    }

    public static RuleStyle parseRuleStyle(String text) {
        if (text == null) {
            return null;
        }
        switch (text.strip().toLowerCase(java.util.Locale.ROOT).replace("_battle", "")) {
            case "double" -> {
                return RuleStyle.DOUBLE;
            }
            case "triple" -> {
                return RuleStyle.TRIPLE;
            }
            case "rotation" -> {
                return RuleStyle.ROTATION;
            }
            default -> {
                return null;
            }
        }
    }

    // ---------------- trainer moves and battle items (added 13/10/2026) ----------------

    /** What "Better movesets" does with the strength of the moves chosen. */
    public enum MovesetCurveMode {
        OFF, GENTLE, BALANCED, CHALLENGING, CUSTOM
    }

    /** Added 19/12/2026: editable power floor/ceiling milestone for Custom moveset curve (floor 0 = no min, ceiling 9999 = unlimited). */
    public record MovesetMilestone(int level, int floor, int ceiling) {
        public static MovesetMilestone sanitize(int level, int floor, int ceiling) {
            int lv = Math.max(1, Math.min(100, level));
            int flr = Math.max(0, Math.min(200, floor));
            int ceil = (ceiling <= 0 || ceiling >= 9999) ? 9999 : Math.max(Math.max(40, flr), Math.min(999, ceiling));
            return new MovesetMilestone(lv, flr, ceil);
        }
    }

    public static List<MovesetMilestone> defaultMovesetCurve() {
        return List.of(
                new MovesetMilestone(14, 28, 66),
                new MovesetMilestone(26, 42, 88),
                new MovesetMilestone(42, 58, 124),
                new MovesetMilestone(60, 65, 155));
    }

    private boolean incrementalMovesets = true;
    private MovesetCurveMode movesetCurveMode = MovesetCurveMode.BALANCED;
    private boolean movesetCurveBoss = true;
    private boolean movesetCurveImportant = true;
    private boolean movesetCurveRegular = true;
    private final List<MovesetMilestone> movesetCustomCurve = new ArrayList<>();
    private int movesetEarlyCeiling = 64;
    private int movesetLateCeiling = 155;
    private int movesetEarlyFloor = 25;
    private int movesetLateFloor = 65;

    public boolean isMovesetCurveBoss() { return movesetCurveBoss; }
    public void setMovesetCurveBoss(boolean v) { movesetCurveBoss = v; }
    public boolean isMovesetCurveImportant() { return movesetCurveImportant; }
    public void setMovesetCurveImportant(boolean v) { movesetCurveImportant = v; }
    public boolean isMovesetCurveRegular() { return movesetCurveRegular; }
    public void setMovesetCurveRegular(boolean v) { movesetCurveRegular = v; }
    public boolean isMovesetCurveEnabledFor(boolean boss, boolean important, boolean regular) {
        if (boss) return movesetCurveBoss;
        if (important) return movesetCurveImportant;
        if (regular) return movesetCurveRegular;
        return movesetCurveRegular;
    }

    public List<MovesetMilestone> getMovesetCustomCurve() {
        return movesetCustomCurve.isEmpty() ? defaultMovesetCurve() : Collections.unmodifiableList(movesetCustomCurve);
    }
    public boolean hasCustomMovesetCurve() { return !movesetCustomCurve.isEmpty(); }
    public void setMovesetCustomCurve(List<MovesetMilestone> curve) {
        movesetCustomCurve.clear();
        if (curve == null || curve.isEmpty()) return;
        List<MovesetMilestone> clean = new ArrayList<>();
        for (MovesetMilestone m : curve) {
            if (m == null) continue;
            clean.add(MovesetMilestone.sanitize(m.level(), m.floor(), m.ceiling()));
            if (clean.size() >= 10) break;
        }
        clean.sort(java.util.Comparator.comparingInt(MovesetMilestone::level));
        movesetCustomCurve.addAll(clean);
    }

    public MovesetCurveMode getMovesetCurveMode() {
        return incrementalMovesets ? movesetCurveMode : MovesetCurveMode.OFF;
    }
    public void setMovesetCurveMode(MovesetCurveMode mode) {
        if (mode == null || mode == MovesetCurveMode.OFF) {
            this.movesetCurveMode = MovesetCurveMode.OFF;
            this.incrementalMovesets = false;
        } else {
            this.movesetCurveMode = mode;
            this.incrementalMovesets = true;
        }
    }
    public void setMovesetCurveMode(String mode) {
        if (mode == null || mode.isBlank()) { setMovesetCurveMode(MovesetCurveMode.BALANCED); return; }
        switch (mode.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "off", "none", "false", "0" -> setMovesetCurveMode(MovesetCurveMode.OFF);
            case "gentle", "easy" -> setMovesetCurveMode(MovesetCurveMode.GENTLE);
            case "balanced", "standard", "normal", "true", "1" -> setMovesetCurveMode(MovesetCurveMode.BALANCED);
            case "challenging", "hard" -> setMovesetCurveMode(MovesetCurveMode.CHALLENGING);
            case "custom" -> setMovesetCurveMode(MovesetCurveMode.CUSTOM);
            default -> {
                warnings.add("Invalid moveset curve \"" + mode + "\"; using balanced instead.");
                setMovesetCurveMode(MovesetCurveMode.BALANCED);
            }
        }
    }
    public int getMovesetEarlyCeiling() { return movesetEarlyCeiling; }
    public void setMovesetEarlyCeiling(int v) { movesetEarlyCeiling = Math.max(40, Math.min(250, v)); }
    public int getMovesetLateCeiling() { return movesetLateCeiling; }
    public void setMovesetLateCeiling(int v) { movesetLateCeiling = Math.max(60, Math.min(250, v)); }
    public int getMovesetEarlyFloor() { return movesetEarlyFloor; }
    public void setMovesetEarlyFloor(int v) { movesetEarlyFloor = Math.max(0, Math.min(100, v)); }
    public int getMovesetLateFloor() { return movesetLateFloor; }
    public void setMovesetLateFloor(int v) { movesetLateFloor = Math.max(0, Math.min(120, v)); }

    /** How trainers' battle items (Potion, Full Restore...) are handled. */
    public enum TrainerItemMode {
        /** The game's own items are left alone. */
        UNCHANGED,
        /** Items are limited by trainer tier and stage of the game, see {@link TrainerBattleItemRules}. */
        TIERED
    }

    private TrainerItemMode trainerItemMode = TrainerItemMode.TIERED;
    private boolean regularTrainersKeepItems = false;

    public boolean isIncrementalMovesets() {
        return incrementalMovesets;
    }

    public void setIncrementalMovesets(boolean on) {
        this.incrementalMovesets = on;
        if (!on) {
            this.movesetCurveMode = MovesetCurveMode.OFF;
        } else if (this.movesetCurveMode == MovesetCurveMode.OFF) {
            this.movesetCurveMode = MovesetCurveMode.BALANCED;
        }
    }

    public TrainerItemMode getTrainerItemMode() {
        return trainerItemMode;
    }

    public void setTrainerItemMode(TrainerItemMode mode) {
        this.trainerItemMode = mode == null ? TrainerItemMode.TIERED : mode;
    }

    /** Parses "tiered" or "unchanged"; anything else falls back to tiered with a warning. */
    public void setTrainerItemMode(String text) {
        String t = text == null ? "" : text.strip().toLowerCase(java.util.Locale.ROOT);
        switch (t) {
            case "unchanged", "off", "none" -> trainerItemMode = TrainerItemMode.UNCHANGED;
            case "tiered", "on" -> trainerItemMode = TrainerItemMode.TIERED;
            default -> {
                warnings.add("Unknown trainer item mode \"" + abbreviate(String.valueOf(text)) + "\"; using the tiered rules.");
                trainerItemMode = TrainerItemMode.TIERED;
            }
        }
    }

    public boolean isRegularTrainersKeepItems() {
        return regularTrainersKeepItems;
    }

    public void setRegularTrainersKeepItems(boolean keep) {
        this.regularTrainersKeepItems = keep;
    }

    // ---------------- fully evolved by level ----------------

    public int getFullyEvolvedByLevel() {
        return fullyEvolvedByLevel;
    }

    /** 0 turns it off; otherwise the level every Pokemon is fully evolved by (15 to 100, clamped with a warning). */
    public void setFullyEvolvedByLevel(int level) {
        if (level <= 0) {
            fullyEvolvedByLevel = 0;
            return;
        }
        int fixed = Math.max(MIN_FULLY_EVOLVED_LEVEL, Math.min(MAX_FULLY_EVOLVED_LEVEL, level));
        if (fixed != level) {
            warnings.add("Fully evolved by level " + level + " is not valid; using " + fixed + " instead.");
        }
        fullyEvolvedByLevel = fixed;
    }

    // ---------------- egg boxes ----------------

    public int getEggBoxCount() {
        return eggBoxCount;
    }

    /** How many eggs the game hands over, 0 to {@value #MAX_EGG_BOX}; 0 turns the feature off. Out of range values are moved. */
    public void setEggBoxCount(int count) {
        int fixed = Math.max(0, Math.min(MAX_EGG_BOX, count));
        if (fixed != count) {
            warnings.add("Egg box size " + count + " is not valid; using " + fixed + " instead.");
        }
        eggBoxCount = fixed;
    }

    public EggLegendary getEggBoxLegendary() {
        return eggBoxLegendary;
    }

    public void setEggBoxLegendary(EggLegendary mode) {
        eggBoxLegendary = mode == null ? EggLegendary.ANY : mode;
    }

    /** The evolution line lengths (1 to 3) the eggs may have; empty means any. */
    public java.util.Set<Integer> getEggBoxStages() {
        return Collections.unmodifiableSet(eggBoxStages);
    }

    public void setEggBoxStages(java.util.Collection<Integer> stages) {
        eggBoxStages.clear();
        if (stages == null) {
            return;
        }
        for (Integer stage : stages) {
            if (stage != null && stage >= 1 && stage <= 3) {
                eggBoxStages.add(stage);
            } else {
                warnings.add("Egg line length " + stage + " is not valid (1 to 3) and was ignored.");
            }
        }
    }

    public boolean isEggBoxBasicOnly() {
        return eggBoxBasicOnly;
    }

    /** Only Pokemon that do not evolve from anything (the way eggs normally are). */
    public void setEggBoxBasicOnly(boolean basicOnly) {
        eggBoxBasicOnly = basicOnly;
    }

    public boolean isEggBoxDuplicates() {
        return eggBoxDuplicates;
    }

    /** Whether the same species may appear more than once in the box. */
    public void setEggBoxDuplicates(boolean duplicates) {
        eggBoxDuplicates = duplicates;
    }

    // ---------------- stat floor ----------------

    public int getBoostFloorBst() {
        return boostFloorBst;
    }

    /** Every Pokemon below this base stat total is raised to it. 0 turns it off; above 1530 is moved to 1530. */
    public void setBoostFloorBst(int floor) {
        int fixed = Math.max(0, Math.min(MAX_BASE_STAT_TOTAL, floor));
        if (fixed != floor) {
            warnings.add("Boost floor " + floor + " is not valid; using " + fixed + " instead.");
        }
        boostFloorBst = fixed;
    }

    public int getBoostPercent() {
        return boostPercent;
    }

    /** Every fully evolved Pokemon gets its base stat total raised by this percent. 0 = off; clamped to 0 to 100. */
    public void setBoostPercent(int percent) {
        int fixed = Math.max(0, Math.min(MAX_BOOST_PERCENT, percent));
        if (fixed != percent) {
            warnings.add("Boost percent " + percent + " is not valid; using " + fixed + " instead.");
        }
        boostPercent = fixed;
    }

    // ---------------- per-species stat edits ----------------
    // Added for YAO (11/10/2026): a precise, single-Pokemon alternative to the whole-dex booster above. See
    // PerSpeciesStatEditor for how an edit is actually applied to a loaded game.

    /** The game's own universal per-stat cap (same as {@code BaseStats.STAT_MAX}); the real, narrower minimum and
     * maximum for a given stat in the loaded game are applied later, by {@link PerSpeciesStatEditor}. */
    public static final int MAX_STAT_VALUE = 255;

    public static final int MAX_STAT_EDITS = 256;
    public static final int MIN_QUICK_STAT_PERCENT = -90;
    public static final int MAX_QUICK_STAT_PERCENT = 300;

    public enum StatEditMode { QUICK, FINE_TUNE }

    /**
     * One Pokemon's stat edit. In {@link StatEditMode#QUICK}, {@code percent} is the only field that matters (the
     * six stats are 0); in {@link StatEditMode#FINE_TUNE}, the six stats are the only fields that matter.
     */
    public record StatEdit(int speciesNumber, StatEditMode mode, int percent, int hp, int attack, int defense,
                            int spatk, int spdef, int speed) {
    }

    // keyed by species number so a Pokemon can only have one edit; the last one set wins
    private final Map<Integer, StatEdit> statEdits = new LinkedHashMap<>();

    public List<StatEdit> getStatEdits() {
        return Collections.unmodifiableList(new ArrayList<>(statEdits.values()));
    }

    /**
     * Quick mode: scale this Pokemon's whole stat spread by a percentage, keeping its shape, the same way as the
     * whole-dex booster but scoped to one species. Unlike the booster this can also lower stats (down to -90%),
     * since this is meant as a precise, deliberate edit rather than a "never make a Pokemon weaker" bulk pass.
     */
    public boolean addQuickStatEdit(int speciesNumber, int percent) {
        if (speciesNumber <= 0) {
            warnings.add("Stat edit for an invalid Pokemon (" + speciesNumber + ") was ignored.");
            return false;
        }
        if (!statEdits.containsKey(speciesNumber) && statEdits.size() >= MAX_STAT_EDITS) {
            warnings.add("Only " + MAX_STAT_EDITS + " stat edits are supported; Pokemon #" + speciesNumber
                    + " was ignored.");
            return false;
        }
        int fixed = Math.max(MIN_QUICK_STAT_PERCENT, Math.min(MAX_QUICK_STAT_PERCENT, percent));
        if (fixed != percent) {
            warnings.add("Stat edit percentage " + percent + " for Pokemon #" + speciesNumber + " is not valid; "
                    + "using " + fixed + " instead.");
        }
        statEdits.put(speciesNumber, new StatEdit(speciesNumber, StatEditMode.QUICK, fixed, 0, 0, 0, 0, 0, 0));
        return true;
    }

    /**
     * Fine-tune mode: set this Pokemon's six base stats to exact values. Each value is clamped here only to the
     * game-wide 0 to {@value #MAX_STAT_VALUE} range; the real, narrower bounds for the loaded game (for example
     * Shedinja's HP of 1, or this game's own highest Speed) are applied later by {@link PerSpeciesStatEditor}, which
     * is the only place that actually knows the loaded game's data.
     */
    public boolean addFineTuneStatEdit(int speciesNumber, int hp, int attack, int defense, int spatk, int spdef,
                                        int speed) {
        if (speciesNumber <= 0) {
            warnings.add("Stat edit for an invalid Pokemon (" + speciesNumber + ") was ignored.");
            return false;
        }
        if (!statEdits.containsKey(speciesNumber) && statEdits.size() >= MAX_STAT_EDITS) {
            warnings.add("Only " + MAX_STAT_EDITS + " stat edits are supported; Pokemon #" + speciesNumber
                    + " was ignored.");
            return false;
        }
        int[] raw = {hp, attack, defense, spatk, spdef, speed};
        int[] fixed = new int[6];
        boolean repaired = false;
        for (int i = 0; i < 6; i++) {
            fixed[i] = Math.max(0, Math.min(MAX_STAT_VALUE, raw[i]));
            repaired |= fixed[i] != raw[i];
        }
        if (repaired) {
            warnings.add("Stat edit for Pokemon #" + speciesNumber + " had a stat outside 0-" + MAX_STAT_VALUE
                    + "; it was moved into range.");
        }
        statEdits.put(speciesNumber, new StatEdit(speciesNumber, StatEditMode.FINE_TUNE, 0, fixed[0], fixed[1],
                fixed[2], fixed[3], fixed[4], fixed[5]));
        return true;
    }

    // ---------------- per-species type edits (added 15/10/2026, v1.1.0) ----------------

    public static final int MAX_TYPE_EDITS = 256;

    /**
     * One Pokemon's type edit. {@code primary} and {@code secondary} are {@link com.uprfvx.romio.gamedata.Type}
     * names in upper case, or "" to leave that slot as it is. {@code secondary} may also be {@value #NO_TYPE}, which
     * removes the second type. Which types really exist depends on the loaded game (no Fairy before Gen 6), that is
     * checked when the edit is applied, see {@link PerSpeciesTypeEditor}.
     */
    public record TypeEdit(int speciesNumber, String primary, String secondary) {
    }

    /** The {@link TypeEdit#secondary()} value that removes the second type. */
    public static final String NO_TYPE = "NONE";

    private final Map<Integer, TypeEdit> typeEdits = new LinkedHashMap<>();

    public List<TypeEdit> getTypeEdits() {
        return Collections.unmodifiableList(new ArrayList<>(typeEdits.values()));
    }

    /**
     * Adds (or replaces) the type edit of a Pokemon. A type name that is not a known type is dropped with a warning
     * (the slot is then left as it is); an edit that changes nothing is ignored.
     */
    public boolean addTypeEdit(int speciesNumber, String primary, String secondary) {
        if (speciesNumber <= 0) {
            warnings.add("Type edit for an invalid Pokemon (" + speciesNumber + ") was ignored.");
            return false;
        }
        if (!typeEdits.containsKey(speciesNumber) && typeEdits.size() >= MAX_TYPE_EDITS) {
            warnings.add("Only " + MAX_TYPE_EDITS + " type edits are supported; Pokemon #" + speciesNumber
                    + " was ignored.");
            return false;
        }
        String first = cleanTypeName(primary, false, speciesNumber);
        String second = cleanTypeName(secondary, true, speciesNumber);
        if (first.isEmpty() && second.isEmpty()) {
            typeEdits.remove(speciesNumber);
            return false;
        }
        typeEdits.put(speciesNumber, new TypeEdit(speciesNumber, first, second));
        return true;
    }

    private String cleanTypeName(String raw, boolean allowNone, int speciesNumber) {
        String text = raw == null ? "" : raw.strip().toUpperCase(java.util.Locale.ROOT);
        if (text.isEmpty() || text.equals("-") || text.equals("KEEP")) {
            return "";
        }
        if (allowNone && (text.equals(NO_TYPE) || text.equals("NO") || text.equals("OFF"))) {
            return NO_TYPE;
        }
        try {
            return com.uprfvx.romio.gamedata.Type.valueOf(text).name();
        } catch (IllegalArgumentException e) {
            warnings.add("Unknown type \"" + abbreviate(String.valueOf(raw)) + "\" in the type edit of Pokemon #"
                    + speciesNumber + " was ignored.");
            return "";
        }
    }

    // ---------------- move edits (added 15/10/2026, v1.1.0) ----------------

    public static final int MAX_MOVE_EDITS = 128;

    /**
     * The edit of one move: any of the keys in {@link MoveEditor#FIELD_KEYS} with a text value (a number, or a type,
     * category or status name). Keys that are not set are left as the game has them. Which of them the loaded game
     * can really store is checked when the edit is applied, see {@link MoveEditor}.
     */
    public record MoveEdit(int moveNumber, Map<String, String> values) {
    }

    private final Map<Integer, MoveEdit> moveEdits = new LinkedHashMap<>();

    public List<MoveEdit> getMoveEdits() {
        return Collections.unmodifiableList(new ArrayList<>(moveEdits.values()));
    }

    /** Adds (or replaces) the edit of a move. Unknown keys and empty values are dropped; an empty edit is ignored. */
    public boolean addMoveEdit(int moveNumber, Map<String, String> values) {
        if (moveNumber <= 0) {
            warnings.add("Move edit for an invalid move (" + moveNumber + ") was ignored.");
            return false;
        }
        if (!moveEdits.containsKey(moveNumber) && moveEdits.size() >= MAX_MOVE_EDITS) {
            warnings.add("Only " + MAX_MOVE_EDITS + " move edits are supported; move #" + moveNumber + " was ignored.");
            return false;
        }
        Map<String, String> clean = new LinkedHashMap<>();
        if (values != null) {
            for (Map.Entry<String, String> e : values.entrySet()) {
                String key = e.getKey() == null ? "" : e.getKey().strip();
                String value = e.getValue() == null ? "" : e.getValue().strip();
                if (value.isEmpty() || value.contains(";") || value.contains("=")) {
                    continue;
                }
                if (!MoveEditor.FIELD_KEYS.contains(key)) {
                    warnings.add("Unknown move edit field \"" + abbreviate(key) + "\" for move #" + moveNumber
                            + " was ignored.");
                    continue;
                }
                clean.put(key, value);
            }
        }
        if (clean.isEmpty()) {
            moveEdits.remove(moveNumber);
            return false;
        }
        moveEdits.put(moveNumber, new MoveEdit(moveNumber, Collections.unmodifiableMap(clean)));
        return true;
    }

    // ---------------- shop item count (added 15/10/2026, v1.1.0) ----------------

    public static final int MAX_SHOP_ITEM_COUNT = 64;

    /** How many items every fully randomized secondary item shop holds. 0 leaves each shop as it is. */
    private int shopItemCount = 0;

    /** How many items every TM shop holds. 0 leaves each TM shop as it is. */
    private int tmShopItemCount = 0;

    public int getShopItemCount() {
        return shopItemCount;
    }

    public void setShopItemCount(int count) {
        int fixed = Math.max(0, Math.min(MAX_SHOP_ITEM_COUNT, count));
        if (fixed != count) {
            warnings.add("Shop item count " + count + " is not valid; using " + fixed + " instead.");
        }
        this.shopItemCount = fixed;
    }

    public int getTmShopItemCount() {
        return tmShopItemCount;
    }

    public void setTmShopItemCount(int count) {
        int fixed = Math.max(0, Math.min(MAX_SHOP_ITEM_COUNT, count));
        if (fixed != count) {
            warnings.add("TM shop item count " + count + " is not valid; using " + fixed + " instead.");
        }
        this.tmShopItemCount = fixed;
    }

    // ---------------- global level modifier (added 15/10/2026, v1.1.0) ----------------

    public static final int MIN_LEVEL_MODIFIER = -90;
    public static final int MAX_LEVEL_MODIFIER = 300;
    public static final int MIN_LEVEL_TARGET_LEAGUE = 30;
    public static final int MAX_LEVEL_TARGET_LEAGUE = 100;
    public static final int DEFAULT_LEVEL_TARGET_LEAGUE = 85;
    public static final int MIN_LEVEL_FLAT_DELTA = -50;
    public static final int MAX_LEVEL_FLAT_DELTA = 50;
    public static final int MAX_TRAINER_LEVEL_SPREAD = 10;

    /** Added 18/12/2026: how the global level modifier computes scaled levels. */
    public enum LevelModifierMode { PERCENT, TARGET_LEAGUE, FLAT, HARD_CAPS }

    /** Added 18/12/2026: curve shape used by TARGET_LEAGUE mode between Lv 5 and the vanilla Champion. */
    public enum LevelCurveShape { GENTLE, BALANCED, STEEP }

    /** Added 18/12/2026: which trainers have their internal team level spread tightened. */
    public enum TrainerSpreadScope { ALL, IMPORTANT }

    /** Percentage added to the level of every trainer, wild, static and gift Pokemon. 0 changes nothing. */
    private int levelModifierPercent = 0;
    private LevelModifierMode levelModifierMode = LevelModifierMode.PERCENT;
    private int levelTargetLeague = DEFAULT_LEVEL_TARGET_LEAGUE;
    private LevelCurveShape levelCurveShape = LevelCurveShape.GENTLE;
    private int levelFlatDelta = 0;
    private java.util.List<Integer> levelCustomCaps = new java.util.ArrayList<>();
    private boolean levelScaleWildAndStatic = true;
    private boolean removeNativeLevelCaps = false;
    /** Transient runtime anchor detected from the loaded ROM (not serialized). */
    private transient int runtimeVanillaLeagueLevel = 0;
    private transient java.util.List<Integer> runtimeVanillaHardCaps = null;

    public int getRuntimeVanillaLeagueLevel() {
        return runtimeVanillaLeagueLevel;
    }

    public void setRuntimeVanillaLeagueLevel(int level) {
        this.runtimeVanillaLeagueLevel = level;
    }

    public java.util.List<Integer> getRuntimeVanillaHardCaps() {
        return runtimeVanillaHardCaps;
    }

    public void setRuntimeVanillaHardCaps(java.util.List<Integer> caps) {
        this.runtimeVanillaHardCaps = caps;
    }
    /** -1 = off; 0..10 = max level gap below a trainer's ace. */
    private int trainerMaxLevelSpread = -1;
    private TrainerSpreadScope trainerSpreadScope = TrainerSpreadScope.ALL;

    public int getLevelModifierPercent() {
        return levelModifierPercent;
    }

    public void setLevelModifierPercent(int percent) {
        int fixed = Math.max(MIN_LEVEL_MODIFIER, Math.min(MAX_LEVEL_MODIFIER, percent));
        if (fixed != percent) {
            warnings.add("Level modifier " + percent + "% is not valid; using " + fixed + "% instead.");
        }
        this.levelModifierPercent = fixed;
    }

    public LevelModifierMode getLevelModifierMode() {
        return levelModifierMode;
    }

    public void setLevelModifierMode(LevelModifierMode mode) {
        this.levelModifierMode = mode != null ? mode : LevelModifierMode.PERCENT;
    }

    public void setLevelModifierMode(String name) {
        if (name == null || name.isBlank()) {
            this.levelModifierMode = LevelModifierMode.PERCENT;
            return;
        }
        switch (name.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "percent", "pct" -> this.levelModifierMode = LevelModifierMode.PERCENT;
            case "target", "target_league", "league" -> this.levelModifierMode = LevelModifierMode.TARGET_LEAGUE;
            case "flat", "additive" -> this.levelModifierMode = LevelModifierMode.FLAT;
            case "hard_caps", "hardcaps", "caps" -> this.levelModifierMode = LevelModifierMode.HARD_CAPS;
            default -> {
                warnings.add("Unknown level modifier mode \"" + name + "\"; using percent instead.");
                this.levelModifierMode = LevelModifierMode.PERCENT;
            }
        }
    }

    public int getLevelTargetLeague() {
        return levelTargetLeague;
    }

    public void setLevelTargetLeague(int target) {
        int fixed = Math.max(MIN_LEVEL_TARGET_LEAGUE, Math.min(MAX_LEVEL_TARGET_LEAGUE, target));
        if (fixed != target) {
            warnings.add("Target League level " + target + " is not valid; using " + fixed + " instead.");
        }
        this.levelTargetLeague = fixed;
    }

    public LevelCurveShape getLevelCurveShape() {
        return levelCurveShape;
    }

    public void setLevelCurveShape(LevelCurveShape shape) {
        this.levelCurveShape = shape != null ? shape : LevelCurveShape.GENTLE;
    }

    public void setLevelCurveShape(String name) {
        if (name == null || name.isBlank()) {
            this.levelCurveShape = LevelCurveShape.GENTLE;
            return;
        }
        switch (name.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "gentle", "gradual" -> this.levelCurveShape = LevelCurveShape.GENTLE;
            case "balanced", "linear" -> this.levelCurveShape = LevelCurveShape.BALANCED;
            case "steep", "front", "front_loaded" -> this.levelCurveShape = LevelCurveShape.STEEP;
            default -> {
                warnings.add("Unknown level curve shape \"" + name + "\"; using gentle instead.");
                this.levelCurveShape = LevelCurveShape.GENTLE;
            }
        }
    }

    public int getLevelFlatDelta() {
        return levelFlatDelta;
    }

    public java.util.List<Integer> getLevelCustomCaps() {
        return java.util.Collections.unmodifiableList(levelCustomCaps);
    }

    public void setLevelCustomCaps(java.util.List<Integer> caps) {
        this.levelCustomCaps.clear();
        if (caps == null) return;
        for (Integer c : caps) {
            if (c == null) continue;
            this.levelCustomCaps.add(Math.max(1, Math.min(100, c)));
        }
    }

    public void setLevelFlatDelta(int delta) {
        int fixed = Math.max(MIN_LEVEL_FLAT_DELTA, Math.min(MAX_LEVEL_FLAT_DELTA, delta));
        if (fixed != delta) {
            warnings.add("Flat level delta " + delta + " is not valid; using " + fixed + " instead.");
        }
        this.levelFlatDelta = fixed;
    }

    public boolean isLevelScaleWildAndStatic() {
        return levelScaleWildAndStatic;
    }

    public void setLevelScaleWildAndStatic(boolean scale) {
        this.levelScaleWildAndStatic = scale;
    }

    public boolean isRemoveNativeLevelCaps() {
        return removeNativeLevelCaps;
    }

    public void setRemoveNativeLevelCaps(boolean remove) {
        this.removeNativeLevelCaps = remove;
    }

    public int getTrainerMaxLevelSpread() {
        return trainerMaxLevelSpread;
    }

    public void setTrainerMaxLevelSpread(int spread) {
        if (spread < 0) {
            this.trainerMaxLevelSpread = -1;
            return;
        }
        int fixed = Math.min(MAX_TRAINER_LEVEL_SPREAD, spread);
        if (fixed != spread) {
            warnings.add("Trainer max level spread " + spread + " is not valid; using " + fixed + " instead.");
        }
        this.trainerMaxLevelSpread = fixed;
    }

    public TrainerSpreadScope getTrainerSpreadScope() {
        return trainerSpreadScope;
    }

    public void setTrainerSpreadScope(TrainerSpreadScope scope) {
        this.trainerSpreadScope = scope != null ? scope : TrainerSpreadScope.ALL;
    }

    public void setTrainerSpreadScope(String name) {
        if (name == null || name.isBlank()) {
            this.trainerSpreadScope = TrainerSpreadScope.ALL;
            return;
        }
        switch (name.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "all" -> this.trainerSpreadScope = TrainerSpreadScope.ALL;
            case "important", "bosses", "boss" -> this.trainerSpreadScope = TrainerSpreadScope.IMPORTANT;
            default -> {
                warnings.add("Unknown trainer spread scope \"" + name + "\"; using all instead.");
                this.trainerSpreadScope = TrainerSpreadScope.ALL;
            }
        }
    }

    /** True when the global level modifier is active in any mode (percent, target league, flat delta, or hard caps). */
    public boolean isGlobalLevelModifierActive() {
        return switch (levelModifierMode) {
            case PERCENT -> levelModifierPercent != 0;
            case TARGET_LEAGUE -> levelTargetLeague > 0;
            case FLAT -> levelFlatDelta != 0;
            case HARD_CAPS -> !levelCustomCaps.isEmpty();
        };
    }

    // ---------------- TM scope (added 15/10/2026, v1.1.0) ----------------

    /**
     * Which TM items get randomized, independently of the Items settings. FOLLOW_ITEMS keeps the old behaviour (TMs
     * in shops and on the floor follow the shop and field item settings). NONE never touches a TM item, SHOPS only
     * the TMs sold in shops, FLOOR only the TMs lying on the ground, BOTH both of them, whatever the item settings say.
     */
    public enum TmScope { FOLLOW_ITEMS, NONE, SHOPS, FLOOR, BOTH;

        public boolean randomizesShops() {
            return this == SHOPS || this == BOTH;
        }

        public boolean randomizesFloor() {
            return this == FLOOR || this == BOTH;
        }
    }

    private TmScope tmScope = TmScope.FOLLOW_ITEMS;

    public TmScope getTmScope() {
        return tmScope;
    }

    public void setTmScope(TmScope scope) {
        this.tmScope = scope == null ? TmScope.FOLLOW_ITEMS : scope;
    }

    /** Parses "follow", "none", "shops", "floor" or "both"; anything else falls back to follow with a warning. */
    public void setTmScope(String text) {
        String t = text == null ? "" : text.strip().toLowerCase(java.util.Locale.ROOT);
        switch (t) {
            case "follow", "follow_items", "items", "default" -> tmScope = TmScope.FOLLOW_ITEMS;
            case "none", "off" -> tmScope = TmScope.NONE;
            case "shops", "shop" -> tmScope = TmScope.SHOPS;
            case "floor", "field" -> tmScope = TmScope.FLOOR;
            case "both", "all" -> tmScope = TmScope.BOTH;
            default -> {
                warnings.add("Unknown TM scope \"" + abbreviate(String.valueOf(text)) + "\"; the Items settings are followed.");
                tmScope = TmScope.FOLLOW_ITEMS;
            }
        }
    }

    // ---------------- custom evolutions ----------------

    public List<EvolutionEdit> getEvolutionEdits() {
        return Collections.unmodifiableList(evolutionEdits);
    }

    public List<EvolutionRemoval> getEvolutionRemovals() {
        return Collections.unmodifiableList(evolutionRemovals);
    }

    /** Adds an evolution to set. Invalid input (ids, type NONE or ITEM) is dropped with a warning. */
    public boolean addEvolutionEdit(int from, int to, com.uprfvx.romio.gamedata.EvolutionType type, int extra) {
        if (from <= 0 || to <= 0 || from == to) {
            warnings.add("Evolution edit " + from + " to " + to + " is not valid and was ignored.");
            return false;
        }
        if (type == null || type == com.uprfvx.romio.gamedata.EvolutionType.NONE
                || type == com.uprfvx.romio.gamedata.EvolutionType.ITEM) {
            warnings.add("Evolution method " + type + " cannot be used and the edit " + from + " to " + to
                    + " was ignored.");
            return false;
        }
        if (evolutionEdits.size() >= MAX_EVOLUTION_EDITS) {
            warnings.add("Only " + MAX_EVOLUTION_EDITS + " evolution edits are supported; one was ignored.");
            return false;
        }
        // the same pair twice: the later one replaces the earlier one
        evolutionEdits.removeIf(e -> e.fromSpecies() == from && e.toSpecies() == to);
        evolutionEdits.add(new EvolutionEdit(from, to, type, Math.max(0, extra)));
        return true;
    }

    public boolean addEvolutionRemoval(int from, int to) {
        if (from <= 0 || to <= 0 || from == to) {
            warnings.add("Evolution removal " + from + " to " + to + " is not valid and was ignored.");
            return false;
        }
        if (evolutionRemovals.size() >= MAX_EVOLUTION_EDITS) {
            warnings.add("Only " + MAX_EVOLUTION_EDITS + " evolution removals are supported; one was ignored.");
            return false;
        }
        EvolutionRemoval removal = new EvolutionRemoval(from, to);
        if (!evolutionRemovals.contains(removal)) {
            evolutionRemovals.add(removal);
        }
        return true;
    }

    public int getEvolutionScaleMinLevel() {
        return evolutionScaleMinLevel;
    }

    public int getEvolutionScalePercent() {
        return evolutionScalePercent;
    }

    public EvolutionScaleScope getEvolutionScaleScope() {
        return evolutionScaleScope;
    }

    public void setEvolutionScaleScope(EvolutionScaleScope scope) {
        this.evolutionScaleScope = scope != null ? scope : EvolutionScaleScope.ALL;
    }

    public void setEvolutionScaleScope(String name) {
        if (name == null || name.isBlank()) { this.evolutionScaleScope = EvolutionScaleScope.ALL; return; }
        switch (name.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "non_final", "early_mid", "middle" -> this.evolutionScaleScope = EvolutionScaleScope.NON_FINAL;
            case "final_only", "final" -> this.evolutionScaleScope = EvolutionScaleScope.FINAL_ONLY;
            default -> this.evolutionScaleScope = EvolutionScaleScope.ALL;
        }
    }

    public int getEvolutionScaleMinGap() {
        return evolutionScaleMinGap;
    }

    public void setEvolutionScaleMinGap(int gap) {
        this.evolutionScaleMinGap = Math.max(0, Math.min(30, gap));
    }

    public int getEvolutionScaleSingleFloor() {
        return evolutionScaleSingleFloor;
    }

    public void setEvolutionScaleSingleFloor(int floor) {
        this.evolutionScaleSingleFloor = Math.max(0, Math.min(60, floor));
    }

    /**
     * Lowers every level-up evolution at or above {@code minLevel} by {@code percent}. The minimum level is moved
     * into 2 to 100 and the percentage into 0 to 90 (0 turns it off), each repair reported as a warning.
     */
    public void setEvolutionLevelScale(int minLevel, int percent) {
        int fixedLevel = Math.max(2, Math.min(100, minLevel));
        int fixedPercent = Math.max(0, Math.min(90, percent));
        if (fixedLevel != minLevel || fixedPercent != percent) {
            warnings.add("Evolution level scale " + minLevel + ":" + percent + " is not valid; using " + fixedLevel
                    + ":" + fixedPercent + " instead.");
        }
        evolutionScaleMinLevel = fixedLevel;
        evolutionScalePercent = fixedPercent;
    }

    public LockeMode getLockeMode() {
        return lockeMode;
    }

    public void setLockeMode(LockeMode mode) {
        this.lockeMode = mode == null ? LockeMode.NONE : mode;
    }

    /** The shiny chance as a percentage with one decimal, from 0.0 to 100.0. */
    public double getShinyChancePercent() {
        return shinyChancePermille / 10.0;
    }

    public int getShinyChancePermille() {
        return shinyChancePermille;
    }

    /**
     * Sets the shiny chance in percent. Decimals are kept to one place (12.34 becomes 12.3). A value outside
     * 0 to 100 is moved to the nearest valid one, and one that is not a number becomes 0, each with a warning.
     */
    public void setShinyChancePercent(double percent) {
        if (Double.isNaN(percent)) {
            warnings.add("The shiny chance is not a number; using 0 instead.");
            shinyChancePermille = 0;
            return;
        }
        double clamped = Math.max(0.0, Math.min(100.0, percent));
        if (clamped != percent) {
            warnings.add("Shiny chance " + percent + " is not valid; using " + clamped + " instead.");
        }
        shinyChancePermille = (int) Math.round(clamped * 10.0);
    }

    public boolean isCodePatchesAccepted() {
        return codePatchesAccepted;
    }

    public void setCodePatchesAccepted(boolean accepted) {
        this.codePatchesAccepted = accepted;
    }

    /** True if some chosen option needs a code patch, so the notice has to be shown. */
    public boolean needsCodePatchConsent() {
        return shinyChancePermille > 0 || lockeMode != LockeMode.NONE;
    }

    /** What the randomization did with these settings (applied, skipped and why), for the log. */
    public List<String> getRunNotes() {
        return Collections.unmodifiableList(runNotes);
    }

    public void addRunNote(String note) {
        runNotes.add(note);
    }

    /** Problems found (and already handled) while reading or building these settings. */
    public List<String> getWarnings() {
        return Collections.unmodifiableList(warnings);
    }

    public void addWarning(String warning) {
        warnings.add(warning);
    }

    /**
     * Replaces the custom items. Entries are sanitized one by one, see {@link #addCustomShopItem}.
     */
    public void setCustomShopItems(List<CustomShopItem> items) {
        customShopItems.clear();
        for (CustomShopItem item : items) {
            addCustomShopItem(item.itemId(), item.price());
        }
    }

    /**
     * Adds an item, repairing or dropping bad input instead of failing.
     * An item id that is not positive is dropped. A price that is not positive becomes 1, and a price
     * above {@link #MAX_REASONABLE_PRICE} is capped. Beyond {@link #MAX_CUSTOM_SHOP_ITEMS} items the
     * extra ones are dropped, but re-pricing an item that is already listed always works.
     *
     * @return whether the item is now in the list
     */
    public boolean addCustomShopItem(int itemId, int price) {
        if (itemId <= 0) {
            warnings.add("Shop item with invalid id " + itemId + " was ignored.");
            return false;
        }
        if (!customShopItems.containsKey(itemId) && customShopItems.size() >= MAX_CUSTOM_SHOP_ITEMS) {
            warnings.add("Only " + MAX_CUSTOM_SHOP_ITEMS + " custom shop items are supported; item #" + itemId
                    + " was ignored.");
            return false;
        }
        int fixed = Math.min(Math.max(price, 1), MAX_REASONABLE_PRICE);
        if (fixed != price) {
            warnings.add("Price " + price + " for item #" + itemId + " is not valid; using " + fixed + " instead.");
        }
        customShopItems.put(itemId, new CustomShopItem(itemId, fixed));
        return true;
    }

    /** True if no YAO-only setting differs from its default, i.e. there is nothing worth saving. */
    public boolean isDefault() {
        return customShopItems.isEmpty() && shinyChancePermille == 0 && lockeMode == LockeMode.NONE
                && !keepBasicShopItems && protectedShopItems.isEmpty()
                && boostFloorBst == 0 && boostPercent == 0 && eggBoxCount == 0 && !isMegaFinaleOn()
                && battleStyleRules.isEmpty() && fullyEvolvedByLevel == 0 && !stoneEvolutionsAlsoLevel && playerSpriteMale.isEmpty() && playerSpriteFemale.isEmpty()
                && evolutionEdits.isEmpty() && evolutionRemovals.isEmpty() && evolutionScalePercent == 0
                && statEdits.isEmpty() && incrementalMovesets && trainerItemMode == TrainerItemMode.TIERED
                && !regularTrainersKeepItems
                && typeEdits.isEmpty() && moveEdits.isEmpty() && shopItemCount == 0 && tmShopItemCount == 0
                && !isGlobalLevelModifierActive() && levelScaleWildAndStatic && !removeNativeLevelCaps && trainerMaxLevelSpread < 0
                && trainerSpreadScope == TrainerSpreadScope.ALL
                && tmScope == TmScope.FOLLOW_ITEMS && healingMovePp == 0 && boostingMovePp == 0 && protectingMovePp == 0 && !tradeAnyPokemon
                && !staticNoLegendaries && !staticNoUltraBeasts && !tradeNoLegendaries && !tradeNoUltraBeasts
                && gauntletMode == GauntletMode.CAP && gauntletCap == GauntletRules.DEFAULT_CAP
                && !stoneEvolutionLearnsets && !earlyPlayerMega && !disableEnemyMegas && !hardLevelCaps && !megaNormalPoint && !spoilerFreeAbilityCapsule
                && excludedAbilities.isEmpty() && excludedMovesAll.isEmpty() && excludedMovesTms.isEmpty()
                && excludedMovesTutors.isEmpty() && excludedMovesLearnsets.isEmpty()
                && independentSectionSeeds && starterReroll == 0
                && movesetsMatchStats && movesetsDropWeakLate && movesetsAllowStatus;
    }

    public YaoSettings copy() {
        YaoSettings copy = new YaoSettings();
        copy.customShopItems.putAll(customShopItems);
        copy.shinyChancePermille = shinyChancePermille;
        copy.lockeMode = lockeMode;
        copy.keepBasicShopItems = keepBasicShopItems;
        copy.protectedShopItems.addAll(protectedShopItems);
        copy.boostFloorBst = boostFloorBst;
        copy.boostPercent = boostPercent;
        copy.statEdits.putAll(statEdits);
        copy.typeEdits.putAll(typeEdits);
        copy.moveEdits.putAll(moveEdits);
        copy.shopItemCount = shopItemCount;
        copy.tmShopItemCount = tmShopItemCount;
        copy.levelModifierPercent = levelModifierPercent;
        copy.levelModifierMode = levelModifierMode;
        copy.levelTargetLeague = levelTargetLeague;
        copy.levelCurveShape = levelCurveShape;
        copy.levelFlatDelta = levelFlatDelta;
        copy.levelCustomCaps.addAll(levelCustomCaps);
        copy.levelScaleWildAndStatic = levelScaleWildAndStatic;
        copy.removeNativeLevelCaps = removeNativeLevelCaps;
        copy.trainerMaxLevelSpread = trainerMaxLevelSpread;
        copy.trainerSpreadScope = trainerSpreadScope;
        copy.tmScope = tmScope;
        copy.eggBoxCount = eggBoxCount;
        copy.megaGymLeaders = megaGymLeaders;
        copy.megaLeague = megaLeague;
        copy.megaEvilBosses = megaEvilBosses;
        copy.megaOtherBosses = megaOtherBosses;
        copy.megaEveryone = megaEveryone;
        copy.megaFromLevel = megaFromLevel;
        copy.megaNormalPoint = megaNormalPoint;
        copy.battleStyleRules.addAll(battleStyleRules);
        copy.fullyEvolvedByLevel = fullyEvolvedByLevel;
        copy.incrementalMovesets = incrementalMovesets;
        copy.movesetCurveMode = movesetCurveMode;
        copy.movesetCurveBoss = movesetCurveBoss;
        copy.movesetCurveImportant = movesetCurveImportant;
        copy.movesetCurveRegular = movesetCurveRegular;
        copy.movesetCustomCurve.addAll(movesetCustomCurve);
        copy.movesetEarlyCeiling = movesetEarlyCeiling;
        copy.movesetLateCeiling = movesetLateCeiling;
        copy.movesetEarlyFloor = movesetEarlyFloor;
        copy.movesetLateFloor = movesetLateFloor;
        copy.trainerItemMode = trainerItemMode;
        copy.regularTrainersKeepItems = regularTrainersKeepItems;
        copy.stoneEvolutionsAlsoLevel = stoneEvolutionsAlsoLevel;
        copy.stoneEvolutionLearnsets = stoneEvolutionLearnsets;
        copy.earlyGameTeamCapMode = earlyGameTeamCapMode;
        copy.earlyGameProtectRival1 = earlyGameProtectRival1;
        copy.earlyGameTrimOversized = earlyGameTrimOversized;
        copy.earlyGameCustomSteps.addAll(earlyGameCustomSteps);
        copy.incrementalDifficulty = incrementalDifficulty;
        copy.incrementalDifficultyWild = incrementalDifficultyWild;
        copy.incrementalDifficultyRegularTrainers = incrementalDifficultyRegularTrainers;
        copy.incrementalDifficultyBossTrainers = incrementalDifficultyBossTrainers;
        copy.incrementalDifficultyStatic = incrementalDifficultyStatic;
        copy.incrementalDifficultyBands.addAll(incrementalDifficultyBands);
        copy.noPrematureEvosCustom = noPrematureEvosCustom;
        copy.noPrematureEvosWild = noPrematureEvosWild;
        copy.noPrematureEvosRegularTrainers = noPrematureEvosRegularTrainers;
        copy.noPrematureEvosBossTrainers = noPrematureEvosBossTrainers;
        copy.noPrematureEvosStatic = noPrematureEvosStatic;
        copy.lockeReviveReplacements.addAll(lockeReviveReplacements);
        copy.earlyPlayerMega = earlyPlayerMega;
        copy.earlyPlayerMegaMilestone = earlyPlayerMegaMilestone;
        copy.disableEnemyMegas = disableEnemyMegas;
        copy.spoilerFreeAbilityCapsule = spoilerFreeAbilityCapsule;
        copy.npcGiftItemsMode = npcGiftItemsMode;
        copy.allowBerriesInBadItems = allowBerriesInBadItems;
        copy.excludedAbilities.addAll(excludedAbilities);
        copy.excludedMovesAll.addAll(excludedMovesAll);
        copy.excludedMovesTms.addAll(excludedMovesTms);
        copy.excludedMovesTutors.addAll(excludedMovesTutors);
        copy.excludedMovesLearnsets.addAll(excludedMovesLearnsets);
        copy.independentSectionSeeds = independentSectionSeeds;
        copy.starterReroll = starterReroll;
        copy.movesetsMatchStats = movesetsMatchStats;
        copy.movesetsMatchStatsStartLevel = movesetsMatchStatsStartLevel;
        copy.movesetsDropWeakLate = movesetsDropWeakLate;
        copy.movesetsDropWeakStartLevel = movesetsDropWeakStartLevel;
        copy.movesetsAllowStatus = movesetsAllowStatus;
        copy.hardLevelCaps = hardLevelCaps;
        copy.healingMovePp = healingMovePp;
        copy.tradeAnyPokemon = tradeAnyPokemon;
        copy.staticNoLegendaries = staticNoLegendaries;
        copy.staticNoUltraBeasts = staticNoUltraBeasts;
        copy.tradeNoLegendaries = tradeNoLegendaries;
        copy.tradeNoUltraBeasts = tradeNoUltraBeasts;
        copy.gauntletMode = gauntletMode;
        copy.gauntletCap = gauntletCap;
        copy.boostingMovePp = boostingMovePp;
        copy.protectingMovePp = protectingMovePp;
        copy.playerSpriteMale = playerSpriteMale;
        copy.playerSpriteFemale = playerSpriteFemale;
        copy.megaFinaleReplace = megaFinaleReplace;
        copy.eggBoxLegendary = eggBoxLegendary;
        copy.eggBoxStages.addAll(eggBoxStages);
        copy.eggBoxBasicOnly = eggBoxBasicOnly;
        copy.eggBoxDuplicates = eggBoxDuplicates;
        copy.evolutionEdits.addAll(evolutionEdits);
        copy.evolutionRemovals.addAll(evolutionRemovals);
        copy.evolutionScaleMinLevel = evolutionScaleMinLevel;
        copy.evolutionScalePercent = evolutionScalePercent;
        copy.evolutionScaleScope = evolutionScaleScope;
        copy.evolutionScaleMinGap = evolutionScaleMinGap;
        copy.evolutionScaleSingleFloor = evolutionScaleSingleFloor;
        copy.codePatchesAccepted = codePatchesAccepted;
        copy.warnings.addAll(warnings);
        return copy;
    }

    /** Serializes to the text block (not base64). */
    public String toText() {
        StringBuilder sb = new StringBuilder();
        sb.append("yao.format=").append(FORMAT).append('\n');
        if (boostFloorBst != 0) {
            sb.append("boost.floor=").append(boostFloorBst).append('\n');
        }
        if (boostPercent != 0) {
            sb.append("boost.percent=").append(boostPercent).append('\n');
        }
        if (!playerSpriteMale.isEmpty()) {
            sb.append("sprite.male=").append(playerSpriteMale).append('\n');
        }
        if (!playerSpriteFemale.isEmpty()) {
            sb.append("sprite.female=").append(playerSpriteFemale).append('\n');
        }
        if (megaNormalPoint) sb.append("megafinale.normalpoint=1\n");
        if (isMegaFinaleOn()) {
            sb.append("megafinale.gym=").append(megaGymLeaders ? 1 : 0).append('\n');
            sb.append("megafinale.league=").append(megaLeague ? 1 : 0).append('\n');
            sb.append("megafinale.evil=").append(megaEvilBosses ? 1 : 0).append('\n');
            sb.append("megafinale.other=").append(megaOtherBosses ? 1 : 0).append('\n');
            sb.append("megafinale.everyone=").append(megaEveryone ? 1 : 0).append('\n');
            if (megaFinaleReplace) {
                sb.append("megafinale.replace=1\n");
            }
            if (megaFromLevel > 0) {
                sb.append("megafinale.fromlevel=").append(megaFromLevel).append('\n');
            }
        }
        int br = 0;
        for (BattleStyleRule r : battleStyleRules) {
            sb.append("battlerule.").append(br++).append('=').append(r.group().key()).append(':')
                    .append(r.style().name().toLowerCase(java.util.Locale.ROOT)).append(':').append(r.chance()).append('\n');
        }
        if (!incrementalMovesets) {
            sb.append("moves.incremental=0\n");
        } else if (movesetCurveMode != MovesetCurveMode.BALANCED) {
            sb.append("moves.curve=").append(movesetCurveMode.name().toLowerCase(java.util.Locale.ROOT)).append('\n');
            if (movesetCurveMode == MovesetCurveMode.CUSTOM) {
                sb.append("moves.bounds=").append(movesetEarlyCeiling).append(':').append(movesetLateCeiling)
                        .append(':').append(movesetEarlyFloor).append(':').append(movesetLateFloor).append('\n');
                if (!movesetCustomCurve.isEmpty()) {
                    StringBuilder mb = new StringBuilder();
                    for (MovesetMilestone m : movesetCustomCurve) {
                        if (mb.length() > 0) mb.append(',');
                        mb.append(m.level()).append(':').append(m.floor()).append(':').append(m.ceiling());
                    }
                    sb.append("moves.milestones=").append(mb).append('\n');
                }
            }
        }
        if (trainerItemMode != TrainerItemMode.TIERED) {
            sb.append("trainer.items=").append(trainerItemMode.name().toLowerCase(java.util.Locale.ROOT)).append('\n');
        }
        if (regularTrainersKeepItems) {
            sb.append("trainer.items.regular=1\n");
        }
        if (stoneEvolutionsAlsoLevel) {
            sb.append("stonelevel=1\n");
        }
        if (stoneEvolutionLearnsets) sb.append("stonelearnsets=1\n");
        if (earlyGameTeamCapMode != EarlyGameTeamCapMode.SAFE) {
            sb.append("earlyteamcap=").append(earlyGameTeamCapMode.name().toLowerCase(java.util.Locale.ROOT)).append('\n');
        }
        if (!earlyGameProtectRival1) sb.append("earlyteamcap.rival1=0\n");
        if (!earlyGameTrimOversized) sb.append("earlyteamcap.trim=0\n");
        if (!earlyGameCustomSteps.isEmpty()) {
            StringBuilder eb = new StringBuilder();
            for (GauntletRules.ProgressionStep s : earlyGameCustomSteps) {
                if (eb.length() > 0) eb.append(',');
                eb.append(s.maxBaseLevel()).append(':').append(s.maxPokemon());
            }
            sb.append("earlyteamcap.steps=").append(eb).append('\n');
        }
        if (incrementalDifficulty != IncrementalDifficultyMode.OFF) {
            sb.append("incdiff=").append(incrementalDifficulty.name().toLowerCase(java.util.Locale.ROOT)).append('\n');
            sb.append("incdiff.wild=").append(incrementalDifficultyWild ? 1 : 0).append('\n');
            sb.append("incdiff.weak=").append(incrementalDifficultyRegularTrainers ? 1 : 0).append('\n');
            sb.append("incdiff.boss=").append(incrementalDifficultyBossTrainers ? 1 : 0).append('\n');
            sb.append("incdiff.static=").append(incrementalDifficultyStatic ? 1 : 0).append('\n');
            if (!incrementalDifficultyBands.isEmpty()) {
                StringBuilder bb = new StringBuilder();
                for (IncrementalBand b : incrementalDifficultyBands) {
                    if (bb.length() > 0) bb.append(',');
                    bb.append(b.maxLevel()).append(':').append(b.minBst()).append(':')
                            .append(b.maxBst()).append(':').append(b.legendaries());
                }
                sb.append("incdiff.bands=").append(bb).append('\n');
            }
        }
        if (noPrematureEvosCustom) {
            sb.append("nopremature.custom=1\n");
            sb.append("nopremature.wild=").append(noPrematureEvosWild ? 1 : 0).append('\n');
            sb.append("nopremature.weak=").append(noPrematureEvosRegularTrainers ? 1 : 0).append('\n');
            sb.append("nopremature.boss=").append(noPrematureEvosBossTrainers ? 1 : 0).append('\n');
            sb.append("nopremature.static=").append(noPrematureEvosStatic ? 1 : 0).append('\n');
        }
        if (!lockeReviveReplacements.isEmpty()) sb.append("locke.replace=").append(joinInts(lockeReviveReplacements)).append('\n');
        if (disableEnemyMegas) sb.append("megafinale.disable=1\n");
        if (earlyPlayerMega) {
            sb.append("megaplayer.early=1\n");
            if (!"start".equals(earlyPlayerMegaMilestone)) {
                sb.append("megaplayer.milestone=").append(earlyPlayerMegaMilestone).append('\n');
            }
        }
        if (hardLevelCaps) sb.append("levels.hard=1\n");
        if (spoilerFreeAbilityCapsule) sb.append("capsule.spoilerfree=1\n");
        if (!"tms_only".equals(npcGiftItemsMode)) sb.append("npc.gifts=").append(npcGiftItemsMode).append('\n');
        if (allowBerriesInBadItems) sb.append("items.allowberries=1\n");
        if (!excludedAbilities.isEmpty()) sb.append("exclude.abilities=").append(joinInts(excludedAbilities)).append('\n');
        if (!excludedMovesAll.isEmpty()) sb.append("exclude.moves.all=").append(joinInts(excludedMovesAll)).append('\n');
        if (!excludedMovesTms.isEmpty()) sb.append("exclude.moves.tms=").append(joinInts(excludedMovesTms)).append('\n');
        if (!excludedMovesTutors.isEmpty()) sb.append("exclude.moves.tutors=").append(joinInts(excludedMovesTutors)).append('\n');
        if (!excludedMovesLearnsets.isEmpty()) sb.append("exclude.moves.learnsets=").append(joinInts(excludedMovesLearnsets)).append('\n');
        if (!independentSectionSeeds) sb.append("seed.independent=0\n");
        if (starterReroll > 0) sb.append("starter.reroll=").append(starterReroll).append('\n');
        if (!movesetCurveBoss) sb.append("moves.curve.boss=0\n");
        if (!movesetCurveImportant) sb.append("moves.curve.important=0\n");
        if (!movesetCurveRegular) sb.append("moves.curve.regular=0\n");
        if (!movesetsMatchStats) sb.append("moves.matchstats=0\n");
        if (movesetsMatchStatsStartLevel > 0) sb.append("moves.matchstats.level=").append(movesetsMatchStatsStartLevel).append('\n');
        if (!movesetsDropWeakLate) sb.append("moves.dropweak=0\n");
        if (movesetsDropWeakStartLevel > 0) sb.append("moves.dropweak.level=").append(movesetsDropWeakStartLevel).append('\n');
        if (!movesetsAllowStatus) sb.append("moves.allowstatus=0\n");
        if (healingMovePp > 0) sb.append("moves.healing.pp=").append(healingMovePp).append('\n');
        if (tradeAnyPokemon) sb.append("trades.any=1\n");
        if (staticNoLegendaries) sb.append("static.nolegendaries=1\n");
        if (staticNoUltraBeasts) sb.append("static.noultrabeasts=1\n");
        if (tradeNoLegendaries) sb.append("trades.nolegendaries=1\n");
        if (tradeNoUltraBeasts) sb.append("trades.noultrabeasts=1\n");
        if (gauntletMode != GauntletMode.CAP) sb.append("gauntlet.mode=").append(gauntletMode.name().toLowerCase(java.util.Locale.ROOT)).append('\n');
        if (gauntletCap != GauntletRules.DEFAULT_CAP) sb.append("gauntlet.cap=").append(gauntletCap).append('\n');
        if (boostingMovePp > 0) sb.append("moves.boosting.pp=").append(boostingMovePp).append('\n');
        if (protectingMovePp > 0) sb.append("moves.protecting.pp=").append(protectingMovePp).append('\n');
        if (fullyEvolvedByLevel != 0) {
            sb.append("fullyevolved=").append(fullyEvolvedByLevel).append('\n');
        }
        if (eggBoxCount != 0) {
            sb.append("eggbox.count=").append(eggBoxCount).append('\n');
            sb.append("eggbox.legendary=").append(eggBoxLegendary.name().toLowerCase(java.util.Locale.ROOT)).append('\n');
            if (!eggBoxStages.isEmpty()) {
                sb.append("eggbox.stages=");
                boolean first = true;
                for (int stage : eggBoxStages) {
                    sb.append(first ? "" : ",").append(stage);
                    first = false;
                }
                sb.append('\n');
            }
            if (eggBoxBasicOnly) {
                sb.append("eggbox.basic=1\n");
            }
            if (eggBoxDuplicates) {
                sb.append("eggbox.duplicates=1\n");
            }
        }
        int se = 0;
        for (StatEdit e : statEdits.values()) {
            sb.append("statedit.").append(se++).append('=').append(e.speciesNumber());
            if (e.mode() == StatEditMode.FINE_TUNE) {
                sb.append(":fine:").append(e.hp()).append(':').append(e.attack()).append(':').append(e.defense())
                        .append(':').append(e.spatk()).append(':').append(e.spdef()).append(':').append(e.speed());
            } else {
                sb.append(":quick:").append(e.percent());
            }
            sb.append('\n');
        }
        int te = 0;
        for (TypeEdit e : typeEdits.values()) {
            sb.append("typeedit.").append(te++).append('=').append(e.speciesNumber()).append(':')
                    .append(e.primary().isEmpty() ? "-" : e.primary()).append(':')
                    .append(e.secondary().isEmpty() ? "-" : e.secondary()).append('\n');
        }
        int me = 0;
        for (MoveEdit e : moveEdits.values()) {
            sb.append("moveedit.").append(me++).append('=').append(e.moveNumber());
            for (Map.Entry<String, String> field : e.values().entrySet()) {
                sb.append(';').append(field.getKey()).append('=').append(field.getValue());
            }
            sb.append('\n');
        }
        if (shopItemCount != 0) {
            sb.append("shopcount=").append(shopItemCount).append('\n');
        }
        if (tmShopItemCount != 0) {
            sb.append("tmshopcount=").append(tmShopItemCount).append('\n');
        }
        if (levelModifierPercent != 0) {
            sb.append("levelmod=").append(levelModifierPercent).append('\n');
        }
        if (levelModifierMode != LevelModifierMode.PERCENT) {
            sb.append("levelmod.mode=").append(levelModifierMode.name().toLowerCase(java.util.Locale.ROOT)).append('\n');
        }
        if (levelModifierMode == LevelModifierMode.TARGET_LEAGUE || levelTargetLeague != DEFAULT_LEVEL_TARGET_LEAGUE) {
            sb.append("levelmod.target=").append(levelTargetLeague).append('\n');
        }
        if (levelCurveShape != LevelCurveShape.GENTLE) {
            sb.append("levelmod.curve=").append(levelCurveShape.name().toLowerCase(java.util.Locale.ROOT)).append('\n');
        }
        if (levelFlatDelta != 0) {
            sb.append("levelmod.flat=").append(levelFlatDelta).append('\n');
        }
        if (!levelCustomCaps.isEmpty()) {
            sb.append("levelmod.caps=");
            for (int i = 0; i < levelCustomCaps.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(levelCustomCaps.get(i));
            }
            sb.append('\n');
        }
        if (!levelScaleWildAndStatic) {
            sb.append("levelmod.wildstatic=0\n");
        }
        if (removeNativeLevelCaps) {
            sb.append("levelmod.removenativecaps=1\n");
        }
        if (trainerMaxLevelSpread >= 0) {
            sb.append("trainer.spread=").append(trainerMaxLevelSpread).append('\n');
        }
        if (trainerSpreadScope != TrainerSpreadScope.ALL) {
            sb.append("trainer.spread.scope=").append(trainerSpreadScope.name().toLowerCase(java.util.Locale.ROOT)).append('\n');
        }
        if (tmScope != TmScope.FOLLOW_ITEMS) {
            sb.append("tmscope=").append(tmScope.name().toLowerCase(java.util.Locale.ROOT)).append('\n');
        }
        int ev = 0;
        for (EvolutionEdit e : evolutionEdits) {
            sb.append("evo.").append(ev++).append('=').append(e.fromSpecies()).append(':').append(e.toSpecies())
                    .append(':').append(e.type().name()).append(':').append(e.extra()).append('\n');
        }
        int rm = 0;
        for (EvolutionRemoval r : evolutionRemovals) {
            sb.append("evoremove.").append(rm++).append('=').append(r.fromSpecies()).append(':').append(r.toSpecies()).append('\n');
        }
        if (evolutionScalePercent != 0) {
            sb.append("evoscale=").append(evolutionScaleMinLevel).append(':').append(evolutionScalePercent).append('\n');
            if (evolutionScaleScope != EvolutionScaleScope.ALL) {
                sb.append("evoscale.scope=").append(evolutionScaleScope.name().toLowerCase(java.util.Locale.ROOT)).append('\n');
            }
            if (evolutionScaleMinGap != 10) {
                sb.append("evoscale.gap=").append(evolutionScaleMinGap).append('\n');
            }
        }
        if (evolutionScaleSingleFloor != 30) {
            sb.append("evoscale.singlefloor=").append(evolutionScaleSingleFloor).append('\n');
        }
        if (keepBasicShopItems) {
            sb.append("shopkeep.basics=1\n");
        }
        int p = 0;
        for (int id : protectedShopItems) {
            sb.append("shopkeep.").append(p++).append('=').append(id).append('\n');
        }
        if (lockeMode != LockeMode.NONE) {
            sb.append("locke=").append(lockeMode.name().toLowerCase(java.util.Locale.ROOT)).append('\n');
        }
        if (shinyChancePermille != 0) {
            sb.append("shiny.permille=").append(shinyChancePermille).append('\n');
        }
        int n = 0;
        for (CustomShopItem item : customShopItems.values()) {
            sb.append("shop.").append(n++).append('=').append(item.itemId()).append(':').append(item.price()).append('\n');
        }
        return sb.toString();
    }

    /**
     * Parses the text block without ever throwing. Lines that cannot be understood are skipped and
     * reported in {@link #getWarnings()}; unknown keys are ignored.
     */
    public static YaoSettings fromText(String text) {
        YaoSettings settings = new YaoSettings();
        for (String rawLine : text.split("\n")) {
            String line = rawLine.strip();
            if (line.isEmpty()) {
                continue;
            }
            int eq = line.indexOf('=');
            if (eq <= 0) {
                settings.warnings.add("Unreadable YAO setting skipped: \"" + abbreviate(line) + "\".");
                continue;
            }
            String key = line.substring(0, eq);
            String value = line.substring(eq + 1);
            if (key.equals("yao.format")) {
                Integer format = parseInt(value);
                if (format != null && format > FORMAT) {
                    settings.warnings.add("These YAO settings were saved by a newer version; settings this version "
                            + "does not know were ignored.");
                }
            } else if (key.equals("sprite.male")) {
                settings.playerSpriteMale = clean(value);
            } else if (key.equals("sprite.female")) {
                settings.playerSpriteFemale = clean(value);
            } else if (key.equals("megafinale")) {
                // older format: a single scope. Converted into tiers rather than rejected.
                if (applyOldMegaFinaleScope(settings, value)) {
                    settings.warnings.add("The mega finale was saved in an older format and was converted to the "
                            + "tier choices.");
                } else {
                    settings.warnings.add("Unknown mega finale mode \"" + abbreviate(value) + "\" skipped.");
                }
            } else if (key.equals("megafinale.evilbosses")) {
                settings.megaEvilBosses |= value.strip().equals("1");
            } else if (key.equals("megafinale.gym")) {
                settings.megaGymLeaders = value.strip().equals("1");
            } else if (key.equals("megafinale.league")) {
                settings.megaLeague = value.strip().equals("1");
            } else if (key.equals("megafinale.evil")) {
                settings.megaEvilBosses = value.strip().equals("1");
            } else if (key.equals("megafinale.other")) {
                settings.megaOtherBosses = value.strip().equals("1");
            } else if (key.equals("megafinale.everyone")) {
                settings.megaEveryone = value.strip().equals("1");
            } else if (key.equals("megafinale.replace")) {
                settings.setMegaFinaleReplace(value.strip().equals("1"));
            } else if (key.equals("megafinale.normalpoint")) {
                settings.setMegaNormalPoint(value.strip().equals("1"));
            } else if (key.equals("megafinale.fromlevel")) {
                Integer level = parseInt(value);
                if (level == null) {
                    settings.warnings.add("Unreadable mega finale start level skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setMegaFinaleTiers(settings.megaGymLeaders, settings.megaLeague, settings.megaEvilBosses,
                            settings.megaOtherBosses, settings.megaEveryone, level);
                }
            } else if (key.startsWith("battlerule.")) {
                String[] parts = value.split(":");
                TrainerGroups.Group group = parts.length == 3 ? TrainerGroups.Group.parse(parts[0]) : null;
                RuleStyle style = parts.length == 3 ? parseRuleStyle(parts[1]) : null;
                Integer chance = parts.length == 3 ? parseInt(parts[2]) : null;
                if (group == null || style == null || chance == null) {
                    settings.warnings.add("Unreadable battle style rule skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.addBattleStyleRule(group, style, chance);
                }
            } else if (key.equals("trades.any")) {
                settings.tradeAnyPokemon = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("static.nolegendaries")) {
                settings.staticNoLegendaries = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("static.noultrabeasts")) {
                settings.staticNoUltraBeasts = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("trades.nolegendaries")) {
                settings.tradeNoLegendaries = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("trades.noultrabeasts")) {
                settings.tradeNoUltraBeasts = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("gauntlet.mode")) {
                settings.setGauntletMode(value);
            } else if (key.equals("gauntlet.cap")) {
                Integer cap = parseInt(value);
                if (cap == null) {
                    settings.warnings.add("Unreadable gauntlet cap skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setGauntletCap(cap);
                }
            } else if (key.equals("moves.healing.pp") || key.equals("moves.boosting.pp") || key.equals("moves.protecting.pp")) {
                Integer pp = parseInt(value);
                if (pp == null) settings.addWarning("Unreadable move group PP skipped: " + abbreviate(line));
                else if (key.equals("moves.healing.pp")) settings.setHealingMovePp(pp);
                else if (key.equals("moves.protecting.pp")) settings.setProtectingMovePp(pp);
                else settings.setBoostingMovePp(pp);
            } else if (key.equals("levels.hard")) {
                settings.hardLevelCaps = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("exclude.abilities")) {
                for (int id : parseIntList(value)) settings.addExcludedAbility(id);
            } else if (key.equals("exclude.moves.all")) {
                for (int id : parseIntList(value)) settings.addExcludedMoveAll(id);
            } else if (key.equals("exclude.moves.tms")) {
                for (int id : parseIntList(value)) settings.addExcludedMoveTm(id);
            } else if (key.equals("exclude.moves.tutors")) {
                for (int id : parseIntList(value)) settings.addExcludedMoveTutor(id);
            } else if (key.equals("exclude.moves.learnsets")) {
                for (int id : parseIntList(value)) settings.addExcludedMoveLearnset(id);
            } else if (key.equals("seed.independent")) {
                settings.independentSectionSeeds = !("0".equals(value.strip()) || "false".equalsIgnoreCase(value.strip()));
            } else if (key.equals("starter.reroll")) {
                Integer rr = parseInt(value);
                if (rr != null) settings.setStarterReroll(rr);
            } else if (key.equals("moves.curve.boss")) {
                settings.movesetCurveBoss = !("0".equals(value.strip()) || "false".equalsIgnoreCase(value.strip()));
            } else if (key.equals("moves.curve.important")) {
                settings.movesetCurveImportant = !("0".equals(value.strip()) || "false".equalsIgnoreCase(value.strip()));
            } else if (key.equals("moves.curve.regular")) {
                settings.movesetCurveRegular = !("0".equals(value.strip()) || "false".equalsIgnoreCase(value.strip()));
            } else if (key.equals("moves.scope")) {
                String sc = value.strip().toLowerCase(java.util.Locale.ROOT);
                if (sc.equals("bosses_important") || sc.equals("bosses") || sc.equals("important")) {
                    settings.movesetCurveRegular = false;
                }
            } else if (key.equals("moves.matchstats")) {
                settings.movesetsMatchStats = !("0".equals(value.strip()) || "false".equalsIgnoreCase(value.strip()));
            } else if (key.equals("moves.matchstats.level")) {
                Integer lv = parseInt(value);
                if (lv != null) settings.setMovesetsMatchStatsStartLevel(lv);
            } else if (key.equals("moves.dropweak")) {
                settings.movesetsDropWeakLate = !("0".equals(value.strip()) || "false".equalsIgnoreCase(value.strip()));
            } else if (key.equals("moves.dropweak.level")) {
                Integer lv = parseInt(value);
                if (lv != null) settings.setMovesetsDropWeakStartLevel(lv);
            } else if (key.equals("moves.allowstatus")) {
                settings.movesetsAllowStatus = !("0".equals(value.strip()) || "false".equalsIgnoreCase(value.strip()));
            } else if (key.equals("earlyteamcap")) {
                settings.setEarlyGameTeamCapMode(value);
            } else if (key.equals("earlyteamcap.rival1")) {
                settings.setEarlyGameProtectRival1(!(value.equals("0") || value.equalsIgnoreCase("false")));
            } else if (key.equals("earlyteamcap.trim")) {
                settings.setEarlyGameTrimOversized(!(value.equals("0") || value.equalsIgnoreCase("false")));
            } else if (key.equals("earlyteamcap.steps")) {
                List<GauntletRules.ProgressionStep> parsed = new ArrayList<>();
                for (String part : value.split(",")) {
                    String[] f = part.trim().split(":");
                    if (f.length >= 2) {
                        try {
                            parsed.add(new GauntletRules.ProgressionStep(
                                    Integer.parseInt(f[0].trim()), Integer.parseInt(f[1].trim())));
                        } catch (NumberFormatException ignored) {
                            settings.warnings.add("Ignored invalid custom early-game team step \"" + part + "\".");
                        }
                    }
                }
                if (!parsed.isEmpty()) settings.setEarlyGameCustomSteps(parsed);
            } else if (key.equals("incdiff")) {
                settings.setIncrementalDifficulty(value);
            } else if (key.equals("incdiff.wild")) {
                settings.setIncrementalDifficultyWild(value.equals("1") || value.equalsIgnoreCase("true"));
            } else if (key.equals("incdiff.weak")) {
                settings.setIncrementalDifficultyRegularTrainers(value.equals("1") || value.equalsIgnoreCase("true"));
            } else if (key.equals("incdiff.boss")) {
                settings.setIncrementalDifficultyBossTrainers(value.equals("1") || value.equalsIgnoreCase("true"));
            } else if (key.equals("incdiff.static")) {
                settings.setIncrementalDifficultyStatic(value.equals("1") || value.equalsIgnoreCase("true"));
            } else if (key.equals("incdiff.bands")) {
                List<IncrementalBand> parsed = new ArrayList<>();
                for (String part : value.split(",")) {
                    String[] f = part.trim().split(":");
                    if (f.length >= 3) {
                        try {
                            int lvl = Integer.parseInt(f[0].trim());
                            int min = Integer.parseInt(f[1].trim());
                            int max = Integer.parseInt(f[2].trim());
                            String leg = f.length >= 4 ? f[3].trim() : "none";
                            parsed.add(IncrementalBand.sanitize(lvl, min, max, leg));
                        } catch (NumberFormatException ignored) {
                            settings.warnings.add("Ignored invalid custom incremental difficulty band \"" + part + "\".");
                        }
                    }
                }
                if (!parsed.isEmpty()) settings.setIncrementalDifficultyBands(parsed);
            } else if (key.equals("nopremature.custom")) {
                settings.noPrematureEvosCustom = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("nopremature.wild")) {
                settings.setNoPrematureEvosWild(value.equals("1") || value.equalsIgnoreCase("true"));
            } else if (key.equals("nopremature.weak")) {
                settings.setNoPrematureEvosRegularTrainers(value.equals("1") || value.equalsIgnoreCase("true"));
            } else if (key.equals("nopremature.boss")) {
                settings.setNoPrematureEvosBossTrainers(value.equals("1") || value.equalsIgnoreCase("true"));
            } else if (key.equals("nopremature.static")) {
                settings.setNoPrematureEvosStatic(value.equals("1") || value.equalsIgnoreCase("true"));
            } else if (key.equals("locke.replace")) {
                for (int id : parseIntList(value)) {
                    settings.addLockeReviveReplacement(id);
                }
            } else if (key.equals("megafinale.disable")) {
                settings.disableEnemyMegas = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("megaplayer.early")) {
                settings.earlyPlayerMega = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("megaplayer.milestone")) {
                settings.setEarlyPlayerMegaMilestone(value);
            } else if (key.equals("capsule.spoilerfree")) {
                settings.spoilerFreeAbilityCapsule = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("npc.gifts")) {
                settings.setNpcGiftItemsMode(value);
            } else if (key.equals("items.allowberries")) {
                settings.allowBerriesInBadItems = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("stonelearnsets")) {
                settings.stoneEvolutionLearnsets = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("stonelevel")) {
                settings.stoneEvolutionsAlsoLevel = value.equals("1") || value.equalsIgnoreCase("true");
            } else if (key.equals("fullyevolved")) {
                Integer level = parseInt(value);
                if (level == null) {
                    settings.warnings.add("Unreadable fully evolved level skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setFullyEvolvedByLevel(level);
                }
            } else if (key.equals("moves.incremental")) {
                settings.setIncrementalMovesets(!("0".equals(value.strip()) || "false".equalsIgnoreCase(value.strip())));
            } else if (key.equals("moves.curve")) {
                settings.setMovesetCurveMode(value);
            } else if (key.equals("moves.bounds")) {
                String[] f = value.trim().split(":");
                if (f.length == 4) {
                    try {
                        settings.setMovesetEarlyCeiling(Integer.parseInt(f[0].trim()));
                        settings.setMovesetLateCeiling(Integer.parseInt(f[1].trim()));
                        settings.setMovesetEarlyFloor(Integer.parseInt(f[2].trim()));
                        settings.setMovesetLateFloor(Integer.parseInt(f[3].trim()));
                    } catch (NumberFormatException ignored) {
                        settings.warnings.add("Ignored invalid moves.bounds \"" + value + "\".");
                    }
                }
            } else if (key.equals("moves.milestones")) {
                List<MovesetMilestone> parsed = new ArrayList<>();
                for (String tok : value.trim().split(",")) {
                    String[] f = tok.trim().split(":");
                    if (f.length == 3) {
                        try {
                            parsed.add(MovesetMilestone.sanitize(
                                    Integer.parseInt(f[0].trim()), Integer.parseInt(f[1].trim()), Integer.parseInt(f[2].trim())));
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
                if (!parsed.isEmpty()) settings.setMovesetCustomCurve(parsed);
            } else if (key.equals("trainer.items")) {
                settings.setTrainerItemMode(value);
            } else if (key.equals("trainer.items.regular")) {
                settings.regularTrainersKeepItems = "1".equals(value.strip()) || "true".equalsIgnoreCase(value.strip());
            } else if (key.equals("eggbox.count")) {
                Integer count = parseInt(value);
                if (count == null) {
                    settings.warnings.add("Unreadable egg box size skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setEggBoxCount(count);
                }
            } else if (key.equals("eggbox.legendary")) {
                String mode = value.strip().toLowerCase(java.util.Locale.ROOT);
                switch (mode) {
                    case "any" -> settings.setEggBoxLegendary(EggLegendary.ANY);
                    case "none" -> settings.setEggBoxLegendary(EggLegendary.NONE);
                    case "only" -> settings.setEggBoxLegendary(EggLegendary.ONLY);
                    default -> settings.warnings.add("Unknown egg legendary mode \"" + abbreviate(value)
                            + "\" skipped (any, none or only).");
                }
            } else if (key.equals("eggbox.stages")) {
                java.util.List<Integer> stages = new java.util.ArrayList<>();
                for (String part : value.split(",")) {
                    Integer stage = parseInt(part);
                    if (stage == null) {
                        settings.warnings.add("Unreadable egg line length skipped: \"" + abbreviate(part) + "\".");
                    } else {
                        stages.add(stage);
                    }
                }
                settings.setEggBoxStages(stages);
            } else if (key.equals("eggbox.basic")) {
                settings.setEggBoxBasicOnly(value.strip().equals("1"));
            } else if (key.equals("eggbox.duplicates")) {
                settings.setEggBoxDuplicates(value.strip().equals("1"));
            } else if (key.equals("boost.floor")) {
                Integer floor = parseInt(value);
                if (floor == null) {
                    settings.warnings.add("Unreadable boost floor skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setBoostFloorBst(floor);
                }
            } else if (key.equals("boost.percent")) {
                Integer percent = parseInt(value);
                if (percent == null) {
                    settings.warnings.add("Unreadable boost percent skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setBoostPercent(percent);
                }
            } else if (key.startsWith("statedit.")) {
                String[] parts = value.split(":");
                Integer species = parts.length >= 3 ? parseInt(parts[0]) : null;
                String mode = parts.length >= 3 ? parts[1].strip().toLowerCase(java.util.Locale.ROOT) : "";
                if (species == null) {
                    settings.warnings.add("Unreadable stat edit skipped: \"" + abbreviate(line) + "\".");
                } else if (mode.equals("quick") && parts.length == 3) {
                    Integer percent = parseInt(parts[2]);
                    if (percent == null) {
                        settings.warnings.add("Unreadable stat edit skipped: \"" + abbreviate(line) + "\".");
                    } else {
                        settings.addQuickStatEdit(species, percent);
                    }
                } else if (mode.equals("fine") && parts.length == 8) {
                    Integer[] stats = new Integer[6];
                    boolean ok = true;
                    for (int i = 0; i < 6; i++) {
                        stats[i] = parseInt(parts[2 + i]);
                        ok &= stats[i] != null;
                    }
                    if (!ok) {
                        settings.warnings.add("Unreadable stat edit skipped: \"" + abbreviate(line) + "\".");
                    } else {
                        settings.addFineTuneStatEdit(species, stats[0], stats[1], stats[2], stats[3], stats[4], stats[5]);
                    }
                } else {
                    settings.warnings.add("Unreadable stat edit skipped: \"" + abbreviate(line) + "\".");
                }
            } else if (key.startsWith("typeedit.")) {
                String[] parts = value.split(":", -1);
                Integer species = parts.length == 3 ? parseInt(parts[0]) : null;
                if (species == null) {
                    settings.warnings.add("Unreadable type edit skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.addTypeEdit(species, parts[1], parts[2]);
                }
            } else if (key.startsWith("moveedit.")) {
                String[] parts = value.split(";");
                Integer move = parts.length >= 2 ? parseInt(parts[0]) : null;
                if (move == null) {
                    settings.warnings.add("Unreadable move edit skipped: \"" + abbreviate(line) + "\".");
                } else {
                    Map<String, String> fields = new LinkedHashMap<>();
                    for (int i = 1; i < parts.length; i++) {
                        int eq2 = parts[i].indexOf('=');
                        if (eq2 > 0) {
                            fields.put(parts[i].substring(0, eq2), parts[i].substring(eq2 + 1));
                        }
                    }
                    settings.addMoveEdit(move, fields);
                }
            } else if (key.equals("shopcount")) {
                Integer count = parseInt(value);
                if (count == null) {
                    settings.warnings.add("Unreadable shop item count skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setShopItemCount(count);
                }
            } else if (key.equals("tmshopcount")) {
                Integer count = parseInt(value);
                if (count == null) {
                    settings.warnings.add("Unreadable TM shop item count skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setTmShopItemCount(count);
                }
            } else if (key.equals("levelmod")) {
                Integer percent = parseInt(value);
                if (percent == null) {
                    settings.warnings.add("Unreadable level modifier skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setLevelModifierPercent(percent);
                }
            } else if (key.equals("levelmod.mode")) {
                settings.setLevelModifierMode(value);
            } else if (key.equals("levelmod.target")) {
                Integer target = parseInt(value);
                if (target == null) {
                    settings.warnings.add("Unreadable target League level skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setLevelTargetLeague(target);
                }
            } else if (key.equals("levelmod.curve")) {
                settings.setLevelCurveShape(value);
            } else if (key.equals("levelmod.flat")) {
                Integer delta = parseInt(value);
                if (delta == null) {
                    settings.warnings.add("Unreadable flat level delta skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setLevelFlatDelta(delta);
                }
            } else if (key.equals("levelmod.caps")) {
                java.util.List<Integer> parsedCaps = new java.util.ArrayList<>();
                for (String part : value.split(",")) {
                    Integer c = parseInt(part.trim());
                    if (c != null) parsedCaps.add(c);
                }
                settings.setLevelCustomCaps(parsedCaps);
            } else if (key.equals("levelmod.wildstatic")) {
                settings.setLevelScaleWildAndStatic(!"0".equals(value) && !"false".equalsIgnoreCase(value));
            } else if (key.equals("levelmod.removenativecaps")) {
                settings.setRemoveNativeLevelCaps("1".equals(value) || "true".equalsIgnoreCase(value));
            } else if (key.equals("trainer.spread")) {
                Integer spread = parseInt(value);
                if (spread == null) {
                    settings.warnings.add("Unreadable trainer max level spread skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setTrainerMaxLevelSpread(spread);
                }
            } else if (key.equals("trainer.spread.scope")) {
                settings.setTrainerSpreadScope(value);
            } else if (key.equals("tmscope")) {
                settings.setTmScope(value);
            } else if (key.startsWith("evoremove.")) {
                int colon = value.indexOf(':');
                Integer from = colon > 0 ? parseInt(value.substring(0, colon)) : null;
                Integer to = colon > 0 ? parseInt(value.substring(colon + 1)) : null;
                if (from == null || to == null) {
                    settings.warnings.add("Unreadable evolution removal skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.addEvolutionRemoval(from, to);
                }
            } else if (key.equals("evoscale")) {
                int colon = value.indexOf(':');
                Integer level = colon > 0 ? parseInt(value.substring(0, colon)) : null;
                Integer percent = colon > 0 ? parseInt(value.substring(colon + 1)) : null;
                if (level == null || percent == null) {
                    settings.warnings.add("Unreadable evolution level scale skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setEvolutionLevelScale(level, percent);
                }
            } else if (key.equals("evoscale.scope")) {
                settings.setEvolutionScaleScope(value);
            } else if (key.equals("evoscale.gap")) {
                Integer g = parseInt(value);
                if (g != null) settings.setEvolutionScaleMinGap(g);
            } else if (key.equals("evoscale.singlefloor")) {
                Integer sf = parseInt(value);
                if (sf != null) settings.setEvolutionScaleSingleFloor(sf);
            } else if (key.startsWith("evo.")) {
                String[] parts = value.split(":");
                Integer from = parts.length == 4 ? parseInt(parts[0]) : null;
                Integer to = parts.length == 4 ? parseInt(parts[1]) : null;
                Integer extra = parts.length == 4 ? parseInt(parts[3]) : null;
                com.uprfvx.romio.gamedata.EvolutionType type = null;
                if (parts.length == 4) {
                    try {
                        type = com.uprfvx.romio.gamedata.EvolutionType.valueOf(parts[2].strip().toUpperCase(java.util.Locale.ROOT));
                    } catch (IllegalArgumentException ignored) {
                        // reported below
                    }
                }
                if (from == null || to == null || extra == null || type == null) {
                    settings.warnings.add("Unreadable evolution edit skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.addEvolutionEdit(from, to, type, extra);
                }
            } else if (key.equals("shopkeep.basics")) {
                settings.keepBasicShopItems = "1".equals(value.strip()) || "true".equalsIgnoreCase(value.strip());
            } else if (key.startsWith("shopkeep.")) {
                Integer id = parseInt(value);
                if (id == null) {
                    settings.warnings.add("Unreadable protected shop item skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.addProtectedShopItem(id);
                }
            } else if (key.equals("locke")) {
                LockeMode mode = parseLocke(value);
                if (mode == null) {
                    settings.warnings.add("Unknown Locke mode skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.lockeMode = mode;
                }
            } else if (key.equals("shiny.permille")) {
                Integer permille = parseInt(value);
                if (permille == null) {
                    settings.warnings.add("Unreadable shiny chance skipped: \"" + abbreviate(line) + "\".");
                } else {
                    settings.setShinyChancePercent(permille / 10.0);
                }
            } else if (key.startsWith("shop.")) {
                int colon = value.indexOf(':');
                Integer id = colon > 0 ? parseInt(value.substring(0, colon)) : null;
                Integer price = colon > 0 ? parseInt(value.substring(colon + 1)) : null;
                if (id == null || price == null) {
                    settings.warnings.add("Unreadable shop item skipped: \"" + abbreviate(line) + "\".");
                    continue;
                }
                settings.addCustomShopItem(id, price);
            }
        }
        return settings;
    }

    /** Serializes to a base64 string that is safe to append to the upstream settings string. */
    public String toBase64() {
        return Base64.getEncoder().encodeToString(toText().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Parses a base64 block without ever throwing. If it is not valid base64 the result is the
     * default settings with a warning explaining that the YAO part was ignored.
     */
    public static YaoSettings fromBase64(String base64) {
        try {
            return fromText(new String(Base64.getDecoder().decode(base64.strip()), StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            YaoSettings fallback = new YaoSettings();
            fallback.warnings.add("The YAO part of the settings is damaged and was ignored; defaults are used for it.");
            return fallback;
        }
    }

    /** "none", "soft" or "full" (any case); null if it is anything else. */
    public static LockeMode parseLocke(String text) {
        if (text == null) {
            return null;
        }
        switch (text.strip().toLowerCase(java.util.Locale.ROOT)) {
            case "none", "off", "no" -> {
                return LockeMode.NONE;
            }
            case "soft", "soft-locke", "softlocke" -> {
                return LockeMode.SOFT;
            }
            case "full", "locke", "hard" -> {
                return LockeMode.FULL;
            }
            default -> {
                return null;
            }
        }
    }

    private static String joinInts(java.util.Collection<Integer> ids) {
        StringBuilder b = new StringBuilder();
        boolean first = true;
        for (int id : ids) {
            if (!first) b.append(',');
            first = false;
            b.append(id);
        }
        return b.toString();
    }

    private static java.util.List<Integer> parseIntList(String text) {
        java.util.List<Integer> out = new ArrayList<>();
        if (text == null || text.isBlank()) return out;
        for (String part : text.split(",")) {
            Integer v = parseInt(part.strip());
            if (v != null && v > 0) out.add(v);
        }
        return out;
    }

    private static Integer parseInt(String value) {
        try {
            return Integer.parseInt(value.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String abbreviate(String line) {
        return line.length() <= 40 ? line : line.substring(0, 40) + "...";
    }
}
