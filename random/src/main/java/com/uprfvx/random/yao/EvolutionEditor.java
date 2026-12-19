package com.uprfvx.random.yao;

/*----------------------------------------------------------------------------*/
/*--  EvolutionEditor.java - custom evolutions chosen by the user.          --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.constants.EvolutionSupport;
import com.uprfvx.romio.gamedata.Evolution;
import com.uprfvx.romio.gamedata.EvolutionType;
import com.uprfvx.romio.gamedata.Species;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lets the user decide how Pokemon evolve: take an evolution away, add one, or change how it happens (Eevee into
 * Umbreon with a Moon Stone), plus a percentage that lowers high evolution levels.
 *
 * <p>Every edit is checked, and one that is not safe is skipped with a note instead of being forced in:
 * <ul>
 *     <li>the Pokemon must exist, and the method must be one the game can store;</li>
 *     <li>the number (level, item, move, Pokemon) must be valid for the method;</li>
 *     <li>no two evolutions of the same Pokemon may happen the same way (that would make one unreachable);</li>
 *     <li>no Pokemon may already evolve from somebody else, and no loops;</li>
 *     <li>a Pokemon cannot have more evolutions than the game has slots (5, 7 or 8 depending on the generation);</li>
 *     <li>This editor currently allows only existing evolution-level changes in Gen 1 and 2.
 *     Structural edits need additional bank-space validation and rollback.</li>
 * </ul>
 * Structural edits run right after the game's own evolution step so everything later sees the new evolutions.
 * Level edits and the level scale run after the "make evolutions easier" step, so the user's numbers win.
 */
public final class EvolutionEditor {

    /** What the editor needs to know about the loaded game. */
    public interface World {
        int generation();

        /** The species with this number, or null. */
        Species species(int number);

        boolean itemExists(int id);

        boolean moveExists(int id);

        /** Every species including formes, or null when the world cannot list them (then numbers are scanned). */
        default java.util.Collection<Species> allSpecies() {
            return null;
        }
    }

    private final World world;
    private final YaoSettings yao;
    private final Set<Long> editedPairs = new HashSet<>();
    private final List<Evolution> editedLevelEvolutions = new ArrayList<>();
    private final List<Integer> editedLevels = new ArrayList<>();

    public EvolutionEditor(World world, YaoSettings yao) {
        this.world = world;
        this.yao = yao;
    }

    private static long pair(int from, int to) {
        return ((long) from << 32) | (to & 0xFFFFFFFFL);
    }

    // ---------------------------------------------------------------- structural edits

    public List<String> applyStructural() {
        List<String> notes = new ArrayList<>();
        int gen = world.generation();

        for (YaoSettings.EvolutionRemoval removal : yao.getEvolutionRemovals()) {
            Species from = world.species(removal.fromSpecies());
            Species to = world.species(removal.toSpecies());
            if (from == null || to == null) {
                notes.add("Remove evolution: Pokemon #" + removal.fromSpecies() + " or #" + removal.toSpecies()
                        + " does not exist in this game; skipped.");
                continue;
            }
            if (!EvolutionSupport.canAddOrRemove(gen)) {
                notes.add("Remove evolution " + from.getFullName() + " to " + to.getFullName()
                        + ": this game cannot take evolutions away; skipped.");
                continue;
            }
            Evolution found = find(from, to);
            if (found == null) {
                notes.add("Remove evolution: " + from.getFullName() + " does not evolve into " + to.getFullName()
                        + "; nothing to remove.");
                continue;
            }
            from.getEvolutionsFrom().remove(found);
            to.getEvolutionsTo().remove(found);
            notes.add("Removed the evolution of " + from.getFullName() + " into " + to.getFullName() + ".");
        }

        for (YaoSettings.EvolutionEdit edit : yao.getEvolutionEdits()) {
            applyEdit(edit, gen, notes);
        }
        return notes;
    }

