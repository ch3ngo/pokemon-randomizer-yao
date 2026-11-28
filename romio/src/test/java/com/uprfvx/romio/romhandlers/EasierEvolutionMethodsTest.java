package com.uprfvx.romio.romhandlers;

import com.uprfvx.romio.constants.ItemIDs;
import com.uprfvx.romio.gamedata.Evolution;
import com.uprfvx.romio.gamedata.EvolutionType;
import com.uprfvx.romio.gamedata.Species;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EasierEvolutionMethodsTest {
    private Evolution evolution(Species from, int target, EvolutionType method, int extra) {
        Evolution e = new Evolution(from, new Species(target), method, extra);
        e.setEstimatedEvoLvl(30);
        from.getEvolutionsFrom().add(e);
        return e;
    }

    @Test
    void removesWeatherPartyAndOrientationWhileKeepingTheirFinalThresholds() {
        for (EvolutionType method : List.of(EvolutionType.LEVEL_RAIN, EvolutionType.LEVEL_WITH_DARK,
                EvolutionType.LEVEL_UPSIDE_DOWN, EvolutionType.LEVEL_DAY, EvolutionType.LEVEL_DUSK)) {
            Species from = new Species(705);
            Evolution e = evolution(from, 706, method, 40);
            List<Species> changed = new ArrayList<>();
            EasierEvolutionMethods.apply(List.of(from), 7, false, changed::add);
            assertEquals(EvolutionType.LEVEL, e.getType(), method.name());
            assertEquals(40, e.getExtraInfo());
            assertEquals(List.of(from), changed);
        }
    }

    @Test
    void removesSpecialRequirementsWithoutMistakingTheirExtraInfoForALevel() {
        for (EvolutionType method : List.of(EvolutionType.WITH_OTHER, EvolutionType.WITH_MOVE,
                EvolutionType.MAGNETIC_FIELD, EvolutionType.MOSS_ROCK, EvolutionType.ICE_ROCK,
                EvolutionType.SNOWY, EvolutionType.HIGH_BEAUTY, EvolutionType.FAIRY_AFFECTION)) {
            Species from = new Species(1);
            Evolution e = evolution(from, 2, method, 999);
            EasierEvolutionMethods.apply(List.of(from), 7, true, ignored -> {});
            assertEquals(EvolutionType.LEVEL, e.getType());
            assertEquals(30, e.getExtraInfo());
        }
    }

    @Test
    void allEeveeBranchesStayDistinctAndExistingStonesStayUnchanged() {
        Species eevee = new Species(133);
        evolution(eevee, 134, EvolutionType.STONE, ItemIDs.waterStone);
        evolution(eevee, 135, EvolutionType.STONE, ItemIDs.thunderStone);
        evolution(eevee, 136, EvolutionType.STONE, ItemIDs.fireStone);
        evolution(eevee, 196, EvolutionType.HAPPINESS_DAY, 0);
        evolution(eevee, 197, EvolutionType.HAPPINESS_NIGHT, 0);
        evolution(eevee, 470, EvolutionType.MOSS_ROCK, 0);
        evolution(eevee, 471, EvolutionType.ICE_ROCK, 0);
        evolution(eevee, 700, EvolutionType.FAIRY_AFFECTION, 0);
        EasierEvolutionMethods.apply(List.of(eevee), 6, false, ignored -> {});
        assertEquals(8, eevee.getEvolutionsFrom().size());
        assertTrue(eevee.getEvolutionsFrom().stream().allMatch(e -> e.getType() == EvolutionType.STONE));
        assertEquals(8, eevee.getEvolutionsFrom().stream().map(Evolution::getExtraInfo).distinct().count());
        assertEquals(ItemIDs.waterStone, eevee.getEvolutionsFrom().getFirst().getExtraInfo());
    }

    @Test
    void alternateMethodsForTheSameTargetDoNotBecomeAnUnnecessaryStoneBranch() {
        Species from = new Species(349);
        Evolution trade = evolution(from, 350, EvolutionType.TRADE_ITEM, ItemIDs.prismScale);
        Evolution beauty = evolution(from, 350, EvolutionType.HIGH_BEAUTY, 170);
        EasierEvolutionMethods.apply(List.of(from), 6, false, ignored -> {});
        assertEquals(EvolutionType.TRADE_ITEM, trade.getType());
        assertEquals(EvolutionType.LEVEL, beauty.getType());
        assertEquals(35, beauty.getExtraInfo());
    }

    @Test
    void genTwoTimeBranchesUseExistingStonesAndOrdinaryMethodsStayUntouched() {
        Species eevee = new Species(133);
        Evolution day = evolution(eevee, 196, EvolutionType.HAPPINESS_DAY, 0);
        Evolution night = evolution(eevee, 197, EvolutionType.HAPPINESS_NIGHT, 0);
        Species other = new Species(1);
        Evolution ordinary = evolution(other, 2, EvolutionType.LEVEL, 16);
        EasierEvolutionMethods.apply(List.of(eevee, other), 2, false, ignored -> {});
        assertEquals(ItemIDs.sunStone, day.getExtraInfo());
        assertEquals(ItemIDs.moonStone, night.getExtraInfo());
        assertEquals(EvolutionType.LEVEL, ordinary.getType());
        assertEquals(16, ordinary.getExtraInfo());
    }
}
