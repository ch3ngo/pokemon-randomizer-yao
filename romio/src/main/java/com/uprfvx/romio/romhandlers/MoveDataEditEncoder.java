package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  MoveDataEditEncoder.java - writes edited Move fields back to the move --*/
/*--                             data of each generation.                   --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX".                                   --*/
/*--  Pokemon and any associated names and the like are                     --*/
/*--  trademark and (C) Nintendo 1996-2020.                                 --*/
/*--                                                                        --*/
/*--  The custom code written here is licensed under the terms of the GPL:  --*/
/*--                                                                        --*/
/*--  This program is free software: you can redistribute it and/or modify  --*/
/*--  it under the terms of the GNU General Public License as published by  --*/
/*--  the Free Software Foundation, either version 3 of the License, or     --*/
/*--  (at your option) any later version.                                   --*/
/*--                                                                        --*/
/*--  This program is distributed in the hope that it will be useful,       --*/
/*--  but WITHOUT ANY WARRANTY; without even the implied warranty of        --*/
/*--  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the          --*/
/*--  GNU General Public License for more details.                          --*/
/*--                                                                        --*/
/*--  You should have received a copy of the GNU General Public License     --*/
/*--  along with this program. If not, see <http://www.gnu.org/licenses/>.  --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.gamedata.*;

import java.util.*;

/**
 * Added 15/10/2026 for the YAO move modifier (Phase 14).
 * <br><br>
 * Every write here is conservative: a field is only written when the {@link Move} differs from the
 * snapshot taken when the moves were loaded, so a run without move edits leaves the move data
 * byte-identical. Bad values are clamped and reported as warnings, never thrown.
 * <br><br>
 * Two encoders live here:
 * <ul>
 * <li>{@link #encodeGen5Plus}: Gen 5 to 7 store every field explicitly in a 34/36 byte record.</li>
 * <li>{@link #encodeEffect}: Gen 1 to 4 describe status, flinch, stat changes, recoil, absorb and
 * critical rate through one effect index (plus one shared chance byte in Gen 2 to 4). An edit of
 * those fields is stored by switching to another effect index that some vanilla move of the same
 * game already uses and that, read back through the generation's own loader, gives exactly the
 * requested combination. When no such effect exists the original effect is kept and a warning
 * says so.</li>
 * </ul>
 */
final class MoveDataEditEncoder {

    private MoveDataEditEncoder() {
    }

    // ------------------------------------------------------------------
    // Common helpers
    // ------------------------------------------------------------------

    static String label(Move m) {
        return "Move " + m.name + " (#" + m.number + ")";
    }

    static int clamp(int value, int min, int max, String what, Move m, List<String> warnings) {
        if (value < min || value > max) {
            int fixed = Math.max(min, Math.min(max, value));
            warnings.add(label(m) + ": " + what + " " + value + " is out of range " + min + ".." + max
                    + ", stored as " + fixed + ".");
            return fixed;
        }
        return value;
    }

    static int clampPercent(double value, String what, Move m, List<String> warnings) {
        if (Double.isNaN(value)) {
            warnings.add(label(m) + ": " + what + " is not a number, stored as 0.");
            return 0;
        }
        return clamp((int) Math.round(value), 0, 100, what, m, warnings);
    }

    static boolean differs(double a, double b) {
        return Math.abs(a - b) > 1e-9;
    }

    static boolean statChangesDiffer(Move a, Move b) {
        int n = Math.max(a.statChanges.length, b.statChanges.length);
        for (int i = 0; i < n; i++) {
            Move.StatChange x = i < a.statChanges.length ? a.statChanges[i] : null;
            Move.StatChange y = i < b.statChanges.length ? b.statChanges[i] : null;
            if (!Objects.equals(normalize(x), normalize(y))) {
                return true;
            }
        }
        return false;
    }

    private static Move.StatChange normalize(Move.StatChange sc) {
        if (sc == null || sc.type == null || sc.type == StatChangeType.NONE) {
            Move.StatChange none = new Move.StatChange();
            none.type = StatChangeType.NONE;
            return none;
        }
        return sc;
    }

    /** Power as a byte: clamped to 0..255, with a warning only when the value was edited. */
    static int powerByte(Move cur, Move orig, List<String> warnings) {
        if (orig != null && cur.power == orig.power) {
            return cur.power & 0xFF;
        }
        return clamp(cur.power, 0, 255, "power", cur, warnings);
    }

