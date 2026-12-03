package com.uprfvx.romio.romhandlers;

import java.nio.file.*;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

public final class Gen2CapReadback {
    private Gen2CapReadback() { }
    public static void verify(RomHandler rom, Path output) throws Exception {
        byte[] saved = Files.readAllBytes(output);
        var program = Gen2HardLevelCapPatch.program(rom.getTrainers());
        for (var edit : program.edits()) assertArrayEquals(edit.bytes(),
                Arrays.copyOfRange(saved, edit.offset(), edit.offset() + edit.bytes().length),
                "Saved cap edit at " + Integer.toHexString(edit.offset()));
        assertFalse(Gen2HardLevelCapPatch.verified(saved), "Original patch sites were replaced");
    }
}
