package com.uprfvx.random.yao;

/*----------------------------------------------------------------------------*/
/*--  PerSpeciesTypeEditor.java - precise, single-Pokemon type edits.       --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.gamedata.Type;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Precise, single-Pokemon type edits (v1.1.0, 15/10/2026): give one Pokemon a new primary type, a new or extra
 * secondary type, or remove its second type (for example Milotic as Water and Fairy). Part of the same "Pokemon
 * modifier" as {@link PerSpeciesStatEditor}.
 *
 * <p>Runs right after the stat edits in {@code GameRandomizer}, so a manual edit is the final word for that species
 * and everything that follows (starters, movesets, trainers, wild Pokemon) already sees the new types. A type the
 * loaded game does not have (Fairy before Gen 6, Dark and Steel in Gen 1) is skipped and reported, never applied.
 *
 * <p>Nothing here throws because of a Pokemon's data: an edit that cannot be applied is skipped and reported.
 */
public final class PerSpeciesTypeEditor {

    private PerSpeciesTypeEditor() {
    }

    public static List<String> apply(Collection<Species> allSpecies, List<Type> gameTypes, YaoSettings yao) {
        List<String> notes = new ArrayList<>();
        if (yao.getTypeEdits().isEmpty()) {
            return notes;
        }
        Map<Integer, Species> byNumber = new HashMap<>();
        for (Species sp : allSpecies) {
            if (sp != null) {
                byNumber.put(sp.getNumber(), sp);
            }
        }
        for (YaoSettings.TypeEdit edit : yao.getTypeEdits()) {
            Species sp = byNumber.get(edit.speciesNumber());
            if (sp == null) {
                notes.add("Type edit: Pokemon #" + edit.speciesNumber() + " does not exist in this game; skipped.");
                continue;
            }
            try {
                Type before1 = sp.getPrimaryType(false);
                Type before2 = sp.getSecondaryType(false);
                Type first = before1;
                Type second = before2;
                if (!edit.primary().isEmpty()) {
                    Type wanted = Type.valueOf(edit.primary());
                    if (gameTypes.contains(wanted)) {
                        first = wanted;
                    } else {
                        notes.add("Type edit: " + sp.getFullName() + " cannot be " + display(wanted)
                                + ", this game has no such type; the primary type was left as it is.");
                    }
                }
                if (edit.secondary().equals(YaoSettings.NO_TYPE)) {
                    second = null;
                } else if (!edit.secondary().isEmpty()) {
                    Type wanted = Type.valueOf(edit.secondary());
                    if (gameTypes.contains(wanted)) {
                        second = wanted;
                    } else {
                        notes.add("Type edit: " + sp.getFullName() + " cannot be " + display(wanted)
                                + ", this game has no such type; the secondary type was left as it is.");
                    }
                }
                if (second == first) {
                    second = null;
                }
                // primary first: setSecondaryType collapses a secondary equal to the primary into "no type"
                sp.setPrimaryType(first);
                sp.setSecondaryType(second);
                notes.add("Type edit: " + sp.getFullName() + " " + describe(before1, before2) + " to "
                        + describe(first, second) + ".");
            } catch (RuntimeException e) {
                notes.add("Type edit: " + sp.getFullName() + " could not be adjusted (" + e.getMessage() + "); skipped.");
            }
        }
        return notes;
    }

    private static String describe(Type first, Type second) {
        return second == null ? display(first) : display(first) + "/" + display(second);
    }

    private static String display(Type type) {
        if (type == null) {
            return "none";
        }
        String name = type.name();
        return name.charAt(0) + name.substring(1).toLowerCase(java.util.Locale.ROOT);
    }
}
