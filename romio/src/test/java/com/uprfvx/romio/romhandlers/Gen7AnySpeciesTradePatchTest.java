package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class Gen7AnySpeciesTradePatchTest {
    private void put(byte[] data, int p, int word) {
        for (int i = 0; i < 4; i++) data[p + i] = (byte) (word >>> (i * 8));
    }
    private void bytes(byte[] data, int p, String hex) {
        byte[] value = HexFormat.of().parseHex(hex);
        System.arraycopy(value, 0, data, p, value.length);
    }
    private byte[] nativeCode() {
        byte[] code = new byte[2048];
        byte[] name = "CallBoxFieldTrade\0".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(name, 0, code, 0x300, name.length);
        put(code, 0x501, 0x100300); put(code, 0x505, 0x100100);
        bytes(code, 0x100, "f8432de90080a0e1d400c1e1ff7001e27060ffe6");
        bytes(code, 0x16c, "0030a0e30720a0e10610a0e10900a0e1");
        put(code, 0x17c, 0xeb00011f);
        bytes(code, 0x668, "0100a0e3b655c4e15a00c4e55860c4e55970c4e5f081bde8");
        return code;
    }

    @Test
    void removesOnlyTheTradeSelectorFilterAndLeavesOtherCodeUntouched() {
        byte[] code = nativeCode();
        var plan = Gen7AnySpeciesTradePatch.plan(code);
        assertNotNull(plan);
        assertEquals(0x17c, plan.filterCall());
        byte[] expected = code.clone(); put(expected, 0x17c, 0xe1a00000);
        assertArrayEquals(expected, plan.apply(code));
        assertArrayEquals(nativeCode(), code);
        byte[] modified = nativeCode(); modified[0x668] ^= 1;
        assertNull(Gen7AnySpeciesTradePatch.plan(modified));
        assertFalse(Gen7AnySpeciesTradePatch.verifiedScript(new byte[12]));
    }

    @Test
    void clearsEveryOfferRestrictionWithoutChangingAnyRewardOrTrainerBytes() {
        byte[] before = new byte[0x34 * 3]; new Random(3).nextBytes(before);
        byte[] saved = Gen7AnySpeciesTradePatch.anyOffers(before);
        for (int p = 0; p < before.length; p += 0x34) {
            assertArrayEquals(Arrays.copyOfRange(before, p, p + 0x2c), Arrays.copyOfRange(saved, p, p + 0x2c));
            assertArrayEquals(HexFormat.of().parseHex("000003ffffffffff"), Arrays.copyOfRange(saved, p + 0x2c, p + 0x34));
        }
        assertArrayEquals(saved, Gen7AnySpeciesTradePatch.anyOffers(saved));
        assertThrows(IllegalArgumentException.class, () -> Gen7AnySpeciesTradePatch.anyOffers(new byte[0x35]));
    }
}
