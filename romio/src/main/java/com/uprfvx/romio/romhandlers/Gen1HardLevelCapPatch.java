package com.uprfvx.romio.romhandlers;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 23/10/2026. */

import com.uprfvx.romio.gamedata.Trainer;
import java.security.MessageDigest;
import java.util.*;

/** Verified English Red/Blue cap hooks. Native stat EXP remains before the capped EXP-award guard. */
final class Gen1HardLevelCapPatch {
    private Gen1HardLevelCapPatch() { }

    private static final byte[] VECTORS = HexFormat.of().parseHex("c3ca3f0000000000f5cda63f57f1c900f5cda63f57fa62daba380157f1c90000");
    private static final byte[] HELPERS = HexFormat.of().parseHex("c5d5e5faa2d5a7201421be00060d5e2356231a4f2aa14e2328050520f10e6479e1d1c1c9c547cda63f4f78b93801bfc1c9");
    private static final byte[] GUARD = HexFormat.of().parseHex("f5e5d5210700197edfd1e12005f1e1c33654f1fa08d0c9");
    record Edit(int offset, byte[] bytes) { }
    record Program(List<Edit> edits, List<Integer> levels, boolean repairedLevelOne) { }

    static boolean verified(byte[] rom) {
        try {
            if (rom == null || rom.length < 0x100000) return false;
            String title = new String(rom, 0x134, 12, java.nio.charset.StandardCharsets.US_ASCII);
            if (!title.startsWith("POKEMON RED") && !title.startsWith("POKEMON BLUE")) return false;
            if (!digest(rom, 0x5524f, 0x250, "8f5c28cbf281a15073355be7b693e77f28e6de12bf64b34d1e7d3c61e044e105")
                    || !digest(rom, 0xde83, 0x80, "299641d63437b1d7e2cdd62abd6277d44923674bd4f6dfb7b91899b20a6fa02d")
                    || !digest(rom, 0x562e1, 0x34, "f9e0af23bb513132c6a7a66207dcefe4438545f6c7ae234e9739ad8dc10515c7")
                    || !digest(rom, 0x58f43, 0x140, "4ba2f509c5dab52c18175381ac9b70a81b78da2ce82e0bace81b582c67238972")) return false;
            for (int start : new int[]{0x18,0x20,0x28,0x30}) {
                if ((rom[start] & 255) != 255 || !zeros(rom, start + 1, 7)) return false;
            }
            return zeros(rom, 0xbe, 52) && zeros(rom, 0x3fa6, HELPERS.length) && zeros(rom, 0x56a4b, GUARD.length);
        } catch (Exception malformed) { return false; }
    }

    static Program program(List<Trainer> trainers) {
        byte[] table = new byte[52];
        List<Integer> levels = new ArrayList<>();
        boolean repaired = false;
        for (int i = 0; i < 13; i++) {
            String tag = i < 8 ? "GYM" + (i + 1) + "-LEADER" : i < 12 ? "ELITE" + (i - 7) : "RIVAL8-";
            int level = 0;
            for (Trainer trainer : trainers) {
                String actual = trainer.getTag();
                if (actual != null && (i == 12 ? actual.startsWith(tag) : actual.equals(tag)))
                    level = Math.max(level, trainer.getHighestLevel());
            }
            if (level < 1) throw new IllegalArgumentException("No final cap team for " + tag);
            // Gen 1 growth formulas underflow at level 1. Two is the closest verified safe cap.
            repaired |= level == 1;
            level = Math.clamp(level, 2, 100);
            levels.add(level);
            int address = i < 8 ? 0xd356 : 0xd863 + i - 8;
            table[i * 4] = (byte) address; table[i * 4 + 1] = (byte) (address >> 8);
            table[i * 4 + 2] = (byte) (i < 8 ? 1 << i : 2); table[i * 4 + 3] = (byte) level;
        }
        List<Edit> edits = List.of(new Edit(0x18, VECTORS.clone()), new Edit(0xbe, table),
                new Edit(0x3fa6, HELPERS.clone()), new Edit(0x56a4b, GUARD.clone()),
                new Edit(0x552a6, HexFormat.of().parseHex("cd4b6a")),
                new Edit(0xde89, new byte[]{(byte)0xdf,0}), new Edit(0x562f9, new byte[]{(byte)0xdf,0}),
                new Edit(0x5530b, new byte[]{(byte)0xe7,0}), new Edit(0x562fd, new byte[]{(byte)0xef,0}),
                new Edit(0x56313, new byte[]{(byte)0xef,0}));
        return new Program(edits, List.copyOf(levels), repaired);
    }

    static void write(byte[] rom, Program program) {
        if (!verified(rom)) throw new IllegalArgumentException("Gen 1 code or insertion space is not verified");
        for (Edit edit : program.edits()) System.arraycopy(edit.bytes(), 0, rom, edit.offset(), edit.bytes().length);
    }
    private static boolean zeros(byte[] bytes, int offset, int count) {
        for (int i = offset; i < offset + count; i++) if (bytes[i] != 0) return false;
        return true;
    }
    private static boolean digest(byte[] rom, int offset, int size, String expected) throws Exception {
        var sha = MessageDigest.getInstance("SHA-256"); sha.update(rom, offset, size);
        return HexFormat.of().formatHex(sha.digest()).equals(expected);
    }
}
