package com.uprfvx.random.yao;

/*----------------------------------------------------------------------------*/
/*--  GlobalLevelModifier.java - global level curves and team spread.       --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.gamedata.Encounter;
import com.uprfvx.romio.gamedata.EncounterArea;
import com.uprfvx.romio.gamedata.StaticEncounter;
import com.uprfvx.romio.gamedata.Trainer;
import com.uprfvx.romio.gamedata.TrainerPokemon;
import com.uprfvx.romio.gamedata.TotemPokemon;
import com.uprfvx.romio.romhandlers.RomHandler;

import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * The global level modifier (v1.1.0, 15/10/2026; expanded 18/12/2026): scales trainer, wild, static, gift,
 * Totem, and native hard level caps using one of three modes:
 * <ul>
 *   <li>{@link YaoSettings.LevelModifierMode#PERCENT}: classic flat percentage ({@code +X%}).</li>
 *   <li>{@link YaoSettings.LevelModifierMode#TARGET_LEAGUE}: smoothly stretches {@code [Lv 5 .. vanilla Champion]}
 *       onto {@code [Lv 5 .. target]} using a Gentle, Balanced, or Steep curve, and compresses postgame levels
 *       above the vanilla Champion into {@code [target .. 100]}.</li>
 *   <li>{@link YaoSettings.LevelModifierMode#FLAT}: adds a fixed {@code +N} level offset uniformly so gaps
 *       between consecutive trainers never widen.</li>
 * </ul>
 * Also supports tightening internal trainer team level spread ({@code trainerMaxLevelSpread}) independently
 * of whether global level scaling is enabled.
 */
public final class GlobalLevelModifier {

    public static final int DEFAULT_VANILLA_LEAGUE_LEVEL = 60;

    private GlobalLevelModifier() {
    }

    /** Resolve old presets before randomizers, check-value calculation and logging read their mode flags. */
    public static void resolveIndividualModifiers(com.uprfvx.random.Settings settings) {
        if (!settings.getYaoSettings().isGlobalLevelModifierActive()) return;
        boolean overridden = settings.isTrainersLevelModified() || settings.isWildLevelsModified()
                || settings.isStaticLevelModified() || settings.isTotemLevelsModified();
        settings.setTrainersLevelModified(false);
        settings.setWildLevelsModified(false);
        settings.setStaticLevelModified(false);
        settings.setTotemLevelsModified(false);
        if (overridden) settings.getYaoSettings().addRunNote(
                "Global level modifier: individual group modifiers were disabled; the global curve applies once.");
    }

    /** Added 24/10/2026: old presets may enable both controls; the global modifier always wins. */
    public static int individualPercent(com.uprfvx.random.Settings settings, boolean enabled, int percent) {
        return enabled && !settings.getYaoSettings().isGlobalLevelModifierActive() ? percent : 0;
    }

    public static int modify(int level, int percent) {
        long modified = Math.round(level * (1 + percent / 100.0));
        return (int) Math.max(1, Math.min(100, modified));
    }

    /**
     * Added 18/12/2026: applies the active global level modifier (Percent, Target League, Flat, or Hard Caps)
     * to a single level. Identical formula is mirrored in {@code app.js} so UI previews match the ROM byte-for-byte.
     */
    public static int modify(int level, YaoSettings yao, int vanillaLeagueLevel) {
        return modify(level, yao, vanillaLeagueLevel, null);
    }

    public static int modify(int level, YaoSettings yao, int vanillaLeagueLevel, List<Integer> vanillaHardCaps) {
        if (yao == null || !yao.isGlobalLevelModifierActive()) {
            return Math.clamp(level, 1, 100);
        }
        return switch (yao.getLevelModifierMode()) {
            case PERCENT -> modify(level, yao.getLevelModifierPercent());
            case FLAT -> Math.clamp(level + yao.getLevelFlatDelta(), 1, 100);
            case TARGET_LEAGUE -> modifyTargetLeague(level, yao.getLevelTargetLeague(), yao.getLevelCurveShape(), vanillaLeagueLevel);
            case HARD_CAPS -> modifyHardCaps(level, vanillaHardCaps, yao.getLevelCustomCaps());
        };
    }

