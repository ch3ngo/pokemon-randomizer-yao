package com.uprfvx.random.randomizers;

import java.util.*;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Added 15/10/2026 (YAO). Pure logic, no ROM needed.
 * <p>
 * Multi-language ROMs (the 3DS games) carry one text bank per language. The randomizer changes the names of the
 * primary (English) bank; the other banks have to follow, with names from their own language, and entries that
 * were not changed must stay exactly as the game had them. This class decides the new names of one extra
 * language from the old and new primary names.
 */
public final class LocalizedNamePicker {

    private final List<String> singles;
    private final List<String> doubles;
    private final Predicate<String> repeatable;

    /**
     * @param singles    names for single trainers/classes in the extra language
     * @param doubles    names for doubles in the extra language
     * @param repeatable names (primary language, old value) that must be picked again each time instead of
     *                   sharing one translation, such as "GRUNT"
     */
    public LocalizedNamePicker(List<String> singles, List<String> doubles, Predicate<String> repeatable) {
        this.singles = singles == null ? List.of() : singles;
        this.doubles = doubles == null ? List.of() : doubles;
        this.repeatable = repeatable == null ? s -> false : repeatable;
    }

    /**
     * Returns the names of the extra language after the randomization.
     *
     * @param oldPrimary    primary language names before the randomization
     * @param newPrimary    primary language names after the randomization (same size)
     * @param localOriginal the extra language names the ROM currently has (same size); null entries stay null
     * @param isDoubles     whether entry i is a doubles entry
     * @param maxLength     maximum length (by lengthOf) of a name written to this language
     * @param lengthOf      length of a name in the text format of the game
     * @param canEncode     whether the game text can hold the name
     * @param random        the random source for the picks, which must not be the one of the main randomization
     */
    public List<String> localize(List<String> oldPrimary, List<String> newPrimary, List<String> localOriginal,
                                 IntPredicate isDoubles, int maxLength, ToIntFunction<String> lengthOf,
                                 Predicate<String> canEncode, Random random) {
        List<String> singlePool = usable(singles, maxLength, lengthOf, canEncode);
        List<String> doublePool = usable(doubles, maxLength, lengthOf, canEncode);
        Map<String, String> picked = new HashMap<>();
        List<String> result = new ArrayList<>(localOriginal.size());
        for (int i = 0; i < localOriginal.size(); i++) {
            String original = localOriginal.get(i);
            String oldName = i < oldPrimary.size() ? oldPrimary.get(i) : null;
            String newName = i < newPrimary.size() ? newPrimary.get(i) : null;
            if (original == null || oldName == null || newName == null || oldName.equals(newName)) {
                result.add(original);
                continue;
            }
            boolean share = !repeatable.test(oldName);
            if (share && picked.containsKey(oldName)) {
                result.add(picked.get(oldName));
                continue;
            }
            List<String> pool = isDoubles.test(i) ? doublePool : singlePool;
            String chosen = original;
            if (!pool.isEmpty()) {
                chosen = pool.get(random.nextInt(pool.size()));
            }
            if (share) {
                picked.put(oldName, chosen);
            }
            result.add(chosen);
        }
        return result;
    }

    private static List<String> usable(List<String> names, int maxLength, ToIntFunction<String> lengthOf,
                                       Predicate<String> canEncode) {
        List<String> out = new ArrayList<>();
        for (String name : names) {
            if (name == null || name.isEmpty() || out.contains(name)) {
                continue;
            }
            if (canEncode.test(name) && lengthOf.applyAsInt(name) <= maxLength) {
                out.add(name);
            }
        }
        return out;
    }
}
