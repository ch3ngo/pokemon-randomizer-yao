package com.uprfvx.romio.romhandlers;

import com.uprfvx.romio.gamedata.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class Gen3HardLevelCapPatchTest {
    private List<Trainer> bosses() {
        List<Trainer> result = new ArrayList<>();
        for (int i = 0; i < Gen3HardLevelCapPatch.TRAINERS.length; i++) {
            Trainer trainer = new Trainer();
            trainer.setIndex(Gen3HardLevelCapPatch.TRAINERS[i]);
            trainer.getPokemon().add(new TrainerPokemon(new Species(1), 15 + i * 3));
            result.add(trainer);
        }
        return result;
    }
    @Test
    void keepsFinalBossCapsEvenWhenTheyDecreaseWithoutMutatingTeams() {
        var trainers = bosses();
        trainers.get(1).getPokemon().getFirst().setLevel(10);
        var program = Gen3HardLevelCapPatch.program(trainers);
        assertEquals(List.of(15,10,21,24,27,30,33,36,39,42,45,48,51), program.levels());
        assertTrue(program.descendingCaps());
        assertEquals(10, trainers.get(1).getHighestLevel());
        assertEquals(10, program.bytes()[0x156] & 255);
        assertEquals(Gen3HardLevelCapPatch.size(), program.bytes().length);
    }
    @Test
    void alternateChampionTeamsShareTheHighestFinalCap() {
        List<Trainer> trainers = new ArrayList<>();
        for (int[] ids : Gen3HardLevelCapPatch.FIRERED_EN.bosses()) for (int id : ids) {
            Trainer trainer = new Trainer(); trainer.setIndex(id);
            trainer.getPokemon().add(new TrainerPokemon(new Species(1), id == 440 ? 78 : 50));
            trainers.add(trainer);
        }
        var en = Gen3HardLevelCapPatch.program(trainers, Gen3HardLevelCapPatch.FIRERED_EN);
        var es = Gen3HardLevelCapPatch.program(trainers, Gen3HardLevelCapPatch.FIRERED_ES);
        assertEquals(78, en.levels().getLast());
        assertEquals(en.levels(), es.levels());
        assertFalse(en.descendingCaps());
        assertFalse(Arrays.equals(en.bytes(), es.bytes()), "Native addresses differ between cartridge languages");
    }

    @Test
    void missingBossesAndUnknownCodeCannotCreateAnIncompleteCapPatch() {
        var trainers = bosses(); trainers.removeLast();
        assertThrows(IllegalArgumentException.class, () -> Gen3HardLevelCapPatch.program(trainers));
        assertFalse(Gen3HardLevelCapPatch.verified(null));
        assertFalse(Gen3HardLevelCapPatch.verified(new byte[0x1000000]));
    }
}
