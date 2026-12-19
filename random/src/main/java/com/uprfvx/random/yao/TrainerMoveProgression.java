package com.uprfvx.random.yao;

/*----------------------------------------------------------------------------*/
/*--  TrainerMoveProgression.java - incremental trainer movesets.           --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.gamedata.Move;
import com.uprfvx.romio.gamedata.MoveCategory;

import java.util.ArrayList;
import java.util.List;

/**
 * Added for YAO (13/10/2026, web UI feedback item 48). Redesigned (14/10/2026, user feedback) around a target power
 * curve instead of a ceiling, aiming at a competitive game from the first gym: trainers use good moves from the start
 * and the Elite Four mostly 65 to 95 power moves with a rare 120 or 150. Used for trainers only, never wild, static,
 * gift or trade Pokemon.
 * <ul>
 *   <li><b>Centre power by level.</b> {@code 45 + 0.8 * level}, capped at 82, plus a tier bonus (gym leaders +2, evil-team and other bosses +3, Elite Four and Champion +4, final value capped at 85).
 *   Level 5: 49, level 15: 57, level 30: 69, Elite Four at 55: 85.
 *   Power means the number shown in game: all hits of a multi-hit move count, charge and recharge moves are not
 *   halved (Hyper Beam is 150).</li>
 *   <li><b>Weights, not a band.</b> {@link #applyWeights} repeats each move in the pool according to how far its power
 *   is from the centre: the core band (0.75 to 1.1 times the centre) is the most likely, 1.1 to 1.4 half as likely,
 *   above that rare (the exceptions). Below 0.75 times the centre moves are half as likely early and fade to the
 *   minimum between level 25 and 50.</li>
 *   <li><b>Hard limits ({@link #narrow}).</b> A ceiling far above the curve (a 250 power self-destruct move never shows
 *   up at level 20, a 100+ power move still can at level 5). A floor of 0.5 times the centre early, rising to 0.75 from
 *   level 45 (the Elite Four's weakest moves are the Fang moves, never Tackle), only while four stronger moves remain.</li>
 *   <li><b>Right category.</b> A Pokemon whose Attack is at least 1.25x its Special Attack (or the reverse at 0.8)
 *   only gets attacking moves of its better category, as long as two remain. Mixed attackers keep both.</li>
 *   <li><b>Status moves</b> are allowed for every Pokemon at every level, at the lowest weight, so Swords Dance or
 *   Spore appear on some Pokemon, not all. A set has at most two status moves and at least two attacking moves when the
 *   pool has them, so it can have two, three or four attacks ({@link #isStatus}).</li>
 * </ul>
 * Type is never looked at here: STAB, ability and stat synergies stay entirely with {@code TrainerMovesetRandomizer}
 * and the weights multiply them. Pure logic, tested in TrainerMoveProgressionTest.
 */
public final class TrainerMoveProgression {

    public static final int MAX_STATUS_MOVES = 2;
    public static final int MIN_ATTACKING_MOVES = 2;
    private static final int[] DEFAULT_GYM_LEVELS = { 5, 14, 20, 26, 32, 38, 44, 50, 56 };

    private TrainerMoveProgression() {
    }

    /**
     * Resolves a story milestone (0 = Start, 1..8 = Gym 1..8) to its vanilla level for the loaded ROM.
     * Uses {@link YaoSettings#getRuntimeVanillaHardCaps()} when available (populated from the ROM's real Gym
     * leaders in {@code GameRandomizer}), falling back to standard progression levels in unit tests.
     */
    public static int resolveGymMilestoneLevel(int gym, YaoSettings yao) {
        if (gym <= 0) {
            return 5;
        }
        List<Integer> caps = yao == null ? null : yao.getRuntimeVanillaHardCaps();
        if (caps != null && gym - 1 < caps.size()) {
            return Math.max(5, caps.get(gym - 1));
        }
        return DEFAULT_GYM_LEVELS[Math.min(gym, DEFAULT_GYM_LEVELS.length - 1)];
    }

    /** The power an average good move has for a Pokemon of this level and trainer tier. */
    public static double centerPower(int level, TrainerGroups.Group tier) {
        double base = Math.min(45 + 0.8 * level, 82);
        double bonus = tier == TrainerGroups.Group.LEAGUE ? 4
                : tier == TrainerGroups.Group.EVIL_BOSSES || tier == TrainerGroups.Group.OTHER_BOSSES ? 3
                : tier == TrainerGroups.Group.GYM_LEADERS ? 2 : 0;
        return Math.min(base + bonus, 85);
    }

