package com.uprfvx.random.yao;

/*----------------------------------------------------------------------------*/
/*--  MoveEditor.java - precise, single-move edits.                         --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.gamedata.CriticalChance;
import com.uprfvx.romio.gamedata.Move;
import com.uprfvx.romio.gamedata.MoveCategory;
import com.uprfvx.romio.gamedata.MoveEditCapabilities;
import com.uprfvx.romio.gamedata.StatChangeMoveType;
import com.uprfvx.romio.gamedata.StatChangeType;
import com.uprfvx.romio.gamedata.StatusMoveType;
import com.uprfvx.romio.gamedata.StatusType;
import com.uprfvx.romio.gamedata.Type;
import com.uprfvx.romio.romhandlers.RomHandler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The move modifier (v1.1.0, 15/10/2026, Phase 14): pick one move and change its power, accuracy, PP, type, category,
 * priority, secondary effect chances (burn, paralysis, freeze, poison, sleep, confusion, flinch), stat changes on the
 * user or the target (which stat, how many stages, with what chance), recoil, drain, critical hit rate and the number
 * of hits.
 *
 * <p>This class only changes the {@link Move} objects of the loaded game; how much of that a generation can really
 * store is decided by {@link RomHandler#getMoveEditCapabilities()} and the handler's {@code saveMoves}, which keeps the
 * original value and reports a warning when it cannot store something. Those warnings are added to the notes of the
 * run. Runs right after the whole-dex move randomization and the move updater, so a manual edit is the final word for
 * that move, and everything that chooses moves afterwards (movesets, trainers) already sees the new values.
 *
 * <p>Values are text: numbers, or a type, category, status, stat or critical name. Nothing here throws because of a
 * value: it is clamped to what makes sense or skipped, and the note says so.
 */
public final class MoveEditor {

    private MoveEditor() {
    }

    /** Every key an edit may carry. {@code statN} is a {@link StatChangeType} name, then stages and chance of slot N. */
    public static final List<String> FIELD_KEYS = List.of("power", "accuracy", "pp", "type", "category", "priority",
            "status", "statusChance", "flinchChance", "recoil", "absorb", "crit", "minHits", "maxHits",
            "stat1", "stat1Stages", "stat1Chance", "stat2", "stat2Stages", "stat2Chance",
            "stat3", "stat3Stages", "stat3Chance");

    /** The keys that describe an effect (not just a number the game shows itself): a text rewrite is needed for these. */
    public static boolean isEffectKey(String key) {
        return !(key.equals("power") || key.equals("accuracy") || key.equals("pp") || key.equals("type")
                || key.equals("category"));
    }

    /** What was applied for one move: the keys that really changed something. */
    public record Applied(int moveNumber, Set<String> keys) {
    }

    public static final int MAX_PP = 64;

    /**
     * Applies all move edits to the loaded game.
     *
     * @param applied filled with the moves that changed and which keys did, for the description writer
     * @return notes for the run log
     */
    public static List<String> apply(RomHandler rom, YaoSettings yao, List<Applied> applied) {
        List<String> notes = new ArrayList<>();
        if (yao.getMoveEdits().isEmpty()) {
            return notes;
        }
        List<Move> moves = rom.getMoves();
        MoveEditCapabilities caps = rom.getMoveEditCapabilities();
        List<Type> gameTypes = rom.getTypeTable().getTypes();
        for (YaoSettings.MoveEdit edit : yao.getMoveEdits()) {
            Move move = edit.moveNumber() > 0 && edit.moveNumber() < moves.size() ? moves.get(edit.moveNumber()) : null;
            if (move == null) {
                notes.add("Move edit: move #" + edit.moveNumber() + " does not exist in this game; skipped.");
                continue;
            }
            Set<String> done = new LinkedHashSet<>();
            Map<String, String> v = edit.values();
            try {
                applyOne(rom, caps, gameTypes, move, v, done, notes);
            } catch (RuntimeException e) {
                notes.add("Move edit: " + move.name + " could not be fully applied (" + e.getMessage() + ").");
            }
            if (!done.isEmpty()) {
                notes.add("Move edit: " + move.name + " changed (" + String.join(", ", done) + ").");
                if (applied != null) {
                    applied.add(new Applied(move.number, done));
                }
            }
        }
        try {
            notes.addAll(rom.checkMoveEdits());
        } catch (RuntimeException e) {
            notes.add("The move edits could not be checked against the game's data format (" + e.getMessage() + ").");
        }
        return notes;
    }

