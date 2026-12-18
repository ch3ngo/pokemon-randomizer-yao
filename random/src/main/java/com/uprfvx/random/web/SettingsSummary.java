package com.uprfvx.random.web;

/*----------------------------------------------------------------------------*/
/*--  SettingsSummary.java - the options that differ from the defaults.     --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.random.Settings;
import com.uprfvx.random.yao.YaoSettings;
import com.uprfvx.romio.gamedata.Item;
import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.romhandlers.RomHandler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Added for YAO (12/10/2026). Turns a settings object into plain sentences listing only what differs from the
 * defaults, for the text log. The wording of every option comes from the same {@code settings-meta.json} the web
 * interface uses, and this program's own extras (shiny, Locke, egg box, shops, stat floor and edits, evolutions,
 * fully evolved by level, evolution scale, mega finale, battle style rules) are described from their own values,
 * with Pokemon and item names taken from the game. Never throws because of odd values: a line that cannot be
 * written is skipped.
 */
public final class SettingsSummary {

    private SettingsSummary() {
    }

    /** One line per changed native option, as {@code "Section > Group: Option = value"}. */
    @SuppressWarnings("unchecked")
    public static List<String> nativeChanges(Settings settings, RomHandler rom) {
        List<String> lines = new ArrayList<>();
        try {
            SettingsSchema schema = new SettingsSchema();
            Map<String, Object> now = schema.extract(settings);
            Map<String, Object> defaults = schema.extract(SettingsSchema.freshSettings());
            Map<String, Object> described = schema.describe(rom);
            List<Object> hiddenGroups = (List<Object>) described.get("hiddenGroups");
            List<Object> hiddenFields = (List<Object>) described.get("hiddenFields");
            for (Object so : (List<Object>) described.get("sections")) {
                Map<String, Object> section = (Map<String, Object>) so;
                for (Object go : (List<Object>) section.get("groups")) {
                    Map<String, Object> group = (Map<String, Object>) go;
                    if (hiddenGroups.contains(group.get("id"))) {
                        continue;
                    }
                    List<Map<String, Object>> fields = new ArrayList<>();
                    if (group.get("main") != null) {
                        fields.add((Map<String, Object>) group.get("main"));
                    }
                    for (Object fo : (List<Object>) group.get("fields")) {
                        fields.add((Map<String, Object>) fo);
                    }
                    for (Map<String, Object> field : fields) {
                        String key = String.valueOf(field.get("key"));
                        // Modified from FVX, 24/10/2026: suppressed individual percentages do not describe the run.
                        if (settings.getYaoSettings().isGlobalLevelModifierActive() && List.of(
                                "trainersLevelModified", "trainersLevelModifier", "wildLevelsModified", "wildLevelModifier",
                                "staticLevelModified", "staticLevelModifier", "totemLevelsModified", "totemLevelModifier").contains(key)) continue;
                        // Report the effective YAO evolution ceiling once, instead of its overridden native value.
                        if (key.equals("makeEvolutionsEasierLvl")
                                && (settings.getYaoSettings().getFullyEvolvedByLevel() > 0
                                || !settings.isMakeEvolutionsEasier())) {
                            continue;
                        }
                        if (key.equals("makeEvolutionsEasierLvl") && settings.getMakeEvolutionsEasierLvl() == 100) {
                            continue;
                        }
                        // the generation pool is narrowed by the game itself (a Gen 6 game has no Gen 7 Pokemon), so it
                        // always differs from the plain default without the user having chosen anything
                        if (hiddenFields.contains(key) || !now.containsKey(key) || key.equals("genRestrictions")) {
                            continue;
                        }
                        Object value = now.get(key);
                        if (Objects.equals(json(value), json(defaults.get(key)))) {
                            continue;
                        }
                        String label = field.get("label") != null ? String.valueOf(field.get("label"))
                                : String.valueOf(group.get("title"));
                        lines.add(section.get("title") + " > " + group.get("title") + ": " + label + " = "
                                + valueText(field, value));
                    }
                }
            }
        } catch (RuntimeException e) {
            lines.add("(the list of changed options could not be written: " + e + ")");
        }
        return lines;
    }

