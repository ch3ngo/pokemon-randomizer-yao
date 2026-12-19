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
        return tag.startsWith("KIMONO") || tag.startsWith("ELITE") || tag.startsWith("CHAMPION")
                || tag.contains("GAUNTLET") || tag.startsWith("THEMED:SHADOW");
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
        if (tag.startsWith("CHAMPION") || tag.endsWith("-FINAL") || tag.equals("THEMED:SHADOW3")) {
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

    /** One base-level progression threshold: trainers up to {@code maxBaseLevel} cap at {@code maxPokemon}. */
    public record ProgressionStep(int maxBaseLevel, int maxPokemon) { }

    /**
     * Added (16/12/2026): Game-specific early-game catchable progression curves (Gen 1 to 7 + expanded hacks).
     * Counts distinct catchable locations available before each battle (starter + routes/caves/cities + fishing
     * only after receiving a Rod), indexed by the game's vanilla (pre-modifier) trainer level.
     * Rival 1 / Friend 1 (before Poke Balls) is always handled separately by {@link Trainer#shouldNotGetBuffs()}.
     */
    public static List<ProgressionStep> earlyGameCurveFor(String romName) {
        String key = detectGameFamily(romName);
        return switch (key) {
            case "rb", "frlg" -> List.of(
                    new ProgressionStep(7, 2),   // Starter + R1 + R22 (3 - 1)
                    new ProgressionStep(9, 3),   // + R2 (4 - 1)
                    new ProgressionStep(14, 4)   // + Viridian Forest through Brock (5 - 1); R3/Mt. Moon Lv 15+ = 6
            );
            case "yellow" -> List.of(
                    new ProgressionStep(7, 2),
                    new ProgressionStep(9, 3),
                    new ProgressionStep(12, 4)
            );
            case "gs", "crystal" -> List.of(
                    new ProgressionStep(6, 3),
                    new ProgressionStep(8, 4)
            );
            case "hgss" -> List.of(
                    new ProgressionStep(6, 3),
                    new ProgressionStep(10, 4)
            );
            case "rs", "emerald", "oras" -> List.of(
                    new ProgressionStep(6, 3),
                    new ProgressionStep(9, 4)
            );
            case "dp", "platinum" -> List.of(
                    new ProgressionStep(6, 3),
                    new ProgressionStep(9, 4)
            );
            case "bw" -> List.of(
                    new ProgressionStep(7, 1),   // Accumula N: Starter + R1 (2 - 1)
                    new ProgressionStep(8, 2),   // R2: 3 - 1
                    new ProgressionStep(14, 3)   // Striaton Gym: 4 - 1; R3/Wellspring Lv 15+ = 6
            );
            case "bw2" -> List.of(
                    new ProgressionStep(6, 2),   // R20: Starter + R19 + R20 (3 - 1)
                    new ProgressionStep(13, 3),  // Floccesy Ranch through Cheren (4 - 1)
                    new ProgressionStep(18, 4)   // Virbank Complex through Roxie Lv 18 (5 - 1); Castelia Sewers Lv 19+ = 6
            );
            case "boundless_bw2" -> List.of(
                    new ProgressionStep(6, 2),   // R20: Starter + R19 + R20 (3 - 1)
                    new ProgressionStep(14, 3),  // Floccesy Ranch, Kalos door fight, Cheren Lv 14 (4 - 1)
                    new ProgressionStep(20, 4)   // Virbank Complex through Lt. Surge Lv 18 & Roxie Lv 20 (5 - 1); Castelia Lv 21+ = 6
            );
            case "xy" -> List.of(
                    new ProgressionStep(6, 2),
                    new ProgressionStep(12, 4)
            );
            case "sm", "usum" -> List.of(
                    new ProgressionStep(7, 2),
                    new ProgressionStep(10, 4)
            );
            default -> List.of(
                    new ProgressionStep(9, 2),
                    new ProgressionStep(14, 3),
                    new ProgressionStep(19, 4)
            );
        };
    }

    public static String earlyGameCurveSummary(String romName) {
        String key = detectGameFamily(romName);
        List<ProgressionStep> steps = earlyGameCurveFor(romName);
        StringBuilder sb = new StringBuilder();
        sb.append(key).append(" [Rival 1: 1");
        for (ProgressionStep s : steps) {
            sb.append(", base Lv<=").append(s.maxBaseLevel()).append(": ").append(s.maxPokemon());
        }
        int last = steps.isEmpty() ? 1 : steps.get(steps.size() - 1).maxBaseLevel() + 1;
        sb.append(", Lv>=").append(last).append(": 6]");
        return sb.toString();
    }

    private static String detectGameFamily(String romName) {
        if (romName == null || romName.isBlank()) return "generic";
        String n = romName.toLowerCase(Locale.ROOT).replaceAll("^pok[eé]mon\\s+", "").strip();
        if (n.contains("boundless")) return "boundless_bw2";
        if (n.startsWith("black 2") || n.startsWith("white 2") || n.startsWith("negro 2") || n.startsWith("blanco 2")) return "bw2";
        if (n.startsWith("black") || n.startsWith("white") || n.startsWith("negro") || n.startsWith("blanco")) return "bw";
        if (n.startsWith("heartgold") || n.startsWith("soulsilver") || n.startsWith("oro heartgold") || n.startsWith("plata soulsilver")) return "hgss";
        if (n.startsWith("platinum") || n.startsWith("platino")) return "platinum";
        if (n.startsWith("diamond") || n.startsWith("pearl") || n.startsWith("diamante") || n.startsWith("perla")) return "dp";
        if (n.startsWith("omega ruby") || n.startsWith("alpha sapphire") || n.startsWith("rubi omega") || n.startsWith("zafiro alfa")) return "oras";
        if (n.startsWith("ultra sun") || n.startsWith("ultra moon") || n.contains("ultrasol") || n.contains("ultraluna") || n.contains("nexus")) return "usum";
        if (n.startsWith("sun") || n.startsWith("moon") || n.startsWith("sol") || n.startsWith("luna")) return "sm";
        if (n.equals("x") || n.startsWith("x ") || n.startsWith("x(") || n.equals("y") || n.startsWith("y ") || n.startsWith("y(")) return "xy";
        if (n.startsWith("fire red") || n.startsWith("firered") || n.startsWith("leaf green") || n.startsWith("leafgreen")
                || n.startsWith("rojo fuego") || n.startsWith("verde hoja")) return "frlg";
        if (n.startsWith("emerald") || n.startsWith("esmeralda")) return "emerald";
        if (n.startsWith("ruby") || n.startsWith("sapphire") || n.startsWith("rubi") || n.startsWith("zafiro")) return "rs";
        if (n.startsWith("crystal") || n.startsWith("cristal")) return "crystal";
        if (n.startsWith("gold") || n.startsWith("silver") || n.startsWith("oro") || n.startsWith("plata")) return "gs";
        if (n.startsWith("yellow") || n.startsWith("amarillo")) return "yellow";
        if (n.startsWith("red") || n.startsWith("blue") || n.startsWith("green") || n.startsWith("rojo") || n.startsWith("azul")) return "rb";
        return "generic";
    }

    /** Backwards-compatible overload using generic fallback curve. */
    public static int earlyGameMaxPokemon(Trainer trainer, int originalSize, int unscaledHighestLevel,
                                          int baseMaxPokemon, boolean earlyGameCapEnabled) {
        return earlyGameMaxPokemon(trainer, originalSize, unscaledHighestLevel, baseMaxPokemon, earlyGameCapEnabled, null);
    }

    public static int earlyGameMaxPokemon(Trainer trainer, int originalSize, int unscaledHighestLevel,
                                          int baseMaxPokemon, YaoSettings yao, String romName) {
        if (originalSize <= 0) {
            return 0;
        }
        YaoSettings.EarlyGameTeamCapMode mode = yao == null
                ? YaoSettings.EarlyGameTeamCapMode.SAFE
                : yao.getEarlyGameTeamCapMode();
        if (mode == YaoSettings.EarlyGameTeamCapMode.YOLO) {
            return baseMaxPokemon;
        }
        boolean protectRival1 = mode == YaoSettings.EarlyGameTeamCapMode.SAFE || yao.isEarlyGameProtectRival1();
        if (protectRival1 && trainer != null && trainer.shouldNotGetBuffs()) {
            return originalSize;
        }
        List<ProgressionStep> steps = (mode == YaoSettings.EarlyGameTeamCapMode.CUSTOM
                && !yao.getEarlyGameCustomSteps().isEmpty())
                ? yao.getEarlyGameCustomSteps()
                : earlyGameCurveFor(romName);
        int cap = 6;
        for (ProgressionStep step : steps) {
            if (unscaledHighestLevel <= step.maxBaseLevel()) {
                cap = step.maxPokemon();
                break;
            }
        }
        return Math.min(baseMaxPokemon, Math.max(originalSize, cap));
    }

    /**
     * Added (19/12/2026): Hard maximum team size for ALL early-game trainers (regular, important, rivals, bosses).
     * Unlike {@link #earlyGameMaxPokemon}, this enforces the cap even if the ROM's base team already exceeded it
     * (trimming down to cap while keeping the ace), and never adds Pokemon.
     */
    public static int earlyGameHardCap(Trainer t, int unscaledHighestLevel, int baseMaxPokemon,
                                       YaoSettings yao, String romName) {
        if (yao == null) return baseMaxPokemon;
        YaoSettings.EarlyGameTeamCapMode mode = yao.getEarlyGameTeamCapMode();
        if (mode == YaoSettings.EarlyGameTeamCapMode.YOLO) {
            return baseMaxPokemon;
        }
        if (t != null && t.shouldNotGetBuffs()) {
            boolean protectRival1 = mode == YaoSettings.EarlyGameTeamCapMode.SAFE || yao.isEarlyGameProtectRival1();
            if (protectRival1) return 1;
        }
        List<ProgressionStep> steps = (mode == YaoSettings.EarlyGameTeamCapMode.CUSTOM
                && !yao.getEarlyGameCustomSteps().isEmpty())
                ? yao.getEarlyGameCustomSteps()
                : earlyGameCurveFor(romName);
        int cap = 6;
        for (ProgressionStep step : steps) {
            if (unscaledHighestLevel <= step.maxBaseLevel()) {
                cap = step.maxPokemon();
                break;
            }
        }
        return Math.max(1, Math.min(baseMaxPokemon, cap));
    }

    /**
     * Added (16/12/2026): Caps added trainer Pokemon during the early game using the specific game's real
     * catchable route progression (evaluated on pre-modifier base levels, so level modifiers automatically
     * scale every cutoff). Always protects Rival 1 / Friend 1 and never shrinks a trainer's vanilla team.
     */
    public static int earlyGameMaxPokemon(Trainer trainer, int originalSize, int unscaledHighestLevel,
                                          int baseMaxPokemon, boolean earlyGameCapEnabled, String romName) {
        if (originalSize <= 0) {
            return 0;
        }
        if (!earlyGameCapEnabled) {
            // YOLO mode: ignore all early-game route limits (including Rival 1).
            return baseMaxPokemon;
        }
        if (trainer != null && trainer.shouldNotGetBuffs()) {
            return originalSize;
        }
        int cap = 6;
        for (ProgressionStep step : earlyGameCurveFor(romName)) {
            if (unscaledHighestLevel <= step.maxBaseLevel()) {
                cap = step.maxPokemon();
                break;
            }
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
