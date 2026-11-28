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

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;

/**
 * Added for YAO (24/11/2026): an exact, hash-bound identification of UltraSol Nexus v0.93F2 from immutable
 * native code, not from the title ID (which Nexus shares with retail Ultra Sun) and not from mutable data.
 * <br><br>
 * Counting species, forms or moves is not enough: another hack can reach the same counts, and a randomized
 * output has different personal, move, evolution and text data. The windows below are the hack's own ability
 * plumbing, verified by disassembly on 24/11/2026:
 * <ul>
 * <li>{@code .code 0x223320}: species ability getter, {@code record[0x18+s] | record[0x48+s] &lt;&lt; 8}, slot
 *     bound {@code cmp r4, 2}.</li>
 * <li>{@code .code 0x3AB278}: the same getter reached through the party/box object.</li>
 * <li>{@code .code 0x4B9C08}: party Pokemon getter/setter, block A offsets 0x0C and 0x33, bound 0x140.</li>
 * <li>{@code Battle.cro 0x11A1F8}: ability dispatch entry that compares against 319 and subtracts 0xEA.</li>
 * <li>{@code Battle.cro 0x112C44}: dispatch table loading 258, 266, 267 and 278.</li>
 * </ul>
 * None of these regions is ever written by the randomizer (its patches live in the forme reversion, Minior,
 * Zygarde, TM and tutor windows), so an output of this program is still recognized when it is loaded again.
 * Retail Ultra Sun fails the first window and is therefore untouched by everything that depends on this profile.
 */
final class Gen7NativeProfile {

    /** A verified native region, addressed by its offset and SHA-256. */
    private record Window(int offset, byte[] expected) {
    }

    private static final byte[] NEXUS_CODE_GETTER_223320 = hex(
            "7b9a16666a1f356b7052120a0a7c7ce42b18c5a59cad91ec8efb9863ac24da3d");
    private static final byte[] NEXUS_CODE_GETTER_3AB278 = hex(
            "3beb6b761e0fb286016da4455a549308c60cc628bd1c04bfb4a541e15e7ed970");
    private static final byte[] NEXUS_CODE_PARTY_4B9C08 = hex(
            "b8a2207c0379eae194233345cff10161b0206b3337761dda6e59ed6541de9608");
    private static final byte[] NEXUS_BATTLE_DISPATCH_11A1F8 = hex(
            "7a0872f9e9a54e42d115bc61e691af05b5fd9bb5d2fe6d435b8827c8bc52c3ef");
    private static final byte[] NEXUS_BATTLE_TABLE_112C44 = hex(
            "110bc26e59906c4c30a0b12236f0c4237ceacef8b4faa229b7cf3628ff1d92a4");

    private static final Window[] CODE_WINDOWS = {
            new Window(0x223320, NEXUS_CODE_GETTER_223320),
            new Window(0x3AB278, NEXUS_CODE_GETTER_3AB278),
            new Window(0x4B9C08, NEXUS_CODE_PARTY_4B9C08),
    };
    private static final int CODE_GETTER_LENGTH = 0x40;
    private static final int CODE_OBJECT_GETTER_LENGTH = 0x18;
    private static final int CODE_PARTY_LENGTH = 0x6C;

    private static final Window[] BATTLE_WINDOWS = {
            new Window(0x11A1F8, NEXUS_BATTLE_DISPATCH_11A1F8),
            new Window(0x112C44, NEXUS_BATTLE_TABLE_112C44),
    };
    private static final int BATTLE_DISPATCH_LENGTH = 0x18;
    private static final int BATTLE_TABLE_LENGTH = 0x30;

    private Gen7NativeProfile() {
    }

    /**
     * Added for YAO (24/11/2026): effect ids whose number of hits comes from the effect itself, not from the
     * record's hit nibbles. Only an entry the native audit substantiated is here, so every other effect-driven
     * case keeps the field value instead of a guess.
     * <ul>
     * <li>454, Population Bomb: 1 to 10 hits until one misses, native effect 454, nibbles 1/1. The balancing
     *     weight is 3.0 (the first hit always lands, and the average run is short).</li>
     * </ul>
     */
    private static final Map<Integer,Double> EFFECT_DRIVEN_HIT_COUNTS = Map.of(454, 3.0);

    /** The effect-driven hit count of an effect id, or null when the audit did not substantiate one. */
    static Double effectDrivenHitCount(int effectIndex) {
        return EFFECT_DRIVEN_HIT_COUNTS.get(effectIndex);
    }

    private static byte[] hex(String value) {
        byte[] out = new byte[value.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(value.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    /**
     * True when the executable carries the hack's two-byte ability getters. This is the cheap half of the
     * check; {@link #matchesNexusBattleCode(byte[])} confirms it against the battle module.
     */
    static boolean matchesNexusCode(byte[] code) {
        return matches(code, CODE_WINDOWS, new int[]{CODE_GETTER_LENGTH, CODE_OBJECT_GETTER_LENGTH,
                CODE_PARTY_LENGTH});
    }

    /** True when the battle module carries the hack's extended ability dispatch. */
    static boolean matchesNexusBattleCode(byte[] battleCro) {
        return matches(battleCro, BATTLE_WINDOWS, new int[]{BATTLE_DISPATCH_LENGTH, BATTLE_TABLE_LENGTH});
    }

    /** The full check: executable and battle module both match the verified v0.93F2 regions. */
    static boolean isNexusV093F2(byte[] code, byte[] battleCro) {
        return matchesNexusCode(code) && matchesNexusBattleCode(battleCro);
    }

    private static boolean matches(byte[] data, Window[] windows, int[] lengths) {
        if (data == null) {
            return false;
        }
        for (int i = 0; i < windows.length; i++) {
            int offset = windows[i].offset();
            int length = lengths[i];
            if (offset < 0 || length <= 0 || offset + length > data.length) {
                return false;
            }
            byte[] actual = sha256(data, offset, length);
            if (!MessageDigest.isEqual(actual, windows[i].expected())) {
                return false;
            }
        }
        return true;
    }

    private static byte[] sha256(byte[] data, int offset, int length) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(data, offset, length);
            return digest.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
