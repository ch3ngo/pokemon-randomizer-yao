package com.uprfvx.random.yao;

import com.uprfvx.random.web.SettingsSchema;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class GlobalLevelModifierTest {
    @Test
    void importedConflictsBecomeOneEffectiveModeWithoutChangingStoredPercentages() {
        var s = new SettingsSchema().build(Map.of("trainersLevelModified", true, "trainersLevelModifier", 50,
                "wildLevelsModified", true, "wildLevelModifier", -50, "staticLevelModified", true,
                "totemLevelsModified", true), -1, "test");
        s.getYaoSettings().setLevelModifierPercent(30);
        GlobalLevelModifier.resolveIndividualModifiers(s);
        assertFalse(s.isTrainersLevelModified()); assertFalse(s.isWildLevelsModified());
        assertFalse(s.isStaticLevelModified()); assertFalse(s.isTotemLevelsModified());
        assertEquals(50, s.getTrainersLevelModifier()); assertEquals(-50, s.getWildLevelModifier());
        assertEquals(30, s.getYaoSettings().getLevelModifierPercent());
        assertEquals(1, s.getYaoSettings().getRunNotes().size());
        GlobalLevelModifier.resolveIndividualModifiers(s);
        assertEquals(1, s.getYaoSettings().getRunNotes().size());
    }
    @Test
    void inactiveGlobalPreservesIndependentGroupChoices() {
        var s = new SettingsSchema().build(Map.of("trainersLevelModified", true, "wildLevelsModified", true), -1, "test");
        GlobalLevelModifier.resolveIndividualModifiers(s);
        assertTrue(s.isTrainersLevelModified()); assertTrue(s.isWildLevelsModified());
        assertEquals(50, GlobalLevelModifier.individualPercent(s, true, 50));
        assertEquals(0, GlobalLevelModifier.individualPercent(s, false, 50));
        s.getYaoSettings().setLevelModifierPercent(-30);
        assertEquals(0, GlobalLevelModifier.individualPercent(s, true, 50));
    }
}
