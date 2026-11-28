package com.uprfvx.romio.gbspace;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class FreedSpaceClaimTest {
    @Test
    void claimedCodeCannotBeReallocatedAndRollbackRestoresTheOriginalRange() {
        var space = new FreedSpace(); space.free(100,100);
        var checkpoint = space.snapshot(); space.claim(125,50);
        assertEquals(List.of(new FreedSpace.Range(100,25),new FreedSpace.Range(175,25)),space.snapshot());
        assertEquals(100,space.findAndUnfree(25)); assertEquals(175,space.findAndUnfree(25));
        assertEquals(-1,space.findAndUnfree(1));
        space.restore(checkpoint); assertEquals(100,space.findAndUnfree(100));
    }
    @Test
    void claimsRemoveOnlyOverlappingFreedBytesAndKeepBankReservations() {
        var space = new BankDividedFreedSpace(100,3,new int[]{1});
        space.free(10,20); space.free(110,20); space.free(210,20);
        space.claim(20,200);
        assertEquals(List.of(new FreedSpace.Range(10,10),new FreedSpace.Range(220,10)),space.snapshot());
        space.free(140,10);
        assertEquals(10,space.findAndUnfree(10)); assertEquals(220,space.findAndUnfree(10));
        assertEquals(-1,space.findAndUnfree(10)); assertEquals(140,space.findAndUnfreeInBank(10,1));
        assertThrows(IllegalArgumentException.class, () -> space.claim(-1,10));
    }
}
