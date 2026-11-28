package com.uprfvx.random.yao;

import com.uprfvx.random.randomizers.TrainerPokemonRandomizer;
import com.uprfvx.random.web.SettingsSchema;
import com.uprfvx.romio.gamedata.*;
import com.uprfvx.romio.romhandlers.Gen6RomHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TrainerEvolutionStageTest {
    private Species mon(int n) {
        Species s = new Species(n);
        s.setName("P" + n);
        return s;
    }

    private void evolve(Species from, Species to, EvolutionType type, int level) {
        Evolution e = new Evolution(from, to, type, level);
        from.getEvolutionsFrom().add(e);
        to.getEvolutionsTo().add(e);
    }

    private Species apply(Species input, int level) {
        Trainer t = new Trainer();
        t.setPokemon(List.of(new TrainerPokemon(input, level)));
        var rom = new Gen6RomHandler() {
            @Override public List<Trainer> getTrainers() { return List.of(t); }
        };
        var settings = new SettingsSchema().build(Map.of("trainersEvolveTheirPokemon", true), -1, "Test");
        new TrainerPokemonRandomizer(rom, settings, new Random(1)).evolveTrainerPokemonAsFarAsLegal();
        return t.getPokemon().getFirst().getSpecies();
    }

    @Test
    void usesTheIntermediateStageAndEvolvesExactlyAtTheThreshold() {
        Species base = mon(152), middle = mon(153), last = mon(154);
        evolve(base, middle, EvolutionType.LEVEL, 16);
        evolve(middle, last, EvolutionType.LEVEL, 32);
        assertSame(base, apply(base, 15));
        assertSame(middle, apply(base, 16));
        assertSame(middle, apply(base, 24));
        assertSame(last, apply(base, 32));
    }

    @Test
    @Timeout(2)
    void cyclesTerminateAndConceptualLinksAreNotEvolutionMethods() {
        Species a = mon(1), b = mon(2);
        evolve(a, b, EvolutionType.NONE, 0);
        assertSame(a, apply(a, 100));
        a.getEvolutionsFrom().clear();
        evolve(a, b, EvolutionType.LEVEL, 10);
        evolve(b, a, EvolutionType.LEVEL, 10);
        assertNotNull(apply(a, 100));
    }
}