    /** Base PP as a byte: clamped to 1..255 when edited, untouched otherwise. */
    static int ppByte(Move cur, Move orig, List<String> warnings) {
        if (orig != null && cur.pp == orig.pp) {
            return cur.pp & 0xFF;
        }
        return clamp(cur.pp, 1, 255, "PP", cur, warnings);
    }

    /**
     * Warnings for edits of fields this generation cannot store at all (category in Gen 1 to 3,
     * priority in Gen 1, hit counts and a free critical stage in Gen 1 to 4).
     */
    static void checkUnsupportedBasics(Move cur, Move orig, MoveEditCapabilities caps, List<String> warnings) {
        if (orig == null) {
            return;
        }
        if (!caps.category() && cur.category != orig.category) {
            warnings.add(label(cur) + ": the category cannot be stored in Gen " + caps.generation()
                    + ", it follows the move type (and power 0 means status).");
        }
        if (!caps.priority() && cur.priority != orig.priority) {
            warnings.add(label(cur) + ": priority cannot be stored in Gen " + caps.generation() + ".");
        }
        if (!caps.hitCount() && (cur.minHits != orig.minHits || cur.maxHits != orig.maxHits)) {
            warnings.add(label(cur) + ": the number of hits belongs to the effect in Gen " + caps.generation()
                    + " and cannot be edited.");
        }
        if (!caps.criticalStage() && cur.criticalStage != orig.criticalStage && cur.criticalStage > 1) {
            warnings.add(label(cur) + ": Gen " + caps.generation() + " only knows normal or increased critical "
                    + "rate, stage " + cur.criticalStage + " is stored as increased if an effect allows it.");
        }
    }

    /** Capabilities of the Gen 5 to 7 move record. */
    static MoveEditCapabilities gen5PlusCapabilities(int generation) {
        return new MoveEditCapabilities(generation,
                true, true, true, true, true, true,
                false, true, true, true, true, true, true, 3,
                true, true, true, true, true, false, 1.0,
                "Every field is an explicit byte. Badly poisoned cannot be set or removed (it belongs to the "
                        + "effect sequence of Toxic and Poison Fang), TOXIC_POISON is stored as regular poison. Adding or removing a status, stat change or drain also "
                        + "updates the move's effect class (quality); a damaging move cannot both inflict a "
                        + "status and change stats, and moves with a special effect class (OHKO, field, "
                        + "switch, unique) may ignore the new fields. Priority -7..5, stages -6..6, chances "
                        + "0..100, critical stage 0..6 (6 = always), hits 0..15.");
    }

    /** Runs {@link #encodeGen5Plus} on a copy and only commits it when nothing threw. */
    static void safeEncodeGen5Plus(Move cur, Move orig, byte[] d, int toxicInflictCount, int poisonInflictCount,
                                   List<String> warnings) {
        safeEncodeGen5Plus(cur, orig, d, toxicInflictCount, poisonInflictCount, warnings, false);
    }

    /**
     * Added for YAO (24/11/2026): {@code safeFieldsOnly} restricts the write to the fields that never depend on the
     * move's effect (priority; power, accuracy, PP, type and category are written by the handler's own code). Used
     * on a ROM whose move carries an effect id the retail model does not describe, where rewriting the status,
     * stat, hit, critical or drain bytes would change behaviour the ROM's own effect sequence owns.
     */
    static void safeEncodeGen5Plus(Move cur, Move orig, byte[] d, int toxicInflictCount, int poisonInflictCount,
                                   List<String> warnings, boolean safeFieldsOnly) {
        if (cur == null || d == null) {
            return;
        }
        byte[] tmp = d.clone();
        try {
            encodeGen5Plus(cur, orig, tmp, toxicInflictCount, poisonInflictCount, warnings, safeFieldsOnly);
            System.arraycopy(tmp, 0, d, 0, d.length);
        } catch (RuntimeException e) {
            warnings.add(label(cur) + ": move edit skipped, the move data is left as it was (" + e + ").");
        }
    }

    static void printWarnings(List<String> warnings) {
        for (String w : warnings) {
            System.err.println("Move data: " + w);
        }
    }

    // ------------------------------------------------------------------
    // Gen 5 to 7: explicit fields
    // ------------------------------------------------------------------

