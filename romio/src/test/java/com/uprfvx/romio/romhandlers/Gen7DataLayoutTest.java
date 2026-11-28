package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Added for YAO (24/11/2026): the data-derived Gen 7 layout, checked with synthetic archives that mirror the retail
 * and UltraSol Nexus structures without using any ROM data.
 */
public class Gen7DataLayoutTest {

    private static final int FORM_COUNT_OFFSET = 32;
    private static final int FIRST_FORME_OFFSET = 28;
    private static final int RECORD_SIZE = 84;

    private static byte[] record(int formCount, int firstForme) {
        byte[] b = new byte[RECORD_SIZE];
        b[FIRST_FORME_OFFSET] = (byte) (firstForme & 0xFF);
        b[FIRST_FORME_OFFSET + 1] = (byte) ((firstForme >> 8) & 0xFF);
        b[FORM_COUNT_OFFSET] = (byte) formCount;
        return b;
    }

    private static List<byte[]> archive(int baseCount, int firstForme, int formCount) {
        List<byte[]> records = new ArrayList<>();
        records.add(record(1, 0));
        // Alternate forms are owned by consecutive base species, at most 9 per species (the count is one byte).
        int[] formsPerSpecies = new int[baseCount + 1];
        int assigned = 0;
        int species = 3;
        while (assigned < formCount) {
            int take = Math.min(9, formCount - assigned);
            formsPerSpecies[species] = take;
            assigned += take;
            species++;
        }
        int nextForm = firstForme;
        for (int i = 1; i <= baseCount; i++) {
            int owns = formsPerSpecies[i];
            if (owns > 0) {
                records.add(record(owns + 1, nextForm));
                nextForm += owns;
            } else {
                records.add(record(1, 0));
            }
        }
        for (int i = 0; i < formCount; i++) {
            records.add(record(1, 0));
        }
        // Trailing bulk copy: the concatenation of all earlier records.
        byte[] duplicate = new byte[records.size() * RECORD_SIZE];
        int offset = 0;
        for (byte[] r : records) {
            System.arraycopy(r, 0, duplicate, offset, RECORD_SIZE);
            offset += RECORD_SIZE;
        }
        records.add(duplicate);
        return records;
    }

    @Test
    public void retailShapeDerivesRetailCounts() {
        List<byte[]> records = archive(807, 808, 168);
        Gen7DataLayout layout = Gen7DataLayout.derive(records, FORM_COUNT_OFFSET, FIRST_FORME_OFFSET, 807, 168);
        assertEquals(807, layout.baseSpeciesCount);
        assertEquals(168, layout.formeCount);
        assertEquals(976, layout.duplicateRecordIndex);
        assertFalse(layout.expanded);
        assertFalse(layout.nexusSignature);
        assertEquals(808, layout.recordForSpecies(808));
        assertEquals(975, layout.recordForSpecies(975));
    }

    @Test
    public void expandedShapeDerivesExpandedCounts() {
        List<byte[]> records = archive(1025, 1026, 304);
        Gen7DataLayout layout = Gen7DataLayout.derive(records, FORM_COUNT_OFFSET, FIRST_FORME_OFFSET, 807, 168);
        assertEquals(1025, layout.baseSpeciesCount);
        assertEquals(304, layout.formeCount);
        assertEquals(1330, layout.duplicateRecordIndex);
        assertEquals(1330, layout.normalRecordCount);
        assertTrue(layout.expanded);
        assertTrue(layout.nexusSignature);
        assertEquals(1026, layout.recordForSpecies(1026));
        assertEquals(1329, layout.recordForSpecies(1329));
    }

    @Test
    public void outOfOrderFormReferenceFallsBackToRetail() {
        List<byte[]> records = archive(807, 808, 168);
        // Make a base species reference itself, which breaks the contiguous base run.
        records.get(5)[FIRST_FORME_OFFSET] = 5;
        records.get(5)[FIRST_FORME_OFFSET + 1] = 0;
        records.get(5)[FORM_COUNT_OFFSET] = 2;
        Gen7DataLayout layout = Gen7DataLayout.derive(records, FORM_COUNT_OFFSET, FIRST_FORME_OFFSET, 807, 168);
        assertEquals(807, layout.baseSpeciesCount);
        assertEquals(168, layout.formeCount);
        assertFalse(layout.expanded);
    }

    @Test
    public void missingRecordsFallBackToRetail() {
        Gen7DataLayout layout = Gen7DataLayout.derive(List.of(new byte[1]), FORM_COUNT_OFFSET, FIRST_FORME_OFFSET,
                807, 168);
        assertEquals(807, layout.baseSpeciesCount);
        assertEquals(168, layout.formeCount);
        assertFalse(layout.expanded);
    }
}
