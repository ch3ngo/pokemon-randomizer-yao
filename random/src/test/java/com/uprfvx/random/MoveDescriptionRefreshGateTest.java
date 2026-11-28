package com.uprfvx.random;

import com.uprfvx.random.yao.MoveEditor;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Added for YAO (24/11/2026): the description refresh that follows generic move data randomization is gated to the
 * expanded Gen 7 data layout (the verified Nexus profile). These cases pin the gate on the set of moves whose
 * description the writer will rewrite: retail keeps its original texts unless the move was edited by hand, the
 * Nexus profile still refreshes generically randomized moves, and a manual edit is refreshed on both.
 */
public class MoveDescriptionRefreshGateTest {

    private static final int FLAMETHROWER = 53;
    private static final int TACKLE = 33;

    private static Map<Integer, Set<String>> genericChanges() {
        Map<Integer, Set<String>> changes = new LinkedHashMap<>();
        changes.put(TACKLE, new LinkedHashSet<>(Set.of("power", "accuracy")));
        changes.put(FLAMETHROWER, new LinkedHashSet<>(Set.of("pp", "accuracy")));
        return changes;
    }

    private static int keyCount(Map<Integer, Set<String>> moves) {
        return moves.size();
    }

    @Test
    public void retailGenericRandomizationLeavesDescriptionsUnchanged() {
        // No manual edit: generic randomization on a retail ROM must not produce any description write at all.
        Map<Integer, Set<String>> retail = GameRandomizer.movesToRefreshDescriptions(
                List.of(), genericChanges(), false);
        assertTrue(retail.isEmpty(), "retail generic changes must not schedule any description rewrite: " + retail);
        assertEquals(0, keyCount(retail));
    }

    @Test
    public void retailManualEditStillUpdatesOnlyItsOwnDescription() {
        // A hand-edited move stays in the set, and a generic change to the same move does not add its fields.
        MoveEditor.Applied manual = new MoveEditor.Applied(FLAMETHROWER, Set.of("power"));
        Map<Integer, Set<String>> retail = GameRandomizer.movesToRefreshDescriptions(
                List.of(manual), genericChanges(), false);
        assertEquals(Set.of(FLAMETHROWER), retail.keySet(), "only the edited move may be rewritten on retail");
        assertEquals(Set.of("power"), retail.get(FLAMETHROWER),
                "a generic change must not widen a manual edit's description on retail");
    }

    @Test
    public void nexusProfileStillRefreshesGenericChanges() {
        Map<Integer, Set<String>> nexus = GameRandomizer.movesToRefreshDescriptions(
                List.of(), genericChanges(), true);
        assertEquals(Set.of(TACKLE, FLAMETHROWER), nexus.keySet(),
                "the broad refresh must run on the expanded Gen 7 data layout");
        assertEquals(Set.of("power", "accuracy"), nexus.get(TACKLE));
        assertEquals(Set.of("pp", "accuracy"), nexus.get(FLAMETHROWER));
    }

    @Test
    public void nexusProfileMergesManualAndGenericFields() {
        MoveEditor.Applied manual = new MoveEditor.Applied(FLAMETHROWER, Set.of("power"));
        Map<Integer, Set<String>> nexus = GameRandomizer.movesToRefreshDescriptions(
                List.of(manual), genericChanges(), true);
        assertEquals(Set.of(TACKLE, FLAMETHROWER), nexus.keySet());
        assertEquals(Set.of("power", "pp", "accuracy"), nexus.get(FLAMETHROWER));
    }

    @Test
    public void manualEditIsRefreshedOnEveryProfile() {
        MoveEditor.Applied manual = new MoveEditor.Applied(FLAMETHROWER, Set.of("power", "statusChance"));
        Map<Integer, Set<String>> retail = GameRandomizer.movesToRefreshDescriptions(
                List.of(manual), Map.of(), false);
        Map<Integer, Set<String>> nexus = GameRandomizer.movesToRefreshDescriptions(
                List.of(manual), Map.of(), true);
        assertEquals(retail, nexus, "a manual move edit must keep rewriting its own description on every ROM");
        assertEquals(Set.of("power", "statusChance"), retail.get(FLAMETHROWER));
    }

    @Test
    public void genericChangesAreReadOnlyInput() {
        Map<Integer, Set<String>> generic = genericChanges();
        Map<Integer, Set<String>> snapshot = new LinkedHashMap<>();
        generic.forEach((move, fields) -> snapshot.put(move, new LinkedHashSet<>(fields)));

        GameRandomizer.movesToRefreshDescriptions(List.of(), generic, true);

        assertEquals(snapshot, generic, "building the refresh set must not modify the randomizer's record");
    }
}