    // Move qualities (byte 1), same values in Gen 5, 6 and 7, see Gen5Constants.
    static final int Q_DAMAGE = 0, Q_NO_DAMAGE_STATUS = 1, Q_NO_DAMAGE_STAT = 2, Q_DAMAGE_STATUS = 4,
            Q_NO_DAMAGE_STATUS_AND_STAT = 5, Q_DAMAGE_TARGET_STAT = 6, Q_DAMAGE_USER_STAT = 7, Q_DAMAGE_ABSORB = 8;
    private static final Set<Integer> GENERIC_QUALITIES = Set.of(Q_DAMAGE, Q_NO_DAMAGE_STATUS, Q_NO_DAMAGE_STAT,
            Q_DAMAGE_STATUS, Q_NO_DAMAGE_STATUS_AND_STAT, Q_DAMAGE_TARGET_STAT, Q_DAMAGE_USER_STAT, Q_DAMAGE_ABSORB);

    /** Inflict ids of the Gen 5 to 7 move data (bytes 8 and 9). */
    static int inflictIdOf(StatusType st) {
        if (st == null) {
            return 0;
        }
        return switch (st) {
            case NONE -> 0;
            case PARALYZE -> 1;
            case SLEEP -> 2;
            case FREEZE -> 3;
            case BURN -> 4;
            case POISON, TOXIC_POISON -> 5;
            case CONFUSION -> 6;
        };
    }

    static int critStageOf(CriticalChance cc) {
        if (cc == null) {
            return 0;
        }
        return switch (cc) {
            case NONE, NORMAL -> 0;
            case INCREASED -> 1;
            case GUARANTEED -> 6;
        };
    }

    /**
     * Writes the changed fields of a Gen 5 to 7 move record (layout shared by the three generations,
     * see pkNX Move6/Move7): 1 quality, 6 priority, 7 hits (max high nibble, min low nibble),
     * 8-9 inflict, 10 inflict chance, 11 inflict count, 14 crit stage, 15 flinch, 18 recoil (negative)
     * or drain (positive), 21-23 stat ids, 24-26 stages, 27-29 stat chances.
     * Type, category, power, accuracy and PP stay with the handler's own (unconditional) code.
     *
     * @param toxicInflictCount  byte 11 of vanilla Toxic (kept for diagnostics, -1 if unknown)
     * @param poisonInflictCount byte 11 of vanilla Poison Sting (kept for diagnostics, -1 if unknown)
     */
    static void encodeGen5Plus(Move cur, Move orig, byte[] d, int toxicInflictCount, int poisonInflictCount,
                               List<String> warnings) {
        encodeGen5Plus(cur, orig, d, toxicInflictCount, poisonInflictCount, warnings, false);
    }

