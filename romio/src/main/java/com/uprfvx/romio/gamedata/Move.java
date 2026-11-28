package com.uprfvx.romio.gamedata;

/*----------------------------------------------------------------------------*/
/*--  Move.java - represents a move usable by Pokemon.                      --*/
/*--                                                                        --*/
/*--  Part of "Universal Pokemon Randomizer ZX" by the UPR-ZX team          --*/
/*--  Originally part of "Universal Pokemon Randomizer" by Dabomstew        --*/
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

import com.uprfvx.romio.constants.GlobalConstants;

import java.util.Objects;

public class Move implements Comparable<Move> {

    public static class StatChange {
        public StatChangeType type;
        public int stages;
        public double percentChance;

        public StatChange() { }
        public StatChange(StatChange original) {
            this.type = original.type;
            this.stages = original.stages;
            this.percentChance = original.percentChance;
        }

        /**
         * Copies the given StatChange. If null, returns null instead.
         * @param original A StatChange to copy, or null.
         * @return Null if original was null; a new StatChange that is a copy of original otherwise.
         */
        public static StatChange copy(StatChange original) {
            if(original == null) {
                return null;
            } else {
                return new StatChange(original);
            }
        }

        @Override
        public boolean equals(Object o) {
            if (o instanceof StatChange) {
                StatChange other = (StatChange) o;
                return this.type == other.type && this.stages == other.stages && this.percentChance == other.percentChance;
            }
            return false;
        }

        @Override
        public int hashCode() {
            return Objects.hash(type, stages, percentChance);
        }
    }

    public String name;
    public int number;
    public int internalId;
    public int power;
    public int pp;
    public double hitratio;
    public Type type;
    public MoveCategory category;
    public StatChangeMoveType statChangeMoveType = StatChangeMoveType.NONE_OR_UNKNOWN;
    public StatChange[] statChanges = new StatChange[3];
    public StatusMoveType statusMoveType = StatusMoveType.NONE_OR_UNKNOWN;
    public StatusType statusType = StatusType.NONE;
    public CriticalChance criticalChance = CriticalChance.NORMAL;
    public double statusPercentChance;
    public double flinchPercentChance;
    public int recoilPercent;
    public int absorbPercent;
    public int priority;
    public boolean makesContact;
    public boolean isChargeMove;
    public boolean isRechargeMove;
    public boolean isPunchMove;
    public boolean isSoundMove;
    public boolean isTrapMove; // True for both binding moves (like Wrap) and trapping moves (like Mean Look)
    public int effectIndex;
    public int target;
    public double hitCount = 1; // not saved, only used in randomized move powers.
    // Modified from FVX 15/10/2026: fields for the YAO move modifier (Phase 14).
    /**
     * Critical hit stage the move adds. Gen 5 to 7 store it as a byte (0..6, 6 = always crits).
     * Gen 1 to 4 have no such byte: it is derived from {@link #criticalChance} (1 for INCREASED,
     * 0 otherwise), and editing it maps back onto {@link #criticalChance}.
     */
    public int criticalStage;
    /**
     * Minimum and maximum number of hits, as stored by Gen 5 to 7 (0 means a normal single hit move).
     * Always 0 in Gen 1 to 4, where multi hit behaviour belongs to the effect index.
     */
    public int minHits;
    public int maxHits;

    public Move() {
        // Initialize all statStageChanges to something sensible so that we don't need to have
        // each RomHandler mess with them if they don't need to.
        for (int i = 0; i < this.statChanges.length; i++) {
            this.statChanges[i] = new StatChange();
            this.statChanges[i].type = StatChangeType.NONE;
        }
    }