    public static int modifyHardCaps(int level, List<Integer> vanillaCaps, List<Integer> customCaps) {
        int clamped = Math.clamp(level, 1, 100);
        if (clamped <= 5 || vanillaCaps == null || customCaps == null || vanillaCaps.isEmpty() || customCaps.isEmpty()) {
            return clamped;
        }
        int n = Math.min(vanillaCaps.size(), customCaps.size());
        for (int k = 0; k < n; k++) {
            int curV = vanillaCaps.get(k);
            int curC = customCaps.get(k);
            if (clamped <= curV) {
                int prevV = k == 0 ? 5 : vanillaCaps.get(k - 1);
                int prevC = k == 0 ? 5 : customCaps.get(k - 1);
                double t = (clamped - prevV) / Math.max(1.0, curV - prevV);
                return Math.clamp((int) Math.round(prevC + t * (curC - prevC)), 1, 100);
            }
        }
        int lastV = vanillaCaps.get(n - 1);
        int lastC = customCaps.get(n - 1);
        double u = (clamped - lastV) / Math.max(1.0, 100.0 - lastV);
        return Math.clamp((int) Math.round(lastC + u * (100.0 - lastC)), 1, 100);
    }

    /** Detects the game's vanilla hard level cap milestones (8 Gym Leaders + first-clear Champion). */
    public static List<Integer> detectVanillaHardCaps(RomHandler rom) {
        if (rom == null) return List.of(15, 21, 28, 34, 38, 45, 53, 58, 74);
        String name = rom.getROMName() == null ? "" : rom.getROMName().toLowerCase(java.util.Locale.ROOT);
        if (name.contains("boundless")) {
            return List.of(15, 21, 28, 34, 38, 45, 53, 58, 74);
        }
        List<Trainer> trainers = rom.getTrainers();
        if (trainers == null || trainers.isEmpty()) return List.of();
        java.util.TreeMap<Integer, Integer> gymCaps = new java.util.TreeMap<>();
        for (Trainer t : trainers) {
            if (!hasStoredTrainerLevels(rom, t) || t.getPokemon().isEmpty()) continue;
            String tag = t.getTag();
            if (tag == null) continue;
            if ((tag.startsWith("GYM") || tag.startsWith("GIO")) && tag.endsWith("-LEADER")) {
                int num = 0;
                for (int i = 3; i < tag.length() && Character.isDigit(tag.charAt(i)); i++) {
                    num = num * 10 + (tag.charAt(i) - '0');
                }
                int maxLvl = t.getPokemon().stream().mapToInt(TrainerPokemon::getLevel).max().orElse(0);
                if (num > 0 && maxLvl >= 5) {
                    gymCaps.merge(num, maxLvl, Math::min);
                }
            }
        }
        java.util.List<Integer> caps = new java.util.ArrayList<>(gymCaps.values());
        int champ = detectVanillaLeagueLevel(rom);
        if (champ >= 20 && (caps.isEmpty() || champ > caps.get(caps.size() - 1))) {
            caps.add(champ);
        }
        return caps;
    }

