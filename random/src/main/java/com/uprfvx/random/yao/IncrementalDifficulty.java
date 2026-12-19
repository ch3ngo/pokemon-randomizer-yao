package com.uprfvx.random.yao;

/*----------------------------------------------------------------------------*/
/*--  IncrementalDifficulty.java - progression-aware BST & legendary ramp.  --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.gamedata.SpeciesSet;
import java.util.List;

/**
 * Added (15/12/2026): Scales candidate Pokemon strength smoothly with encounter/trainer level so early routes
 * never roll high-BST single-stage monsters (like Aerodactyl, Snorlax) or early Legendaries/Mythicals (like
 * Volcanion), while mid-game and late-game fights ramp up cleanly without losing challenge.
 *
 * <p>Always falls back gracefully (widening the BST window, then dropping BST while keeping legendary gating,
 * then returning the original pool) so restricted pools or mono-type gyms never fail.
 */
public final class IncrementalDifficulty {

    private IncrementalDifficulty() {
    }

    private record Band(int minBst, int maxBst, boolean blockAllLegendaries,
                        boolean blockStrongLegendaries, boolean blockUltraBeasts) {
    }

    private static Band bandFor(int level, boolean isBoss, YaoSettings.IncrementalDifficultyMode mode,
                                List<YaoSettings.IncrementalBand> customBands) {
        return switch (mode) {
            case GENTLE -> {
                if (level <= 12) yield new Band(0, 370, true, true, true);
                if (level <= 22) yield new Band(0, 440, true, true, true);
                if (level <= 34) yield new Band(0, 510, true, true, true);
                if (level <= 44) yield new Band(0, 570, true, true, false);
                yield new Band(0, 9999, false, false, false);
            }
            case STANDARD -> {
                if (level <= 12) yield new Band(0, 420, true, true, true);
                if (level <= 22) yield new Band(0, 490, true, true, true);
                if (level <= 32) yield new Band(0, 555, true, true, true);
                if (level <= 42) yield new Band(0, 610, false, true, false);
                yield new Band(0, 9999, false, false, false);
            }
            case HARD -> {
                if (level <= 10) yield new Band(280, 460, true, true, true);
                if (level <= 20) yield new Band(350, 525, true, true, true);
                if (level <= 30) yield new Band(420, 585, false, true, false);
                if (level <= 42) yield new Band(isBoss ? 500 : 470, 630, false, true, false);
                yield new Band(isBoss ? 535 : 500, 9999, false, false, false);
            }
            case CUSTOM -> {
                List<YaoSettings.IncrementalBand> bands = (customBands == null || customBands.isEmpty())
                        ? YaoSettings.defaultIncrementalBands() : customBands;
                YaoSettings.IncrementalBand picked = bands.get(bands.size() - 1);
                for (YaoSettings.IncrementalBand cb : bands) {
                    if (level <= cb.maxLevel()) {
                        picked = cb;
                        break;
                    }
                }
                String leg = YaoSettings.IncrementalBand.normalizeLegendaries(picked.legendaries());
                boolean blockAll = "none".equals(leg);
                boolean blockStrong = "none".equals(leg) || "no_strong".equals(leg);
                boolean blockUb = "none".equals(leg);
                yield new Band(picked.minBst(), picked.maxBst(), blockAll, blockStrong, blockUb);
            }
            default -> new Band(0, 9999, false, false, false);
        };
    }

    private static boolean allowedLegendary(Species sp, Band b) {
        if (b.blockAllLegendaries && sp.isLegendary()) return false;
        if (b.blockStrongLegendaries && sp.isStrongLegendary()) return false;
        if (b.blockUltraBeasts && sp.isUltraBeast()) return false;
        return true;
    }

    public static SpeciesSet filter(SpeciesSet pool, int level, boolean isBoss, YaoSettings yao) {
        if (yao == null) return pool;
        // Preset modes evaluate on the unscaled story progression level so raising overall levels
        // (e.g. Target League = 100) scales presets automatically; Custom bands use exact battle levels directly.
        int evalLevel = yao.getIncrementalDifficulty() == YaoSettings.IncrementalDifficultyMode.CUSTOM
                ? level : GlobalLevelModifier.unscale(level, yao);
        return filter(pool, evalLevel, isBoss, yao.getIncrementalDifficulty(), yao.getIncrementalDifficultyBands());
    }

    public static SpeciesSet filter(SpeciesSet pool, int level, boolean isBoss,
                                    YaoSettings.IncrementalDifficultyMode mode) {
        return filter(pool, level, isBoss, mode, null);
    }

    public static SpeciesSet filter(SpeciesSet pool, int level, boolean isBoss,
                                    YaoSettings.IncrementalDifficultyMode mode,
                                    List<YaoSettings.IncrementalBand> customBands) {
        if (mode == null || mode == YaoSettings.IncrementalDifficultyMode.OFF
                || pool == null || pool.isEmpty() || level <= 0) {
            return pool;
        }
        Band b = bandFor(level, isBoss, mode, customBands);
        if (b.minBst == 0 && b.maxBst >= 9999 && !b.blockAllLegendaries
                && !b.blockStrongLegendaries && !b.blockUltraBeasts) {
            return pool;
        }

        // 1. Exact BST band + legendary/UB gate
        SpeciesSet strict = pool.filter(sp -> {
            if (!allowedLegendary(sp, b)) return false;
            int bst = sp.getBST(false);
            return bst >= b.minBst && bst <= b.maxBst;
        });
        if (!strict.isEmpty()) return strict;

        // 2. Widen BST band by +-60 while keeping legendary/UB gate
        int wideMin = Math.max(0, b.minBst - 60);
        int wideMax = b.maxBst >= 9999 ? 9999 : b.maxBst + 60;
        SpeciesSet widened = pool.filter(sp -> {
            if (!allowedLegendary(sp, b)) return false;
            int bst = sp.getBST(false);
            return bst >= wideMin && bst <= wideMax;
        });
        if (!widened.isEmpty()) return widened;

        // 3. Drop BST cap, keep legendary/UB gate
        if (b.blockAllLegendaries || b.blockStrongLegendaries || b.blockUltraBeasts) {
            SpeciesSet legOnly = pool.filter(sp -> allowedLegendary(sp, b));
            if (!legOnly.isEmpty()) return legOnly;
        }

        // 4. Fallback to original pool
        return pool;
    }
}
