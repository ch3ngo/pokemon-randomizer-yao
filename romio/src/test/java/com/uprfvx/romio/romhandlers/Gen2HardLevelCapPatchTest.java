package com.uprfvx.romio.romhandlers;

import com.uprfvx.romio.gamedata.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class Gen2HardLevelCapPatchTest {
    private List<Trainer> bosses() {
        List<Trainer> result = new ArrayList<>();
        for (int i = 0; i < 13; i++) {
            Trainer trainer = new Trainer();
            trainer.setTag(i < 8 ? "GYM" + (i + 1) + "-LEADER" : i < 12 ? "ELITE" + (i - 7) : "CHAMPION");
            trainer.getPokemon().add(new TrainerPokemon(new Species(1), 15 + i * 3)); result.add(trainer);
        }
        return result;
    }
    @Test
    void finalTeamsFillFlagMilestonesAndPreserveDescendingFinalLevels() {
        var teams = bosses();
        teams.get(6).getPokemon().getFirst().setLevel(10);
        var program = Gen2HardLevelCapPatch.program(teams);
        assertEquals(10,program.levels().get(6));
        assertEquals(13, program.levels().size()); assertEquals(51, program.levels().getLast());
        assertEquals(15, program.levels().getFirst());
        assertFalse(program.repairedLevelOne());
        byte[] table = program.edits().stream().filter(e -> e.offset() == 0xbe).findFirst().orElseThrow().bytes();
        assertEquals(128, table[30] & 255); assertEquals(0x29, table[32] & 255); assertEquals(1, table[34]);
    }
    @Test
    void unsafeLevelOneIsRepairedAndMissingTeamsOrUnknownCodeAreRejected() {
        var teams = bosses(); teams.getFirst().getPokemon().getFirst().setLevel(1);
        var program = Gen2HardLevelCapPatch.program(teams);
        assertTrue(program.repairedLevelOne()); assertEquals(2, program.levels().getFirst());
        teams.removeFirst(); assertThrows(IllegalArgumentException.class, () -> Gen2HardLevelCapPatch.program(teams));
        assertFalse(Gen2HardLevelCapPatch.verified(null)); assertFalse(Gen2HardLevelCapPatch.verified(new byte[0x100000]));
    }
}
