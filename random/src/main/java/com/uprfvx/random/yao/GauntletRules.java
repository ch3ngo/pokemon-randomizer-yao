package com.uprfvx.random.yao;

/*----------------------------------------------------------------------------*/
/*--  GauntletRules.java - cap or adjust extra Pokemon in no-heal chains.   --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.gamedata.Trainer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Added for YAO (28/11/2026, Phase 17): protects back-to-back no-heal gauntlets and multi-battle
 * boss pairs from turning into oversized marathons when "additional trainer Pokemon" is enabled.
 *
 * <p>Uses FVX's own trainer metadata (never hardcoded English names, so English and Spanish ROMs
 * behave identically):
 * <ul>
 *   <li>{@code KIMONO[n]}: HeartGold/SoulSilver Kimono Girls 5-battle no-heal chain.</li>
 *   <li>{@code ELITE[n]} / {@code CHAMPION}: Elite Four + Champion League chain across Gen 1 to 7.</li>
 *   <li>{@code MultiBattleStatus != NEVER}: double-battle partner fights (e.g. Platinum Galactic
 *       commanders, Emerald/ORAS Mossdeep Space Center, X/Y Team Flare partner fights).</li>
 * </ul>
 */
public final class GauntletRules {

    public static final int DEFAULT_CAP = 3;
    public static final int MIN_CAP = 1;
    public static final int MAX_CAP = 6;
    /** Warn in SoftlockValidator when a non-League gauntlet (e.g. Kimono Girls) exceeds this total. */
    public static final int KIMONO_WARN_THRESHOLD = 15;

    private GauntletRules() {
    }

    /** True if this trainer belongs to a recognized back-to-back no-heal chain or multi-battle pair. */
    public static boolean isGauntletMember(Trainer trainer) {
        if (trainer == null) {
            return false;
        }
        if (trainer.getMultiBattleStatus() != Trainer.MultiBattleStatus.NEVER) {
            return true;
        }
        String tag = upperTag(trainer);
        return tag.startsWith("KIMONO") || tag.startsWith("ELITE") || tag.equals("CHAMPION");
    }

    /**
     * True if this trainer is the final fight of a sequential gauntlet chain (Champion in the League,
     * or the highest-numbered Kimono Girl). Multi-battle partners are fought simultaneously so neither
     * is treated as a sequential final member.
     */
    public static boolean isFinalChainMember(Trainer trainer, List<Trainer> allTrainers) {
        if (trainer == null) {
            return false;
        }
        String tag = upperTag(trainer);
        if (tag.equals("CHAMPION")) {
            return true;
        }
        if (tag.startsWith("KIMONO")) {
            int num = trailingNumber(tag, "KIMONO");
            int max = num;
            if (allTrainers != null) {
                for (Trainer other : allTrainers) {
                    String otherTag = upperTag(other);
                    if (otherTag.startsWith("KIMONO")) {
                        max = Math.max(max, trailingNumber(otherTag, "KIMONO"));
                    }
                }
            }
            return num > 0 && num == max;
        }
        return false;
    }

    /**
     * Computes the effective team-size limit (max Pokemon after adding extras) for a trainer,
     * respecting {@link YaoSettings.GauntletMode}. Never shrinks a trainer's original team.
     */
    public static int effectiveMaxPokemon(Trainer trainer, List<Trainer> allTrainers, int originalSize,
                                          int baseMaxPokemon, YaoSettings.GauntletMode mode, int cap) {
        if (mode == null || mode == YaoSettings.GauntletMode.OFF || !isGauntletMember(trainer)) {
            return baseMaxPokemon;
        }
        int clampedCap = Math.max(MIN_CAP, Math.min(MAX_CAP, cap));
        return switch (mode) {
            case OFF -> baseMaxPokemon;
            case SKIP -> originalSize;
            case LAST_ONLY -> isFinalChainMember(trainer, allTrainers) ? baseMaxPokemon : originalSize;
            case CAP -> Math.min(baseMaxPokemon, Math.max(originalSize, clampedCap));
        };
    }

    /**
     * Added (16/12/2026): Caps added trainer Pokemon during the early game so trainers never exceed the
     * maximum team size a player can realistically assemble from starter + available routes before that battle.
     * Always protects the first rival battle (and any Lv <= 6 single-Pokemon opener) from receiving extras.
     * Never shrinks a trainer's original vanilla team size.
     */
    public static int earlyGameMaxPokemon(Trainer trainer, int originalSize, int unscaledHighestLevel,
                                          int baseMaxPokemon, boolean earlyGameCapEnabled) {
        if (trainer != null && trainer.shouldNotGetBuffs()) {
            return originalSize;
        }
        if (originalSize <= 1 && unscaledHighestLevel <= 6) {
            return originalSize;
        }
        if (!earlyGameCapEnabled) {
            return baseMaxPokemon;
        }
        int cap;
        if (unscaledHighestLevel <= 6) {
            cap = 1; // First rival / tutorial (starter only)
        } else if (unscaledHighestLevel <= 9) {
            cap = 2; // First route (starter + 1 route)
        } else if (unscaledHighestLevel <= 13) {
            cap = 3; // Early routes / pre-Gym 1 (starter + 2 routes)
        } else if (unscaledHighestLevel <= 17) {
            cap = 4; // Gym 1 & Gym 1 gatekeepers (starter + 3 routes)
        } else if (unscaledHighestLevel <= 22) {
            cap = 5; // Approaching Gym 2 (starter + 4 routes)
        } else {
            cap = 6; // Gym 2+ (full 6-Pokemon teams unlocked)
        }
        return Math.min(baseMaxPokemon, Math.max(originalSize, cap));
    }

    /** Checks randomized trainer teams for oversized gauntlets and returns plain-English warnings. */
    public static List<String> checkOversizedGauntlets(List<Trainer> trainers) {
        List<String> warnings = new ArrayList<>();
        if (trainers == null || trainers.isEmpty()) {
            return warnings;
        }
        int kimonoCount = 0;
        int kimonoTotal = 0;
        for (Trainer t : trainers) {
            if (t == null || t.getPokemon() == null) {
                continue;
            }
            if (upperTag(t).startsWith("KIMONO")) {
                kimonoCount++;
                kimonoTotal += t.getPokemon().size();
            }
        }
        if (kimonoCount >= 2 && kimonoTotal > KIMONO_WARN_THRESHOLD) {
            warnings.add("Gauntlet warning: the Kimono Girls chain (" + kimonoCount + " back-to-back battles) has "
                    + kimonoTotal + " Pokemon total. Consider enabling Gauntlet-safe extra Pokemon (cap or skip) "
                    + "to avoid an overly long no-heal marathon.");
        }
        return warnings;
    }

    private static String upperTag(Trainer trainer) {
        if (trainer == null || trainer.getTag() == null) {
            return "";
        }
        return trainer.getTag().strip().toUpperCase(Locale.ROOT);
    }

    private static int trailingNumber(String tag, String prefix) {
        String rest = tag.substring(prefix.length());
        int n = 0;
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c >= '0' && c <= '9') {
                n = n * 10 + (c - '0');
            } else {
                break;
            }
        }
        return n;
    }
}
