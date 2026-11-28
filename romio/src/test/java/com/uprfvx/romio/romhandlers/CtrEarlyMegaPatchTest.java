package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CtrEarlyMegaPatchTest {
    private void put(byte[] data, int p, int word) {
        for (int i = 0; i < 4; i++) data[p + i] = (byte) (word >>> (i * 8));
    }

    private byte[] battle() {
        byte[] data = new byte[1024];
        put(data, 0x80, 0x304f5243);
        put(data, 0xc8, 0x140); put(data, 0xcc, 1);
        put(data, 0x140, 0x180); put(data, 0x144, 0x180); put(data, 0x148, 0);
        put(data, 0x100, 0x300); put(data, 0x104, 1);
        put(data, 0x300, 0x340); put(data, 0x304, 0x320);
        byte[] name = "_ZNK8Savedata8MyStatus11HasMegaRingEv".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(name, 0, data, 0x340, name.length);
        put(data, 0xf8, 0x320); put(data, 0xfc, 1);
        put(data, 0x320, 0x440); data[0x324] = 2; data[0x325] = 1;
        put(data, 0x1c0, 0xe51ff004);
        // bl 0x1c0; cmp r0, #0
        put(data, 0x200, 0xebffffee); put(data, 0x204, 0xe3500000);
        return data;
    }

    @Test
    void resolvesTheImportAndPatchesOnlyItsCallLeavingRelocationsAndInputIntact() {
        byte[] before = battle();
        var plan = CtrEarlyMegaPatch.plan(before, null, null, 7, 1);
        assertNotNull(plan);
        assertEquals(List.of(0x200), plan.calls());
        byte[] expected = before.clone(); put(expected, 0x200, 0xe3a00001);
        assertArrayEquals(expected, plan.apply(before));
        assertArrayEquals(battle(), before);
    }

    @Test
    void refusesMissingChecksAndMalformedRelocationsWithoutGuessing() {
        assertNull(CtrEarlyMegaPatch.plan(battle(), null, null, 7, 2));
        byte[] foreign = battle(); foreign[0x340] = 'X';
        assertNull(CtrEarlyMegaPatch.plan(foreign, null, null, 7, 1));
        byte[] addend = battle(); put(addend, 0x328, 4);
        assertNull(CtrEarlyMegaPatch.plan(addend, null, null, 7, 1));
        byte[] truncated = Arrays.copyOf(battle(), 800);
        assertNull(CtrEarlyMegaPatch.plan(truncated, null, null, 7, 1));
        byte[] relocated = battle(); put(relocated, 0x304, 0x324);
        assertNull(CtrEarlyMegaPatch.plan(relocated, null, null, 7, 1));
        byte[] differentUse = battle(); put(differentUse, 0x204, 0xe3500001);
        assertNull(CtrEarlyMegaPatch.plan(differentUse, null, null, 7, 1));
    }
}
