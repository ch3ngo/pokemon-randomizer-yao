package com.uprfvx.romio.romhandlers;

import com.uprfvx.romio.gamedata.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class Gen1HardLevelCapPatchTest {
    private List<Trainer> bosses() {
        List<Trainer> result = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            Trainer trainer = new Trainer();
            trainer.setTag(i < 8 ? "GYM" + (i + 1) + "-LEADER" : i < 12 ? "ELITE" + (i - 7) : "RIVAL8-" + (i - 12));
            trainer.getPokemon().add(new TrainerPokemon(new Species(1), 15 + i * 3)); result.add(trainer);
        }
        return result;
    }
    @Test
    void finalTeamsFillFlagMilestonesAndShareTheHighestChampionVariant() {
        var program = Gen1HardLevelCapPatch.program(bosses());
        assertEquals(13, program.levels().size()); assertEquals(57, program.levels().getLast());
        assertEquals(15, program.levels().getFirst());
        assertFalse(program.repairedLevelOne());
        byte[] table = program.edits().stream().filter(e -> e.offset() == 0xbe).findFirst().orElseThrow().bytes();
        assertEquals(128, table[30] & 255); assertEquals(0x63, table[32] & 255); assertEquals(2, table[34]);
    }
    @Test
    void unsafeLevelOneIsRepairedAndMissingTeamsOrUnknownCodeAreRejected() {
        var teams = bosses(); teams.getFirst().getPokemon().getFirst().setLevel(1);
        var program = Gen1HardLevelCapPatch.program(teams);
        assertTrue(program.repairedLevelOne()); assertEquals(2, program.levels().getFirst());
        teams.removeFirst(); assertThrows(IllegalArgumentException.class, () -> Gen1HardLevelCapPatch.program(teams));
        assertFalse(Gen1HardLevelCapPatch.verified(null)); assertFalse(Gen1HardLevelCapPatch.verified(new byte[0x100000]));
    }
}
