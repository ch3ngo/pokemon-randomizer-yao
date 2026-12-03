package com.uprfvx.romio.romhandlers;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 23/10/2026. */

import com.uprfvx.romio.gamedata.Trainer;
import java.security.MessageDigest;
import java.util.*;

/** Verified English Crystal cap hooks. Native stat EXP remains before the capped EXP-award guard. */
final class Gen2HardLevelCapPatch {
    private Gen2HardLevelCapPatch() { }

    private static final byte[] VECTORS = HexFormat.of().parseHex("c3da3f0000000000f5cdb53f57f1c900");
    private static final byte[] HELPERS = HexFormat.of().parseHex("c5d5e5fa7adacb67201421be00060d5e2356231a4f2aa14e2328050520f10e6479e1d1c1c9c547cdb53f4f78b93801bfc1c9");
    private static final byte[] GUARD = HexFormat.of().parseHex("f5e5d5210a00197edfd1e12006f1e1c1c3b970f1afe0b4c9");
    private static final byte[] DAYCARE = HexFormat.of().parseHex("fa2bdf1803fa64dfc5f547cdb53fb8300178477ab8380150f1c1c9");
    record Edit(int offset, byte[] bytes) { }
    record Program(List<Edit> edits, List<Integer> levels, boolean repairedLevelOne) { }

    static boolean verified(byte[] rom) {
        try {
            if (rom == null || rom.length < 0x100000) return false;
            String title = new String(rom, 0x134, 10, java.nio.charset.StandardCharsets.US_ASCII);
            if (!title.equals("PM_CRYSTAL")) return false;
            if (!digest(rom, 0x3ee3b, 0x450, "ebc96f5b1580e1c27ab13cef3c084d825352589ffb358c9ef127f03acb41c296")
                    || !digest(rom, 0xef14, 0x100, "7c78bf252e40b74d6e781f55fce0facc680b8a25c79df1722b1d8535ab0c5e54")
                    || !digest(rom, 0xe698, 0x36, "6f995d08d5861015ea32d61a79d581a37406d2806d59aaadbe65c35c3cd52c94")
                    || !digest(rom, 0x54e1b, 0x10f, "9a9ff20f205a02fec9c879640ba0067bd710ec93e30bf7e145eb40f767fe1de7")) return false;
            for (int start : new int[]{0x18,0x20}) {
                if ((rom[start] & 255) != 255 || !zeros(rom, start + 1, 7)) return false;
            }
            return zeros(rom, 0xbe, 52) && zeros(rom, 0x3fb5, HELPERS.length) && zeros(rom, 0x3fe86, GUARD.length) && zeros(rom, 0xfa0b, DAYCARE.length);
        } catch (Exception malformed) { return false; }
    }

    static Program program(List<Trainer> trainers) {
        byte[] table = new byte[52];
        List<Integer> levels = new ArrayList<>();
        boolean repaired = false;
        for (int i = 0; i < 13; i++) {
            String tag = i < 8 ? "GYM" + (i + 1) + "-LEADER" : i < 12 ? "ELITE" + (i - 7) : "CHAMPION";
            int level = 0;
            for (Trainer trainer : trainers) {
                String actual = trainer.getTag();
                if (actual != null && actual.equals(tag))
                    level = Math.max(level, trainer.getHighestLevel());
            }
            if (level < 1) throw new IllegalArgumentException("No final cap team for " + tag);
            // Gen 2 growth formulas underflow at level 1. Two is the closest verified safe cap.
            repaired |= level == 1;
            level = Math.clamp(level, 2, 100);
            levels.add(level);
            int address = i < 8 ? 0xd857 : 0xdb29;
            table[i * 4] = (byte) address; table[i * 4 + 1] = (byte) (address >> 8);
            table[i * 4 + 2] = (byte) (i < 8 ? 1 << i : 1 << (i - 8)); table[i * 4 + 3] = (byte) level;
        }
        List<Edit> edits = List.of(new Edit(0x18, VECTORS.clone()), new Edit(0xbe, table),
                new Edit(0x3fb5, HELPERS.clone()), new Edit(0x3fe86, GUARD.clone()), new Edit(0xfa0b, DAYCARE.clone()),
                new Edit(0x3eeae, HexFormat.of().parseHex("cd867e")),
                new Edit(0xef25, HexFormat.of().parseHex("df00")),
                new Edit(0x3ef4f, HexFormat.of().parseHex("e700")), new Edit(0x3f186, HexFormat.of().parseHex("e700")),
                new Edit(0xe6aa, HexFormat.of().parseHex("cd0b7a")), new Edit(0xe6c5, HexFormat.of().parseHex("cd107a")));
        return new Program(edits, List.copyOf(levels), repaired);
    }

    static void write(byte[] rom, Program program) {
        if (!verified(rom)) throw new IllegalArgumentException("Gen 2 code or insertion space is not verified");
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