    /**
     * @param safeFieldsOnly when true, only priority is written here; every effect-dependent byte (hits, status,
     *                       status chance, critical stage, flinch, drain, stat changes, quality) is left as the
     *                       ROM stores it, with one warning when an edit asked for one of them.
     */
    static void encodeGen5Plus(Move cur, Move orig, byte[] d, int toxicInflictCount, int poisonInflictCount,
                               List<String> warnings, boolean safeFieldsOnly) {
        if (orig == null || d == null || d.length < 30) {
            return;
        }

        if (cur.priority != orig.priority) {
            d[6] = (byte) clamp(cur.priority, -7, 5, "priority", cur, warnings);
        }

        if (safeFieldsOnly) {
            warnAboutSkippedEffectEdits(cur, orig, d, warnings);
            return;
        }

        if (cur.minHits != orig.minHits || cur.maxHits != orig.maxHits) {
            int min = clamp(cur.minHits, 0, 15, "minimum hits", cur, warnings);
            int max = clamp(cur.maxHits, 0, 15, "maximum hits", cur, warnings);
            if (max < min) {
                warnings.add(label(cur) + ": maximum hits " + max + " is below minimum hits " + min
                        + ", stored as " + min + ".");
                max = min;
            }
            d[7] = (byte) ((max << 4) | min);
        }

        if (cur.criticalStage != orig.criticalStage || cur.criticalChance != orig.criticalChance) {
            int stage = cur.criticalStage != orig.criticalStage ? cur.criticalStage : critStageOf(cur.criticalChance);
            d[14] = (byte) clamp(stage, 0, 6, "critical stage", cur, warnings);
        }

        if (differs(cur.flinchPercentChance, orig.flinchPercentChance)) {
            d[15] = (byte) clampPercent(cur.flinchPercentChance, "flinch chance", cur, warnings);
        }

        if (cur.statusType != orig.statusType) {
            int oldInflict = (d[8] & 0xFF) | ((d[9] & 0xFF) << 8);
            if (oldInflict >= 7 && cur.statusType != StatusType.NONE) {
                warnings.add(label(cur) + ": its special inflicted condition (id " + oldInflict
                        + ", for example binding or infatuation) is replaced by " + cur.statusType + ".");
            }
            int inflict = inflictIdOf(cur.statusType);
            d[8] = (byte) inflict;
            d[9] = 0;
            // Read back on all Gen 5 to 7 ROMs (15/10/2026): Toxic and Poison Sting have identical bytes 8 to 11
            // (inflict 5, count 1), so "badly" poisoned lives in the effect sequence, not in these fields.
            if (cur.statusType == StatusType.TOXIC_POISON) {
                warnings.add(label(cur) + ": badly poisoned is decided by the effect sequence of Toxic and Poison "
                        + "Fang in Gen 5 to 7 and cannot be stored, stored as regular poison.");
            } else if (orig.statusType == StatusType.TOXIC_POISON && cur.statusType == StatusType.POISON) {
                warnings.add(label(cur) + ": badly poisoned is decided by the effect sequence in Gen 5 to 7, it "
                        + "cannot be turned into regular poison.");
            }
        }

        if (differs(cur.statusPercentChance, orig.statusPercentChance)) {
            d[10] = (byte) clampPercent(cur.statusPercentChance, "status chance", cur, warnings);
        }

        boolean statsChanged = statChangesDiffer(cur, orig);
        if (statsChanged) {
            for (int k = 0; k < 3 && k < cur.statChanges.length; k++) {
                Move.StatChange sc = normalize(cur.statChanges[k]);
                Move.StatChange os = k < orig.statChanges.length ? normalize(orig.statChanges[k]) : normalize(null);
                if (Objects.equals(sc, os)) {
                    continue;
                }
                if (sc.type == StatChangeType.NONE) {
                    d[21 + k] = 0;
                    d[24 + k] = 0;
                    d[27 + k] = 0;
                    continue;
                }
                if (sc.type == StatChangeType.SPECIAL) {
                    warnings.add(label(cur) + ": stat SPECIAL does not exist after Gen 1, stat change slot "
                            + (k + 1) + " left unchanged.");
                    continue;
                }
                d[21 + k] = (byte) sc.type.ordinal(); // NONE..ALL map 1:1 onto ids 0..8
                d[24 + k] = (byte) clamp(sc.stages, -6, 6, "stat change stages", cur, warnings);
                d[27 + k] = (byte) clampPercent(sc.percentChance, "stat change chance", cur, warnings);
            }
        }

        if (cur.recoilPercent != orig.recoilPercent || cur.absorbPercent != orig.absorbPercent) {
            if (cur.absorbPercent > 0) {
                d[18] = (byte) clamp(cur.absorbPercent, 1, 100, "drain percent", cur, warnings);
                if (cur.recoilPercent > 0) {
                    warnings.add(label(cur) + ": a move cannot both drain and take recoil, recoil dropped.");
                }
            } else {
                d[18] = (byte) -clamp(cur.recoilPercent, -100, 100, "recoil percent", cur, warnings);
            }
        }

        boolean statusPresenceChanged = cur.hasStatusEffect() != orig.hasStatusEffect();
        boolean statPresenceChanged = cur.hasStatChange() != orig.hasStatChange();
        boolean statTargetChanged = cur.hasStatChange() && cur.statChangeMoveType != orig.statChangeMoveType;
        boolean absorbPresenceChanged = cur.hasAbsorb() != orig.hasAbsorb();
        if (statusPresenceChanged || statPresenceChanged || statTargetChanged || absorbPresenceChanged) {
            int oldQuality = d[1] & 0xFF;
            if (!GENERIC_QUALITIES.contains(oldQuality)) {
                warnings.add(label(cur) + ": its effect class (quality " + oldQuality + ") is special, the new "
                        + "status/stat change/drain fields are stored but the game may ignore them.");
            } else {
                d[1] = (byte) qualityFor(cur, oldQuality, warnings);
            }
        }
    }

