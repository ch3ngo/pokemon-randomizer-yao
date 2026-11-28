package com.uprfvx.random.yao;

/*----------------------------------------------------------------------------*/
/*--  MoveDescriptionText.java - in-game move text for edited moves.        --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.gamedata.CriticalChance;
import com.uprfvx.romio.gamedata.Move;
import com.uprfvx.romio.gamedata.StatChangeMoveType;
import com.uprfvx.romio.gamedata.StatChangeType;
import com.uprfvx.romio.gamedata.StatusType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Writes the description the game shows for a move the user edited (v1.1.0, 15/10/2026), in English and in Spanish,
 * from the move's FINAL data, so the text always agrees with what the move now does. The numbers the game itself
 * shows on the move screen (power, accuracy, PP) are repeated at the start of the text, because the user asked for the
 * description to reflect them too.
 *
 * <p>Only English ("en") and Spanish ("es") have templates; every other language returns null and the caller leaves
 * that language's original text alone (stale, but never in the wrong language).
 *
 * <p>The text is kept short on purpose: a move description box is two or three short lines. When the full text does not
 * fit, sentences that describe things the user did not edit are dropped first, then the oldest edited ones.
 */
public final class MoveDescriptionText {

    private MoveDescriptionText() {
    }

    /** A sentence and whether it describes something the user edited (so it is the last to be dropped). */
    private record Part(String text, boolean edited) {
    }

    public static boolean supports(String language) {
        return "en".equals(language) || "es".equals(language);
    }

    /**
     * @param language     "en" or "es"
     * @param move         the move with all edits applied
     * @param editedKeys   the {@link MoveEditor#FIELD_KEYS} the user changed that were really applied
     * @param originalText the move's original description (flat text), used when only numbers changed and it still fits
     * @param maxLength    how many characters the game's description box takes
     * @return the new text, or null if this language has no templates
     */
    public static String generate(String language, Move move, Set<String> editedKeys, String originalText,
                                  int maxLength, int perfectAccuracy, boolean percentOk) {
        String text = generate(language, move, editedKeys, originalText, maxLength, perfectAccuracy);
        if (text != null && !percentOk) {
            // the game's font may have no percent sign (the 3DS games): say it with words
            text = text.replaceAll("(\\d+)%", language.equals("es") ? "$1 por ciento" : "$1 percent");
        }
        return text;
    }

    private static String generate(String language, Move move, Set<String> editedKeys, String originalText,
                                   int maxLength, int perfectAccuracy) {
        if (!supports(language)) {
            return null;
        }
        boolean es = language.equals("es");
        List<Part> facts = new ArrayList<>();
        if (editedKeys.contains("power") && move.power > 0) {
            facts.add(new Part((es ? "Potencia " : "Power ") + move.power + ".", true));
        }
        if (editedKeys.contains("accuracy")) {
            if (move.hitratio >= perfectAccuracy && perfectAccuracy > 100 || move.hitratio == 0) {
                facts.add(new Part(es ? "Nunca falla." : "Never misses.", true));
            } else {
                facts.add(new Part((es ? "Precisión " : "Accuracy ") + Math.round(move.hitratio) + "%.", true));
            }
        }
        if (editedKeys.contains("pp")) {
            facts.add(new Part("PP " + move.pp + ".", true));
        }

        boolean effectEdited = false;
        for (String key : editedKeys) {
            if (!key.equals("power") && !key.equals("accuracy") && !key.equals("pp") && !key.equals("type")
                    && !key.equals("category")) {
                effectEdited = true;
            }
        }

        if (!effectEdited) {
            // only numbers (or type or category) changed: keep the original flavor when the numbers fit after it
            String numbers = join(facts);
            if (!numbers.isEmpty() && originalText != null && !originalText.isBlank()) {
                String combined = originalText.strip() + " " + numbers;
                if (combined.length() <= maxLength) {
                    return combined;
                }
            }
            if (numbers.isEmpty()) {
                return originalText;
            }
            return fit(facts, maxLength);
        }

        // the effect is what the player cannot see anywhere else, so when space is short the numbers (which the game
        // shows on its own move screen) are the first to go
        List<Part> parts = new ArrayList<>();
        for (Part fact : facts) {
            parts.add(new Part(fact.text(), false));
        }
        boolean statusEdited = editedKeys.contains("status") || editedKeys.contains("statusChance");
        boolean flinchEdited = editedKeys.contains("flinchChance");
        boolean recoilEdited = editedKeys.contains("recoil");
        boolean absorbEdited = editedKeys.contains("absorb");
        boolean critEdited = editedKeys.contains("crit");
        boolean priorityEdited = editedKeys.contains("priority");

        String status = statusSentence(es, move);
        if (status != null) {
            parts.add(new Part(status, statusEdited));
        }
        if (move.flinchPercentChance > 0) {
            int chance = (int) Math.round(move.flinchPercentChance);
            parts.add(new Part(chance >= 100 ? (es ? "Amedrenta al objetivo." : "Makes the target flinch.")
                    : (es ? chance + "% de probabilidad de amedrentar al objetivo."
                    : chance + "% chance to make the target flinch."), flinchEdited));
        }
        boolean statEdited = false;
        for (String key : editedKeys) {
            if (key.startsWith("stat")) {
                statEdited = true;
            }
        }
        parts.addAll(statSentences(es, move, statEdited));
        if (move.recoilPercent > 0) {
            parts.add(new Part(es ? "El usuario sufre un " + move.recoilPercent + "% del daño causado como retroceso."
                    : "The user takes " + move.recoilPercent + "% of the damage dealt as recoil.", recoilEdited));
        }
        if (move.absorbPercent > 0) {
            parts.add(new Part(es ? "El usuario recupera un " + move.absorbPercent + "% del daño causado."
                    : "The user recovers " + move.absorbPercent + "% of the damage dealt.", absorbEdited));
        }
        if (move.criticalChance == CriticalChance.INCREASED) {
            parts.add(new Part(es ? "Alta probabilidad de golpe crítico." : "High critical-hit ratio.", critEdited));
        } else if (move.criticalChance == CriticalChance.GUARANTEED) {
            parts.add(new Part(es ? "Siempre asesta un golpe crítico." : "Always lands a critical hit.", critEdited));
        }
        if (move.priority != 0) {
            parts.add(new Part((es ? "Prioridad " : "Priority ") + (move.priority > 0 ? "+" : "") + move.priority + ".",
                    priorityEdited));
        }
        if (parts.isEmpty()) {
            return originalText;
        }
        return fit(parts, maxLength);
    }

