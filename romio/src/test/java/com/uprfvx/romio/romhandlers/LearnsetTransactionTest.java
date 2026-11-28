package com.uprfvx.romio.romhandlers;

import com.uprfvx.romio.gamedata.MoveLearnt;
import com.uprfvx.romio.gbspace.BankDividedFreedSpace;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LearnsetTransactionTest {
    @Test
    void delayedSerializationFailureRestoresRomPointersAllocatorAndMap() {
        var rom = new Gen2RomHandler() {
            final BankDividedFreedSpace space = new BankDividedFreedSpace(32, 2, new int[]{1});
            { rom = new byte[64]; space.free(32, 10); }
            @Override protected BankDividedFreedSpace getFreedSpace() { return space; }
            @Override protected void flushExpandedLearnsets() {
                rom[0] = 99;
                space.findAndUnfreeInBank(4, 1);
                throw new IllegalStateException("Bank full");
            }
            byte[] bytes() { return rom.clone(); }
        };
        var before = Map.of(1, List.of(new MoveLearnt(1, 1)));
        rom.setMovesLearnt(before);
        var result = rom.trySetMovesLearnt(Map.of(1, List.of(new MoveLearnt(2, 10))));
        assertFalse(result.applied());
        assertArrayEquals(new byte[64], rom.bytes());
        assertSame(before, rom.getMovesLearnt());
        assertEquals(32, rom.space.findAndUnfreeInBank(10, 1));
    }
}
