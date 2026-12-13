package com.uprfvx.romio.romhandlers;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 23/10/2026. */

import java.nio.charset.StandardCharsets;
import java.util.*;

/** Resolves the battle module's Mega-unlock import, preserving saved story flags and import relocations. */
final class CtrEarlyMegaPatch {
    private CtrEarlyMegaPatch() { }

    private static final String HAS_RING = "_ZNK8Savedata8MyStatus11HasMegaRingEv";
    // Gen 6 MyStatus: object header (8) + savedata Mega-unlock flags (0x14A), bit 0.
    private static final byte[] GEN6_GETTER = HexFormat.of().parseHex("010c80e2b205d0e1010000e21eff2fe1");
    private static final int MOV_TRUE = 0xe3a00001;
    private static final int MOV_FALSE = 0xe3a00000;

    record Plan(List<Integer> calls) {
        byte[] apply(byte[] battle) {
            return apply(battle, true);
        }

        byte[] apply(byte[] battle, boolean allow) {
            byte[] result = battle.clone();
            int insn = allow ? MOV_TRUE : MOV_FALSE;
            for (int offset : calls) put(result, offset, insn);
            return result;
        }
    }

    static Plan plan(byte[] battle, byte[] code, byte[] staticSymbols, int generation, int expectedCalls) {
        try {
            if (battle == null || word(battle, 0x80) != 0x304f5243) return null;
            List<Segment> segments = segments(battle);
            Set<Integer> relocations = new LinkedHashSet<>();
            if (generation == 7) {
                int table = word(battle, 0x100), count = word(battle, 0x104);
                checkTable(battle, table, count, 8);
                for (int i = 0; i < count; i++) {
                    int row = table + i * 8;
                    if (HAS_RING.equals(string(battle, word(battle, row)))) relocations.add(word(battle, row + 4));
                }
            } else if (generation == 6) {
                int getter = unique(code, GEN6_GETTER);
                if (getter < 0 || staticSymbols == null || word(staticSymbols, 0x80) != 0x304f5243) return null;
                List<Segment> mainSegments = segments(staticSymbols);
                int base = mainSegments.stream().filter(s -> s.type == 0).findFirst().orElseThrow().offset;
                int address = base + getter;
                int table = word(battle, 0x110), count = word(battle, 0x114);
                checkTable(battle, table, count, 8);
                for (int i = 0; i < count; i++) {
                    int row = table + i * 8;
                    if (resolve(mainSegments, word(battle, row)) == address) relocations.add(word(battle, row + 4));
                }
            } else return null;
            if (relocations.size() != 1) return null;
            int reloc = relocations.iterator().next();
            int relocStart = word(battle, 0xf8), relocCount = word(battle, 0xfc);
            checkTable(battle, relocStart, relocCount, 12);
            Set<Integer> veneers = new LinkedHashSet<>();
            while (true) {
                if (reloc < relocStart || (reloc - relocStart) % 12 != 0
                        || (reloc - relocStart) / 12 >= relocCount) return null;
                int pointer = resolve(segments, word(battle, reloc));
                if ((battle[reloc + 4] & 255) != 2 || word(battle, reloc + 8) != 0
                        || word(battle, pointer - 4) != 0xe51ff004) return null;
                veneers.add(pointer - 4);
                if (battle[reloc + 5] != 0) break;
                reloc += 12;
            }
            List<Integer> calls = new ArrayList<>();
            for (Segment segment : segments) {
                if (segment.type != 0) continue;
                checkTable(battle, segment.offset, segment.size, 1);
                for (int p = segment.offset; p + 8 <= segment.offset + segment.size; p += 4) {
                    int instruction = word(battle, p);
                    if ((instruction & 0xff000000) != 0xeb000000) continue;
                    int target = p + 8 + ((instruction << 8) >> 6);
                    if (veneers.contains(target)) {
                        if (word(battle, p + 4) != 0xe3500000) return null;
                        calls.add(p);
                    }
                }
            }
            return calls.size() == expectedCalls ? new Plan(List.copyOf(calls)) : null;
        } catch (RuntimeException malformed) {
            return null;
        }
    }

    private record Segment(int offset, int size, int type) { }

    private static List<Segment> segments(byte[] data) {
        int table = word(data, 0xc8), count = word(data, 0xcc);
        checkTable(data, table, count, 12);
        if (count < 1 || count > 16) throw new IllegalArgumentException("Segment table");
        List<Segment> result = new ArrayList<>();
        for (int i = 0; i < count; i++) result.add(new Segment(word(data, table + 12 * i),
                word(data, table + 12 * i + 4), word(data, table + 12 * i + 8)));
        return result;
    }

    private static int resolve(List<Segment> segments, int address) {
        Segment segment = segments.get(address & 15);
        int relative = address >>> 4;
        if (relative >= segment.size && segment.size != 0) throw new IllegalArgumentException("Segment offset");
        return Math.addExact(segment.offset, relative);
    }

    private static void checkTable(byte[] data, int offset, int count, int size) {
        if (offset < 0 || count < 0 || offset + (long) count * size > data.length)
            throw new IllegalArgumentException("Truncated table");
    }

    private static String string(byte[] data, int offset) {
        int end = offset;
        while (end < data.length && data[end] != 0 && end - offset < 512) end++;
        if (end >= data.length || data[end] != 0) throw new IllegalArgumentException("String");
        return new String(data, offset, end - offset, StandardCharsets.US_ASCII);
    }

    private static int unique(byte[] data, byte[] pattern) {
        if (data == null) return -1;
        int found = -1;
        outer: for (int p = 0; p + pattern.length <= data.length; p += 4) {
            for (int j = 0; j < pattern.length; j++) if (data[p + j] != pattern[j]) continue outer;
            if (found >= 0) return -1;
            found = p;
        }
        return found;
    }

    private static int word(byte[] data, int p) {
        return (data[p] & 255) | (data[p + 1] & 255) << 8 | (data[p + 2] & 255) << 16 | data[p + 3] << 24;
    }

    private static void put(byte[] data, int p, int value) {
        for (int i = 0; i < 4; i++) data[p + i] = (byte) (value >>> (i * 8));
    }
}
