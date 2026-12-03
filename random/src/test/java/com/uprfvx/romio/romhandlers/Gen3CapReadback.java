package com.uprfvx.romio.romhandlers;

import java.nio.file.*;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

/** Physical saved-ROM checks, separate from machine-code execution probes. */
public final class Gen3CapReadback {
    private Gen3CapReadback() { }
    public static void verifyUnpatched(Path output) throws Exception {
        assertTrue(Gen3HardLevelCapPatch.verified(Files.readAllBytes(output)));
    }
    public static void verify(RomHandler rom, Path output) throws Exception {
        byte[] saved = Files.readAllBytes(output);
        var layout = Gen3HardLevelCapPatch.profile(saved);
        assertNotNull(layout);
        assertEquals(0x47184b00, word(saved, layout.get()));
        assertEquals(0x47184b00, word(saved, layout.set()));
        assertEquals(0x47184b00, word(saved, layout.daycareLevel()));
        int target = word(saved, layout.get() + 4) - 0x08000001;
        assertTrue(target >= 0 && target + Gen3HardLevelCapPatch.size() <= saved.length);
        assertEquals(0x08000001 + target + 0x2a, word(saved, layout.set() + 4));
        assertEquals(0x08000001 + target + 0x184, word(saved, layout.daycareLevel() + 4));
        var expected = Gen3HardLevelCapPatch.program(rom.getTrainers(), layout);
        assertArrayEquals(expected.bytes(), Arrays.copyOfRange(saved, target, target + Gen3HardLevelCapPatch.size()));
    }
    private static int word(byte[] data, int p) {
        return (data[p] & 255) | (data[p + 1] & 255) << 8 | (data[p + 2] & 255) << 16 | data[p + 3] << 24;
    }
}
