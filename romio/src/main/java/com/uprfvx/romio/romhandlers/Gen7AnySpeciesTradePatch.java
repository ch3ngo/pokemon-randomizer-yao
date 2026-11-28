package com.uprfvx.romio.romhandlers;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 23/10/2026. */

import com.uprfvx.romio.ctr.AMX;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Keeps the script's egg/cancel checks and rewards; removes only the species/gender selection filter. */
final class Gen7AnySpeciesTradePatch {
    private Gen7AnySpeciesTradePatch() { }

    private static final Set<String> SCRIPT_DIGESTS = Set.of(
            "0b92753f6b33ba56d550e92e298797a7d08e684f0885c62ed19000f281b71267",
            "e465b88f680a1b9d7ec56f57cfc858c0ac09cc07f44f3292fe391828487cfba7");
    private static final byte[] NATIVE_NAME = "CallBoxFieldTrade\0".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] NATIVE_ENTRY = HexFormat.of().parseHex("f8432de90080a0e1d400c1e1ff7001e27060ffe6");
    private static final byte[] FILTER_ARGUMENTS = HexFormat.of().parseHex("0030a0e30720a0e10610a0e10900a0e1");
    private static final byte[] FILTER_STORES = HexFormat.of().parseHex("0100a0e3b655c4e15a00c4e55860c4e55970c4e5f081bde8");

    static boolean verifiedScript(byte[] script) {
        try {
            // Both retail scripts reject eggs first and treat requested species <= 0 as unrestricted.
            return SCRIPT_DIGESTS.contains(HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(new AMX(script).decData)));
        } catch (Exception malformed) { return false; }
    }

    record Plan(int filterCall) {
        byte[] apply(byte[] code) {
            byte[] patched = code.clone();
            put(patched, filterCall, 0xe1a00000); // NOP: retain the selector constructor's unrestricted defaults.
            return patched;
        }
    }

    static Plan plan(byte[] code) {
        if (code == null) return null;
        try {
            int name = unique(code, NATIVE_NAME);
            if (name < 0) return null;
            byte[] pointer = new byte[4]; put(pointer, 0, name + 0x100000);
            // The native-name binding table is byte packed, so pointers need not be aligned.
            int binding = unique(code, pointer);
            if (binding < 0) return null;
            int nativeOffset = word(code, binding + 4) - 0x100000;
            if ((nativeOffset & 3) != 0 || !matches(code, nativeOffset, NATIVE_ENTRY)
                    || !matches(code, nativeOffset + 0x6c, FILTER_ARGUMENTS)) return null;
            int call = nativeOffset + 0x7c;
            int instruction = word(code, call);
            if ((instruction & 0xff000000) != 0xeb000000) return null;
            int target = call + 8 + ((instruction << 8) >> 6);
            if (!matches(code, target + 0x68, FILTER_STORES)) return null;
            return new Plan(call);
        } catch (RuntimeException malformed) { return null; }
    }

    static byte[] anyOffers(byte[] original) {
        if (original == null || original.length == 0 || original.length % 0x34 != 0)
            throw new IllegalArgumentException("Unexpected Gen 7 trade table");
        byte[] result = original.clone();
        for (int p = 0; p < result.length; p += 0x34) {
            result[p + 0x2c] = result[p + 0x2d] = 0; // requested species: zero means any in the verified script
            result[p + 0x2e] = 3; // any gender
            result[p + 0x2f] = (byte) 255; // any nature
            Arrays.fill(result, p + 0x30, p + 0x34, (byte) 255); // no origin/move requirement
        }
        return result;
    }

    private static int unique(byte[] data, byte[] pattern) {
        int found = -1;
        for (int p = 0; p + pattern.length <= data.length; p++) {
            if (!matches(data, p, pattern)) continue;
            if (found >= 0) return -1;
            found = p;
        }
        return found;
    }

    private static boolean matches(byte[] data, int p, byte[] pattern) {
        if (p < 0 || p + (long) pattern.length > data.length) return false;
        for (int i = 0; i < pattern.length; i++) if (data[p + i] != pattern[i]) return false;
        return true;
    }

    private static int word(byte[] data, int p) {
        return (data[p] & 255) | (data[p + 1] & 255) << 8 | (data[p + 2] & 255) << 16 | data[p + 3] << 24;
    }

    private static void put(byte[] data, int p, int word) {
        for (int i = 0; i < 4; i++) data[p + i] = (byte) (word >>> (i * 8));
    }
}