    private static String statusSentence(boolean es, Move move) {
        StatusType type = move.statusType;
        if (type == null || type == StatusType.NONE) {
            return null;
        }
        int chance = (int) Math.round(move.statusPercentChance);
        if (chance <= 0) {
            return null;
        }
        if (chance >= 100) {
            return switch (type) {
                case PARALYZE -> es ? "Paraliza al objetivo." : "Paralyzes the target.";
                case SLEEP -> es ? "Duerme al objetivo." : "Puts the target to sleep.";
                case FREEZE -> es ? "Congela al objetivo." : "Freezes the target.";
                case BURN -> es ? "Quema al objetivo." : "Burns the target.";
                case POISON -> es ? "Envenena al objetivo." : "Poisons the target.";
                case TOXIC_POISON -> es ? "Envenena gravemente al objetivo." : "Badly poisons the target.";
                case CONFUSION -> es ? "Confunde al objetivo." : "Confuses the target.";
                default -> null;
            };
        }
        String verb = switch (type) {
            case PARALYZE -> es ? "paralizar" : "paralyze";
            case SLEEP -> es ? "dormir" : "put to sleep";
            case FREEZE -> es ? "congelar" : "freeze";
            case BURN -> es ? "quemar" : "burn";
            case POISON -> es ? "envenenar" : "poison";
            case TOXIC_POISON -> es ? "envenenar gravemente" : "badly poison";
            case CONFUSION -> es ? "confundir" : "confuse";
            default -> null;
        };
        if (verb == null) {
            return null;
        }
        return es ? chance + "% de probabilidad de " + verb + " al objetivo."
                : chance + "% chance to " + verb + " the target.";
    }