    public static double powerCeiling(int level, TrainerGroups.Group tier) {
        return powerCeiling(level, tier, YaoSettings.MovesetCurveMode.BALANCED, 64, 155);
    }

    public static double powerCeiling(int level, TrainerGroups.Group tier,
                                      YaoSettings.MovesetCurveMode mode, int customEarly, int customLate) {
        double early;
        double late;
        switch (mode == null ? YaoSettings.MovesetCurveMode.BALANCED : mode) {
            case GENTLE -> { early = 58; late = 130; }
            case CHALLENGING -> { early = 75; late = 165; }
            case CUSTOM -> { early = Math.max(40, customEarly); late = Math.max(early, customLate); }
            default -> { early = 64; late = 155; }
        }
        double t = Math.max(0.0, Math.min(1.0, (level - 5) / 45.0));
        double curved = Math.pow(t, 1.4);
        double bonus = tier == TrainerGroups.Group.LEAGUE ? 10
                : tier == TrainerGroups.Group.EVIL_BOSSES || tier == TrainerGroups.Group.OTHER_BOSSES ? 6
                : tier == TrainerGroups.Group.GYM_LEADERS ? 4 : 0;
        return Math.min(late, early + (late - early) * curved + bonus);
    }

    public static double powerFloor(int level, TrainerGroups.Group tier,
                                    YaoSettings.MovesetCurveMode mode, int customEarly, int customLate) {
        double early;
        double late;
        switch (mode == null ? YaoSettings.MovesetCurveMode.BALANCED : mode) {
            case GENTLE -> { early = 20; late = 55; }
            case CHALLENGING -> { early = 35; late = 75; }
            case CUSTOM -> { early = Math.max(0, customEarly); late = Math.max(early, customLate); }
            default -> {
                double centre = centerPower(level, tier);
                double floorFactor = 0.5 + 0.25 * Math.max(0, Math.min(1, (level - 25) / 20.0));
                return floorFactor * centre;
            }
        }
        double t = Math.max(0.0, Math.min(1.0, (level - 5) / 40.0));
        return early + (late - early) * t;
    }

    /** Piecewise-linear interpolation across user-defined Custom power curve milestones (ceiling >= 9999 = unlimited). */
    public static double interpolateCustomCurve(int level, List<YaoSettings.MovesetMilestone> curve, boolean isCeiling) {
        if (curve == null || curve.isEmpty()) {
            return isCeiling ? 155.0 : 25.0;
        }
        YaoSettings.MovesetMilestone first = curve.get(0);
        if (level <= first.level()) {
            return isCeiling ? first.ceiling() : first.floor();
        }
        YaoSettings.MovesetMilestone last = curve.get(curve.size() - 1);
        if (level >= last.level()) {
            return isCeiling ? last.ceiling() : last.floor();
        }
        for (int i = 0; i < curve.size() - 1; i++) {
            YaoSettings.MovesetMilestone a = curve.get(i);
            YaoSettings.MovesetMilestone b = curve.get(i + 1);
            if (level <= b.level()) {
                double va = isCeiling ? a.ceiling() : a.floor();
                double vb = isCeiling ? b.ceiling() : b.floor();
                if (isCeiling && (va >= 9999 || vb >= 9999)) {
                    return 9999.0;
                }
                double t = (level - a.level()) / (double) Math.max(1, b.level() - a.level());
                return va + (vb - va) * t;
            }
        }
        return isCeiling ? last.ceiling() : last.floor();
    }

    /**
     * Effective power as felt in battle (updated 18/12/2026):
     * <ul>
     *   <li>Escalating 3-hit moves (Triple Kick #167: 10+20+30=60, Triple Axel #813: 20+40+60=120) use 6x base power.</li>
     *   <li>Population Bomb (#860, up to 10 hits) uses 7x base power (~140 avg, 200 max).</li>
     *   <li>Always-crit moves (Storm Throw #480, Frost Breath #524, Zippy Zap #729, Wicked Blow #817,
     *       Surging Strikes #818, Flower Trick #870, or {@code CRITICAL_ALWAYS}) apply the 1.5x crit multiplier.</li>
     *   <li>Other multi-hit moves multiply by {@code Math.max(1, mv.hitCount)}.</li>
     * </ul>
     */
    public static double effectivePower(Move mv) {
        if (mv == null) return 0;
        double base;
        if (mv.number == 167 || mv.number == 813) {
            // Triple Kick (10+20+30) and Triple Axel (20+40+60): 1x + 2x + 3x = 6x
            base = mv.power * 6.0;
        } else if (mv.number == 860) {
            // Population Bomb: up to 10 hits (20 * 10 = 200 max; ~140 typical)
            base = mv.power * 7.0;
        } else {
            base = mv.power * Math.max(1.0, mv.hitCount);
        }
        boolean alwaysCrit = mv.criticalChance == com.uprfvx.romio.gamedata.CriticalChance.GUARANTEED
                || mv.number == 480 || mv.number == 524 || mv.number == 729
                || mv.number == 817 || mv.number == 818 || mv.number == 870;
        if (alwaysCrit) {
            base *= 1.5;
        }
        return base;
    }

