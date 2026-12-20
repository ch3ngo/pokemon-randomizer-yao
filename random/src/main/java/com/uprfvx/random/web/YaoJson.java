package com.uprfvx.random.web;

/*----------------------------------------------------------------------------*/
/*--  YaoJson.java - the extra options of this program, to and from JSON.   --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.random.yao.YaoSettings;
import com.uprfvx.romio.gamedata.EvolutionType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reads the interface's choices for the extra options ({@link YaoSettings}) and writes them back. Everything goes
 * through the setters of {@code YaoSettings}, which repair or drop values that make no sense and say so in the
 * settings' warnings, so a bad request cannot produce a broken settings object.
 */
final class YaoJson {

    private YaoJson() {
    }

    static void apply(YaoSettings yao, Json.Obj in) {
        yao.setHealingMovePp(in.integer("healingMovePp", 0));
        yao.setTradeAnyPokemon(in.bool("tradeAnyPokemon", false));
        yao.setStaticNoLegendaries(in.bool("staticNoLegendaries", false));
        yao.setStaticNoUltraBeasts(in.bool("staticNoUltraBeasts", false));
        yao.setTradeNoLegendaries(in.bool("tradeNoLegendaries", false));
        yao.setTradeNoUltraBeasts(in.bool("tradeNoUltraBeasts", false));
        if (in.has("gauntletMode")) {
            yao.setGauntletMode(in.string("gauntletMode", "cap"));
        }
        if (in.has("gauntletCap")) {
            yao.setGauntletCap(in.integer("gauntletCap", com.uprfvx.random.yao.GauntletRules.DEFAULT_CAP));
        }
        if (in.has("earlyGameTeamCapMode")) {
            yao.setEarlyGameTeamCapMode(in.string("earlyGameTeamCapMode", "safe"));
        } else if (in.has("earlyGameTeamCap")) {
            yao.setEarlyGameTeamCap(in.bool("earlyGameTeamCap", true));
        }
        if (in.has("earlyGameProtectRival1")) {
            yao.setEarlyGameProtectRival1(in.bool("earlyGameProtectRival1", true));
        }
        if (in.has("earlyGameTrimOversized")) {
            yao.setEarlyGameTrimOversized(in.bool("earlyGameTrimOversized", true));
        }
        if (in.has("earlyGameCustomSteps")) {
            List<com.uprfvx.random.yao.GauntletRules.ProgressionStep> steps = new ArrayList<>();
            for (Object entry : in.list("earlyGameCustomSteps")) {
                if (entry instanceof Map<?, ?> sm) {
                    int lvl = sm.get("maxBaseLevel") instanceof Number n ? n.intValue() : 10;
                    int cap = sm.get("maxPokemon") instanceof Number n ? n.intValue() : 4;
                    steps.add(new com.uprfvx.random.yao.GauntletRules.ProgressionStep(lvl, cap));
                } else {
                    yao.addWarning("An invalid entry in earlyGameCustomSteps was ignored.");
                }
            }
            if (!steps.isEmpty()) yao.setEarlyGameCustomSteps(steps);
        }
        yao.setStoneEvolutionLearnsets(in.bool("stoneEvolutionLearnsets", false));
        yao.setEarlyPlayerMega(in.bool("earlyPlayerMega", false));
        if (in.has("earlyPlayerMegaMilestone")) {
            yao.setEarlyPlayerMegaMilestone(in.string("earlyPlayerMegaMilestone", "start"));
        }
        if (in.has("npcGiftItemsMode")) {
            yao.setNpcGiftItemsMode(in.string("npcGiftItemsMode", "tms_only"));
        }
        yao.setAllowBerriesInBadItems(in.bool("allowBerriesInBadItems", false));
        yao.setDisableEnemyMegas(in.bool("disableEnemyMegas", false));
        if (in.has("incrementalDifficulty")) {
            yao.setIncrementalDifficulty(in.string("incrementalDifficulty", "off"));
        }
        if (in.has("incrementalDifficultyWild")) yao.setIncrementalDifficultyWild(in.bool("incrementalDifficultyWild", true));
        if (in.has("incrementalDifficultyRegularTrainers")) yao.setIncrementalDifficultyRegularTrainers(in.bool("incrementalDifficultyRegularTrainers", true));
        if (in.has("incrementalDifficultyBossTrainers")) yao.setIncrementalDifficultyBossTrainers(in.bool("incrementalDifficultyBossTrainers", true));
        if (in.has("incrementalDifficultyStatic")) yao.setIncrementalDifficultyStatic(in.bool("incrementalDifficultyStatic", false));
        if (in.has("incrementalDifficultyBands")) {
            List<YaoSettings.IncrementalBand> bands = new ArrayList<>();
            for (Object entry : in.list("incrementalDifficultyBands")) {
                if (entry instanceof Map<?, ?> bm) {
                    int maxLvl = bm.get("maxLevel") instanceof Number n ? n.intValue() : 100;
                    int minBst = bm.get("minBst") instanceof Number n ? n.intValue() : 0;
                    int maxBst = bm.get("maxBst") instanceof Number n ? n.intValue() : 9999;
                    String leg = bm.get("legendaries") != null ? String.valueOf(bm.get("legendaries")) : "none";
                    bands.add(YaoSettings.IncrementalBand.sanitize(maxLvl, minBst, maxBst, leg));
                } else {
                    yao.addWarning("An invalid entry in incrementalDifficultyBands was ignored.");
                }
            }
            if (!bands.isEmpty()) yao.setIncrementalDifficultyBands(bands);
        }
        if (in.has("noPrematureEvosWild") || in.has("noPrematureEvosRegularTrainers")
                || in.has("noPrematureEvosBossTrainers") || in.has("noPrematureEvosStatic")) {
            yao.setNoPrematureEvosWild(in.bool("noPrematureEvosWild", true));
            yao.setNoPrematureEvosRegularTrainers(in.bool("noPrematureEvosRegularTrainers", true));
            yao.setNoPrematureEvosBossTrainers(in.bool("noPrematureEvosBossTrainers", true));
            yao.setNoPrematureEvosStatic(in.bool("noPrematureEvosStatic", false));
        }
        for (Object id : in.list("lockeReviveReplacements")) {
            if (id instanceof Number n) {
                yao.addLockeReviveReplacement(n.intValue());
            }
        }
        yao.setHardLevelCaps(in.bool("hardLevelCaps", false));
        yao.setSpoilerFreeAbilityCapsule(in.bool("spoilerFreeAbilityCapsule", false));
        yao.setBoostingMovePp(in.integer("boostingMovePp", 0));
        yao.setProtectingMovePp(in.integer("protectingMovePp", 0));
        // Added (03/12/2026): pool exclusions, independent per-section RNG seeds, and starter reroll nonce.
        for (Object id : in.list("excludedAbilities")) {
            if (id instanceof Number n) {
                yao.addExcludedAbility(n.intValue());
            } else {
                yao.addWarning("An invalid entry in excludedAbilities was ignored.");
            }
        }
        for (Object id : in.list("excludedMovesAll")) {
            if (id instanceof Number n) {
                yao.addExcludedMoveAll(n.intValue());
            } else {
                yao.addWarning("An invalid entry in excludedMovesAll was ignored.");
            }
        }
        for (Object id : in.list("excludedMovesTms")) {
            if (id instanceof Number n) {
                yao.addExcludedMoveTm(n.intValue());
            } else {
                yao.addWarning("An invalid entry in excludedMovesTms was ignored.");
            }
        }
        for (Object id : in.list("excludedMovesTutors")) {
            if (id instanceof Number n) {
                yao.addExcludedMoveTutor(n.intValue());
            } else {
                yao.addWarning("An invalid entry in excludedMovesTutors was ignored.");
            }
        }
        for (Object id : in.list("excludedMovesLearnsets")) {
            if (id instanceof Number n) {
                yao.addExcludedMoveLearnset(n.intValue());
            } else {
                yao.addWarning("An invalid entry in excludedMovesLearnsets was ignored.");
            }
        }
        if (in.has("independentSectionSeeds")) {
            yao.setIndependentSectionSeeds(in.bool("independentSectionSeeds", true));
        }
        if (in.has("starterReroll")) {
            yao.setStarterReroll(in.integer("starterReroll", 0));
        }
        if (in.has("movesetCurveBoss")) {
            yao.setMovesetCurveBoss(in.bool("movesetCurveBoss", true));
        }
        if (in.has("movesetCurveImportant")) {
            yao.setMovesetCurveImportant(in.bool("movesetCurveImportant", true));
        }
        if (in.has("movesetCurveRegular")) {
            yao.setMovesetCurveRegular(in.bool("movesetCurveRegular", true));
        }
        if (in.has("movesetCurveScope") && !in.has("movesetCurveRegular")) {
            String sc = in.string("movesetCurveScope", "all").trim().toLowerCase(Locale.ROOT);
            if (sc.equals("bosses_important") || sc.equals("bosses") || sc.equals("important")) {
                yao.setMovesetCurveRegular(false);
            }
        }
        if (in.has("movesetsMatchStats")) {
            yao.setMovesetsMatchStats(in.bool("movesetsMatchStats", true));
        }
        if (in.has("movesetsMatchStatsStartLevel")) {
            yao.setMovesetsMatchStatsStartLevel(in.integer("movesetsMatchStatsStartLevel", 0));
        }
        if (in.has("movesetsDropWeakLate")) {
            yao.setMovesetsDropWeakLate(in.bool("movesetsDropWeakLate", true));
        }
        if (in.has("movesetsDropWeakStartLevel")) {
            yao.setMovesetsDropWeakStartLevel(in.integer("movesetsDropWeakStartLevel", 0));
        }
        if (in.has("movesetsAllowStatus")) {
            yao.setMovesetsAllowStatus(in.bool("movesetsAllowStatus", true));
        }
        if (in.has("shinyPercent")) {
            yao.setShinyChancePercent(in.number("shinyPercent", 0));
        }
        if (in.has("locke")) {
            YaoSettings.LockeMode mode = YaoSettings.parseLocke(in.string("locke", "none"));
            yao.setLockeMode(mode == null ? YaoSettings.LockeMode.NONE : mode);
        }
        yao.setKeepBasicShopItems(in.bool("keepBasicShopItems", false));
        // Added (13/10/2026): trainer moves and battle items. The defaults are on, so a page that never sends them
        // gets the incremental movesets and the tiered battle item rules.
        if (in.has("movesetCurveMode")) {
            yao.setMovesetCurveMode(in.string("movesetCurveMode", "balanced"));
        } else {
            yao.setIncrementalMovesets(in.bool("incrementalMovesets", true));
        }
        if (in.has("movesetEarlyCeiling")) yao.setMovesetEarlyCeiling(in.integer("movesetEarlyCeiling", 64));
        if (in.has("movesetLateCeiling")) yao.setMovesetLateCeiling(in.integer("movesetLateCeiling", 155));
        if (in.has("movesetEarlyFloor")) yao.setMovesetEarlyFloor(in.integer("movesetEarlyFloor", 25));
        if (in.has("movesetLateFloor")) yao.setMovesetLateFloor(in.integer("movesetLateFloor", 65));
        if (in.has("movesetCustomCurve")) {
            List<YaoSettings.MovesetMilestone> curve = new ArrayList<>();
            for (Object entry : in.list("movesetCustomCurve")) {
                if (entry instanceof Map<?, ?> mm) {
                    int lv = mm.get("level") instanceof Number n ? n.intValue() : 14;
                    int flr = mm.get("floor") instanceof Number n ? n.intValue() : 25;
                    int ceil = mm.get("ceiling") instanceof Number n ? n.intValue() : 100;
                    curve.add(YaoSettings.MovesetMilestone.sanitize(lv, flr, ceil));
                }
            }
            if (!curve.isEmpty()) yao.setMovesetCustomCurve(curve);
        }
        yao.setTrainerItemMode(in.string("trainerItems", "tiered"));
        yao.setRegularTrainersKeepItems(in.bool("regularTrainersKeepItems", false));
        for (Object id : in.list("protectedItems")) {
            if (id instanceof Number n) {
                yao.addProtectedShopItem(n.intValue());
            }
        }
        for (Object entry : in.list("shopItems")) {
            if (entry instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked") Json.Obj o = new Json.Obj((Map<String, Object>) m);
                yao.addCustomShopItem(o.integer("id", 0), o.integer("price", 1));
            }
        }
        if (in.has("boostPercent")) {
            yao.setBoostPercent(in.integer("boostPercent", 0));
        }
        if (in.has("boostFloor")) {
            yao.setBoostFloorBst(in.integer("boostFloor", 0));
        }
        for (Object entry : in.list("statEdits")) {
            if (entry instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked") Json.Obj o = new Json.Obj((Map<String, Object>) m);
                if ("fine".equals(o.string("mode", "quick"))) {
                    yao.addFineTuneStatEdit(o.integer("species", 0), o.integer("hp", 0), o.integer("attack", 0),
                            o.integer("defense", 0), o.integer("spatk", 0), o.integer("spdef", 0),
                            o.integer("speed", 0));
                } else {
                    yao.addQuickStatEdit(o.integer("species", 0), o.integer("percent", 0));
                }
            }
        }
        // Added (15/10/2026, v1.1.0): type edits, move edits, shop item count, level modifier, TM scope.
        for (Object entry : in.list("typeEdits")) {
            if (entry instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked") Json.Obj o = new Json.Obj((Map<String, Object>) m);
                yao.addTypeEdit(o.integer("species", 0), o.string("primary", ""), o.string("secondary", ""));
            }
        }
        for (Object entry : in.list("moveEdits")) {
            if (entry instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked") Json.Obj o = new Json.Obj((Map<String, Object>) m);
                Map<String, String> values = new LinkedHashMap<>();
                Json.Obj fields = o.object("values");
                for (String key : com.uprfvx.random.yao.MoveEditor.FIELD_KEYS) {
                    if (fields.has(key)) {
                        Object raw = fields.raw().get(key);
                        values.put(key, raw instanceof Number n && n.doubleValue() == Math.rint(n.doubleValue())
                                ? String.valueOf(n.longValue()) : String.valueOf(raw));
                    }
                }
                yao.addMoveEdit(o.integer("move", 0), values);
            }
        }
        if (in.has("shopItemCount")) {
            yao.setShopItemCount(in.integer("shopItemCount", 0));
        }
        if (in.has("tmShopItemCount")) {
            yao.setTmShopItemCount(in.integer("tmShopItemCount", 0));
        }
        if (in.has("levelModifier")) {
            yao.setLevelModifierPercent(in.integer("levelModifier", 0));
        }
        if (in.has("levelModifierMode")) {
            yao.setLevelModifierMode(in.string("levelModifierMode", "percent"));
        }
        if (in.has("levelTargetLeague")) {
            yao.setLevelTargetLeague(in.integer("levelTargetLeague", YaoSettings.DEFAULT_LEVEL_TARGET_LEAGUE));
        }
        if (in.has("levelCurveShape")) {
            yao.setLevelCurveShape(in.string("levelCurveShape", "gentle"));
        }
        if (in.has("levelFlatDelta")) {
            yao.setLevelFlatDelta(in.integer("levelFlatDelta", 0));
        }
        if (in.has("levelCustomCaps")) {
            List<Integer> caps = new ArrayList<>();
            for (Object entry : in.list("levelCustomCaps")) {
                if (entry instanceof Number n) caps.add(n.intValue());
            }
            yao.setLevelCustomCaps(caps);
        }
        if (in.has("levelScaleWildAndStatic")) {
            yao.setLevelScaleWildAndStatic(in.bool("levelScaleWildAndStatic", true));
        }
        if (in.has("removeNativeLevelCaps")) {
            yao.setRemoveNativeLevelCaps(in.bool("removeNativeLevelCaps", false));
        }
        if (in.has("trainerMaxLevelSpread")) {
            yao.setTrainerMaxLevelSpread(in.integer("trainerMaxLevelSpread", -1));
        }
        if (in.has("trainerSpreadScope")) {
            yao.setTrainerSpreadScope(in.string("trainerSpreadScope", "all"));
        }
        if (in.has("tmScope")) {
            yao.setTmScope(in.string("tmScope", "follow"));
        }
        for (Object entry : in.list("removals")) {
            if (entry instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked") Json.Obj o = new Json.Obj((Map<String, Object>) m);
                yao.addEvolutionRemoval(o.integer("from", 0), o.integer("to", 0));
            }
        }
        for (Object entry : in.list("evolutions")) {
            if (entry instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked") Json.Obj o = new Json.Obj((Map<String, Object>) m);
                EvolutionType type = null;
                try {
                    type = EvolutionType.valueOf(o.string("type", ""));
                } catch (IllegalArgumentException e) {
                    yao.addWarning("An evolution with the unknown method \"" + o.string("type", "") + "\" was ignored.");
                }
                if (type != null) {
                    yao.addEvolutionEdit(o.integer("from", 0), o.integer("to", 0), type, o.integer("extra", 0));
                }
            }
        }
        Json.Obj scale = in.object("evolutionScale");
        if (scale.has("percent") && scale.integer("percent", 0) > 0) {
            yao.setEvolutionLevelScale(scale.integer("minLevel", 30), scale.integer("percent", 0));
        }
        if (scale.has("scope")) {
            yao.setEvolutionScaleScope(scale.string("scope", "all"));
        }
        if (scale.has("minGap")) {
            yao.setEvolutionScaleMinGap(scale.integer("minGap", 10));
        }
        if (scale.has("singleFloor")) {
            yao.setEvolutionScaleSingleFloor(scale.integer("singleFloor", 30));
        }
        Json.Obj sprites = in.object("playerSprites");
        if (sprites.has("male") || sprites.has("female")) {
            yao.setPlayerSprites(sprites.string("male", ""), sprites.string("female", ""));
        }
        // Modified (12/10/2026): megaFinale is an object of independent tiers plus a start level.
        Json.Obj mega = in.object("megaFinale");
        if (mega.has("gymLeaders") || mega.has("league") || mega.has("evilBosses") || mega.has("otherBosses")
                || mega.has("everyone") || mega.has("fromLevel") || mega.has("normalPoint")) {
            yao.setMegaFinaleTiers(mega.bool("gymLeaders", false), mega.bool("league", false), mega.bool("evilBosses", false),
                    mega.bool("otherBosses", false), mega.bool("everyone", false), mega.integer("fromLevel", 0));
            yao.setMegaFinaleReplace(mega.bool("replace", false));
            yao.setMegaNormalPoint(mega.bool("normalPoint", false));
        }
        for (Object entry : in.list("battleStyleRules")) {
            if (entry instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked") Json.Obj o = new Json.Obj((Map<String, Object>) m);
                yao.addBattleStyleRule(com.uprfvx.random.yao.TrainerGroups.Group.parse(o.string("group", "")),
                        YaoSettings.parseRuleStyle(o.string("style", "")), o.integer("chance", 0));
            }
        }
        if (in.has("stoneEvolutionsAlsoLevel")) {
            yao.setStoneEvolutionsAlsoLevel(in.bool("stoneEvolutionsAlsoLevel", false));
        }
        if (in.has("fullyEvolvedByLevel")) {
            yao.setFullyEvolvedByLevel(in.integer("fullyEvolvedByLevel", 0));
        }
        Json.Obj egg = in.object("eggBox");
        if (egg.has("count")) {
            yao.setEggBoxCount(egg.integer("count", 0));
            switch (egg.string("legendary", "any").toLowerCase(Locale.ROOT)) {
                case "none" -> yao.setEggBoxLegendary(YaoSettings.EggLegendary.NONE);
                case "only" -> yao.setEggBoxLegendary(YaoSettings.EggLegendary.ONLY);
                default -> yao.setEggBoxLegendary(YaoSettings.EggLegendary.ANY);
            }
            List<Integer> stages = new ArrayList<>();
            for (Object s : egg.list("stages")) {
                if (s instanceof Number n) {
                    stages.add(n.intValue());
                }
            }
            yao.setEggBoxStages(stages);
            yao.setEggBoxBasicOnly(egg.bool("basicOnly", false));
            yao.setEggBoxDuplicates(egg.bool("duplicates", false));
        }
    }

