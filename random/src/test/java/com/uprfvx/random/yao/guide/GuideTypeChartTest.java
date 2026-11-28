package com.uprfvx.random.yao.guide;

import com.uprfvx.romio.gamedata.*;
import com.uprfvx.romio.romhandlers.Gen1RomHandler;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GuideTypeChartTest {
    @Test
    void exportsTheLoadedChartRatherThanAssumingModernRules() {
        var table = new TypeTable(List.of(Type.POISON, Type.BUG, Type.GHOST, Type.PSYCHIC));
        table.setEffectiveness(Type.POISON, Type.BUG, Effectiveness.DOUBLE);
        table.setEffectiveness(Type.GHOST, Type.PSYCHIC, Effectiveness.ZERO);
        var rom = new Gen1RomHandler() {
            @Override public TypeTable getTypeTable() { return table; }
        };
        var chart = GuideDataCollector.typeChart(rom);
        assertEquals(List.of("POISON", "BUG", "GHOST", "PSYCHIC"), chart.get("types"));
        var rows = (List<?>) chart.get("matrix");
        assertEquals(2.0, ((List<?>) rows.get(0)).get(1));
        assertEquals(0.0, ((List<?>) rows.get(2)).get(3));
        assertFalse(((List<?>) chart.get("types")).contains("FAIRY"));
    }
}