    /**
     * Added for YAO (24/11/2026): one warning listing the edits that were skipped because this move's own effect
     * owns the corresponding bytes. Only fields the user really changed are named.
     */
    private static void warnAboutSkippedEffectEdits(Move cur, Move orig, byte[] d, List<String> warnings) {
        List<String> skipped = new ArrayList<>();
        if (cur.minHits != orig.minHits || cur.maxHits != orig.maxHits) {
            skipped.add("the number of hits");
        }
        if (cur.criticalStage != orig.criticalStage || cur.criticalChance != orig.criticalChance) {
            skipped.add("the critical rate");
        }
        if (differs(cur.flinchPercentChance, orig.flinchPercentChance)) {
            skipped.add("the flinch chance");
        }
        if (cur.statusType != orig.statusType) {
            skipped.add("the inflicted status");
        }
        if (differs(cur.statusPercentChance, orig.statusPercentChance)) {
            skipped.add("the status chance");
        }
        if (statChangesDiffer(cur, orig)) {
            skipped.add("the stat changes");
        }
        if (cur.recoilPercent != orig.recoilPercent || cur.absorbPercent != orig.absorbPercent) {
            skipped.add("the recoil or drain");
        }
        boolean presenceChanged = cur.hasStatusEffect() != orig.hasStatusEffect()
                || cur.hasStatChange() != orig.hasStatChange()
                || cur.hasAbsorb() != orig.hasAbsorb()
                || (cur.hasStatChange() && cur.statChangeMoveType != orig.statChangeMoveType);
        if (presenceChanged) {
            skipped.add("the effect class");
        }
        if (skipped.isEmpty()) {
            return;
        }
        int effect = (d[16] & 0xFF) | ((d[17] & 0xFF) << 8);
        warnings.add(label(cur) + ": its effect (id " + effect + ") belongs to this ROM's own move table, so only "
                + "power, accuracy, PP, type, category and priority are written; "
                + String.join(", ", skipped) + " left as the ROM stores it.");
    }

    private static int qualityFor(Move m, int oldQuality, List<String> warnings) {
        boolean status = m.hasStatusEffect();
        boolean stat = m.hasStatChange();
        boolean damaging = m.category != MoveCategory.STATUS;
        if (damaging) {
            if (m.hasAbsorb()) {
                if (status || stat) {
                    warnings.add(label(m) + ": a draining move cannot also inflict a status or change stats, "
                            + "only the drain is used by the game.");
                }
                return Q_DAMAGE_ABSORB;
            }
            if (status) {
                if (stat) {
                    warnings.add(label(m) + ": a damaging move cannot both inflict a status and change stats, "
                            + "only the status is used by the game.");
                }
                return Q_DAMAGE_STATUS;
            }
            if (stat) {
                StatChangeMoveType t = m.statChangeMoveType;
                if (t == StatChangeMoveType.DAMAGE_USER || t == StatChangeMoveType.NO_DAMAGE_USER) {
                    return Q_DAMAGE_USER_STAT;
                }
                if (t == StatChangeMoveType.DAMAGE_TARGET || t == StatChangeMoveType.NO_DAMAGE_TARGET) {
                    return Q_DAMAGE_TARGET_STAT;
                }
                return firstStages(m) > 0 ? Q_DAMAGE_USER_STAT : Q_DAMAGE_TARGET_STAT;
            }
            return Q_DAMAGE;
        } else {
            if (m.hasAbsorb()) {
                warnings.add(label(m) + ": a status move cannot drain HP, drain ignored by the game.");
            }
            if (status && stat) {
                return Q_NO_DAMAGE_STATUS_AND_STAT;
            }
            if (status) {
                return Q_NO_DAMAGE_STATUS;
            }
            if (stat) {
                return Q_NO_DAMAGE_STAT;
            }
            warnings.add(label(m) + ": a status move without any status or stat change would do nothing, "
                    + "its effect class is left unchanged.");
            return oldQuality;
        }
    }