    @SuppressWarnings("unchecked")
    private static String valueText(Map<String, Object> field, Object value) {
        String type = String.valueOf(field.get("type"));
        switch (type) {
            case "bool":
                return Boolean.TRUE.equals(value) ? "on" : "off";
            case "enum":
                for (Object oo : (List<Object>) field.get("options")) {
                    Map<String, Object> option = (Map<String, Object>) oo;
                    if (Objects.equals(option.get("value"), value) && option.get("label") != null) {
                        return String.valueOf(option.get("label"));
                    }
                }
                return String.valueOf(value);
            default:
                return plain(value);
        }
    }

    private static String plain(Object value) {
        if (value instanceof List<?> list) {
            List<String> parts = new ArrayList<>();
            for (Object o : list) {
                parts.add(plain(o));
            }
            return String.join(", ", parts);
        }
        if (value instanceof Map<?, ?> map) {
            List<String> parts = new ArrayList<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                parts.add(e.getKey() + ": " + plain(e.getValue()));
            }
            return String.join("; ", parts);
        }
        if (value instanceof int[] ints) {
            List<String> parts = new ArrayList<>();
            for (int i : ints) {
                parts.add(String.valueOf(i));
            }
            return String.join(", ", parts);
        }
        return String.valueOf(value);
    }

    private static String json(Object value) {
        return Json.write(value);
    }

    // ------------------------------------------------------------------ this program's own extras

    /** One line per extra option that is in use. Empty when none is. */
    @SuppressWarnings("unchecked")
    public static List<String> extras(YaoSettings yao, RomHandler rom) {
        List<String> lines = new ArrayList<>();
        try {
            Map<String, Object> y = YaoJson.extract(yao);
            Json.Obj o = new Json.Obj(y);
            if (yao.getHealingMovePp() > 0) lines.add("Recovery move base PP: " + yao.getHealingMovePp() + " (individual PP edits take priority)");
            if (yao.isTradeAnyPokemon()) lines.add("In-game trades accept any offered Pokemon where supported; the configured reward is unchanged.");
            if (yao.getBoostingMovePp() > 0) lines.add("Strong boosting move base PP: " + yao.getBoostingMovePp() + " (individual PP edits take priority)");
            double shiny = o.number("shinyPercent", 0);
            if (shiny > 0) {
                lines.add("Real shiny chance: " + trim(shiny) + "% for wild, static, gift, egg and trainer Pokemon");
            }
            String locke = o.string("locke", "none");
            if (!locke.equals("none")) {
                lines.add("Locke rules: " + (locke.equals("soft") ? "Soft-locke (Pokemon Centers do not revive fainted Pokemon)"
                        : "Locke (Pokemon Centers do not revive, revive items removed)"));
            }
            int eggs = o.object("eggBox").integer("count", 0);
            if (eggs > 0) {
                Json.Obj egg = o.object("eggBox");
                lines.add("Egg box: " + eggs + " egg(s), legendaries: " + egg.string("legendary", "any")
                        + (egg.list("stages").isEmpty() ? "" : ", evolution line length: " + plain(egg.list("stages")))
                        + (egg.bool("basicOnly", false) ? ", only Pokemon that do not evolve from another" : "")
                        + (egg.bool("duplicates", false) ? ", the same species may repeat" : ""));
            }
            for (Object s : o.list("shopItems")) {
                Json.Obj item = new Json.Obj((Map<String, Object>) s);
                lines.add("Extra shop item: " + itemName(rom, item.integer("id", 0)) + " for " + item.integer("price", 0));
            }
            if (!o.bool("incrementalMovesets", true)) {
                lines.add("Better movesets may use the strongest moves at any level (incremental movesets off)");
            }
            if ("unchanged".equals(o.string("trainerItems", "tiered"))) {
                lines.add("Trainer battle items: the game's own are kept");
            } else if (o.bool("regularTrainersKeepItems", false)) {
                lines.add("Trainer battle items: limited by tier and stage, ordinary trainers keep Potion and Super Potion");
            }
            if (o.bool("keepBasicShopItems", false)) {
                lines.add("Everyday shop supplies keep their place when shops are randomized");
            }
            List<Object> protectedItems = o.list("protectedItems");
            if (!protectedItems.isEmpty()) {
                List<String> names = new ArrayList<>();
                for (Object id : protectedItems) {
                    names.add(itemName(rom, ((Number) id).intValue()));
                }
                lines.add("Items kept in place in shops: " + String.join(", ", names));
            }
            int floor = o.integer("boostFloor", 0);
            int boostPercentSummary = o.integer("boostPercent", 0);
            if (floor > 0) {
                lines.add(boostPercentSummary > 0
                        ? "Automatic stat boost: fully evolved Pokemon below a base stat total of " + floor + " are boosted by " + boostPercentSummary + "%"
                        : "Automatic stat floor: fully evolved Pokemon below a base stat total of " + floor + " are raised to it");
            }
            for (Object e : o.list("statEdits")) {
                Json.Obj edit = new Json.Obj((Map<String, Object>) e);
                String name = speciesName(rom, edit.integer("species", 0));
                if ("fine".equals(edit.string("mode", "quick"))) {
                    lines.add("Stat edit: " + name + " HP " + edit.integer("hp", 0) + ", Atk " + edit.integer("attack", 0)
                            + ", Def " + edit.integer("defense", 0) + ", SpA " + edit.integer("spatk", 0)
                            + ", SpD " + edit.integer("spdef", 0) + ", Spe " + edit.integer("speed", 0));
                } else {
                    int pct = edit.integer("percent", 0);
                    lines.add("Stat edit: " + name + " " + (pct >= 0 ? "+" : "") + pct + "% on the whole spread");
                }
            }
            for (Object e : o.list("typeEdits")) {
                Json.Obj edit = new Json.Obj((Map<String, Object>) e);
                String first = edit.string("primary", "");
                String second = edit.string("secondary", "");
                lines.add("Type edit: " + speciesName(rom, edit.integer("species", 0))
                        + (first.isEmpty() ? "" : " primary " + first.toLowerCase(Locale.ROOT))
                        + (second.isEmpty() ? "" : " secondary " + ("NONE".equals(second) ? "removed" : second.toLowerCase(Locale.ROOT))));
            }
            for (Object e : o.list("moveEdits")) {
                Json.Obj edit = new Json.Obj((Map<String, Object>) e);
                List<String> parts = new ArrayList<>();
                for (Map.Entry<String, Object> v : edit.object("values").raw().entrySet()) {
                    parts.add(v.getKey() + " " + v.getValue());
                }
                lines.add("Move edit: " + moveName(rom, edit.integer("move", 0)) + " (" + String.join(", ", parts) + ")");
            }
            int shopCount = o.integer("shopItemCount", 0);
            if (shopCount > 0) {
                lines.add("Randomized shops hold " + shopCount + " items each");
            }
            String lvlMode = o.string("levelModifierMode", "percent").toLowerCase(java.util.Locale.ROOT);
            int levelMod = o.integer("levelModifier", 0);
            int targetLeague = o.integer("levelTargetLeague", com.uprfvx.random.yao.YaoSettings.DEFAULT_LEVEL_TARGET_LEAGUE);
            String curveShape = o.string("levelCurveShape", "gentle").toLowerCase(java.util.Locale.ROOT);
            int flatDelta = o.integer("levelFlatDelta", 0);
            boolean scaleWildStatic = o.bool("levelScaleWildAndStatic", true);
            String targetScope = scaleWildStatic
                    ? "on trainers, wild, static, gift and Totem Pokemon"
                    : "on trainers and hard level caps (wild & static kept vanilla)";
            if (lvlMode.equals("target_league") || lvlMode.equals("target")) {
                lines.add("Level modifier: Target League Lv " + targetLeague + " (" + curveShape + " curve) " + targetScope);
            } else if (lvlMode.equals("hard_caps") || lvlMode.equals("caps")) {
                lines.add("Level modifier: Direct Hard Level Caps " + o.list("levelCustomCaps") + " " + targetScope);
            } else if (lvlMode.equals("flat") && flatDelta != 0) {
                lines.add("Level modifier: " + (flatDelta > 0 ? "+" : "") + flatDelta + " flat levels " + targetScope);
            } else if (levelMod != 0) {
                lines.add("Level modifier: " + (levelMod > 0 ? "+" : "") + levelMod + "% " + targetScope + "; overrides individual level modifiers");
            }
            if (o.bool("removeNativeLevelCaps", false)) {
                lines.add("Native in-game hard level caps removed (unlocked to Lv 100)");
            }
            int maxSpread = o.integer("trainerMaxLevelSpread", -1);
            if (maxSpread >= 0) {
                String spreadScope = o.string("trainerSpreadScope", "all").equalsIgnoreCase("important")
                        ? "bosses & important trainers" : "all trainers";
                lines.add("Trainer team level spread: max " + maxSpread + " level(s) below ace (" + spreadScope + ")");
            }
            String tmScope = o.string("tmScope", "follow_items");
            if (!tmScope.equals("follow_items") && !tmScope.equals("follow")) {
                lines.add("TM scope: " + switch (tmScope) {
                    case "none" -> "no TM item is randomized";
                    case "shops" -> "only the TMs sold in shops are randomized";
                    case "floor" -> "only the TMs on the floor are randomized";
                    default -> "TMs in shops and on the floor are randomized";
                });
            }
            for (Object e : o.list("evolutions")) {
                Json.Obj evo = new Json.Obj((Map<String, Object>) e);
                lines.add("Custom evolution: " + speciesName(rom, evo.integer("from", 0)) + " into "
                        + speciesName(rom, evo.integer("to", 0)) + " by " + evo.string("type", "?").toLowerCase(Locale.ROOT)
                        .replace('_', ' ') + (evo.integer("extra", 0) > 0 ? " (" + evo.integer("extra", 0) + ")" : ""));
            }
            for (Object e : o.list("removals")) {
                Json.Obj rem = new Json.Obj((Map<String, Object>) e);
                lines.add("Removed evolution: " + speciesName(rom, rem.integer("from", 0)) + " no longer evolves into "
                        + speciesName(rom, rem.integer("to", 0)));
            }
            if (o.bool("stoneEvolutionsAlsoLevel", false)) {
                lines.add("Stone evolutions can also be reached by leveling (Pokemon with a single evolution)");
            }
            if (o.bool("stoneEvolutionLearnsets", false)) {
                lines.add("Stone evolutions learn new random moves at pre-evolution learning levels");
            }
            String npcGifts = o.string("npcGiftItemsMode", "tms_only");
            if (!"tms_only".equals(npcGifts)) {
                String lbl = switch (npcGifts) {
                    case "all" -> "All safe NPC gifts (TMs & items)";
                    case "items_only" -> "Only non-TM NPC gifts";
                    case "off" -> "Off (vanilla NPC gifts)";
                    default -> npcGifts;
                };
                lines.add("NPC gift items: " + lbl);
            }
            if (o.bool("allowBerriesInBadItems", false)) {
                lines.add("Keep berries allowed when Ban Bad Items is enabled (mail/junk still banned)");
            }
            if (o.bool("earlyPlayerMega", false)) {
                String ms = o.string("earlyPlayerMegaMilestone", "start");
                if ("disabled".equals(ms)) {
                    lines.add("Player Mega Evolution: disabled completely");
                } else {
                    String msNote = switch (ms) {
                        case "gym1" -> "after Gym 1 (Cheren)";
                        case "gym2" -> "after Gym 2 (Roxie)";
                        case "gym3" -> "after Gym 3 (Burgh)";
                        case "gym4" -> "after Gym 4 (Elesa)";
                        case "gym5" -> "after Gym 5 (Clay)";
                        case "gym6" -> "after Gym 6 (Skyla)";
                        case "gym7" -> "after Gym 7 (Drayden)";
                        case "gym8" -> "after Gym 8 (Marlon)";
                        default -> "from the start";
                    };
                    lines.add("Player Mega access: " + msNote + " (matching Mega Stone still required)");
                }
            }
            if (o.bool("disableEnemyMegas", false)) {
                lines.add("Enemy Mega Evolutions: disabled (all trainer Mega Stones stripped)");
            }
            String incDiff = o.string("incrementalDifficulty", "off");
            if (!"off".equalsIgnoreCase(incDiff)) {
                List<String> sc = new ArrayList<>();
                if (o.bool("incrementalDifficultyWild", true)) sc.add("wild");
                if (o.bool("incrementalDifficultyRegularTrainers", true)) sc.add("regular trainers");
                if (o.bool("incrementalDifficultyBossTrainers", true)) sc.add("bosses");
                if (o.bool("incrementalDifficultyStatic", false)) sc.add("static/gifts");
                String extra = "";
                if ("custom".equalsIgnoreCase(incDiff)) {
                    int cnt = o.list("incrementalDifficultyBands").size();
                    extra = cnt > 0 ? ", " + cnt + " custom bands" : ", custom bands";
                }
                lines.add("Incremental difficulty: " + incDiff + (sc.isEmpty() ? "" : " (" + String.join(", ", sc) + extra + ")"));
            }
            String egMode = o.string("earlyGameTeamCapMode", o.bool("earlyGameTeamCap", true) ? "safe" : "yolo");
            if ("yolo".equalsIgnoreCase(egMode)) {
                lines.add("Early-game team size cap: YOLO (no early limits)");
            } else if ("custom".equalsIgnoreCase(egMode)) {
                int cnt = o.list("earlyGameCustomSteps").size();
                lines.add("Early-game team size cap: custom (" + cnt + " level step" + (cnt == 1 ? "" : "s") + ")");
            }
            if (o.has("noPrematureEvosWild") || o.has("noPrematureEvosRegularTrainers")
                    || o.has("noPrematureEvosBossTrainers") || o.has("noPrematureEvosStatic")) {
                List<String> np = new ArrayList<>();
                if (o.bool("noPrematureEvosWild", true)) np.add("wild Pokemon");
                if (o.bool("noPrematureEvosRegularTrainers", true)) np.add("regular trainers");
                if (o.bool("noPrematureEvosBossTrainers", true)) np.add("boss/important trainers");
                if (o.bool("noPrematureEvosStatic", false)) np.add("static/gift Pokemon");
                lines.add("No Premature Evolutions: " + (np.isEmpty() ? "off" : String.join(", ", np)));
            }
            if (o.bool("hardLevelCaps", false)) {
                lines.add("Strict in-game EXP level caps (blocks EXP, Rare Candy and Daycare from passing the active boss cap)");
            }
            if (o.bool("spoilerFreeAbilityCapsule", false)) {
                lines.add("Spoiler-free Ability Capsule confirmation prompt (hides the target ability name)");
            }
            boolean staticNoLegs = o.bool("staticNoLegendaries", false);
            boolean staticNoUbs = o.bool("staticNoUltraBeasts", false);
            if (staticNoLegs || staticNoUbs) {
                lines.add("Static and gift Pokemon: exclude "
                        + (staticNoLegs && staticNoUbs ? "legendaries, mythicals and Ultra Beasts"
                        : staticNoLegs ? "legendaries and mythicals" : "Ultra Beasts"));
            }
            boolean tradeNoLegs = o.bool("tradeNoLegendaries", false);
            boolean tradeNoUbs = o.bool("tradeNoUltraBeasts", false);
            if (tradeNoLegs || tradeNoUbs) {
                lines.add("In-game trades: exclude "
                        + (tradeNoLegs && tradeNoUbs ? "legendaries, mythicals and Ultra Beasts"
                        : tradeNoLegs ? "legendaries and mythicals" : "Ultra Beasts"));
            }
            String gauntletMode = o.string("gauntletMode", "cap");
            int gauntletCap = o.integer("gauntletCap", com.uprfvx.random.yao.GauntletRules.DEFAULT_CAP);
            if (!"cap".equals(gauntletMode) || gauntletCap != com.uprfvx.random.yao.GauntletRules.DEFAULT_CAP) {
                lines.add("Gauntlet-safe extra Pokemon: " + switch (gauntletMode) {
                    case "skip" -> "skip extra Pokemon for gauntlet trainers";
                    case "last_only" -> "give extra Pokemon only to the last trainer of each gauntlet";
                    case "off" -> "off (no gauntlet limit)";
                    default -> "cap gauntlet members at " + gauntletCap + " Pokemon";
                });
            }
            int fully = o.integer("fullyEvolvedByLevel", 0);
            if (fully > 0) {
                lines.add("Level-based evolution thresholds capped at " + fully
                        + "; item, weather and other special requirements still apply. Trainer stages follow the trainer evolution setting.");
            }
            Json.Obj scale = o.object("evolutionScale");
            if (scale.integer("percent", 0) > 0) {
                lines.add("Evolution level scale: level-up evolutions from level " + scale.integer("minLevel", 0)
                        + " are lowered by " + scale.integer("percent", 0) + "%");
            }
            Json.Obj mega = o.object("megaFinale");
            List<String> tiers = new ArrayList<>();
            if (mega.bool("gymLeaders", false)) {
                tiers.add("gym leaders");
            }
            if (mega.bool("league", false)) {
                tiers.add("Elite Four and Champion");
            }
            if (mega.bool("evilBosses", false)) {
                tiers.add("evil team bosses");
            }
            if (mega.bool("otherBosses", false)) {
                tiers.add("other boss trainers");
            }
            if (mega.bool("everyone", false)) {
                tiers.add("every trainer");
            }
            if (!tiers.isEmpty()) {
                lines.add("Mega finale: the last Pokemon of " + String.join(", ", tiers)
                        + (mega.bool("normalPoint",false) ? ", from the normal player-unlock level, adjusted by trainer/global level modifiers"
                        : mega.integer("fromLevel", 0) > 0 ? ", only from level " + mega.integer("fromLevel", 0) + " onward" : "")
                        + (mega.bool("replace", false) ? "; a last Pokemon without a Mega may be replaced by one that has one" : ""));
            }
            for (Object r : o.list("battleStyleRules")) {
                Json.Obj rule = new Json.Obj((Map<String, Object>) r);
                lines.add("Battle style rule: " + rule.integer("chance", 0) + "% of " + rule.string("group", "?")
                        + " trainers fight as " + rule.string("style", "?").toLowerCase(Locale.ROOT).replace('_', ' '));
            }
        } catch (RuntimeException e) {
            lines.add("(the list of extra options could not be written: " + e + ")");
        }
        return lines;
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    private static String itemName(RomHandler rom, int id) {
        try {
            for (Item item : rom.getItems()) {
                if (item != null && item.getId() == id) {
                    return item.getName();
                }
            }
        } catch (RuntimeException ignored) {
            // falls through to the number
        }
        return "item #" + id;
    }

    private static String moveName(RomHandler rom, int number) {
        try {
            java.util.List<com.uprfvx.romio.gamedata.Move> moves = rom.getMoves();
            if (number > 0 && number < moves.size() && moves.get(number) != null) {
                return moves.get(number).name;
            }
        } catch (RuntimeException ignored) {
            // falls through to the number
        }
        return "move #" + number;
    }

    private static String speciesName(RomHandler rom, int number) {
        try {
            for (Species s : rom.getSpeciesInclFormes()) {
                if (s != null && s.getNumber() == number) {
                    return s.getFullName();
                }
            }
        } catch (RuntimeException ignored) {
            // falls through to the number
        }
        return "Pokemon #" + number;
    }

    /** Used by tests: the YAO values as the JSON-shaped map the summary reads. */
    static Map<String, Object> asMap(YaoSettings yao) {
        return new LinkedHashMap<>(YaoJson.extract(yao));
    }
}