    private void applyEdit(YaoSettings.EvolutionEdit edit, int gen, List<String> notes) {
        Species from = world.species(edit.fromSpecies());
        Species to = world.species(edit.toSpecies());
        if (from == null || to == null) {
            notes.add("Evolution edit: Pokemon #" + edit.fromSpecies() + " or #" + edit.toSpecies()
                    + " does not exist in this game; skipped.");
            return;
        }
        String label = from.getFullName() + " to " + to.getFullName();
        EvolutionType type = edit.type();
        if (!EvolutionSupport.supports(gen, type)) {
            notes.add("Evolution " + label + ": this game cannot store the method " + type + "; skipped.");
            return;
        }

        int extra = edit.extra();
        String problem = checkParameter(type, extra);
        if (problem != null) {
            // a level that is out of range is moved into range; anything else cannot be repaired
            if (type.usesLevelThreshold()) {
                int fixed = Math.max(1, Math.min(100, extra));
                notes.add("Evolution " + label + ": level " + extra + " is not valid, using " + fixed + " instead.");
                extra = fixed;
            } else {
                notes.add("Evolution " + label + ": " + problem + "; skipped.");
                return;
            }
        }

        Evolution existing = find(from, to);

        if (!EvolutionSupport.canAddOrRemove(gen)) {
            // Gen 1 and 2: only the level of an existing level evolution
            if (existing == null || existing.getType() != EvolutionType.LEVEL || type != EvolutionType.LEVEL) {
                notes.add("Evolution " + label + ": this game can only change the level of an existing level "
                        + "evolution; skipped.");
                return;
            }
            existing.updateEvolutionMethod(EvolutionType.LEVEL, extra);
            rememberLevel(existing, from, to, extra);
            notes.add("Evolution " + label + ": level set to " + extra + ".");
            return;
        }

        Species conflict = overlapWith(from, existing, type, extra);
        if (conflict != null) {
            notes.add("Evolution " + label + ": " + from.getFullName() + " already evolves into " + conflict.getFullName()
                    + " the same way (" + type + "), so one of them could never happen; skipped.");
            return;
        }

        if (existing != null) {
            existing.updateEvolutionMethod(type, extra);
            if (type.usesLevelThreshold()) {
                rememberLevel(existing, from, to, extra);
            } else {
                editedPairs.add(pair(from.getNumber(), to.getNumber()));
            }
            notes.add("Evolution " + label + ": now by " + describe(type, extra) + ".");
            return;
        }

        // a brand new evolution
        if (countReal(from) >= EvolutionSupport.maxEvolutions(gen)) {
            notes.add("Evolution " + label + ": " + from.getFullName() + " already has the most evolutions this game "
                    + "can store (" + EvolutionSupport.maxEvolutions(gen) + "); skipped.");
            return;
        }
        for (Evolution other : to.getEvolutionsTo()) {
            if (other.getType() != EvolutionType.NONE && other.getFrom() != from) {
                notes.add("Evolution " + label + ": " + to.getFullName() + " already evolves from "
                        + other.getFrom().getFullName() + "; remove that evolution first. Skipped.");
                return;
            }
        }
        if (reaches(to, from)) {
            notes.add("Evolution " + label + ": that would make a loop of evolutions; skipped.");
            return;
        }
        Evolution created = new Evolution(from, to, type, extra);
        from.getEvolutionsFrom().add(created);
        to.getEvolutionsTo().add(created);
        if (type.usesLevelThreshold()) {
            rememberLevel(created, from, to, extra);
        } else {
            editedPairs.add(pair(from.getNumber(), to.getNumber()));
        }
        notes.add("Evolution " + label + ": added, by " + describe(type, extra) + ".");
    }

    private void rememberLevel(Evolution evo, Species from, Species to, int level) {
        editedPairs.add(pair(from.getNumber(), to.getNumber()));
        editedLevelEvolutions.add(evo);
        editedLevels.add(level);
    }

    // ---------------------------------------------------------------- stone evolutions also by level

