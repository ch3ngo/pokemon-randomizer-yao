package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  Part of "Universal Pokemon Randomizer ZX" by the UPR-ZX team          --*/
/*--  Pokemon and any associated names and the like are                     --*/
/*--  trademark and (C) Nintendo 1996-2020.                                 --*/
/*--                                                                        --*/
/*--  This program is free software: you can redistribute it and/or modify  --*/
/*--  it under the terms of the GNU General Public License as published by  --*/
/*--  the Free Software Foundation, either version 3 of the License, or     --*/
/*--  (at your option) any later version.                                   --*/
/*--                                                                        --*/
/*--  This program is distributed in the hope that it will be useful,       --*/
/*--  but WITHOUT ANY WARRANTY; without even the implied warranty of        --*/
/*--  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the          --*/
/*--  GNU General Public License for more details.                          --*/
/*--                                                                        --*/
/*--  You should have received a copy of the GNU General Public License     --*/
/*--  along with this program. If not, see <http://www.gnu.org/licenses/>.  --*/
/*----------------------------------------------------------------------------*/

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Added for YAO (24/11/2026): the shape of a Gen 7 personal-data archive, derived from the archive itself instead
 * of trusting the retail constants.
 * <br><br>
 * The retail layout is a run of base species records, then a run of alternate-form records referenced by the base
 * records, then one padded "duplicate" record holding every earlier record concatenated, which the game reads as a
 * single block. Expanded ROM hacks (for example UltraSol Nexus) add species and forms but keep that structure, so
 * the counts and the form-to-record mapping can be recovered from the records instead of from a title ID.
 * <br><br>
 * Nothing in this class writes a ROM. When the records do not follow the expected structure, {@link #derive} returns
 * the retail constants with an identity mapping and flags the layout as unexpanded, so the caller keeps vanilla
 * behaviour.
 */
public final class Gen7DataLayout {

    /** Number of base (non-form) species, excluding index 0. */
    public final int baseSpeciesCount;
    /** Number of alternate-form species. */
    public final int formeCount;
    /** Number of ordinary records, excluding the trailing duplicate record when there is one. */
    public final int normalRecordCount;
    /** Index of the duplicate record, or -1 when the archive has none. */
    public final int duplicateRecordIndex;
    /** Species number to personal/learnset record index. Base species map to themselves. */
    public final Map<Integer, Integer> personalRecordBySpecies;
    /** True when the archive is larger than the retail one for this game. */
    public final boolean expanded;
    /** True when the record counts also match UltraSol Nexus v0.93F2. A data-shape hint only, never a profile. */
    public final boolean nexusSignature;

    private Gen7DataLayout(int baseSpeciesCount, int formeCount, int normalRecordCount, int duplicateRecordIndex,
                           Map<Integer, Integer> personalRecordBySpecies,
                           int retailPokemonCount, int retailFormeCount) {
        this.baseSpeciesCount = baseSpeciesCount;
        this.formeCount = formeCount;
        this.normalRecordCount = normalRecordCount;
        this.duplicateRecordIndex = duplicateRecordIndex;
        this.personalRecordBySpecies = Collections.unmodifiableMap(personalRecordBySpecies);
        this.expanded = baseSpeciesCount > retailPokemonCount || formeCount > retailFormeCount;
        this.nexusSignature = baseSpeciesCount == 1025 && normalRecordCount == 1330 && duplicateRecordIndex == 1330;
    }

    /**
     * Derives the layout from the personal-data records.
     * @param records every record in the archive, in order.
     * @param formCountOffset offset of the alternate-form count byte inside a record (0x20 in Gen 7 personal data).
     * @param firstFormeOffset offset of the little-endian u16 that points at the first alternate-form record
     *                          (0x1C in Gen 7 personal data).
     * @param retailPokemonCount the retail number of base species for this game type.
     * @param retailFormeCount the retail number of alternate forms for this game type.
     */


    public static Gen7DataLayout derive(List<byte[]> records, int formCountOffset, int firstFormeOffset,
                                        int retailPokemonCount, int retailFormeCount) {
        if (records == null || records.size() < 2 || records.get(1) == null || records.get(1).length == 0) {
            return retailFallback(retailPokemonCount, retailFormeCount, -1);
        }
        int recordSize = records.get(1).length;
        int last = records.size() - 1;

        // A trailing record that is exactly the concatenation of all earlier records is the game's bulk copy.
        int normalRecordCount = records.size();
        int duplicateRecordIndex = -1;
        byte[] lastRecord = records.get(last);
        if (lastRecord != null && lastRecord.length > recordSize
                && lastRecord.length % recordSize == 0
                && lastRecord.length / recordSize == records.size() - 1) {
            duplicateRecordIndex = last;
            normalRecordCount = last;
        }

        TreeSet<Integer> referencedForms = new TreeSet<>();
        for (int i = 1; i < normalRecordCount; i++) {
            byte[] record = records.get(i);
            if (record == null || record.length <= Math.max(formCountOffset, firstFormeOffset + 1)) {
                continue;
            }
            int forms = record[formCountOffset] & 0xFF;
            int firstForme = (record[firstFormeOffset] & 0xFF) | ((record[firstFormeOffset + 1] & 0xFF) << 8);
            if (forms <= 1 || firstForme == 0) {
                continue;
            }
            for (int form = 1; form < forms; form++) {
                int referenced = firstForme + form - 1;
                if (referenced >= 1 && referenced < normalRecordCount) {
                    referencedForms.add(referenced);
                }
            }
        }

        List<Integer> bases = new ArrayList<>();
        for (int i = 1; i < normalRecordCount; i++) {
            if (!referencedForms.contains(i)) {
                bases.add(i);
            }
        }
        // The base species must be the contiguous run 1..N. Anything else is not a layout we understand.
        for (int i = 0; i < bases.size(); i++) {
            if (bases.get(i) != i + 1) {
                return retailFallback(retailPokemonCount, retailFormeCount, duplicateRecordIndex);
            }
        }
        int baseSpeciesCount = bases.size();
        int formeCount = normalRecordCount - 1 - baseSpeciesCount;
        if (formeCount < 0 || referencedForms.size() != formeCount) {
            return retailFallback(retailPokemonCount, retailFormeCount, duplicateRecordIndex);
        }

        Map<Integer, Integer> mapping = new LinkedHashMap<>();
        for (int i = 1; i <= baseSpeciesCount; i++) {
            mapping.put(i, i);
        }
        int species = baseSpeciesCount + 1;
        for (int recordIndex : referencedForms) {
            mapping.put(species++, recordIndex);
        }
        if (species - 1 != normalRecordCount - 1) {
            return retailFallback(retailPokemonCount, retailFormeCount, duplicateRecordIndex);
        }
        return new Gen7DataLayout(baseSpeciesCount, formeCount, normalRecordCount, duplicateRecordIndex, mapping,
                retailPokemonCount, retailFormeCount);
    }

    private static Gen7DataLayout retailFallback(int retailPokemonCount, int retailFormeCount,
                                                 int duplicateRecordIndex) {
        Map<Integer, Integer> mapping = new LinkedHashMap<>();
        for (int i = 1; i <= retailPokemonCount + retailFormeCount; i++) {
            mapping.put(i, i);
        }
        return new Gen7DataLayout(retailPokemonCount, retailFormeCount,
                retailPokemonCount + retailFormeCount + 1,
                duplicateRecordIndex < 0 ? retailPokemonCount + retailFormeCount + 1 : duplicateRecordIndex,
                mapping, retailPokemonCount, retailFormeCount);
    }

    /** The record that holds the personal and learnset data of a species number, or -1 when unmapped. */
    public int recordForSpecies(int speciesNumber) {
        Integer record = personalRecordBySpecies.get(speciesNumber);
        return record == null ? -1 : record;
    }

    /** The highest species number, base or form. */
    public int maxSpeciesNumber() {
        return baseSpeciesCount + formeCount;
    }
}