    private static boolean isAttack(Move mv) {
        return mv.category != MoveCategory.STATUS && mv.power > 1;
    }

    public static boolean isStatus(Move mv) {
        return mv.category == MoveCategory.STATUS;
    }

    /**
     * Hard limits only, no weighting. See {@link #applyWeights} for the likelihoods.
     *
     * @param pool          the moves the Pokemon could use (not changed)
     * @param level         the Pokemon's level
     * @param tier          the trainer's tier, null for an ordinary trainer
     * @param atkSpatkRatio Attack divided by Special Attack, with ability effects
     * @return the narrowed pool, never empty if the pool was not
     */
    public static List<Move> narrow(List<Move> pool, int level, TrainerGroups.Group tier, double atkSpatkRatio) {
        return narrow(pool, level, tier, atkSpatkRatio, true, true, true);
    }

    /** Added (03/12/2026): granular toggles for stat-category matching, late-game weak-move drop, and status moves. */
    public static List<Move> narrow(List<Move> pool, int level, TrainerGroups.Group tier, double atkSpatkRatio,
                                    boolean matchStats, boolean dropWeakLate, boolean allowStatus) {
        return narrow(pool, level, tier, atkSpatkRatio, matchStats, dropWeakLate, allowStatus, null);
    }

    /** Added (16/12/2026): preset/custom floor & ceiling curves from YaoSettings. */
    public static List<Move> narrow(List<Move> pool, int level, TrainerGroups.Group tier, double atkSpatkRatio,
                                    boolean matchStats, boolean dropWeakLate, boolean allowStatus, YaoSettings yao) {
        return narrow(pool, level, level, tier, atkSpatkRatio, matchStats, dropWeakLate, allowStatus, yao);
    }