    public static int modifyTargetLeague(int level, int targetLeague, YaoSettings.LevelCurveShape shape, int vanillaLeagueLevel) {
        int clamped = Math.clamp(level, 1, 100);
        if (clamped <= 5) {
            return clamped;
        }
        int anchor = Math.max(20, Math.min(99, vanillaLeagueLevel > 0 ? vanillaLeagueLevel : DEFAULT_VANILLA_LEAGUE_LEVEL));
        int target = Math.clamp(targetLeague, YaoSettings.MIN_LEVEL_TARGET_LEAGUE, YaoSettings.MAX_LEVEL_TARGET_LEAGUE);
        if (clamped <= anchor) {
            double t = (clamped - 5.0) / (anchor - 5.0);
            double exp = switch (shape != null ? shape : YaoSettings.LevelCurveShape.GENTLE) {
                case GENTLE -> 1.5;
                case BALANCED -> 1.0;
                case STEEP -> 0.7;
            };
            double scaled = clamped + (target - anchor) * Math.pow(t, exp);
            return Math.clamp((int) Math.round(scaled), 1, 100);
        }
        // Smoothly compress postgame levels (anchor..100] into (target..100].
        double u = (clamped - anchor) / Math.max(1.0, 100.0 - anchor);
        double scaled = target + u * (100.0 - target);
        return Math.clamp((int) Math.round(scaled), 1, 100);
    }

    /**
     * Added 19/12/2026: inverse of {@link #modify(int, YaoSettings, int, List)} so difficulty curves
     * (Incremental Difficulty BST bands, Trainer Move Progression power floor/ceiling, Early-Game Team Caps)
     * evaluate at the slot's true story progression level even when the player scales endgame to Lv 100.
     */
    public static int unscale(int scaledLevel, YaoSettings yao) {
        if (yao == null || !yao.isGlobalLevelModifierActive() || scaledLevel <= 1) {
            return Math.clamp(scaledLevel, 1, 100);
        }
        int anchor = yao.getRuntimeVanillaLeagueLevel() > 0
                ? yao.getRuntimeVanillaLeagueLevel()
                : DEFAULT_VANILLA_LEAGUE_LEVEL;
        List<Integer> hardCaps = yao.getRuntimeVanillaHardCaps();
        int bestV = Math.clamp(scaledLevel, 1, 100);
        int bestDiff = Integer.MAX_VALUE;
        for (int v = 1; v <= 100; v++) {
            int mapped = modify(v, yao, anchor, hardCaps);
            int diff = Math.abs(mapped - scaledLevel);
            if (diff < bestDiff) {
                bestDiff = diff;
                bestV = v;
                if (diff == 0) break;
            }
        }
        return bestV;
    }

    /** True if the active modifier raises levels (used to keep the first rival fight beatable). */
    public static boolean isPositiveBoost(YaoSettings yao, int vanillaLeagueLevel) {
        if (yao == null || !yao.isGlobalLevelModifierActive()) return false;
        return switch (yao.getLevelModifierMode()) {
            case PERCENT -> yao.getLevelModifierPercent() > 0;
            case FLAT -> yao.getLevelFlatDelta() > 0;
            case TARGET_LEAGUE -> yao.getLevelTargetLeague() > (vanillaLeagueLevel > 0 ? vanillaLeagueLevel : DEFAULT_VANILLA_LEAGUE_LEVEL);
            case HARD_CAPS -> !yao.getLevelCustomCaps().isEmpty()
                    && yao.getLevelCustomCaps().get(yao.getLevelCustomCaps().size() - 1) >= (vanillaLeagueLevel > 0 ? vanillaLeagueLevel : DEFAULT_VANILLA_LEAGUE_LEVEL);
        };
    }

    /** Short human-readable description of the active global level modifier for run notes and cap logs. */
    public static String describe(YaoSettings yao) {
        if (yao == null || !yao.isGlobalLevelModifierActive()) return "off";
        return switch (yao.getLevelModifierMode()) {
            case PERCENT -> signed(yao.getLevelModifierPercent());
            case FLAT -> (yao.getLevelFlatDelta() >= 0 ? "+" : "") + yao.getLevelFlatDelta() + " lvls";
            case TARGET_LEAGUE -> "Target League Lv " + yao.getLevelTargetLeague()
                    + " (" + yao.getLevelCurveShape().name().toLowerCase(java.util.Locale.ROOT) + ")";
            case HARD_CAPS -> "Hard Caps " + yao.getLevelCustomCaps();
        };
    }

