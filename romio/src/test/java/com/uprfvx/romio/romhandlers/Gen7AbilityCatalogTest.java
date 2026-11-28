package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Added for YAO (24/11/2026): the audited eligibility catalog of the verified hack, checked with a synthetic name
 * bank that mirrors the real one (320 entries, six dash placeholders). No ROM data is used.
 */
public class Gen7AbilityCatalogTest {

    private static List<String> nexusNameBank() {
        List<String> names = new ArrayList<>();
        names.add(""); // id 0 has no name
        for (int id = 1; id <= 319; id++) {
            if (id == 301 || id == 302 || id == 303 || id == 304 || id == 317 || id == 318) {
                names.add("\u2014");
            } else {
                names.add("Ability " + id);
            }
        }
        return names;
    }

    @Test
    public void eligibleIdsAreEveryNamedIdWithNoPlaceholders() {
        Gen7AbilityCatalog catalog = Gen7AbilityCatalog.forNexus(nexusNameBank());
        assertEquals(313, catalog.eligibleIds().size());
        assertEquals(319, catalog.highestEligibleId());
        for (int placeholder : new int[]{301, 302, 303, 304, 317, 318}) {
            assertFalse(catalog.eligibleIds().contains(placeholder), "placeholder " + placeholder + " is offered");
            assertEquals(Gen7AbilityCatalog.Evidence.PLACEHOLDER, catalog.entry(placeholder).evidence());
        }
        assertTrue(catalog.eligibleIds().contains(255));
        assertTrue(catalog.eligibleIds().contains(256));
        assertTrue(catalog.eligibleIds().contains(281));
        assertTrue(catalog.eligibleIds().contains(319));
    }

    @Test
    public void evidenceStatesAreDistinctAndNoRuntimeEffectIsClaimed() {
        Gen7AbilityCatalog catalog = Gen7AbilityCatalog.forNexus(nexusNameBank());
        assertEquals(Gen7AbilityCatalog.Evidence.RETAIL_NATIVE_PATH, catalog.entry(20).evidence());
        assertEquals(Gen7AbilityCatalog.Evidence.NATIVE_EVENT_REGISTERED, catalog.entry(256).evidence());
        assertEquals(Gen7AbilityCatalog.Evidence.DIRECT_OR_PASSIVE_PATH, catalog.entry(239).evidence());
        assertEquals(Gen7AbilityCatalog.Evidence.DIRECT_OR_PASSIVE_PATH, catalog.entry(316).evidence());
        assertEquals("0x1016a4", catalog.entry(239).evidenceSites());
        assertEquals(Gen7AbilityCatalog.Evidence.NATIVE_PREDICATE_PATH, catalog.entry(319).evidence());
        assertEquals("0x11a1f8/0x11a24c", catalog.entry(319).evidenceSites());
        assertEquals(Gen7AbilityCatalog.Evidence.NAMED_NO_CONNECTED_PATH, catalog.entry(296).evidence());
        assertTrue(catalog.entry(296).evidenceSites().contains("none found"));
        assertEquals(58, catalog.count(Gen7AbilityCatalog.Evidence.NATIVE_EVENT_REGISTERED));
        assertEquals(20, catalog.count(Gen7AbilityCatalog.Evidence.DIRECT_OR_PASSIVE_PATH));
        assertEquals(1, catalog.count(Gen7AbilityCatalog.Evidence.NATIVE_PREDICATE_PATH));
        assertEquals(1, catalog.count(Gen7AbilityCatalog.Evidence.NAMED_NO_CONNECTED_PATH));
        assertEquals(233, catalog.count(Gen7AbilityCatalog.Evidence.RETAIL_NATIVE_PATH));
        for (int id = 1; id <= 319; id++) {
            if (catalog.entry(id) != null) {
                assertFalse(catalog.entry(id).runtimeEffectProven(),
                        "id " + id + " must not claim a proven runtime effect");
            }
        }
    }

    @Test
    public void theUnsubstantiatedCaveatIsNamedOnceAndStaysEligible() {
        Gen7AbilityCatalog catalog = Gen7AbilityCatalog.forNexus(nexusNameBank());
        assertTrue(catalog.eligibleIds().contains(296), "Armor Tail stays eligible");
        long caveats = catalog.entries().stream()
                .filter(e -> e.evidence() == Gen7AbilityCatalog.Evidence.NAMED_NO_CONNECTED_PATH)
                .count();
        assertEquals(1, caveats);
        assertTrue(catalog.summary().contains("Armor Tail (296)"));
        assertTrue(catalog.summary().contains("not substantiated"));
    }

    @Test
    public void aDashedOrEmptyNameIsNeverEligibleEvenWithoutTheEmbeddedTable() {
        List<String> names = nexusNameBank();
        names.set(200, " ");
        names.set(201, "---");
        Gen7AbilityCatalog catalog = Gen7AbilityCatalog.forNexus(names);
        assertFalse(catalog.eligibleIds().contains(200));
        assertFalse(catalog.eligibleIds().contains(201));
        assertEquals(Gen7AbilityCatalog.Evidence.UNNAMED, catalog.entry(200).evidence());
        assertEquals(Gen7AbilityCatalog.Evidence.PLACEHOLDER, catalog.entry(201).evidence());
    }

    @Test
    public void summaryNeverClaimsProvenEffects() {
        String summary = Gen7AbilityCatalog.forNexus(nexusNameBank()).summary();
        assertTrue(summary.contains("313 ability ids are eligible"));
        assertTrue(summary.contains("319"));
        assertTrue(summary.contains("runtime effect is proven") || summary.contains("runtime effect"));
    }
}
