package com.uprfvx.random.yao;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 23/10/2026; revised 24/10/2026. */

import com.uprfvx.romio.gamedata.*;
import com.uprfvx.romio.romhandlers.RomHandler;
import java.util.*;

/** Fills a stone evolution's missing learning levels with its own independently randomized moves. */
public final class StoneEvolutionLearnsets {
    private StoneEvolutionLearnsets() { }
    public record Route(int from, int to) { }
    public record Expansion(Map<Integer, List<MoveLearnt>> learnsets, List<String> notes) { }

    /** Capture before Make Evolutions Easier changes stone methods. */
    public static List<Route> routes(Collection<Species> species) {
        List<Route> result = new ArrayList<>();
        for (Species sp : species) {
            if (sp == null) continue;
            for (Evolution e : sp.getEvolutionsFrom()) {
                if (switch (e.getType()) {
                    case STONE, STONE_MALE_ONLY, STONE_FEMALE_ONLY, STONE_ULTRA -> true;
                    default -> false;
                }) result.add(new Route(e.getFrom().getNumber(), e.getTo().getNumber()));
            }
        }
        return result.stream().distinct().sorted(Comparator.comparingInt(Route::to).thenComparingInt(Route::from)).toList();
    }

    /**
     * Added 20/12/2026: fixed-size in-game level-up learnset buffers in DS engines
     * (Gen 4: 20 entries, Gen 5 BW/BW2/Boundless Black 2: 25 entries + 0xFFFF terminator).
     * Writing more entries overflows the stack/heap buffer on evolution or level-up and
     * crashes the game to a black screen.
     */
    public static int maxLearnsetEntriesForGeneration(int generation) {
        if (generation == 4) return 20;
        if (generation == 5) return 25;
        return 0;
    }

    public static Expansion expand(Map<Integer, List<MoveLearnt>> original, List<Route> routes,
                                   List<Integer> allowedMoves, Random random) {
        return expand(original, routes, allowedMoves, random, 0);
    }

    public static Expansion expand(Map<Integer, List<MoveLearnt>> original, List<Route> routes,
                                   List<Integer> allowedMoves, Random random, int maxEntriesPerSpecies) {
        Map<Integer, List<MoveLearnt>> result = new TreeMap<>();
        original.forEach((id, moves) -> result.put(id, moves.stream().map(MoveLearnt::new)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new))));
        List<String> notes = new ArrayList<>();
        Map<Integer, List<Integer>> parents = new TreeMap<>();
        for (Route route : routes) parents.computeIfAbsent(route.to(), key -> new ArrayList<>()).add(route.from());
        for (int target : parents.keySet()) {
            List<MoveLearnt> own = result.get(target);
            if (own == null) continue;
            Set<Integer> ancestors = new TreeSet<>();
            ancestors(target, parents, ancestors, new HashSet<>(Set.of(target)));
            Set<Integer> excluded = new HashSet<>();
            own.forEach(move -> excluded.add(move.move));
            Map<Integer, Integer> required = new TreeMap<>();
            for (int parent : ancestors) {
                Map<Integer, Integer> levels = new TreeMap<>();
                for (MoveLearnt move : original.getOrDefault(parent, List.of())) {
                    excluded.add(move.move);
                    // Starting/evolution moves are retained as they are. Only add real post-start learning slots.
                    if (move.move > 0 && move.level > 1 && move.level <= 100) levels.merge(move.level, 1, Integer::sum);
                }
                levels.forEach((level, count) -> required.merge(level, count, Math::max));
            }
            for (MoveLearnt move : own) required.computeIfPresent(move.level, (level, count) -> Math.max(0, count - 1));
            List<Integer> pool = new ArrayList<>(new TreeSet<>(allowedMoves));
            pool.removeIf(id -> id <= 0 || excluded.contains(id));
            Collections.shuffle(pool, random);
            int needed = required.values().stream().mapToInt(Integer::intValue).sum();
            if (maxEntriesPerSpecies > 0 && own.size() + needed > maxEntriesPerSpecies) {
                // Trim excess Lv 1 relearner moves (keeping at least 4 starting moves) so
                // stone evolutions like Shiftry (22 Lv 1 moves in Boundless Black 2) can gain
                // pre-evolution level-up moves without overflowing the engine's learnset buffer.
                int lv1Count = 0;
                for (MoveLearnt m : own) if (m.level <= 1) lv1Count++;
                int toTrim = Math.min((own.size() + needed) - maxEntriesPerSpecies, Math.max(0, lv1Count - 4));
                if (toTrim > 0) {
                    for (int idx = own.size() - 1; idx >= 0 && toTrim > 0; idx--) {
                        if (own.get(idx).level <= 1) {
                            own.remove(idx);
                            toTrim--;
                        }
                    }
                }
            }
            int used = 0, skipped = 0, capped = 0;
            for (var slot : required.entrySet()) for (int n = 0; n < slot.getValue(); n++) {
                if (maxEntriesPerSpecies > 0 && own.size() >= maxEntriesPerSpecies) { capped++; continue; }
                if (used >= pool.size()) { skipped++; continue; }
                own.add(new MoveLearnt(pool.get(used++), slot.getKey()));
            }
            if (skipped > 0) notes.add("Stone-evolution learnsets: species " + target + " skipped " + skipped
                    + " learning slot(s), no distinct legal move remained.");
            if (capped > 0) notes.add("Stone-evolution learnsets: species " + target + " capped " + capped
                    + " slot(s) to stay within the game's " + maxEntriesPerSpecies + "-move learnset limit.");
            own.sort(Comparator.comparingInt(move -> move.level));
        }
        return new Expansion(result, List.copyOf(notes));
    }

    private static void ancestors(int target, Map<Integer, List<Integer>> parents, Set<Integer> found, Set<Integer> visiting) {
        for (int parent : parents.getOrDefault(target, List.of())) {
            if (!visiting.add(parent)) continue;
            found.add(parent);
            ancestors(parent, parents, found, visiting);
            visiting.remove(parent);
        }
    }

    /** Draw once, then retry the same moves with fewer expanded species if the ROM cannot store them. */
    public static List<String> apply(RomHandler rom, Expansion expansion) {
        var original = rom.getMovesLearnt();
        var expanded = new TreeMap<>(expansion.learnsets());
        List<Integer> changed = expanded.keySet().stream().filter(id -> !expanded.get(id).equals(original.get(id))).toList();
        List<String> notes = new ArrayList<>(expansion.notes());
        if (changed.isEmpty()) {
            notes.add("Stone-evolution learnsets: no missing learning levels to fill.");
            return notes;
        }
        int kept = changed.size();
        while (kept > 0) {
            var write = rom.trySetMovesLearnt(expanded);
            if (write.applied()) {
                notes.add("Stone-evolution learnsets: " + kept + " species learn new random moves at pre-evolution levels.");
                return notes;
            }
            int id = changed.get(--kept);
            expanded.put(id, original.get(id));
            notes.add("Stone-evolution learnsets: skipped species " + id + ". " + write.message());
        }
        notes.add("Stone-evolution learnsets: original learnsets preserved because the ROM could not store expansion.");
        return notes;
    }
}