    /**
     * Detects the game's first-clear vanilla Champion / League ace level from the trainer table
     * (takes the lowest {@code CHAMPION} ace level so postgame rematches like Lv 85 Iris do not skew the anchor).
     */
    public static int detectVanillaLeagueLevel(RomHandler rom) {
        if (rom == null) return DEFAULT_VANILLA_LEAGUE_LEVEL;
        List<Trainer> trainers = rom.getTrainers();
        if (trainers == null || trainers.isEmpty()) return DEFAULT_VANILLA_LEAGUE_LEVEL;
        int minChampion = Integer.MAX_VALUE;
        java.util.Map<String, Integer> minByEliteTag = new java.util.HashMap<>();
        int bossAny = 0;
        for (Trainer t : trainers) {
            if (!hasStoredTrainerLevels(rom, t) || t.getPokemon().isEmpty()) continue;
            int maxLvl = 0;
            for (TrainerPokemon tp : t.getPokemon()) {
                if (tp.getLevel() > maxLvl) maxLvl = tp.getLevel();
            }
            String tag = t.getTag();
            if (tag != null && tag.startsWith("CHAMPION")) {
                if (maxLvl >= 20 && maxLvl < minChampion) minChampion = maxLvl;
            } else if (tag != null && tag.startsWith("ELITE")) {
                if (maxLvl >= 20) {
                    minByEliteTag.merge(tag, maxLvl, Math::min);
                }
            }
            if (t.isBoss() && maxLvl <= 80 && maxLvl > bossAny) {
                bossAny = maxLvl;
            }
        }
        if (minChampion != Integer.MAX_VALUE) return minChampion;
        int maxFirstElite = minByEliteTag.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        if (maxFirstElite >= 20) return maxFirstElite;
        if (bossAny >= 20) return bossAny;
        return DEFAULT_VANILLA_LEAGUE_LEVEL;
    }

    /** Returns an IntUnaryOperator suitable for RomHandler.scaleNativeLevelCaps. */
    public static IntUnaryOperator scaler(YaoSettings yao, int vanillaLeagueLevel) {
        return scaler(yao, vanillaLeagueLevel, null);
    }

    public static IntUnaryOperator scaler(YaoSettings yao, int vanillaLeagueLevel, List<Integer> vanillaHardCaps) {
        return lvl -> modify(lvl, yao, vanillaLeagueLevel, vanillaHardCaps);
    }

    /** BW2 tournament records have no level field; their native level must also remain accurate in the guide. */
    public static boolean hasStoredTrainerLevels(RomHandler rom, Trainer trainer) {
        // Gen5RomHandler sets this flag only on its 17 fixed-level Driftveil tournament records.
        return rom.generationOfPokemon() != 5 || !trainer.isRequiresUniqueHeldItems();
    }

    /** Legacy percentage-only entrypoint kept for backward compatibility with existing tests. */
    public static String applyToTrainers(RomHandler rom, int percent) {
        YaoSettings tmp = new YaoSettings();
        tmp.setLevelModifierMode(YaoSettings.LevelModifierMode.PERCENT);
        tmp.setLevelModifierPercent(percent);
        return applyToTrainers(rom, tmp, DEFAULT_VANILLA_LEAGUE_LEVEL);
    }

    public static String applyToTrainers(RomHandler rom, YaoSettings yao, int vanillaLeagueLevel) {
        return applyToTrainers(rom, yao, vanillaLeagueLevel, null);
    }