    /**
     * Added for YAO (13/10/2026, Phase 19). A Pokemon with exactly ONE evolution, reached by a stone, gets a second
     * evolution into the same Pokemon by plain leveling, keeping the stone. Pokemon with several evolutions
     * (Eevee, Gloom, Poliwhirl, Tyrogue, Wurmple...) are never touched, and neither is anything the user edited
     * or removed in the evolution editor (those choices always win).
     *
     * <p>Level: the game's own estimate for that evolution ({@link Evolution#getEstimatedEvoLvl()}, worked out from
     * how similar-sized Pokemon evolve by level, and already lowered by "make evolutions easier" when on). When
     * there is no estimate, {@code round(BST of the evolved Pokemon / 16)}, so a 500 BST evolution comes at 31.
     * It is then limited to {@code levelCap} (the "fully evolved by" or "make evolutions easier" level; 75% of it
     * when the evolved Pokemon evolves further), kept above the level the Pokemon itself evolved at, and kept
     * within 2 to 100.
     *
     * <p>Gen 1 and 2 structural additions are not supported by this editor yet. A Pokemon with no free evolution
     * slot is skipped. Every skip and the total are returned as notes for the log.
     *
     * @param levelCap the level every Pokemon is fully evolved by, or 0 for no limit
     */
    public List<String> addLevelRoutesToStoneEvolutions(int levelCap) {
        List<String> notes = new ArrayList<>();
        int gen = world.generation();
        if (!EvolutionSupport.canAddOrRemove(gen)) {
            notes.add("Stone evolutions also by level: structural evolution edits are not implemented for this generation; "
                    + "nothing was added.");
            return notes;
        }
        Set<Integer> touched = new HashSet<>();
        for (YaoSettings.EvolutionEdit edit : yao.getEvolutionEdits()) {
            touched.add(edit.fromSpecies());
        }
        for (YaoSettings.EvolutionRemoval removal : yao.getEvolutionRemovals()) {
            touched.add(removal.fromSpecies());
        }
        java.util.Collection<Species> all = world.allSpecies();
        List<Species> candidates = new ArrayList<>();
        if (all != null) {
            candidates.addAll(all);
        } else {
            for (int number = 1; number <= 2000; number++) {
                Species sp = world.species(number);
                if (sp != null) {
                    candidates.add(sp);
                }
            }
        }
        int added = 0;
        int fullSlots = 0;
        List<String> examples = new ArrayList<>();
        Set<Species> seen = new HashSet<>();
        int maxSlots = EvolutionSupport.maxEvolutions(gen);
        for (Species from : candidates) {
            if (from == null || !seen.add(from) || countReal(from) == 0) {
                continue;
            }
            List<Evolution> stoneEvos = new ArrayList<>();
            for (Evolution evo : from.getEvolutionsFrom()) {
                if (evo.getType() != EvolutionType.NONE && isStone(evo.getType())) {
                    stoneEvos.add(evo);
                }
            }
            if (stoneEvos.isEmpty()) {
                continue;
            }
            if (touched.contains(from.getNumber())) {
                notes.add("Stone evolutions also by level: " + from.getFullName() + " was edited by you; left as it is.");
                continue;
            }
            for (Evolution stone : stoneEvos) {
                Species to = stone.getTo();
                if (editedPairs.contains(pair(from.getNumber(), to.getNumber()))) {
                    continue;
                }
                boolean alreadyLevel = false;
                for (Evolution ex : from.getEvolutionsFrom()) {
                    if (ex.getTo() == to && ex.getType().usesLevelThreshold()) {
                        alreadyLevel = true;
                        break;
                    }
                }
                if (alreadyLevel) {
                    continue;
                }
                if (countReal(from) >= maxSlots) {
                    fullSlots++;
                    notes.add("Stone evolutions also by level: " + from.getFullName() + " has no free evolution slot ("
                            + countReal(from) + "/" + maxSlots + "); skipped " + to.getFullName() + ".");
                    break;
                }
                int level = stone.getEstimatedEvoLvl() > 1 ? stone.getEstimatedEvoLvl()
                        : (int) Math.round(bstOf(to) / 16.0);
                // Added 19/12/2026: strong single-evolution lines (e.g. Feebas -> Milotic, Onix -> Steelix)
                // respect the configurable single-evolution level floor (default Lv 30, 0 = off).
                int singleFloor = yao.getEvolutionScaleSingleFloor();
                if (singleFloor > 0 && isStrongSingleEvolution(from, to)) {
                    level = Math.max(singleFloor, level);
                }
                if (levelCap > 0) {
                    int cap = to.getEvolutionsFrom().stream().anyMatch(e -> e.getType() != EvolutionType.NONE)
                            ? (int) Math.ceil(0.75 * levelCap) : levelCap;
                    level = Math.min(level, cap);
                }
                for (Evolution before : from.getEvolutionsTo()) {
                    if (before.getType().usesLevelThreshold()) {
                        level = Math.max(level, before.getExtraInfo() + 1);
                    }
                }
                level = Math.max(2, Math.min(100, level));
                EvolutionType chosen = pickNonCollidingLevelType(from, stone.getType(), level, gen, stoneEvos.size() > 1);
                if (chosen == null) {
                    notes.add("Stone evolutions also by level: no distinct level trigger left for "
                            + from.getFullName() + " to " + to.getFullName() + "; skipped.");
                    continue;
                }
                Evolution created = new Evolution(from, to, chosen, level);
                from.getEvolutionsFrom().add(created);
                to.getEvolutionsTo().add(created);
                added++;
                if (examples.size() < 6) {
                    examples.add(from.getFullName() + " to " + to.getFullName() + " (" + chosen + " Lv " + level + ")");
                }
            }
        }
        notes.add("Stone evolutions also by level: added " + added + " non-colliding level route(s)"
                + (examples.isEmpty() ? "" : " (for example " + String.join(", ", examples) + ")")
                + (fullSlots > 0 ? "; " + fullSlots + " species had no free slots" : "")
                + ". The original stones still work.");
        return notes;
    }

