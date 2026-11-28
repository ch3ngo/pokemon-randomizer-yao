package com.uprfvx.romio.romhandlers;

import com.uprfvx.romio.constants.ItemIDs;
import com.uprfvx.romio.gamedata.Evolution;
import com.uprfvx.romio.gamedata.EvolutionType;
import com.uprfvx.romio.gamedata.Species;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/** Shared data-only simplification, 19/10/2026. Evolution branches remain individually selectable. */
final class EasierEvolutionMethods {
    private EasierEvolutionMethods() { }

    static void apply(Collection<Species> species, int generation, boolean estimated, Consumer<Species> beforeChange) {
        for (Species from : species) {
            if (from == null) continue;
            List<Evolution> original = from.getEvolutionsFrom().stream().map(Evolution::new).toList();
            long branches = original.stream().filter(e -> e.getType() != EvolutionType.NONE)
                    .map(e -> e.getTo().getNumber()).distinct().count();
            for (Evolution evo : from.getEvolutionsFrom()) {
                EvolutionType type = evo.getType();
                boolean simplify = switch (type) {
                    case HAPPINESS_DAY, HAPPINESS_NIGHT, ITEM_DAY, ITEM_NIGHT, WITH_MOVE, WITH_OTHER,
                            MAGNETIC_FIELD, MOSS_ROCK, ICE_ROCK, HIGH_BEAUTY, FAIRY_AFFECTION, LEVEL_WITH_DARK,
                            LEVEL_UPSIDE_DOWN, LEVEL_RAIN, LEVEL_DAY, LEVEL_NIGHT, LEVEL_GAME_THIS,
                            LEVEL_GAME_OTHER, LEVEL_GAME_THIS_DAY, LEVEL_GAME_THIS_NIGHT,
                            LEVEL_GAME_OTHER_DAY, LEVEL_GAME_OTHER_NIGHT, SNOWY, LEVEL_DUSK,
                            LEVEL_ULTRA, STONE_ULTRA -> true;
                    default -> false;
                };
                if (!simplify) continue;
                if (branches > 1) {
                    // Identical LEVEL methods would silently make later branches unreachable.
                    // Stones also avoid a newly simplified Eevee route stealing every level-up.
                    int stone = unusedStone(from, preferredStone(type, generation), generation);
                    if (stone < 0) {
                        System.err.println("Easier evolution: " + from.getFullName()
                                + " keeps " + type + "; no distinct evolution stone is available.");
                        continue;
                    }
                    beforeChange.accept(from);
                    evo.updateEvolutionMethod(EvolutionType.STONE, stone);
                } else if (type == EvolutionType.HAPPINESS_DAY || type == EvolutionType.HAPPINESS_NIGHT) {
                    beforeChange.accept(from);
                    evo.updateEvolutionMethod(EvolutionType.HAPPINESS, 0);
                } else if (type == EvolutionType.STONE_ULTRA) {
                    beforeChange.accept(from);
                    evo.updateEvolutionMethod(EvolutionType.STONE, evo.getExtraInfo());
                } else {
                    beforeChange.accept(from);
                    int level = type.usesLevelThreshold() ? evo.getExtraInfo()
                            : estimated && evo.getEstimatedEvoLvl() > 0 ? evo.getEstimatedEvoLvl() : 35;
                    evo.updateEvolutionMethod(EvolutionType.LEVEL, Math.max(1, Math.min(100, level)));
                }
            }
        }
    }

    private static int preferredStone(EvolutionType type, int generation) {
        return switch (type) {
            case MOSS_ROCK -> ItemIDs.leafStone;
            case ICE_ROCK, SNOWY -> generation >= 7 ? ItemIDs.iceStone : ItemIDs.dawnStone;
            case FAIRY_AFFECTION -> ItemIDs.shinyStone;
            case LEVEL_DUSK -> ItemIDs.duskStone;
            case HAPPINESS_NIGHT, ITEM_NIGHT, LEVEL_NIGHT, LEVEL_GAME_THIS_NIGHT,
                    LEVEL_GAME_OTHER_NIGHT, LEVEL_GAME_OTHER -> ItemIDs.moonStone;
            default -> ItemIDs.sunStone;
        };
    }

    private static int unusedStone(Species from, int preferred, int generation) {
        List<Integer> stones = generation >= 7
                ? List.of(preferred, ItemIDs.sunStone, ItemIDs.moonStone, ItemIDs.leafStone, ItemIDs.waterStone,
                    ItemIDs.fireStone, ItemIDs.thunderStone, ItemIDs.duskStone, ItemIDs.dawnStone,
                    ItemIDs.shinyStone, ItemIDs.iceStone)
                : generation >= 4
                ? List.of(preferred, ItemIDs.sunStone, ItemIDs.moonStone, ItemIDs.leafStone, ItemIDs.waterStone,
                    ItemIDs.fireStone, ItemIDs.thunderStone, ItemIDs.duskStone, ItemIDs.dawnStone, ItemIDs.shinyStone)
                : List.of(preferred, ItemIDs.sunStone, ItemIDs.moonStone, ItemIDs.leafStone, ItemIDs.waterStone,
                    ItemIDs.fireStone, ItemIDs.thunderStone);
        return stones.stream().filter(item -> from.getEvolutionsFrom().stream().noneMatch(e ->
                        e.getType().usesItem() && e.getExtraInfo() == item))
                .findFirst().orElse(-1);
    }
}