    /** Trainer Pokemon. Run before trainer movesets are chosen, so the moves match the final levels. */
    public static String applyToTrainers(RomHandler rom, YaoSettings yao, int vanillaLeagueLevel, List<Integer> vanillaHardCaps) {
        List<Trainer> trainers = rom.getTrainers();
        if (trainers == null) {
            return "Level modifier: this game's trainers cannot be edited; trainer levels were left as they are.";
        }
        boolean scaleActive = yao.isGlobalLevelModifierActive();
        boolean protectFirstRival = isPositiveBoost(yao, vanillaLeagueLevel);
        int maxSpread = yao.getTrainerMaxLevelSpread();
        YaoSettings.TrainerSpreadScope scope = yao.getTrainerSpreadScope();
        int changed = 0, spreadAdjusted = 0, fixedTeams = 0;
        for (Trainer t : trainers) {
            if (!hasStoredTrainerLevels(rom, t)) { fixedTeams++; continue; }
            if (scaleActive && !(t.isFirstRivalOrFriend() && protectFirstRival)) {
                for (TrainerPokemon tp : t.getPokemon()) {
                    int level = modify(tp.getLevel(), yao, vanillaLeagueLevel, vanillaHardCaps);
                    if (level != tp.getLevel()) {
                        tp.setLevel(level);
                        changed++;
                    }
                }
            }
            if (maxSpread >= 0 && t.getPokemon().size() > 1) {
                boolean inScope = scope == YaoSettings.TrainerSpreadScope.ALL || t.isBoss() || t.isImportant();
                if (inScope && !(t.isFirstRivalOrFriend() && protectFirstRival)) {
                    spreadAdjusted += tightenTeamSpread(t, maxSpread);
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        if (scaleActive) {
            sb.append("Level modifier ").append(describe(yao)).append(": ")
                    .append(changed).append(" trainer Pokemon changed level.");
        }
        if (maxSpread >= 0) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append("Team level spread (max ").append(maxSpread).append(" below ace, ")
                    .append(scope == YaoSettings.TrainerSpreadScope.ALL ? "all trainers" : "bosses & important")
                    .append("): ").append(spreadAdjusted).append(" trainer Pokemon raised.");
        }
        if (fixedTeams > 0) {
            sb.append(' ').append(fixedTeams).append(" fixed-level tournament teams kept their native levels.");
        }
        return sb.toString();
    }

    /**
     * Raises teammates that sit more than {@code maxSpread} levels below the trainer's ace,
     * smoothly compressing {@code [min..ace]} into {@code [ace - maxSpread..ace]} while preserving order.
     */
    public static int tightenTeamSpread(Trainer t, int maxSpread) {
        if (t == null || maxSpread < 0 || t.getPokemon().size() <= 1) return 0;
        int ace = 0;
        int minLvl = 100;
        for (TrainerPokemon tp : t.getPokemon()) {
            if (tp.getLevel() > ace) ace = tp.getLevel();
            if (tp.getLevel() < minLvl) minLvl = tp.getLevel();
        }
        if (ace - minLvl <= maxSpread) return 0;
        int floor = Math.max(1, ace - maxSpread);
        int span = ace - minLvl;
        int adjusted = 0;
        for (TrainerPokemon tp : t.getPokemon()) {
            int target;
            if (maxSpread == 0) {
                target = ace;
            } else {
                double ratio = (tp.getLevel() - minLvl) / (double) span;
                target = Math.clamp((int) Math.round(floor + ratio * (ace - floor)), 1, ace);
            }
            if (target != tp.getLevel()) {
                tp.setLevel(target);
                adjusted++;
            }
        }
        return adjusted;
    }

    public static String applyToWild(RomHandler rom, boolean useTimeOfDay, int percent) {
        YaoSettings tmp = new YaoSettings();
        tmp.setLevelModifierMode(YaoSettings.LevelModifierMode.PERCENT);
        tmp.setLevelModifierPercent(percent);
        return applyToWild(rom, useTimeOfDay, tmp, DEFAULT_VANILLA_LEAGUE_LEVEL);
    }

    public static String applyToWild(RomHandler rom, boolean useTimeOfDay, YaoSettings yao, int vanillaLeagueLevel) {
        return applyToWild(rom, useTimeOfDay, yao, vanillaLeagueLevel, null);
    }

    public static String applyToWild(RomHandler rom, boolean useTimeOfDay, YaoSettings yao, int vanillaLeagueLevel, List<Integer> vanillaHardCaps) {
        List<EncounterArea> areas = rom.getEncounters(useTimeOfDay);
        if (areas == null) {
            return "Level modifier: this game's wild encounters cannot be edited; they were left as they are.";
        }
        int changed = 0;
        for (EncounterArea area : areas) {
            for (Encounter enc : area) {
                int level = modify(enc.getLevel(), yao, vanillaLeagueLevel, vanillaHardCaps);
                int max = modify(enc.getMaxLevel(), yao, vanillaLeagueLevel, vanillaHardCaps);
                if (level != enc.getLevel() || max != enc.getMaxLevel()) {
                    changed++;
                }
                enc.setLevel(level);
                enc.setMaxLevel(max);
            }
        }
        rom.setEncounters(useTimeOfDay, areas);
        return "Level modifier " + describe(yao) + ": " + changed + " wild encounter slot(s) changed level.";
    }

    public static String applyToStatics(RomHandler rom, int percent) {
        YaoSettings tmp = new YaoSettings();
        tmp.setLevelModifierMode(YaoSettings.LevelModifierMode.PERCENT);
        tmp.setLevelModifierPercent(percent);
        return applyToStatics(rom, tmp, DEFAULT_VANILLA_LEAGUE_LEVEL);
    }

    public static String applyToStatics(RomHandler rom, YaoSettings yao, int vanillaLeagueLevel) {
        return applyToStatics(rom, yao, vanillaLeagueLevel, null);
    }

    /** Static encounters, gifts and Totem Pokemon (eggs keep their level). */
    public static String applyToStatics(RomHandler rom, YaoSettings yao, int vanillaLeagueLevel, List<Integer> vanillaHardCaps) {
        int changed = 0;
        if (rom.canChangeStaticPokemon()) {
            List<StaticEncounter> statics = rom.getStaticPokemon();
            for (StaticEncounter se : statics) {
                changed += modifyStatic(se, yao, vanillaLeagueLevel, vanillaHardCaps);
                for (StaticEncounter linked : se.getLinkedEncounters()) {
                    changed += modifyStatic(linked, yao, vanillaLeagueLevel, vanillaHardCaps);
                }
            }
            rom.setStaticPokemon(statics);
        }
        if (rom.hasTotemPokemon()) {
            List<TotemPokemon> totems = rom.getTotemPokemon();
            for (TotemPokemon totem : totems) {
                totem.setLevel(modify(totem.getLevel(), yao, vanillaLeagueLevel, vanillaHardCaps));
                changed++;
                for (StaticEncounter ally : totem.getAllies().values()) {
                    ally.setLevel(modify(ally.getLevel(), yao, vanillaLeagueLevel, vanillaHardCaps));
                }
            }
            rom.setTotemPokemon(totems);
        }
        return "Level modifier " + describe(yao) + ": " + changed + " static, gift or Totem Pokemon changed level.";
    }

    private static int modifyStatic(StaticEncounter se, YaoSettings yao, int vanillaLeagueLevel, List<Integer> vanillaHardCaps) {
        if (se.isEgg()) {
            return 0;
        }
        int level = modify(se.getLevel(), yao, vanillaLeagueLevel, vanillaHardCaps);
        int max = modify(se.getMaxLevel(), yao, vanillaLeagueLevel, vanillaHardCaps);
        boolean changed = level != se.getLevel() || max != se.getMaxLevel();
        se.setLevel(level);
        se.setMaxLevel(max);
        return changed ? 1 : 0;
    }

    private static String signed(int percent) {
        return (percent >= 0 ? "+" : "") + percent + "%";
    }
}
