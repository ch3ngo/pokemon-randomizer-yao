package com.uprfvx.romio.romhandlers;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 28/11/2026. */

import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.gamedata.Trainer;
import com.uprfvx.romio.gamedata.TrainerPokemon;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class Gen4HardLevelCapPatchTest {

    private static List<Trainer> mockTrainers(int[] bossIds, int[] levels) {
        List<Trainer> list = new ArrayList<>();
        for (int i = 0; i < bossIds.length; i++) {
            Trainer t = new Trainer();
            t.setIndex(bossIds[i]);
            TrainerPokemon tp = new TrainerPokemon(new Species(25), levels[i]);
            t.getPokemon().add(tp);
            list.add(t);
        }
        return list;
    }

    @Test
    void thumbBlRoundTripAcrossArm9AndOverlaysToItcm() {
        byte[] buf = new byte[16];
        // From Battle overlay (0x02245AE0) to ITCM (0x01FF8860)
        Gen4HardLevelCapPatch.writeBl(buf, 4, 0x02245ADC, 0x01FF8860);
        assertEquals(0x01FF8860, Gen4HardLevelCapPatch.decodeBl(buf, 4, 0x02245ADC));

        // From ARM9 (0x0208FEE6) to ITCM (0x01FF8800)
        Gen4HardLevelCapPatch.writeBl(buf, 8, 0x0208FEDE, 0x01FF8800);
        assertEquals(0x01FF8800, Gen4HardLevelCapPatch.decodeBl(buf, 8, 0x0208FEDE));

        // Out of +-4 MB range must fail cleanly
        assertThrows(IllegalArgumentException.class,
                () -> Gen4HardLevelCapPatch.writeBl(buf, 0, 0x02400000, 0x01FF8000));
    }

    @Test
    void platinumCapTableUsesFantinaBit4AndDetectsDescendingCaps() {
        int[] platBosses = {0xF6, 0x13B, 0x13E, 0x13D, 0x13C, 0xFA, 0x13F, 0x140, 0x105, 0x106, 0x107, 0x108, 0x10B};
        int[] levels = {14, 22, 26, 32, 30, 41, 44, 50, 53, 55, 57, 59, 62}; // Gym 5 (30) < Gym 4 (32)
        var prog = Gen4HardLevelCapPatch.program(mockTrainers(platBosses, levels), Gen4HardLevelCapPatch.PLATINUM_EN);

        assertEquals(352, prog.bytes().length);
        assertTrue(prog.descendingCaps());
        assertEquals(List.of(14, 22, 26, 32, 30, 41, 44, 50, 53, 55, 57, 59, 62), prog.levels());

        byte[] b = prog.bytes();
        // Gym 3 (index 2) = Fantina = Relic Badge (bit 4), cap 26
        int offGym3 = Gen4HardLevelCapPatch.CAP_TABLE_OFFSET + 2 * 4;
        assertEquals(0, (b[offGym3] & 0xFF) | ((b[offGym3 + 1] & 0xFF) << 8));
        assertEquals(4, b[offGym3 + 2] & 0xFF);
        assertEquals(26, b[offGym3 + 3] & 0xFF);

        // E4 #1 (index 8) = Aaron = flag 0xB0, cap 53
        int offE4 = Gen4HardLevelCapPatch.CAP_TABLE_OFFSET + 8 * 4;
        assertEquals(0xB0, (b[offE4] & 0xFF) | ((b[offE4 + 1] & 0xFF) << 8));
        assertEquals(53, b[offE4 + 3] & 0xFF);

        // Champion (index 12) = Cynthia = SYSFLAG_GAME_CLEAR (0x964), cap 62
        int offChamp = Gen4HardLevelCapPatch.CAP_TABLE_OFFSET + 12 * 4;
        assertEquals(0x964, (b[offChamp] & 0xFF) | ((b[offChamp + 1] & 0xFF) << 8));
        assertEquals(62, b[offChamp + 3] & 0xFF);
    }

    @Test
    void unknownRomCodeIsRejectedWithoutCrashing() {
        var avail = Gen4HardLevelCapPatch.check(new byte[1024], new Gen4HardLevelCapPatch.Memory() {
            @Override public String romCode() { return "ADAE"; }
            @Override public int arm9Base() { return 0x02000000; }
            @Override public int itcmRamAddress(int arm9Offset) { return 0x01FF8000; }
            @Override public int overlayBase(int overlayNum) { return 0x02200000; }
            @Override public byte[] readOverlay(int overlayNum) { return new byte[0]; }
            @Override public void writeOverlay(int overlayNum, byte[] data) { }
        });
        assertFalse(avail.available());
        assertTrue(avail.reason().contains("SoulSilver and Platinum"));
    }
}
