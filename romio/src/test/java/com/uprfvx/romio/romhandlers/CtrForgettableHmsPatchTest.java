package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** Synthetic code.bin and CRO data shaped like X/Y and ORAS (see {@link CtrForgettableHmsPatch}). */
public class CtrForgettableHmsPatchTest {

    private static final int FUNCTION = 0x40;      // offset of the HM check in the fake code.bin
    private static final int TM_TABLE = 0x200;     // offset of the fake TM/HM table
    private static final int SEG = 0x100;          // CRO code segment start (file offset)
    private static final int STUB = SEG;           // import stub at the start of the segment
    private static final int CALL = SEG + 0x10;    // the call site

    private static void put(byte[] data, int offset, int value) {
        ByteBuffer.wrap(data, offset, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(value);
    }

    private static int get(byte[] data, int offset) {
        return ByteBuffer.wrap(data, offset, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
    }

    private static byte[] code(int[] function, boolean twice) {
        byte[] code = new byte[0x400];
        for (int i = 0; i < function.length; i++) {
            put(code, FUNCTION + 4 * i, function[i]);
            if (twice) {
                put(code, 0x300 + 4 * i, function[i]);
            }
        }
        // ORAS literal: the TM/HM table address
        put(code, FUNCTION + 4 * function.length, CtrForgettableHmsPatch.CODE_BASE + TM_TABLE);
        return code;
    }

    private static byte[] cro(boolean withCompare, boolean relocateCall) {
        byte[] d = new byte[0x400];
        d[0x80] = 'C';
        d[0x81] = 'R';
        d[0x82] = 'O';
        d[0x83] = '0';
        // segment table: one code segment
        put(d, 0xC8, 0x300);
        put(d, 0xCC, 1);
        put(d, 0x300, SEG);
        put(d, 0x304, 0x80);
        put(d, 0x308, 0);
        // import module table: "|static|" with one anonymous import
        put(d, 0xF0, 0x320);
        put(d, 0xF4, 1);
        put(d, 0x320, 0x3C0);                      // name
        put(d, 0x32C, 0x350);                      // anonymous head
        put(d, 0x330, 1);                          // anonymous count
        byte[] name = "|static|".getBytes(StandardCharsets.ISO_8859_1);
        System.arraycopy(name, 0, d, 0x3C0, name.length);
        put(d, 0x350, FUNCTION << 4);              // static segment 0, offset of the function
        put(d, 0x354, 0x360);                      // patch batch
        put(d, 0x360, ((STUB + 4 - SEG) << 4));    // patch target: the stub's word
        d[0x364] = 2;                              // R_ARM_ABS32
        d[0x365] = 1;                              // last
        // import patches table (the same single patch) and relocations
        put(d, 0xF8, 0x360);
        put(d, 0xFC, 1);
        put(d, 0x128, 0x380);
        put(d, 0x12C, relocateCall ? 1 : 0);
        put(d, 0x380, (CALL - SEG) << 4);
        d[0x384] = 2;
        // code: stub, then "bl stub; cmp r0, #0"
        put(d, STUB, CtrForgettableHmsPatch.IMPORT_STUB);
        int imm = (STUB - (CALL + 8)) >> 2;
        put(d, CALL, 0xEB000000 | (imm & 0xFFFFFF));
        put(d, CALL + 4, withCompare ? CtrForgettableHmsPatch.CMP_R0_0 : 0xE3500001);
        return d;
    }

    @Test
    public void xyFunctionIsFoundAndCallsArePatched() {
        byte[] learn = cro(true, false);
        byte[] battle = cro(true, false);
        CtrForgettableHmsPatch.Check check = CtrForgettableHmsPatch.check(
                code(CtrForgettableHmsPatch.IS_HM_XY, false), -1, learn, battle);
        assertTrue(check.ok(), check.reason());
        assertEquals(CtrForgettableHmsPatch.CODE_BASE + FUNCTION, check.plan().functionAddress());
        byte[] learnBefore = learn.clone();
        CtrForgettableHmsPatch.apply(check.plan(), learn, battle);
        assertEquals(CtrForgettableHmsPatch.MOV_R0_0, get(learn, CALL));
        assertEquals(CtrForgettableHmsPatch.MOV_R0_0, get(battle, CALL));
        for (int i = 0; i < learn.length; i++) {
            if (i < CALL || i >= CALL + 4) {
                assertEquals(learnBefore[i], learn[i], "only the call changes, offset " + i);
            }
        }
    }

    @Test
    public void orasFunctionNeedsItsTablePointer() {
        byte[] code = code(CtrForgettableHmsPatch.IS_HM_ORAS, false);
        assertTrue(CtrForgettableHmsPatch.check(code, TM_TABLE, cro(true, false), cro(true, false)).ok());
        assertFalse(CtrForgettableHmsPatch.check(code, TM_TABLE + 2, cro(true, false), cro(true, false)).ok());
        assertFalse(CtrForgettableHmsPatch.check(code, -1, cro(true, false), cro(true, false)).ok());
    }

    @Test
    public void anythingUnexpectedMeansNoPatch() {
        byte[] code = code(CtrForgettableHmsPatch.IS_HM_XY, false);
        assertFalse(CtrForgettableHmsPatch.check(code(CtrForgettableHmsPatch.IS_HM_XY, true), -1,
                cro(true, false), cro(true, false)).ok(), "function found twice");
        assertFalse(CtrForgettableHmsPatch.check(code, -1, cro(false, false), cro(true, false)).ok(),
                "call not followed by cmp r0, #0");
        assertFalse(CtrForgettableHmsPatch.check(code, -1, cro(true, true), cro(true, false)).ok(),
                "call rewritten by a relocation");
        assertFalse(CtrForgettableHmsPatch.check(code, -1, new byte[0x400], cro(true, false)).ok(),
                "not a CRO");
        assertFalse(CtrForgettableHmsPatch.check(new byte[0x400], -1, cro(true, false), cro(true, false)).ok(),
                "no function");
        assertFalse(CtrForgettableHmsPatch.check(code, -1, null, cro(true, false)).ok(), "missing file");
    }
}
