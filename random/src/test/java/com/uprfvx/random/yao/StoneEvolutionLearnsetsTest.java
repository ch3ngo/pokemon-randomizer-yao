package com.uprfvx.random.yao;

import com.uprfvx.romio.gamedata.*;
import com.uprfvx.romio.romhandlers.Gen6RomHandler;
import com.uprfvx.romio.romhandlers.PatchResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class StoneEvolutionLearnsetsTest {
    private final List<StoneEvolutionLearnsets.Route> branches = List.of(
            new StoneEvolutionLearnsets.Route(1, 2), new StoneEvolutionLearnsets.Route(1, 3));
    private final List<Integer> pool = java.util.stream.IntStream.rangeClosed(1, 50).boxed().toList();

    @Test
    void newMovesUseParentLevelsWhilePreservingOwnMovesAndInput() {
        var source = Map.of(1, List.of(new MoveLearnt(10, 34), new MoveLearnt(11, 40), new MoveLearnt(12, 47)),
                2, List.of(new MoveLearnt(13, 1)), 3, List.of(new MoveLearnt(14, 1)));
        var result = StoneEvolutionLearnsets.expand(source, branches, pool, new Random(123)).learnsets();
        assertEquals(List.of(1, 34, 40, 47), result.get(2).stream().map(m -> m.level).toList());
        assertTrue(result.get(2).contains(new MoveLearnt(13, 1)));
        assertTrue(result.get(2).stream().filter(m -> m.level > 1).allMatch(m -> !Set.of(10,11,12,13).contains(m.move)));
        assertEquals(4, result.get(2).stream().map(m -> m.move).distinct().count());
        assertEquals(1, source.get(2).size());
        assertEquals(result, StoneEvolutionLearnsets.expand(source, branches, pool, new Random(123)).learnsets());
        assertEquals(result, StoneEvolutionLearnsets.expand(result, branches, pool, new Random(99)).learnsets());
    }
    @Test
    @Timeout(2)
    void cyclesTerminateAndSeveralMovesAtOneLevelKeepSeparateSlots() {
        var routes = List.of(new StoneEvolutionLearnsets.Route(1, 2), new StoneEvolutionLearnsets.Route(2, 3),
                new StoneEvolutionLearnsets.Route(3, 1));
        var source = Map.of(1, List.of(new MoveLearnt(10, 8),new MoveLearnt(11,8)),
                2, List.of(new MoveLearnt(12,9)), 3, List.of(new MoveLearnt(13,10)));
        var result = StoneEvolutionLearnsets.expand(source,routes,pool,new Random(1)).learnsets();
        assertEquals(List.of(8,8,9,10),result.get(3).stream().map(m->m.level).toList());
        assertTrue(result.get(3).stream().filter(m->m.level<10).noneMatch(m->Set.of(10,11,12,13).contains(m.move)));
    }
    @Test
    void startingMovesAreNotExpandedAndExhaustionWarnsInsteadOfCopyingParentMoves() {
        var source=Map.of(1,List.of(new MoveLearnt(1,1),new MoveLearnt(2,20)),2,List.of(new MoveLearnt(3,1)));
        var expansion=StoneEvolutionLearnsets.expand(source,branches,List.of(1,2,3),new Random(1));
        assertEquals(source,expansion.learnsets());
        assertTrue(expansion.notes().stream().anyMatch(n->n.contains("no distinct legal move")));
    }
    @Test
    void skipsOneSpeciesAfterCapacityFailureThenRetriesTheSameDraw() {
        var rom = new Gen6RomHandler() {
            Map<Integer,List<MoveLearnt>> data=Map.of(1,List.of(new MoveLearnt(1,5)),2,List.of(),3,List.of());
            int calls;
            @Override public Map<Integer,List<MoveLearnt>> getMovesLearnt(){return data;}
            @Override public PatchResult trySetMovesLearnt(Map<Integer,List<MoveLearnt>> value){
                if(++calls==1)return PatchResult.notApplied("No space");data=value;return PatchResult.applied("OK");
            }
        };
        var expansion=StoneEvolutionLearnsets.expand(rom.data,branches,pool,new Random(3));
        var expected=List.copyOf(expansion.learnsets().get(2));
        var notes=StoneEvolutionLearnsets.apply(rom,expansion);
        assertEquals(expected,rom.data.get(2));assertEquals(List.of(),rom.data.get(3));assertEquals(2,rom.calls);
        assertTrue(notes.stream().anyMatch(n->n.contains("skipped species 3")));
    }
    @Test
    void settingsPersistIndependentlyOfEvolutionMethods() {
        var settings=new YaoSettings();settings.setStoneEvolutionLearnsets(true);
        for(var saved:List.of(settings.copy(),YaoSettings.fromText(settings.toText()),YaoSettings.fromBase64(settings.toBase64()))) {
            assertTrue(saved.isStoneEvolutionLearnsets());assertFalse(saved.isStoneEvolutionsAlsoLevel());assertFalse(saved.isDefault());
        }
    }
}