    private static List<Part> statSentences(boolean es, Move move, boolean edited) {
        List<Part> out = new ArrayList<>();
        StatChangeMoveType kind = move.statChangeMoveType;
        boolean onUser = kind == StatChangeMoveType.DAMAGE_USER || kind == StatChangeMoveType.NO_DAMAGE_USER;
        boolean onAlly = kind == StatChangeMoveType.NO_DAMAGE_ALLY;
        boolean onAll = kind == StatChangeMoveType.NO_DAMAGE_ALL;
        // group slots that raise or lower by the same amount with the same chance: "Attack and Defense by 1 stage"
        List<Move.StatChange> used = new ArrayList<>();
        for (Move.StatChange sc : move.statChanges) {
            if (sc != null && sc.type != null && sc.type != StatChangeType.NONE && sc.stages != 0) {
                used.add(sc);
            }
        }
        boolean[] done = new boolean[used.size()];
        for (int i = 0; i < used.size(); i++) {
            if (done[i]) {
                continue;
            }
            Move.StatChange a = used.get(i);
            List<String> names = new ArrayList<>();
            names.add(statName(es, a.type));
            for (int j = i + 1; j < used.size(); j++) {
                Move.StatChange b = used.get(j);
                if (!done[j] && b.stages == a.stages && Math.round(b.percentChance) == Math.round(a.percentChance)) {
                    names.add(statName(es, b.type));
                    done[j] = true;
                }
            }
            int chance = (int) Math.round(a.percentChance);
            if (chance <= 0) {
                chance = 100; // a stat change with no chance stored is a guaranteed one
            }
            int stages = Math.abs(a.stages);
            boolean up = a.stages > 0;
            out.add(new Part(es ? statSpanish(names, up, stages, chance, onUser, onAlly, onAll)
                    : statEnglish(names, up, stages, chance, onUser, onAlly, onAll), edited));
        }
        return out;
    }

    private static String statEnglish(List<String> names, boolean up, int stages, int chance, boolean onUser,
                                      boolean onAlly, boolean onAll) {
        String who = onUser ? "the user's" : onAlly ? "an ally's" : onAll ? "every Pokemon's" : "the target's";
        String what = String.join(" and ", names);
        String amount = " by " + stages + " stage" + (stages == 1 ? "" : "s");
        if (chance >= 100) {
            return (up ? "Raises " : "Lowers ") + who + " " + what + amount + ".";
        }
        return chance + "% chance to " + (up ? "raise " : "lower ") + who + " " + what + amount + ".";
    }

    private static String statSpanish(List<String> names, boolean up, int stages, int chance, boolean onUser,
                                      boolean onAlly, boolean onAll) {
        String who = onUser ? "del usuario" : onAlly ? "del aliado" : onAll ? "de todos" : "del objetivo";
        String what;
        if (names.size() == 1) {
            what = names.get(0);
        } else {
            what = String.join(", ", names.subList(0, names.size() - 1)) + " y " + names.get(names.size() - 1);
        }
        String amount = " en " + stages + (stages == 1 ? " nivel" : " niveles");
        // "el Ataque", "la Defensa": the article comes with the stat name, see statName()
        if (chance >= 100) {
            return (up ? "Sube " : "Baja ") + what + " " + who + amount + ".";
        }
        return chance + "% de probabilidad de " + (up ? "subir " : "bajar ") + what + " " + who + amount + ".";
    }

    private static String statName(boolean es, StatChangeType type) {
        return switch (type) {
            case ATTACK -> es ? "el Ataque" : "Attack";
            case DEFENSE -> es ? "la Defensa" : "Defense";
            case SPECIAL_ATTACK -> es ? "el At. Esp." : "Sp. Atk";
            case SPECIAL_DEFENSE -> es ? "la Def. Esp." : "Sp. Def";
            case SPEED -> es ? "la Velocidad" : "Speed";
            case ACCURACY -> es ? "la Precisión" : "Accuracy";
            case EVASION -> es ? "la Evasión" : "Evasion";
            case ALL -> es ? "todas las características" : "all stats";
            case SPECIAL -> es ? "el Especial" : "Special";
            default -> "";
        };
    }

    private static String join(List<Part> parts) {
        StringBuilder sb = new StringBuilder();
        for (Part p : parts) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(p.text());
        }
        return sb.toString();
    }

    /** Drops sentences until the text fits: the ones about things the user did not edit first, from the end. */
    private static String fit(List<Part> parts, int maxLength) {
        List<Part> work = new ArrayList<>(parts);
        while (join(work).length() > maxLength && work.size() > 1) {
            int drop = -1;
            for (int i = work.size() - 1; i >= 0; i--) {
                if (!work.get(i).edited()) {
                    drop = i;
                    break;
                }
            }
            if (drop < 0) {
                drop = work.size() - 1; // everything left was edited: drop from the end
            }
            work.remove(drop);
        }
        String text = join(work);
        if (text.length() > maxLength) {
            text = text.substring(0, Math.max(0, maxLength));
            int space = text.lastIndexOf(' ');
            if (space > maxLength / 2) {
                text = text.substring(0, space);
            }
        }
        return text;
    }
}
