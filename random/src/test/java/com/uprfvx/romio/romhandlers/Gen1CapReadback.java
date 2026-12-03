package com.uprfvx.romio.romhandlers;

import java.nio.file.*;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

public final class Gen1CapReadback {
    private Gen1CapReadback() { }
    public static void verifyTrades(Path input, Path output) throws Exception {
        var plan = GbAnySpeciesTradePatch.inspect(Files.readAllBytes(input),1);
        assertNotNull(plan);
        byte[] saved = Files.readAllBytes(output);
        assertEquals(0xbf,saved[plan.check()+7] & 255,"Native acceptance compares selected species with itself");
        assertEquals(plan.selectedAddress(),(saved[plan.transfer()+4] & 255) | (saved[plan.transfer()+5] & 255) << 8,
                "Native animation uses the actual offered species");
    }
    public static void verify(RomHandler rom, Path output) throws Exception {
        byte[] saved = Files.readAllBytes(output);
        var program = Gen1HardLevelCapPatch.program(rom.getTrainers());
        for (var edit : program.edits()) assertArrayEquals(edit.bytes(),
                Arrays.copyOfRange(saved, edit.offset(), edit.offset() + edit.bytes().length),
                "Saved cap edit at " + Integer.toHexString(edit.offset()));
        assertFalse(Gen1HardLevelCapPatch.verified(saved), "Original patch sites were replaced");
    }
}