    static Map<String, Object> extract(YaoSettings yao) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("healingMovePp", yao.getHealingMovePp());
        out.put("tradeAnyPokemon", yao.isTradeAnyPokemon());
        out.put("staticNoLegendaries", yao.isStaticNoLegendaries());
        out.put("staticNoUltraBeasts", yao.isStaticNoUltraBeasts());
        out.put("tradeNoLegendaries", yao.isTradeNoLegendaries());
        out.put("tradeNoUltraBeasts", yao.isTradeNoUltraBeasts());
        out.put("gauntletMode", yao.getGauntletMode().name().toLowerCase(Locale.ROOT));
        out.put("gauntletCap", yao.getGauntletCap());
        out.put("earlyGameTeamCap", yao.isEarlyGameTeamCap());
        out.put("earlyGameTeamCapMode", yao.getEarlyGameTeamCapMode().name().toLowerCase(Locale.ROOT));
        out.put("earlyGameProtectRival1", yao.isEarlyGameProtectRival1());
        out.put("earlyGameTrimOversized", yao.isEarlyGameTrimOversized());
        List<Map<String, Object>> earlySteps = new ArrayList<>();
        for (com.uprfvx.random.yao.GauntletRules.ProgressionStep s : yao.getEarlyGameCustomSteps()) {
            Map<String, Object> sm = new LinkedHashMap<>();
            sm.put("maxBaseLevel", s.maxBaseLevel());
            sm.put("maxPokemon", s.maxPokemon());
            earlySteps.add(sm);
        }
        out.put("earlyGameCustomSteps", earlySteps);
        out.put("stoneEvolutionLearnsets", yao.isStoneEvolutionLearnsets());
        out.put("earlyPlayerMega", yao.isEarlyPlayerMega());
        out.put("earlyPlayerMegaMilestone", yao.getEarlyPlayerMegaMilestone());
        out.put("npcGiftItemsMode", yao.getNpcGiftItemsMode());
        out.put("allowBerriesInBadItems", yao.isAllowBerriesInBadItems());
        out.put("disableEnemyMegas", yao.isDisableEnemyMegas());
        out.put("incrementalDifficulty", yao.getIncrementalDifficulty().name().toLowerCase(Locale.ROOT));
        out.put("incrementalDifficultyWild", yao.isIncrementalDifficultyWild());
        out.put("incrementalDifficultyRegularTrainers", yao.isIncrementalDifficultyRegularTrainers());
        out.put("incrementalDifficultyBossTrainers", yao.isIncrementalDifficultyBossTrainers());
        out.put("incrementalDifficultyStatic", yao.isIncrementalDifficultyStatic());
        List<Map<String, Object>> incBands = new ArrayList<>();
        for (YaoSettings.IncrementalBand b : yao.getIncrementalDifficultyBands()) {
            Map<String, Object> bm = new LinkedHashMap<>();
            bm.put("maxLevel", b.maxLevel());
            bm.put("minBst", b.minBst());
            bm.put("maxBst", b.maxBst());
            bm.put("legendaries", b.legendaries());
            incBands.add(bm);
        }
        out.put("incrementalDifficultyBands", incBands);
        out.put("noPrematureEvosWild", yao.isNoPrematureEvosWild());
        out.put("noPrematureEvosRegularTrainers", yao.isNoPrematureEvosRegularTrainers());
        out.put("noPrematureEvosBossTrainers", yao.isNoPrematureEvosBossTrainers());
        out.put("noPrematureEvosStatic", yao.isNoPrematureEvosStatic());
        out.put("lockeReviveReplacements", new ArrayList<>(yao.getLockeReviveReplacements()));
        out.put("hardLevelCaps", yao.isHardLevelCaps());
        out.put("spoilerFreeAbilityCapsule", yao.isSpoilerFreeAbilityCapsule());
        out.put("boostingMovePp", yao.getBoostingMovePp());
        out.put("protectingMovePp", yao.getProtectingMovePp());
        out.put("excludedAbilities", new ArrayList<>(yao.getExcludedAbilities()));
        out.put("excludedMovesAll", new ArrayList<>(yao.getExcludedMovesAll()));
        out.put("excludedMovesTms", new ArrayList<>(yao.getExcludedMovesTms()));
        out.put("excludedMovesTutors", new ArrayList<>(yao.getExcludedMovesTutors()));
        out.put("excludedMovesLearnsets", new ArrayList<>(yao.getExcludedMovesLearnsets()));
        out.put("independentSectionSeeds", yao.isIndependentSectionSeeds());
        out.put("starterReroll", yao.getStarterReroll());
        out.put("movesetCurveBoss", yao.isMovesetCurveBoss());
        out.put("movesetCurveImportant", yao.isMovesetCurveImportant());
        out.put("movesetCurveRegular", yao.isMovesetCurveRegular());
        out.put("movesetsMatchStats", yao.isMovesetsMatchStats());
        out.put("movesetsMatchStatsStartLevel", yao.getMovesetsMatchStatsStartLevel());
        out.put("movesetsDropWeakLate", yao.isMovesetsDropWeakLate());
        out.put("movesetsDropWeakStartLevel", yao.getMovesetsDropWeakStartLevel());
        out.put("movesetsAllowStatus", yao.isMovesetsAllowStatus());
        out.put("shinyPercent", yao.getShinyChancePercent());
        out.put("locke", yao.getLockeMode().name().toLowerCase(Locale.ROOT));
        out.put("keepBasicShopItems", yao.isKeepBasicShopItems());
        out.put("incrementalMovesets", yao.isIncrementalMovesets());
        out.put("movesetCurveMode", yao.getMovesetCurveMode().name().toLowerCase(Locale.ROOT));
        out.put("movesetEarlyCeiling", yao.getMovesetEarlyCeiling());
        out.put("movesetLateCeiling", yao.getMovesetLateCeiling());
        out.put("movesetEarlyFloor", yao.getMovesetEarlyFloor());
        out.put("movesetLateFloor", yao.getMovesetLateFloor());
        List<Map<String, Object>> customCurve = new ArrayList<>();
        for (YaoSettings.MovesetMilestone m : yao.getMovesetCustomCurve()) {
            Map<String, Object> mm = new LinkedHashMap<>();
            mm.put("level", m.level());
            mm.put("floor", m.floor());
            mm.put("ceiling", m.ceiling());
            customCurve.add(mm);
        }
        out.put("movesetCustomCurve", customCurve);
        out.put("trainerItems", yao.getTrainerItemMode().name().toLowerCase(Locale.ROOT));
        out.put("regularTrainersKeepItems", yao.isRegularTrainersKeepItems());
        out.put("protectedItems", new ArrayList<>(yao.getProtectedShopItems()));
        List<Object> shop = new ArrayList<>();
        for (YaoSettings.CustomShopItem item : yao.getCustomShopItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", item.itemId());
            m.put("price", item.price());
            shop.add(m);
        }
        out.put("shopItems", shop);
        out.put("boostFloor", yao.getBoostFloorBst());
        out.put("boostPercent", yao.getBoostPercent());
        List<Object> statEdits = new ArrayList<>();
        for (YaoSettings.StatEdit e : yao.getStatEdits()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("species", e.speciesNumber());
            m.put("mode", e.mode() == YaoSettings.StatEditMode.FINE_TUNE ? "fine" : "quick");
            m.put("percent", e.percent());
            m.put("hp", e.hp());
            m.put("attack", e.attack());
            m.put("defense", e.defense());
            m.put("spatk", e.spatk());
            m.put("spdef", e.spdef());
            m.put("speed", e.speed());
            statEdits.add(m);
        }
        out.put("statEdits", statEdits);
        List<Object> typeEdits = new ArrayList<>();
        for (YaoSettings.TypeEdit e : yao.getTypeEdits()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("species", e.speciesNumber());
            m.put("primary", e.primary());
            m.put("secondary", e.secondary());
            typeEdits.add(m);
        }
        out.put("typeEdits", typeEdits);
        List<Object> moveEdits = new ArrayList<>();
        for (YaoSettings.MoveEdit e : yao.getMoveEdits()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("move", e.moveNumber());
            m.put("values", new LinkedHashMap<String, Object>(e.values()));
            moveEdits.add(m);
        }
        out.put("moveEdits", moveEdits);
        out.put("shopItemCount", yao.getShopItemCount());
        out.put("tmShopItemCount", yao.getTmShopItemCount());
        out.put("levelModifier", yao.getLevelModifierPercent());
        out.put("levelModifierMode", yao.getLevelModifierMode().name().toLowerCase(Locale.ROOT));
        out.put("levelTargetLeague", yao.getLevelTargetLeague());
        out.put("levelCurveShape", yao.getLevelCurveShape().name().toLowerCase(Locale.ROOT));
        out.put("levelFlatDelta", yao.getLevelFlatDelta());
        out.put("levelCustomCaps", new ArrayList<>(yao.getLevelCustomCaps()));
        out.put("levelScaleWildAndStatic", yao.isLevelScaleWildAndStatic());
        out.put("removeNativeLevelCaps", yao.isRemoveNativeLevelCaps());
        out.put("trainerMaxLevelSpread", yao.getTrainerMaxLevelSpread());
        out.put("trainerSpreadScope", yao.getTrainerSpreadScope().name().toLowerCase(Locale.ROOT));
        out.put("tmScope", yao.getTmScope().name().toLowerCase(Locale.ROOT));
        List<Object> evolutions = new ArrayList<>();
        for (YaoSettings.EvolutionEdit e : yao.getEvolutionEdits()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("from", e.fromSpecies());
            m.put("to", e.toSpecies());
            m.put("type", e.type().name());
            m.put("extra", e.extra());
            evolutions.add(m);
        }
        out.put("evolutions", evolutions);
        List<Object> removals = new ArrayList<>();
        for (YaoSettings.EvolutionRemoval r : yao.getEvolutionRemovals()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("from", r.fromSpecies());
            m.put("to", r.toSpecies());
            removals.add(m);
        }
        out.put("removals", removals);
        Map<String, Object> scale = new LinkedHashMap<>();
        scale.put("minLevel", yao.getEvolutionScaleMinLevel());
        scale.put("percent", yao.getEvolutionScalePercent());
        scale.put("scope", yao.getEvolutionScaleScope().name().toLowerCase(Locale.ROOT));
        scale.put("minGap", yao.getEvolutionScaleMinGap());
        scale.put("singleFloor", yao.getEvolutionScaleSingleFloor());
        out.put("evolutionScale", scale);
        Map<String, Object> sprites = new LinkedHashMap<>();
        sprites.put("male", yao.getPlayerSpriteMale());
        sprites.put("female", yao.getPlayerSpriteFemale());
        out.put("playerSprites", sprites);
        Map<String, Object> mega = new LinkedHashMap<>();
        mega.put("gymLeaders", yao.isMegaGymLeaders());
        mega.put("league", yao.isMegaLeague());
        mega.put("evilBosses", yao.isMegaEvilBosses());
        mega.put("otherBosses", yao.isMegaOtherBosses());
        mega.put("everyone", yao.isMegaEveryone());
        mega.put("replace", yao.isMegaFinaleReplace());
        mega.put("fromLevel", yao.getMegaFromLevel());
        mega.put("normalPoint", yao.isMegaNormalPoint());
        out.put("megaFinale", mega);
        List<Object> rules = new ArrayList<>();
        for (YaoSettings.BattleStyleRule r : yao.getBattleStyleRules()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("group", r.group().key());
            m.put("style", r.style().name());
            m.put("chance", r.chance());
            rules.add(m);
        }
        out.put("battleStyleRules", rules);
        out.put("fullyEvolvedByLevel", yao.getFullyEvolvedByLevel());
        out.put("stoneEvolutionsAlsoLevel", yao.isStoneEvolutionsAlsoLevel());
        Map<String, Object> egg = new LinkedHashMap<>();
        egg.put("count", yao.getEggBoxCount());
        egg.put("legendary", yao.getEggBoxLegendary().name().toLowerCase(Locale.ROOT));
        egg.put("stages", new ArrayList<>(yao.getEggBoxStages()));
        egg.put("basicOnly", yao.isEggBoxBasicOnly());
        egg.put("duplicates", yao.isEggBoxDuplicates());
        out.put("eggBox", egg);
        out.put("warnings", new ArrayList<>(yao.getWarnings()));
        return out;
    }
}
