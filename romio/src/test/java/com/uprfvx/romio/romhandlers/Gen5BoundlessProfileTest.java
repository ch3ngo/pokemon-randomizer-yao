package com.uprfvx.romio.romhandlers;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 03/12/2026. */

import com.uprfvx.romio.gamedata.Effectiveness;
import com.uprfvx.romio.gamedata.Type;
import com.uprfvx.romio.gamedata.TypeTable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Gen5BoundlessProfileTest {

    @Test
    void abilitySplitCodecRoundTripsLowAndHighBytesWithoutTouchingTms() {
        byte[] personal = new byte[76];
        // Fill retail TM bytes 0x28..0x34 with 0xFF (Mew)
        for (int i = 0x28; i <= 0x34; i++) personal[i] = (byte) 0xFF;

        // Write abilities: 65 (Overgrow), 289 (Hadron Engine = 0x121), 307 (Poison Puppeteer = 0x133)
        Gen5BoundlessProfile.writeAbility(personal, 0, 65);
        Gen5BoundlessProfile.writeAbility(personal, 1, 289);
        Gen5BoundlessProfile.writeAbility(personal, 2, 307);

        assertEquals(65, Gen5BoundlessProfile.readAbility(personal, 0));
        assertEquals(289, Gen5BoundlessProfile.readAbility(personal, 1));
        assertEquals(307, Gen5BoundlessProfile.readAbility(personal, 2));

        // Verify low & high byte placement
        assertEquals(0x21, personal[0x19] & 0xFF);
        assertEquals(0x01, personal[0x36] & 0xFF);
        assertEquals(0x33, personal[0x1A] & 0xFF);
        assertEquals(0x01, personal[0x37] & 0xFF);

        // Overwriting high-ID ability with low-ID ability must clear high byte!
        Gen5BoundlessProfile.writeAbility(personal, 1, 22);
        assertEquals(22, Gen5BoundlessProfile.readAbility(personal, 1));
        assertEquals(0x00, personal[0x36] & 0xFF);

        // TM bytes 0x28..0x34 must remain untouched
        for (int i = 0x28; i <= 0x34; i++) {
            assertEquals(0xFF, personal[i] & 0xFF);
        }
    }

    @Test
    void fairyTypeAndGen6PlusChartAreConsistent() {
        assertEquals(Type.FAIRY, Gen5BoundlessProfile.typeFromByte(17));
        assertEquals(17, Gen5BoundlessProfile.typeToByte(Type.FAIRY) & 0xFF);

        TypeTable tt = Gen5BoundlessProfile.standardGen6PlusTypeTable();
        assertEquals(18, tt.getTypes().size());
        assertEquals(Effectiveness.ZERO, tt.getEffectiveness(Type.DRAGON, Type.FAIRY));
        assertEquals(Effectiveness.DOUBLE, tt.getEffectiveness(Type.FAIRY, Type.DRAGON));
        assertEquals(Effectiveness.DOUBLE, tt.getEffectiveness(Type.STEEL, Type.FAIRY));
        assertEquals(Effectiveness.DOUBLE, tt.getEffectiveness(Type.POISON, Type.FAIRY));
    }

    @Test
    void playableBaseSpeciesExcludesPokestarAndLegacyFormSlots() {
        assertTrue(Gen5BoundlessProfile.isPlayableBaseSpecies(1, 1085));
        assertTrue(Gen5BoundlessProfile.isPlayableBaseSpecies(649, 1085));
        assertFalse(Gen5BoundlessProfile.isPlayableBaseSpecies(650, 1085));
        assertFalse(Gen5BoundlessProfile.isPlayableBaseSpecies(709, 1085));
        assertTrue(Gen5BoundlessProfile.isPlayableBaseSpecies(710, 1085));
        assertTrue(Gen5BoundlessProfile.isPlayableBaseSpecies(1085, 1085));
        assertEquals(com.uprfvx.romio.constants.Gen5Constants.highestAbilityIndex,
                Gen5BoundlessProfile.highestAbilityIndex(List.of("--", "Stench")));
    }
}
