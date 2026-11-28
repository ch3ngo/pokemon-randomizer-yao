package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX".                                   --*/
/*--  Pokemon and any associated names and the like are                     --*/
/*--  trademark and (C) Nintendo 1996-2020.                                 --*/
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
 * Added for YAO (24/11/2026): the Gen 7 personal-record ability layout, read and written as the game itself
 * does it.
 * <br><br>
 * A Gen 7 species record is 0x54 bytes. Ability slot {@code s} (0, 1, 2) is a 16-bit little-endian value split
 * across the record:
 * <pre>
 *   id = record[0x18 + s] | (record[0x48 + s] &lt;&lt; 8)
 * </pre>
 * This is not a guess. The native readers at {@code .code} offsets 0x223320 and 0x3AB278 load exactly those two
 * bytes and combine them ({@code ldrb / ldrb / orr r0, r0, r1, lsl 8}), and the party Pokemon accessors at
 * 0x4B9C08 / 0x4B9C58 do the same through block A offsets 0x0C and 0x33 with a bound of 0x140. The retail games
 * keep every high byte at zero, so a one-byte reader happens to work there; a hack that stores ids above 255 does
 * not, and writing only the low byte leaves a stale high byte behind (id 60 written into a record that held 281
 * reads back as 316).
 * <br><br>
 * Nothing here writes a ROM by itself; {@link Gen7RomHandler} calls these helpers with the record array it
 * already owns.
 */
final class Gen7AbilityCodec {

    /** Ability slots per species record. */
    static final int SLOTS = 3;
    /** Offset of slot 0's low byte inside a 0x54-byte personal record. */
    static final int LOW_OFFSET = 0x18;
    /** Offset of slot 0's high byte; the three high bytes sit at 0x48, 0x49 and 0x4A. */
    static final int HIGH_OFFSET = 0x48;
    /** Highest id the native readers accept: 0x140 is rejected, so the accepted range is 0..0x13F (319). */
    static final int NATIVE_MAX_ID = 0x13F;
    /** Highest id a one-byte record can hold. */
    static final int ONE_BYTE_MAX_ID = 0xFF;

    private Gen7AbilityCodec() {
    }

    /** True when the record is long enough to hold both halves of every slot. */
    static boolean fits(byte[] record) {
        return record != null && record.length >= HIGH_OFFSET + SLOTS;
    }

    /** Decodes one slot exactly as the native getter at 0x223320 does. */
    static int read(byte[] record, int slot) {
        if (!fits(record) || slot < 0 || slot >= SLOTS) {
            return 0;
        }
        return (record[LOW_OFFSET + slot] & 0xFF) | ((record[HIGH_OFFSET + slot] & 0xFF) << 8);
    }

    /** Decodes every slot of a record. */
    static int[] readSlots(byte[] record) {
        int[] values = new int[SLOTS];
        for (int slot = 0; slot < SLOTS; slot++) {
            values[slot] = read(record, slot);
        }
        return values;
    }

    /**
     * Writes one slot. In {@code wide} mode both bytes are written, so a value that drops below 256 clears the
     * high byte it used to have. In one-byte mode the high byte is left exactly as loaded, which is what the
     * retail games expect (their high bytes are zero and stay zero).
     */
    static void write(byte[] record, int slot, int id, boolean wide) {
        if (!fits(record) || slot < 0 || slot >= SLOTS) {
            return;
        }
        record[LOW_OFFSET + slot] = (byte) (id & 0xFF);
        if (wide) {
            record[HIGH_OFFSET + slot] = (byte) ((id >> 8) & 0xFF);
        }
    }

    /** Writes every slot in one call. */
    static void writeSlots(byte[] record, int[] ids, boolean wide) {
        for (int slot = 0; slot < SLOTS && slot < ids.length; slot++) {
            write(record, slot, ids[slot], wide);
        }
    }

    /**
     * Applies the game's "slot 2 duplicates slot 1" convention using complete ids. The retail game stores the
     * same value twice for a species with a single ability; the randomizer models that as slot 2 being zero.
     * Comparing low bytes only would treat 25 (Wonder Guard) and 281 (Protosynthesis) as the same ability, which
     * is what made previously randomized output look like it carried Wonder Guard.
     */
    static int[] normalizeSlots(int[] decoded) {
        int[] values = decoded.clone();
        if (values.length > 1 && values[0] != 0 && values[0] == values[1]) {
            values[1] = 0;
        }
        return values;
    }

    /**
     * The values to store for a species: a zero second slot means "same as the first", so it is stored as a
     * complete copy of the first id, high byte included.
     */
    static int[] slotsForWrite(int ability1, int ability2, int ability3) {
        return new int[]{ability1, ability2 != 0 ? ability2 : ability1, ability3};
    }

    /**
     * Rebuilds the trailing record that holds every earlier record concatenated, which the game reads as one
     * bulk block. Returns false, without touching {@code bulk}, when the archive shape does not match the
     * bulk record, so a caller never writes a bulk block of the wrong length.
     */
    static boolean rebuildBulk(byte[][] records, int ordinaryCount, byte[] bulk) {
        if (records == null || bulk == null || ordinaryCount < 0 || ordinaryCount > records.length) {
            return false;
        }
        int total = 0;
        for (int i = 0; i < ordinaryCount; i++) {
            if (records[i] == null) {
                return false;
            }
            total += records[i].length;
        }
        if (total != bulk.length) {
            return false;
        }
        int offset = 0;
        for (int i = 0; i < ordinaryCount; i++) {
            System.arraycopy(records[i], 0, bulk, offset, records[i].length);
            offset += records[i].length;
        }
        return true;
    }
}
