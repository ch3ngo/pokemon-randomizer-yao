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

    private static Band bandFor(int level, boolean isBoss, YaoSettings.IncrementalDifficultyMode mode) {
        return switch (mode) {
            case GENTLE -> {
                if (level <= 12) yield new Band(0, 370, true, true, true);
                if (level <= 22) yield new Band(0, 440, true, true, true);
                if (level <= 34) yield new Band(0, 510, true, true, true);
                if (level <= 44) yield new Band(0, 570, true, true, false);
                yield new Band(0, 9999, false, false, false);
            }
            case STANDARD -> {
                if (level <= 12) yield new Band(0, 400, true, true, true);
                if (level <= 22) yield new Band(0, 470, true, true, true);
                if (level <= 32) yield new Band(0, 535, true, true, false);
                if (level <= 42) yield new Band(0, 590, false, true, false);
                yield new Band(0, 9999, false, false, false);
            }
            case HARD -> {
                if (level <= 10) yield new Band(250, 430, true, true, true);
                if (level <= 20) yield new Band(310, 500, true, true, true);
                if (level <= 30) yield new Band(380, 560, false, true, false);
                if (level <= 42) yield new Band(isBoss ? 470 : 430, 610, false, false, false);
                yield new Band(isBoss ? 510 : 470, 9999, false, false, false);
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

    public static SpeciesSet filter(SpeciesSet pool, int level, boolean isBoss,
                                    YaoSettings.IncrementalDifficultyMode mode) {
        if (mode == null || mode == YaoSettings.IncrementalDifficultyMode.OFF
                || pool == null || pool.isEmpty() || level <= 0) {
            return pool;
        }
        Band b = bandFor(level, isBoss, mode);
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