    private static int firstStages(Move m) {
        for (Move.StatChange sc : m.statChanges) {
            if (sc != null && sc.type != null && sc.type != StatChangeType.NONE) {
                return sc.stages;
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------
    // Gen 1 to 4: effect index based
    // ------------------------------------------------------------------

    /** Re-runs a generation's own "derive fields from effect" loader on a scratch copy of a move. */
    @FunctionalInterface
    interface EffectDeriver {
        /**
         * @param base      the move whose number, power, target, type and category are used
         * @param effect    the effect index to derive from
         * @param chanceRaw the raw effect chance byte (ignored in Gen 1)
         * @return a new Move with the effect dependent fields filled in as the loader would
         */
        Move derive(Move base, int effect, int chanceRaw);
    }

    /** How a generation stores the shared effect chance byte. */
    record ChanceCodec(boolean present, int maxRaw, double percentPerRaw) {
        static final ChanceCodec NONE = new ChanceCodec(false, 0, 1);
        static final ChanceCodec PERCENT = new ChanceCodec(true, 100, 1);
        static final ChanceCodec OUT_OF_255 = new ChanceCodec(true, 255, 100.0 / 255);

        int toRaw(double percent) {
            return (int) Math.round(Math.max(0, Math.min(100, percent)) / percentPerRaw);
        }

        int sentinelA() {
            return maxRaw == 255 ? 77 : 37;
        }

        int sentinelB() {
            return maxRaw == 255 ? 153 : 59;
        }
    }

    record EffectEncoding(int effectIndex, int chanceRaw) {
    }

    /** Builds a scratch Move with the identity and basic data of {@code base}, ready for a loader. */
    static Move scratch(Move base, int effect) {
        Move m = new Move();
        m.name = base.name;
        m.number = base.number;
        m.internalId = base.internalId;
        m.power = base.power;
        m.pp = base.pp;
        m.hitratio = base.hitratio;
        m.type = base.type;
        m.category = base.category;
        m.target = base.target;
        m.priority = base.priority;
        m.effectIndex = effect;
        return m;
    }

    /** Gen 1 to 4 criticalStage is only a mirror of criticalChance. */
    static int derivedCritStage(Move m) {
        return m.criticalChance == CriticalChance.INCREASED ? 1 : 0;
    }

    private static String collapse(StatChangeMoveType t) {
        if (t == null) {
            return "?";
        }
        return switch (t) {
            case DAMAGE_TARGET -> "DT";
            case DAMAGE_USER -> "DU";
            case NONE_OR_UNKNOWN -> "?";
            default -> "N";
        };
    }

    /**
     * Everything an effect index decides, as one comparable string. Chances are left out unless
     * {@code withChances} (Gen 1, where every chance is fixed by the effect).
     */
    static String signature(Move m, boolean withPriority, boolean withChances) {
        StringBuilder sb = new StringBuilder();
        if (m.hasStatusEffect()) {
            sb.append("S:").append(m.statusType).append('/')
                    .append(m.statusMoveType == StatusMoveType.NO_DAMAGE ? "N" : "D");
            if (withChances) {
                sb.append('/').append(Math.round(m.statusPercentChance * 100));
            }
            sb.append(';');
        }
        if (m.hasStatChange()) {
            sb.append("C:").append(collapse(m.statChangeMoveType));
            for (Move.StatChange sc : m.statChanges) {
                if (sc != null && sc.type != null && sc.type != StatChangeType.NONE) {
                    sb.append('/').append(sc.type).append(sc.stages);
                    if (withChances) {
                        sb.append('@').append(Math.round(sc.percentChance * 100));
                    }
                }
            }
            sb.append(';');
        }
        if (m.hasFlinchEffect()) {
            sb.append("F");
            if (withChances) {
                sb.append(Math.round(m.flinchPercentChance * 100));
            }
            sb.append(';');
        }
        if (m.recoilPercent != 0) {
            sb.append("R").append(m.recoilPercent).append(';');
        }
        if (m.absorbPercent != 0) {
            sb.append("A").append(m.absorbPercent).append(';');
        }
        if (m.criticalChance != CriticalChance.NORMAL) {
            sb.append("K").append(m.criticalChance).append(';');
        }
        if (m.isChargeMove) {
            sb.append("CH;");
        }
        if (m.isRechargeMove) {
            sb.append("RC;");
        }
        if (m.isTrapMove) {
            sb.append("TR;");
        }
        if (withPriority && m.priority != 1) {
            // Gen 2 priority 1 is the normal bracket
            sb.append("P").append(m.priority).append(';');
        }
        return sb.toString();
    }

    /**
     * Normalizes an edited move before its signature is compared: maps criticalStage onto
     * criticalChance, and fills in a missing damage/no damage classification for a newly added
     * status or stat change.
     */
    static Move normalizedTarget(Move cur, Move orig) {
        Move n = new Move(cur);
        if (cur.criticalStage != orig.criticalStage && cur.criticalChance == orig.criticalChance) {
            if (cur.criticalStage > 0) {
                n.criticalChance = CriticalChance.INCREASED;
            } else if (orig.criticalChance == CriticalChance.INCREASED) {
                n.criticalChance = CriticalChance.NORMAL;
            }
        }
        if (n.criticalChance == CriticalChance.GUARANTEED) {
            // Gen 1 to 4 have no "always crits" effect: the closest is increased
            n.criticalChance = CriticalChance.INCREASED;
        }
        boolean damaging = n.power > 0 || n.category != MoveCategory.STATUS;
        if (n.hasStatusEffect() && n.statusMoveType == StatusMoveType.NONE_OR_UNKNOWN) {
            n.statusMoveType = damaging ? StatusMoveType.DAMAGE : StatusMoveType.NO_DAMAGE;
        }
        if (n.hasStatChange() && n.statChangeMoveType == StatChangeMoveType.NONE_OR_UNKNOWN) {
            boolean user = firstStages(n) > 0;
            if (damaging) {
                n.statChangeMoveType = user ? StatChangeMoveType.DAMAGE_USER : StatChangeMoveType.DAMAGE_TARGET;
            } else {
                n.statChangeMoveType = user ? StatChangeMoveType.NO_DAMAGE_USER : StatChangeMoveType.NO_DAMAGE_TARGET;
            }
        }
        return n;
    }

    private interface ChanceField {
        double get(Move m);

        String name();
    }

    private static List<ChanceField> chanceFields(int statSlots) {
        List<ChanceField> fields = new ArrayList<>();
        fields.add(new ChanceField() {
            public double get(Move m) {
                return m.statusPercentChance;
            }

            public String name() {
                return "status chance";
            }
        });
        fields.add(new ChanceField() {
            public double get(Move m) {
                return m.flinchPercentChance;
            }

            public String name() {
                return "flinch chance";
            }
        });
        for (int k = 0; k < statSlots; k++) {
            final int slot = k;
            fields.add(new ChanceField() {
                public double get(Move m) {
                    return slot < m.statChanges.length && m.statChanges[slot] != null
                            ? m.statChanges[slot].percentChance : 0;
                }

                public String name() {
                    return "stat change " + (slot + 1) + " chance";
                }
            });
        }
        return fields;
    }

    /**
     * Works out the effect index and chance byte for an edited Gen 1 to 4 move.
     *
     * @param cur            the move as it is now
     * @param orig           the move as loaded (snapshot)
     * @param origChanceRaw  the chance byte currently in the ROM (ignored without a chance byte)
     * @param snapshot       all moves as loaded, their effect indices are the only candidates
     * @param deriver        the generation's own loader logic
     * @param codec          how the chance byte is stored
     * @param withPriority   the effect decides the priority (Gen 2)
     * @param withChances    the effect decides every chance (Gen 1)
     * @param plainHitEffect the effect index of a plain damaging hit (vanilla Tackle's)
     */
    static EffectEncoding encodeEffect(Move cur, Move orig, int origChanceRaw, Collection<Move> snapshot,
                                       EffectDeriver deriver, ChanceCodec codec, boolean withPriority,
                                       boolean withChances, int plainHitEffect, List<String> warnings) {
        if (orig == null) {
            return new EffectEncoding(cur.effectIndex, origChanceRaw);
        }
        Move target = normalizedTarget(cur, orig);
        String targetSig = signature(target, withPriority, withChances);
        String origSig = signature(orig, withPriority, withChances);

        int effect = cur.effectIndex;
        boolean remapped = false;
        if (!targetSig.equals(origSig)) {
            Integer found = findEffect(target, targetSig, snapshot, deriver, codec, withPriority, withChances,
                    plainHitEffect);
            if (found == null) {
                warnings.add(label(cur) + ": no effect of this game has the requested combination ("
                        + describe(targetSig) + "); the original effect is kept, so status, flinch, stat change, "
                        + "recoil, drain, critical" + (withPriority ? ", priority" : "") + " edits of this move are not stored.");
            } else if (found != effect) {
                remapped = true;
                warnings.add(label(cur) + ": effect index changed from " + effect + " to " + found
                        + " to store the edit; any special hardcoded behaviour of the old effect is replaced.");
                effect = found;
            }
        }

        int raw = origChanceRaw;
        if (codec.present()) {
            raw = chooseChanceRaw(cur, orig, target, effect, origChanceRaw, remapped, deriver, codec, warnings);
        }

        // Final read back check through the loader logic.
        Move result = deriver.derive(target, effect, raw);
        if (!withChances) {
            for (ChanceField f : chanceFields(target.statChanges.length)) {
                double want = f.get(target);
                double got = f.get(result);
                if (differs(f.get(cur), f.get(orig)) && Math.abs(want - got) > codec.percentPerRaw() / 2 + 1e-6) {
                    warnings.add(label(cur) + ": " + f.name() + " " + fmt(want) + "% cannot be stored with this "
                            + "effect, it reads back as " + fmt(got) + "%.");
                }
            }
        }
        return new EffectEncoding(effect, raw);
    }

    private static int chooseChanceRaw(Move cur, Move orig, Move target, int effect, int origChanceRaw,
                                       boolean remapped, EffectDeriver deriver, ChanceCodec codec,
                                       List<String> warnings) {
        Move a = deriver.derive(target, effect, codec.sentinelA());
        Move b = deriver.derive(target, effect, codec.sentinelB());
        List<ChanceField> driven = new ArrayList<>();
        for (ChanceField f : chanceFields(target.statChanges.length)) {
            if (differs(f.get(a), f.get(b))) {
                driven.add(f);
            }
        }
        if (driven.isEmpty()) {
            return origChanceRaw;
        }
        ChanceField chosen = null;
        for (ChanceField f : driven) {
            if (differs(f.get(cur), f.get(orig))) {
                chosen = f;
                break;
            }
        }
        if (chosen == null && remapped) {
            chosen = driven.get(0);
        }
        if (chosen == null) {
            return origChanceRaw;
        }
        double want = chosen.get(target);
        if (Double.isNaN(want) || want < 0 || want > 100) {
            warnings.add(label(cur) + ": " + chosen.name() + " " + want + " is out of range 0..100, clamped.");
        }
        // Keep the original byte when it already reads back as the wanted value (0 often means 100).
        Move withOrig = deriver.derive(target, effect, origChanceRaw);
        if (Math.abs(chosen.get(withOrig) - want) <= codec.percentPerRaw() / 2 + 1e-6) {
            return origChanceRaw;
        }
        int raw = codec.toRaw(want);
        Move check = deriver.derive(target, effect, raw);
        for (ChanceField f : driven) {
            if (f != chosen && Math.abs(f.get(check) - f.get(target)) > codec.percentPerRaw() / 2 + 1e-6) {
                warnings.add(label(cur) + ": " + f.name() + " shares the single effect chance byte with the "
                        + chosen.name() + ", it is now " + fmt(f.get(check)) + "%.");
            }
        }
        return raw;
    }

    private static Integer findEffect(Move target, String targetSig, Collection<Move> snapshot, EffectDeriver deriver,
                                      ChanceCodec codec, boolean withPriority, boolean withChances,
                                      int plainHitEffect) {
        boolean damaging = target.power > 0 || target.category != MoveCategory.STATUS;
        if (targetSig.isEmpty()) {
            // "No secondary effect at all" matches many unrelated no damage effects (Haze, Splash...):
            // only allow it for damaging moves, and then use the plain hit effect.
            if (damaging && plainHitEffect >= 0) {
                // Verify through the loader: some fields are hardcoded per move (Gen 1 and 2 critical rate).
                Move d = deriver.derive(target, plainHitEffect, codec.present() ? codec.sentinelA() : 0);
                if (signature(d, withPriority, withChances).isEmpty()) {
                    return plainHitEffect;
                }
            }
            return null;
        }
        Map<Integer, int[]> stats = new HashMap<>(); // effect -> {users, damaging users}
        for (Move m : snapshot) {
            if (m == null) {
                continue;
            }
            int[] s = stats.computeIfAbsent(m.effectIndex, k -> new int[2]);
            s[0]++;
            if (m.power > 0) {
                s[1]++;
            }
        }
        List<Integer> candidates = new ArrayList<>(stats.keySet());
        candidates.sort((x, y) -> {
            int[] sx = stats.get(x), sy = stats.get(y);
            boolean mx = (sx[1] * 2 >= sx[0]) == damaging;
            boolean my = (sy[1] * 2 >= sy[0]) == damaging;
            if (mx != my) {
                return mx ? -1 : 1;
            }
            if (sx[0] != sy[0]) {
                return Integer.compare(sy[0], sx[0]);
            }
            return Integer.compare(x, y);
        });
        if (candidates.remove((Integer) target.effectIndex)) {
            candidates.addFirst(target.effectIndex);
        }
        int sentinel = codec.present() ? codec.sentinelA() : 0;
        for (int e : candidates) {
            Move d = deriver.derive(target, e, sentinel);
            if (signature(d, withPriority, withChances).equals(targetSig)) {
                return e;
            }
        }
        return null;
    }

    private static String describe(String sig) {
        return sig.isEmpty() ? "no secondary effect" : sig;
    }

    private static String fmt(double d) {
        if (Math.abs(d - Math.round(d)) < 1e-9) {
            return Long.toString(Math.round(d));
        }
        return String.format(Locale.ROOT, "%.2f", d);
    }
}
