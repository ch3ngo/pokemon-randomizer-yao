package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AnySpeciesTradePatchTest {
    @Test void gbaAcceptsDifferentSpeciesButRetainsEggRejectionAndBranchTarget() {
        byte[] script = {0x22, 0x0D, (byte)0x80, 9, (byte)0x80, 6, 5, 12, 0, 0, 8, 0, 2};
        var sites = AnySpeciesTradePatch.gbaSites(script);
        assertEquals(List.of(0), sites);
        byte[] original = script.clone();
        AnySpeciesTradePatch.applyGba(script, sites);
        for (int species : new int[]{1, 25, 150, 386}) assertFalse(rejectedGba(script, species));
        assertTrue(rejectedGba(script, 0), "The native getter returns zero for an egg");
        assertArrayEquals(java.util.Arrays.copyOfRange(original,7,script.length),
                java.util.Arrays.copyOfRange(script,7,script.length), "Branch destination and next commands stay identical");
    }

    private boolean rejectedGba(byte[] script, int selected) {
        assertEquals(0x21, script[0]);
        assertEquals(6, script[5]);
        assertEquals(1, script[6]);
        return selected == AnySpeciesTradePatch.word(script,3);
    }

    @Test void malformedBranchDestinationsDoNotMatch() {
        byte[] script = {0x22, 0x0D, (byte)0x80, 9, (byte)0x80, 6, 5, 0, 0, 0, 9, 0, 2};
        assertTrue(AnySpeciesTradePatch.gbaSites(script).isEmpty());
    }

    @Test void dsPreservesCancellationAndTradeCompletionWithNonzeroSpeciesGuard() {
        byte[] script = new byte[30];
        put(script,0,472);put(script,2,0x800C);put(script,4,18);put(script,6,0x8005);
        put(script,8,0x800C);put(script,10,28);script[12]=5;script[13]=6;
        put(script,17,473);put(script,19,0x8004);put(script,21,474);
        var sites = AnySpeciesTradePatch.dsSites(script,472,473);
        assertEquals(List.of(0),sites);
        byte[] original=script.clone();
        AnySpeciesTradePatch.applyDs(script,sites);
        assertEquals(17,AnySpeciesTradePatch.word(script,4));
        assertEquals(0,AnySpeciesTradePatch.word(script,8));
        assertEquals(1,script[12]);
        assertArrayEquals(java.util.Arrays.copyOfRange(original,13,script.length),java.util.Arrays.copyOfRange(script,13,script.length));
    }
    private void put(byte[] data,int at,int value){data[at]=(byte)value;data[at+1]=(byte)(value>>>8);}
}