    private static void applyOne(RomHandler rom, MoveEditCapabilities caps, List<Type> gameTypes, Move move,
                                 Map<String, String> v, Set<String> done, List<String> notes) {
        String name = move.name;
        if (v.containsKey("power")) {
            Integer power = integer(v.get("power"));
            if (power != null && caps.power()) {
                int fixed = clamp(power, 0, 255);
                if (fixed != move.power) {
                    move.power = fixed;
                    done.add("power");
                }
                if (move.power > 0 && move.category == MoveCategory.STATUS && caps.category()) {
                    notes.add(name + ": it now has power but is still a status move; set its category too.");
                }
            }
        }
        if (v.containsKey("accuracy")) {
            String text = v.get("accuracy").strip().toLowerCase(Locale.ROOT);
            double wanted = text.equals("never") ? rom.getPerfectAccuracy() : integerOr(text, -1);
            if (wanted >= 0 && caps.accuracy()) {
                wanted = text.equals("never") ? wanted : clamp((int) wanted, 1, 100);
                if (wanted != move.hitratio) {
                    move.hitratio = wanted;
                    done.add("accuracy");
                }
            }
        }
        if (v.containsKey("pp")) {
            Integer pp = integer(v.get("pp"));
            if (pp != null && caps.pp()) {
                int fixed = clamp(pp, 1, MAX_PP);
                if (fixed != pp) {
                    notes.add(name + ": PP " + pp + " is out of range; using " + fixed + ".");
                }
                if (fixed != move.pp) {
                    move.pp = fixed;
                    done.add("pp");
                }
            }
        }
        if (v.containsKey("type") && caps.type()) {
            Type type = enumValue(Type.class, v.get("type"));
            if (type != null && gameTypes.contains(type)) {
                if (type != move.type) {
                    move.type = type;
                    done.add("type");
                }
            } else {
                notes.add(name + ": the type \"" + v.get("type") + "\" does not exist in this game; skipped.");
            }
        }
        if (v.containsKey("category")) {
            MoveCategory category = enumValue(MoveCategory.class, v.get("category"));
            if (category != null && caps.category()) {
                if (category != move.category) {
                    move.category = category;
                    done.add("category");
                }
            } else if (category != null) {
                notes.add(name + ": this game decides physical or special from the type; the category was not changed.");
            }
        }
        if (v.containsKey("priority") && caps.priority()) {
            Integer priority = integer(v.get("priority"));
            if (priority != null) {
                int fixed = clamp(priority, -7, 5);
                if (fixed != move.priority) {
                    move.priority = fixed;
                    done.add("priority");
                }
            }
        }

        boolean damaging = move.category != MoveCategory.STATUS;
        // ---- status
        boolean statusKey = v.containsKey("status");
        boolean chanceKey = v.containsKey("statusChance");
        if (statusKey || chanceKey) {
            StatusType status = statusKey ? enumValue(StatusType.class, v.get("status")) : move.statusType;
            Integer chance = chanceKey ? integer(v.get("statusChance")) : null;
            if (statusKey && status == null) {
                notes.add(name + ": the status \"" + v.get("status") + "\" is not known; skipped.");
            } else if (status != null) {
                if (status == StatusType.NONE) {
                    if (move.statusType != StatusType.NONE) {
                        move.statusType = StatusType.NONE;
                        move.statusPercentChance = 0;
                        move.statusMoveType = StatusMoveType.NONE_OR_UNKNOWN;
                        done.add("status");
                    }
                } else {
                    boolean had = move.statusType != StatusType.NONE;
                    move.statusType = status;
                    double newChance = chance != null ? caps.quantizeChance(clamp(chance, 0, 100))
                            : (had && move.statusPercentChance > 0 ? move.statusPercentChance
                            : (damaging ? caps.quantizeChance(10) : 100));
                    move.statusPercentChance = newChance;
                    move.statusMoveType = damaging ? StatusMoveType.DAMAGE : StatusMoveType.NO_DAMAGE;
                    done.add(statusKey ? "status" : "statusChance");
                    if (statusKey && chanceKey) {
                        done.add("statusChance");
                    }
                }
            }
        }
        if (v.containsKey("flinchChance")) {
            Integer chance = integer(v.get("flinchChance"));
            if (chance != null) {
                double fixed = caps.quantizeChance(clamp(chance, 0, 100));
                if (fixed != move.flinchPercentChance) {
                    move.flinchPercentChance = fixed;
                    done.add("flinchChance");
                }
            }
        }
        // ---- stat changes
        for (int slot = 1; slot <= 3; slot++) {
            String statKey = "stat" + slot, stagesKey = statKey + "Stages", chanceKeyN = statKey + "Chance";
            if (!v.containsKey(statKey) && !v.containsKey(stagesKey) && !v.containsKey(chanceKeyN)) {
                continue;
            }
            if (slot > Math.max(1, caps.statChangeSlots())) {
                notes.add(name + ": this game can store only " + caps.statChangeSlots() + " stat change(s) per move; slot "
                        + slot + " skipped.");
                continue;
            }
            Move.StatChange sc = move.statChanges[slot - 1];
            boolean wasUsed = sc.type != null && sc.type != StatChangeType.NONE && sc.stages != 0;
            if (v.containsKey(statKey)) {
                StatChangeType type = enumValue(StatChangeType.class, v.get(statKey));
                if (type == null) {
                    notes.add(name + ": the stat \"" + v.get(statKey) + "\" is not known; skipped.");
                } else if (type == StatChangeType.NONE) {
                    sc.type = StatChangeType.NONE;
                    sc.stages = 0;
                    sc.percentChance = 0;
                    done.add(statKey);
                } else {
                    sc.type = type;
                    done.add(statKey);
                }
            }
            if (sc.type != null && sc.type != StatChangeType.NONE) {
                Integer stages = v.containsKey(stagesKey) ? integer(v.get(stagesKey)) : null;
                if (stages != null) {
                    sc.stages = clamp(stages, -6, 6);
                    done.add(stagesKey);
                } else if (!wasUsed || sc.stages == 0) {
                    sc.stages = damaging ? -1 : 1;
                }
                Integer chance = v.containsKey(chanceKeyN) ? integer(v.get(chanceKeyN)) : null;
                if (chance != null) {
                    sc.percentChance = caps.quantizeChance(clamp(chance, 0, 100));
                    done.add(chanceKeyN);
                } else if (!wasUsed) {
                    sc.percentChance = damaging ? caps.quantizeChance(10) : 100;
                }
                if (move.statChangeMoveType == null || move.statChangeMoveType == StatChangeMoveType.NONE_OR_UNKNOWN) {
                    boolean user = damaging ? sc.stages > 0 : sc.stages > 0;
                    move.statChangeMoveType = damaging
                            ? (user ? StatChangeMoveType.DAMAGE_USER : StatChangeMoveType.DAMAGE_TARGET)
                            : (user ? StatChangeMoveType.NO_DAMAGE_USER : StatChangeMoveType.NO_DAMAGE_TARGET);
                }
            }
        }
        // ---- recoil, drain
        if (v.containsKey("recoil")) {
            Integer recoil = integer(v.get("recoil"));
            if (recoil != null) {
                int fixed = clamp(recoil, 0, 100);
                if (fixed != move.recoilPercent) {
                    move.recoilPercent = fixed;
                    if (fixed > 0) {
                        move.absorbPercent = 0;
                    }
                    done.add("recoil");
                }
            }
        }
        if (v.containsKey("absorb")) {
            Integer absorb = integer(v.get("absorb"));
            if (absorb != null) {
                int fixed = clamp(absorb, 0, 100);
                if (fixed != move.absorbPercent) {
                    move.absorbPercent = fixed;
                    if (fixed > 0) {
                        move.recoilPercent = 0;
                    }
                    done.add("absorb");
                }
            }
        }
        // ---- critical hit
        if (v.containsKey("crit")) {
            String text = v.get("crit").strip().toLowerCase(Locale.ROOT);
            Integer stage = switch (text) {
                case "normal", "0" -> 0;
                case "increased", "high", "1" -> 1;
                case "guaranteed", "always", "6" -> 6;
                default -> integer(text);
            };
            if (stage != null) {
                int fixed = clamp(stage, 0, 6);
                if (!caps.criticalStage() && fixed > 1 && fixed < 6) {
                    fixed = 1;
                }
                move.criticalStage = fixed;
                move.criticalChance = fixed >= 6 ? CriticalChance.GUARANTEED
                        : fixed >= 1 ? CriticalChance.INCREASED : CriticalChance.NORMAL;
                done.add("crit");
            }
        }
        // ---- hits
        if (v.containsKey("minHits") || v.containsKey("maxHits")) {
            if (!caps.hitCount()) {
                notes.add(name + ": this game cannot store the number of hits; skipped.");
            } else {
                Integer min = integer(v.getOrDefault("minHits", String.valueOf(Math.max(1, move.minHits))));
                Integer max = integer(v.getOrDefault("maxHits", String.valueOf(Math.max(1, move.maxHits))));
                if (min != null && max != null) {
                    min = clamp(min, 1, 15);
                    max = clamp(max, min, 15);
                    move.minHits = min;
                    move.maxHits = max;
                    move.hitCount = (min + max) / 2.0;
                    done.add("minHits");
                    done.add("maxHits");
                }
            }
        }
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }

    private static Integer integer(String text) {
        try {
            return (int) Math.round(Double.parseDouble(text.strip().replace(',', '.')));
        } catch (NumberFormatException | NullPointerException e) {
            return null;
        }
    }

    private static int integerOr(String text, int fallback) {
        Integer value = integer(text);
        return value == null ? fallback : value;
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, String text) {
        if (text == null) {
            return null;
        }
        String key = text.strip().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        if (type == StatusType.class) {
            key = switch (key) {
                case "PARALYSIS" -> "PARALYZE";
                case "BADLY_POISONED", "TOXIC" -> "TOXIC_POISON";
                case "SLEEPING" -> "SLEEP";
                case "FROZEN" -> "FREEZE";
                case "BURNED" -> "BURN";
                case "POISONED" -> "POISON";
                default -> key;
            };
        }
        try {
            return Enum.valueOf(type, key);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
