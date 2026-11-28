package com.uprfvx.romio.gamedata;

/*----------------------------------------------------------------------------*/
/*--  MoveEditCapabilities.java - which Move fields a game can persist.     --*/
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

/**
 * Added 15/10/2026 for the YAO move modifier (Phase 14). Tells which {@link Move} fields the
 * current game's {@code saveMoves()} can write back to the ROM.
 * <br><br>
 * A flag being true means "edits of this field are persisted", not "every value is possible":
 * when {@link #viaEffectIndex} is true (Gen 1 to 4), status, flinch, stat change, recoil, absorb,
 * critical and (Gen 2) priority edits are stored by switching the move to another effect index
 * already used by some vanilla move that has exactly the requested combination. A combination no
 * vanilla effect has is reported as unsupported by {@code RomHandler.checkMoveEdits()} and the
 * original effect is kept.
 * <br><br>
 * When {@link #secondaryEffectChance} is true (Gen 2 to 4) there is ONE chance byte per move. It
 * drives, depending on the effect: the status chance (damaging status moves), the flinch chance,
 * and the chance of the stat change slots (damaging stat change moves). All of those fields read
 * back as the same value, so editing one of them changes the others that the effect uses too.
 * Moves whose effect never uses the byte ignore it.
 *
 * @param generation             the game generation, 1 to 7
 * @param power                  base power byte
 * @param accuracy               accuracy byte ({@link Move#hitratio})
 * @param pp                     base PP byte
 * @param type                   move type
 * @param category               physical/special/status byte (Gen 4+; Gen 1 to 3 follow the type)
 * @param priority               priority (explicit byte in Gen 3+, effect based in Gen 2, none in Gen 1)
 * @param secondaryEffectChance  the single shared effect chance byte (Gen 2 to 4)
 * @param statusChance           {@link Move#statusPercentChance}
 * @param statusType             {@link Move#statusType}
 * @param flinchChance           {@link Move#flinchPercentChance}
 * @param statChangeStat         {@link Move.StatChange#type}
 * @param statChangeStages       {@link Move.StatChange#stages}
 * @param statChangeChance       {@link Move.StatChange#percentChance}
 * @param statChangeSlots        how many stat change slots the format has (3 in Gen 5 to 7, up to 2 via effects in Gen 1 to 4)
 * @param recoil                 {@link Move#recoilPercent}
 * @param absorb                 {@link Move#absorbPercent}
 * @param critical               {@link Move#criticalChance} (normal/increased; guaranteed only in Gen 5 to 7)
 * @param criticalStage          {@link Move#criticalStage} as a free 0..6 value (Gen 5 to 7)
 * @param hitCount               {@link Move#minHits}/{@link Move#maxHits} (Gen 5 to 7)
 * @param viaEffectIndex         effect related edits are stored by switching the effect index (Gen 1 to 4)
 * @param chanceStepPercent      resolution of stored chances in percent (100/255 in Gen 2, 1 elsewhere)
 * @param note                   human readable caveats for this generation
 */
public record MoveEditCapabilities(
        int generation,
        boolean power,
        boolean accuracy,
        boolean pp,
        boolean type,
        boolean category,
        boolean priority,
        boolean secondaryEffectChance,
        boolean statusChance,
        boolean statusType,
        boolean flinchChance,
        boolean statChangeStat,
        boolean statChangeStages,
        boolean statChangeChance,
        int statChangeSlots,
        boolean recoil,
        boolean absorb,
        boolean critical,
        boolean criticalStage,
        boolean hitCount,
        boolean viaEffectIndex,
        double chanceStepPercent,
        String note) {

    /** Nothing can be persisted. Used by handlers that do not support move editing. */
    public static final MoveEditCapabilities NONE = new MoveEditCapabilities(0,
            false, false, false, false, false, false, false, false, false, false, false, false, false,
            0, false, false, false, false, false, false, 1.0, "Move editing is not supported for this game.");

    /**
     * Rounds a percentage to the nearest value the game can store, using {@link #chanceStepPercent}.
     * Values are clamped to 0..100.
     */
    public double quantizeChance(double percent) {
        if (Double.isNaN(percent)) {
            return 0;
        }
        double p = Math.max(0, Math.min(100, percent));
        if (chanceStepPercent <= 0 || chanceStepPercent == 1.0) {
            return Math.round(p);
        }
        long steps = Math.round(p / chanceStepPercent);
        return steps * chanceStepPercent;
    }
}