    /** Added (19/12/2026): evaluates presets on progLevel and explicit Custom/start levels on actualLevel. */
    public static List<Move> narrow(List<Move> pool, int progLevel, int actualLevel, TrainerGroups.Group tier,
                                    double atkSpatkRatio, boolean matchStats, boolean dropWeakLate,
                                    boolean allowStatus, YaoSettings yao) {
        List<Move> result = new ArrayList<>(pool);
        if (result.isEmpty()) {
            return result;
        }
        YaoSettings.MovesetCurveMode mode = yao == null ? YaoSettings.MovesetCurveMode.BALANCED : yao.getMovesetCurveMode();
        int cEarlyCeil = yao == null ? 64 : yao.getMovesetEarlyCeiling();
        int cLateCeil = yao == null ? 155 : yao.getMovesetLateCeiling();
        int cEarlyFloor = yao == null ? 25 : yao.getMovesetEarlyFloor();
        int cLateFloor = yao == null ? 65 : yao.getMovesetLateFloor();
        boolean useCustomCurve = mode == YaoSettings.MovesetCurveMode.CUSTOM && yao != null && yao.hasCustomMovesetCurve();
        double tierBonus = tier == TrainerGroups.Group.LEAGUE ? 10
                : tier == TrainerGroups.Group.EVIL_BOSSES || tier == TrainerGroups.Group.OTHER_BOSSES ? 6
                : tier == TrainerGroups.Group.GYM_LEADERS ? 4 : 0;
        double customCeil = useCustomCurve ? interpolateCustomCurve(actualLevel, yao.getMovesetCustomCurve(), true) : 0;
        double ceiling = useCustomCurve
                ? (customCeil >= 9999 ? 9999.0 : Math.min(999.0, customCeil + tierBonus))
                : powerCeiling(progLevel, tier, mode, cEarlyCeil, cLateCeil);

        // 1. ceiling (skipped when unlimited >= 9999)
        if (ceiling < 9999.0) {
            List<Move> attacks = new ArrayList<>();
            for (Move mv : result) {
                if (isAttack(mv)) {
                    attacks.add(mv);
                }
            }
            List<Move> tooStrong = new ArrayList<>();
            for (Move mv : attacks) {
                if (effectivePower(mv) > ceiling) {
                    tooStrong.add(mv);
                }
            }
            if (!attacks.isEmpty() && tooStrong.size() == attacks.size()) {
                // Everything exceeds the ceiling: keep the four weakest so the picker has real choices.
                List<Move> sorted = new ArrayList<>(attacks);
                sorted.sort((a, b) -> Double.compare(effectivePower(a), effectivePower(b)));
                tooStrong.removeAll(sorted.subList(0, Math.min(4, sorted.size())));
            }
            result.removeAll(tooStrong);
        }

        // 2. floor: 0 = auto (Gym 3 / base Lv 26 on progLevel), 1..100 = exact actualLevel
        int customDrop = yao == null ? 0 : yao.getMovesetsDropWeakStartLevel();
        int dropEvalLv = customDrop > 0 ? actualLevel : progLevel;
        int dropStart = customDrop > 0 ? customDrop : 26;
        if (dropWeakLate && dropEvalLv >= dropStart) {
            double ramp = Math.max(0.25, Math.min(1.0, (dropEvalLv - dropStart + 5) / 25.0));
            double baseFloor = useCustomCurve
                    ? interpolateCustomCurve(actualLevel, yao.getMovesetCustomCurve(), false)
                    : powerFloor(progLevel, tier, mode, cEarlyFloor, cLateFloor);
            double floor = baseFloor * ramp;
            if (floor > 0) {
                List<Move> filler = new ArrayList<>();
                int attackCount = 0;
                for (Move mv : result) {
                    if (isAttack(mv)) {
                        attackCount++;
                        if (effectivePower(mv) < floor) {
                            filler.add(mv);
                        }
                    }
                }
                if (attackCount - filler.size() >= 4) {
                    result.removeAll(filler);
                }
            }
        }

        // 3. right category: 0 = auto (Gym 3 / base Lv 26 on progLevel), 1..100 = exact actualLevel
        int customStat = yao == null ? 0 : yao.getMovesetsMatchStatsStartLevel();
        int statEvalLv = customStat > 0 ? actualLevel : progLevel;
        int statStart = customStat > 0 ? customStat : 26;
        if (matchStats && statEvalLv >= statStart) {
            double ramp = Math.max(0.0, Math.min(1.0, (statEvalLv - statStart) / 20.0));
            double physThresh = 1.60 - 0.35 * ramp; // 1.60 -> 1.25
            double specThresh = 1.0 / physThresh;   // 0.625 -> 0.80
            MoveCategory wanted = atkSpatkRatio >= physThresh ? MoveCategory.PHYSICAL
                    : atkSpatkRatio <= specThresh ? MoveCategory.SPECIAL : null;
            if (wanted != null) {
                long matching = result.stream().filter(mv -> isAttack(mv) && mv.category == wanted).count();
                if (matching >= 2) {
                    result.removeIf(mv -> isAttack(mv) && mv.category != wanted);
                }
            }
        }

        // 4. status moves filter (only when at least 2 attacks remain)
        if (!allowStatus) {
            long remainingAttacks = result.stream().filter(mv -> !isStatus(mv)).count();
            if (remainingAttacks >= 2) {
                result.removeIf(TrainerMoveProgression::isStatus);
            }
        }

        return result.isEmpty() ? new ArrayList<>(pool) : result;
    }

    /** How many times a move is repeated in the pick pool, always at least 1. Package-visible for the tests. */
    static int weightOf(Move mv, int level, TrainerGroups.Group tier) {
        if (isStatus(mv)) {
            return 1;
        }
        if (!isAttack(mv)) {
            return 2; // fixed damage moves have no power to compare
        }
        double ratio = effectivePower(mv) / centerPower(level, tier);
        double lowFade = Math.max(0, Math.min(1, (level - 25) / 25.0));
        double w;
        if (ratio < 0.75) {
            w = 2 * (1 - lowFade);
        } else if (ratio < 1.1) {
            w = 4;
        } else if (ratio < 1.4) {
            w = 2;
        } else {
            w = 1;
        }
        return Math.max(1, (int) Math.round(w));
    }

    /**
     * Repeats every occurrence of each move by its weight, so a move that already appears twice because of a STAB or
     * synergy bias stays proportionally more likely. The list order of first appearance is kept.
     */
    public static List<Move> applyWeights(List<Move> pool, int level, TrainerGroups.Group tier) {
        List<Move> out = new ArrayList<>();
        for (Move mv : pool) {
            int w = weightOf(mv, level, tier);
            for (int i = 0; i < w; i++) {
                out.add(mv);
            }
        }
        return out;
    }
}