    /** Picks a supported level-based trigger for {@code from} that does not overlap with any existing evolution. */
    private static EvolutionType pickNonCollidingLevelType(Species from, EvolutionType stoneType, int level, int gen,
                                                           boolean multiStone) {
        List<EvolutionType> order = new ArrayList<>();
        if (stoneType == EvolutionType.STONE_MALE_ONLY) {
            order.add(EvolutionType.LEVEL_MALE_ONLY);
        } else if (stoneType == EvolutionType.STONE_FEMALE_ONLY) {
            order.add(EvolutionType.LEVEL_FEMALE_ONLY);
        } else if (multiStone && stoneType == EvolutionType.ITEM_DAY) {
            order.add(EvolutionType.LEVEL_DAY);
        } else if (multiStone && stoneType == EvolutionType.ITEM_NIGHT) {
            order.add(EvolutionType.LEVEL_NIGHT);
        }
        if (!multiStone) {
            order.add(EvolutionType.LEVEL);
        }
        order.add(EvolutionType.LEVEL_DAY);
        order.add(EvolutionType.LEVEL_NIGHT);
        order.add(EvolutionType.LEVEL_MALE_ONLY);
        order.add(EvolutionType.LEVEL_FEMALE_ONLY);
        order.add(EvolutionType.LEVEL_ATTACK_HIGHER);
        order.add(EvolutionType.LEVEL_DEFENSE_HIGHER);
        order.add(EvolutionType.LEVEL_ATK_DEF_SAME);
        if (multiStone) {
            order.add(EvolutionType.LEVEL);
        }
        for (EvolutionType candidate : order) {
            if (EvolutionSupport.supports(gen, candidate) && overlapWith(from, null, candidate, level) == null) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean isStrongSingleEvolution(Species from, Species to) {
        return from != null && to != null
                && from.getEvolutionsTo().isEmpty()
                && !hasRealEvolution(to)
                && bstOf(to) >= 480;
    }

    private static int bstOf(Species species) {
        return species.getBaseStats() == null ? 400 : species.getBST(false);
    }

    private static boolean isStone(EvolutionType type) {
        return type == EvolutionType.STONE || type == EvolutionType.STONE_MALE_ONLY
                || type == EvolutionType.STONE_FEMALE_ONLY
                || type == EvolutionType.ITEM
                || type == EvolutionType.ITEM_DAY
                || type == EvolutionType.ITEM_NIGHT;
    }

    // ---------------------------------------------------------------- level edits and scale

    /** Re-applies the user's own levels (the game's "make evolutions easier" may have changed them), then scales. */
    public List<String> applyLevels() {
        List<String> notes = new ArrayList<>();
        for (int i = 0; i < editedLevelEvolutions.size(); i++) {
            Evolution evo = editedLevelEvolutions.get(i);
            if (evo.getType().usesLevelThreshold() && evo.getExtraInfo() != editedLevels.get(i)) {
                evo.updateEvolutionMethod(evo.getType(), editedLevels.get(i));
            }
        }

        int percent = yao.getEvolutionScalePercent();
        int minLevel = yao.getEvolutionScaleMinLevel();
        YaoSettings.EvolutionScaleScope scope = yao.getEvolutionScaleScope();
        int minGap = yao.getEvolutionScaleMinGap();
        int singleFloor = yao.getEvolutionScaleSingleFloor();
        if (percent > 0) {
            int changed = 0;
            List<String> examples = new ArrayList<>();
            Set<Species> seen = new HashSet<>();
            java.util.Map<Evolution, Integer> originalLevels = new java.util.IdentityHashMap<>();
            List<Species> orderedSpecies = new ArrayList<>();
            for (int number = 1; number <= 2000; number++) {
                Species from = world.species(number);
                if (from == null || !seen.add(from)) {
                    continue;
                }
                orderedSpecies.add(from);
            }
            // Pass 1: scale eligible evolutions according to stage scope.
            for (Species from : orderedSpecies) {
                for (Evolution evo : from.getEvolutionsFrom()) {
                    if (!evo.getType().usesLevelThreshold()
                            || editedPairs.contains(pair(from.getNumber(), evo.getTo().getNumber()))) {
                        continue; // the user's own choices are never scaled
                    }
                    boolean targetEvolvesFurther = hasRealEvolution(evo.getTo());
                    if (scope == YaoSettings.EvolutionScaleScope.NON_FINAL && !targetEvolvesFurther) {
                        continue;
                    }
                    if (scope == YaoSettings.EvolutionScaleScope.FINAL_ONLY && targetEvolvesFurther) {
                        continue;
                    }
                    int level = evo.getExtraInfo();
                    if (level >= minLevel) {
                        int scaled = Math.max(2, (int) Math.round(level * (100 - percent) / 100.0));
                        // Strong single-evolution lines (e.g. Feebas -> Milotic, Wimpod -> Golisopod) respect the configurable floor.
                        if (singleFloor > 0 && isStrongSingleEvolution(from, evo.getTo()) && level >= singleFloor) {
                            scaled = Math.max(singleFloor, scaled);
                        }
                        if (scaled < level) {
                            originalLevels.put(evo, level);
                            evo.updateEvolutionMethod(evo.getType(), scaled);
                        }
                    }
                }
            }
            // Pass 2: enforce minimum level gap between consecutive stages in multi-stage lines
            // so scaling never crams stage 2 and stage 3 right next to each other (never raises above original).
            if (minGap > 0) {
                for (Species mid : orderedSpecies) {
                    int prevMax = 0;
                    for (Evolution in : mid.getEvolutionsTo()) {
                        if (in.getType().usesLevelThreshold()) {
                            prevMax = Math.max(prevMax, in.getExtraInfo());
                        }
                    }
                    if (prevMax <= 0) continue;
                    for (Evolution out : mid.getEvolutionsFrom()) {
                        Integer orig = originalLevels.get(out);
                        if (orig == null) continue;
                        int cur = out.getExtraInfo();
                        int floored = Math.min(orig, prevMax + minGap);
                        if (cur < floored) {
                            out.updateEvolutionMethod(out.getType(), floored);
                        }
                    }
                }
            }
            for (Species from : orderedSpecies) {
                for (Evolution evo : from.getEvolutionsFrom()) {
                    Integer orig = originalLevels.get(evo);
                    if (orig != null && evo.getExtraInfo() < orig) {
                        changed++;
                        if (examples.size() < 5) {
                            examples.add(from.getFullName() + " " + orig + " to " + evo.getExtraInfo());
                        }
                    }
                }
            }
            notes.add("Evolution levels of " + minLevel + " or more were lowered by " + percent + " percent: "
                    + changed + " evolution(s)" + (examples.isEmpty() ? "" : " (for example "
                    + String.join(", ", examples) + ")") + ".");
        }
        return notes;
    }

    /** Re-applies manual user level edits after any post-scale ceiling cap so user numbers always win. */
    public void reapplyManualLevels() {
        for (int i = 0; i < editedLevelEvolutions.size(); i++) {
            Evolution evo = editedLevelEvolutions.get(i);
            if (evo.getType().usesLevelThreshold() && evo.getExtraInfo() != editedLevels.get(i)) {
                evo.updateEvolutionMethod(evo.getType(), editedLevels.get(i));
            }
        }
    }

    private static boolean hasRealEvolution(Species sp) {
        if (sp == null) return false;
        for (Evolution e : sp.getEvolutionsFrom()) {
            if (e.getType() != EvolutionType.NONE) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- checks

    private String checkParameter(EvolutionType type, int extra) {
        if (type.usesLevelThreshold()) {
            return extra >= 1 && extra <= 100 ? null : "level " + extra + " is not between 1 and 100";
        }
        if (type.usesItem()) {
            return world.itemExists(extra) ? null : "item #" + extra + " does not exist in this game";
        }
        if (type.usesMove()) {
            return world.moveExists(extra) ? null : "move #" + extra + " does not exist in this game";
        }
        if (type.usesSpecies()) {
            return world.species(extra) != null ? null : "Pokemon #" + extra + " does not exist in this game";
        }
        return null; // happiness, trade, location types and the like carry no number the user chooses
    }

    private static String describe(EvolutionType type, int extra) {
        if (type.usesLevelThreshold()) {
            return type + " at level " + extra;
        }
        if (type.usesItem() || type.usesMove() || type.usesSpecies()) {
            return type + " (#" + extra + ")";
        }
        return type.toString();
    }

    private static Evolution find(Species from, Species to) {
        for (Evolution evo : from.getEvolutionsFrom()) {
            if (evo.getTo() == to && evo.getType() != EvolutionType.NONE) {
                return evo;
            }
        }
        return null;
    }

    private static int countReal(Species from) {
        int n = 0;
        for (Evolution evo : from.getEvolutionsFrom()) {
            if (evo.getType() != EvolutionType.NONE) {
                n++;
            }
        }
        return n;
    }

    /** True if {@code start} can evolve (through any number of steps) into {@code target}. */
    private static boolean reaches(Species start, Species target) {
        Deque<Species> queue = new ArrayDeque<>();
        Set<Species> seen = new HashSet<>();
        queue.add(start);
        while (!queue.isEmpty()) {
            Species current = queue.poll();
            if (current == target) {
                return true;
            }
            if (seen.add(current)) {
                for (Evolution evo : current.getEvolutionsFrom()) {
                    if (evo.getType() != EvolutionType.NONE) {
                        queue.add(evo.getTo());
                    }
                }
            }
        }
        return false;
    }

    /**
     * The Pokemon that {@code from} already evolves into in a way that overlaps with this method, or null.
     * {@code ignored} is the evolution being replaced, which does not count.
     */
    private static Species overlapWith(Species from, Evolution ignored, EvolutionType type, int extra) {
        for (Evolution other : from.getEvolutionsFrom()) {
            if (other == ignored || other.getType() == EvolutionType.NONE) {
                continue;
            }
            if (overlaps(other.getType(), other.getExtraInfo(), type, extra)) {
                return other.getTo();
            }
        }
        return null;
    }

    /** The method with day or night and male or female stripped, so that "same way" can be compared. */
    private static EvolutionType kind(EvolutionType type) {
        EvolutionType timeless = type.timeless();
        EvolutionType base = timeless != null ? timeless : type;
        return switch (base) {
            case STONE_MALE_ONLY, STONE_FEMALE_ONLY -> EvolutionType.STONE;
            case LEVEL_MALE_ONLY, LEVEL_FEMALE_ONLY -> EvolutionType.LEVEL;
            default -> base;
        };
    }

    private static boolean oppositeVariants(EvolutionType a, EvolutionType b) {
        if (a.oppositeTime() == b) {
            return true;
        }
        return (a == EvolutionType.STONE_MALE_ONLY && b == EvolutionType.STONE_FEMALE_ONLY)
                || (a == EvolutionType.STONE_FEMALE_ONLY && b == EvolutionType.STONE_MALE_ONLY)
                || (a == EvolutionType.LEVEL_MALE_ONLY && b == EvolutionType.LEVEL_FEMALE_ONLY)
                || (a == EvolutionType.LEVEL_FEMALE_ONLY && b == EvolutionType.LEVEL_MALE_ONLY);
    }

    /**
     * Two evolutions of one Pokemon overlap when they happen the same way: the same kind of level up (whatever the
     * level, since the lower one always comes first), the same item, the same move, and so on. Day versus night and
     * male versus female are different ways.
     *
     * <p>Made {@code public} (11/10/2026, web UI feedback item 12) so the web interface can ask this exact rule
     * about a set of in-progress evolution edits (see {@code WebServer}'s {@code /api/evolution-conflicts}) and
     * highlight the rows live, instead of the frontend guessing at the rule with its own, less correct check.
     */
    public static boolean overlaps(EvolutionType a, int extraA, EvolutionType b, int extraB) {
        if (oppositeVariants(a, b)) {
            return false;
        }
        EvolutionType ka = kind(a);
        EvolutionType kb = kind(b);
        if (ka != kb) {
            return false;
        }
        if (ka.usesLevelThreshold()) {
            return true; // two level ups of the same kind: the lower level always wins, the other is unreachable
        }
        return extraA == extraB; // items, moves, species and the like must be the same to overlap
    }
}
