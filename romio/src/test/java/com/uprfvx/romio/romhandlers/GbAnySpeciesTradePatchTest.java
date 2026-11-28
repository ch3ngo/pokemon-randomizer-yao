package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class GbAnySpeciesTradePatchTest {
    private byte[] crystalRoutine() {
        byte[] data = new byte[256];
        byte[] check = {0x1e, 1, (byte)0xcd, 0x34, 0x45, (byte)0xfa, 8, (byte)0xd1,
                (byte)0xbe, 0x3e, 2, 0x20, 50, (byte)0xcd, 0x56, 0x45, 0x3e, 2, 0x38, 43, 6, 1};
        byte[] transfer = {0x1e, 1, (byte)0xcd, 0x34, 0x45, 0x7e, (byte)0xea, 0x20, (byte)0xd1,
                0x1e, 2, (byte)0xcd, 0x34, 0x45, 0x7e, (byte)0xea};
        System.arraycopy(check, 0, data, 32, check.length);
        System.arraycopy(transfer, 0, data, 96, transfer.length);
        return data;
    }

    @Test
    void crystalAcceptsEverySpeciesButEggsAndKeepsTheNativeRejectionTarget() {
        byte[] data = crystalRoutine();
        var plan = GbAnySpeciesTradePatch.inspect(data, 2);
        assertNotNull(plan);
        byte[] before = data.clone();
        GbAnySpeciesTradePatch.apply(data, plan);
        for (int species : new int[]{1, 25, 152, 251}) assertTrue(accepts(data, plan.check(), species));
        assertFalse(accepts(data, plan.check(), 253));
        assertEquals(before[44], data[44], "The relative rejection target stays in the same place");
        assertArrayEquals(Arrays.copyOfRange(before, 54, 96), Arrays.copyOfRange(data, 54, 96),
                "Completion/cancellation code outside the guarded check must stay unchanged");
        assertArrayEquals(new byte[]{(byte)0xfa, 8, (byte)0xd1, 0, 0, 0}, Arrays.copyOfRange(data, 96, 102),
                "The animation uses the selected species, not the originally requested one");
    }

    // Execute just the actual LR35902 instructions in the patched guard, including carry-sensitive rejection.
    private boolean accepts(byte[] code, int start, int selectedSpecies) {
        int pc = start, a = 0;
        boolean zero = false, carry = false;
        while (pc < start + 20) {
            int op = code[pc++] & 255;
            switch (op) {
                case 0 -> { }
                case 0xfa -> { a = selectedSpecies; pc += 2; }
                case 0xfe -> { int value = code[pc++] & 255; zero = a == value; carry = a < value; }
                case 0x3e -> a = code[pc++] & 255;
                case 0xaf -> { a = 0; zero = true; carry = false; }
                case 0x28 -> { pc++; if (zero) return false; }
                case 0x38 -> { pc++; if (carry) return false; }
                default -> throw new AssertionError("Unexpected opcode " + op);
            }
        }
        return true;
    }

    @Test
    void ambiguousAndTruncatedCodeIsNotPatched() {
        byte[] original = crystalRoutine();
        byte[] ambiguous = new byte[512];
        System.arraycopy(original, 0, ambiguous, 0, 256);
        System.arraycopy(original, 0, ambiguous, 256, 256);
        assertNull(GbAnySpeciesTradePatch.inspect(ambiguous, 2));
        assertNull(GbAnySpeciesTradePatch.inspect(Arrays.copyOf(original, 45), 2));
    }

    @Test
    void genOneKeepsRewardInstructionsAndUsesTheActualOfferedSpeciesForAnimation() {
        byte[] data = new byte[256];
        byte[] check = {(byte)0xfa, 0x20, (byte)0xd0, 0x47, (byte)0xfa, 0x30, (byte)0xd0,
                (byte)0xb8, 0x3e, 2, 0x20, 20, (byte)0xfa, 0x40, (byte)0xd0, 0x21, 0x50, (byte)0xd0, 1};
        byte[] transfer = {0x21, 0x60, (byte)0xd0, (byte)0xfa, 0x20, (byte)0xd0, 0x22,
                (byte)0xfa, 0x70, (byte)0xd0, 0x77, 0x21};
        System.arraycopy(check, 0, data, 32, check.length);
        System.arraycopy(transfer, 0, data, 96, transfer.length);
        var plan = GbAnySpeciesTradePatch.inspect(data, 1);
        assertNotNull(plan);
        GbAnySpeciesTradePatch.apply(data, plan);
        assertEquals(0xbf, data[39] & 255);
        assertEquals(0x30, data[100] & 255);
        assertArrayEquals(Arrays.copyOfRange(transfer, 6, transfer.length), Arrays.copyOfRange(data, 102, 108));
    }
}