    public Move(Move original) {
        this();

        this.name = original.name;
        this.number = original.number;
        this.internalId = original.internalId;
        this.power = original.power;
        this.pp = original.pp;
        this.hitratio = original.hitratio;
        this.type = original.type;
        this.category = original.category;
        this.statChangeMoveType = original.statChangeMoveType;

        this.statChanges = new StatChange[original.statChanges.length];
        for(int i = 0; i < original.statChanges.length; i++) {
            this.statChanges[i] = StatChange.copy(original.statChanges[i]);
        }

        this.statusMoveType = original.statusMoveType;
        this.statusType = original.statusType;
        this.criticalChance = original.criticalChance;
        this.statusPercentChance = original.statusPercentChance;
        this.flinchPercentChance = original.flinchPercentChance;
        this.recoilPercent = original.recoilPercent;
        this.absorbPercent = original.absorbPercent;
        this.priority = original.priority;
        this.makesContact = original.makesContact;
        this.isChargeMove = original.isChargeMove;
        this.isRechargeMove = original.isRechargeMove;
        this.isPunchMove = original.isPunchMove;
        this.isSoundMove = original.isSoundMove;
        this.isTrapMove = original.isTrapMove;
        this.effectIndex = original.effectIndex;
        this.target = original.target;
        this.hitCount = original.hitCount;
        this.criticalStage = original.criticalStage;
        this.minHits = original.minHits;
        this.maxHits = original.maxHits;
    }

    // Modified from FVX 15/10/2026: helpers for the YAO move modifier, so an editor only shows the
    // fields a move really has.

    /** True when the move inflicts a non volatile status or confusion. */
    public boolean hasStatusEffect() {
        return statusType != null && statusType != StatusType.NONE;
    }

    /** True when the move has a chance to make the target flinch. */
    public boolean hasFlinchEffect() {
        return flinchPercentChance > 0;
    }

    /** Number of stat change slots that hold a stat (slot order is kept, a NONE slot in the middle counts as unused). */
    public int statChangeSlotsInUse() {
        int used = 0;
        for (StatChange sc : statChanges) {
            if (sc != null && sc.type != null && sc.type != StatChangeType.NONE) {
                used++;
            }
        }
        return used;
    }

    /** True when at least one stat change slot is in use. */
    public boolean hasStatChange() {
        return statChangeSlotsInUse() > 0;
    }

    /** True when the stat change applies to the user (as opposed to the target). */
    public boolean statChangeAffectsUser() {
        return statChangeMoveType == StatChangeMoveType.NO_DAMAGE_USER
                || statChangeMoveType == StatChangeMoveType.DAMAGE_USER;
    }

    public boolean hasRecoil() {
        return recoilPercent > 0;
    }

    public boolean hasAbsorb() {
        return absorbPercent > 0;
    }

    public boolean isMultiHit() {
        return maxHits > 1;
    }

    /** True when the move deals damage (power above 0, or a damaging move with variable power). */
    public boolean isDamaging() {
        return category != MoveCategory.STATUS;
    }

    public boolean hasSpecificStatChange(StatChangeType type, boolean isPositive) {
        for (StatChange sc: this.statChanges) {
            if (sc.type == type && (isPositive ^ sc.stages < 0)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasBeneficialStatChange() {
        return (statChangeMoveType == StatChangeMoveType.DAMAGE_TARGET && statChanges[0].stages < 0) ||
                statChangeMoveType == StatChangeMoveType.DAMAGE_USER && statChanges[0].stages > 0;
    }

    public boolean isGoodDamaging(int perfectAccuracy) {
        return (power * hitCount) >= 2 * GlobalConstants.MIN_DAMAGING_MOVE_POWER
                || ((power * hitCount) >= GlobalConstants.MIN_DAMAGING_MOVE_POWER && (hitratio >= 90 || hitratio == perfectAccuracy));
    }

    @Override
    public int compareTo(Move o) {
        return Integer.compare(number, o.number);
    }

    @Override
    public String toString() {
        return "#" + number + " " + name + " - Power: " + power + ", Base PP: " + pp + ", Type: " + type + ", Hit%: "
                + (hitratio) + ", Effect: " + effectIndex + ", Priority: " + priority;
    }

}
