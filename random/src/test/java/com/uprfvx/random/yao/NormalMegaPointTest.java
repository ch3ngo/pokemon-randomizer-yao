package com.uprfvx.random.yao;

import com.uprfvx.random.web.SettingsSchema;
import com.uprfvx.romio.constants.N3DSConstants;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class NormalMegaPointTest {
    @Test
    void normalPointsUseThePlayerUnlockReferenceForEveryMegaGame() {
        assertEquals(32,NormalMegaPoint.baseLevel(6,N3DSConstants.Type_XY));
        assertEquals(30,NormalMegaPoint.baseLevel(6,N3DSConstants.Type_ORAS));
        assertEquals(61,NormalMegaPoint.baseLevel(7,N3DSConstants.Type_SM));
        assertEquals(60,NormalMegaPoint.baseLevel(7,N3DSConstants.Type_USUM));
        assertEquals(0,NormalMegaPoint.baseLevel(5,0));
        assertEquals(0,NormalMegaPoint.baseLevel(6,100));
    }
    @Test
    void globalLevelScalingOverridesTrainerScalingAndStaysIndependentOfEarlyPlayerAccess() {
        var settings = new SettingsSchema().build(Map.of("trainersLevelModified",true,"trainersLevelModifier",20),-1,"X");
        settings.getYaoSettings().setLevelModifierPercent(20);
        assertEquals(38,NormalMegaPoint.level(6,N3DSConstants.Type_XY,settings));
        assertEquals(36,NormalMegaPoint.level(6,N3DSConstants.Type_ORAS,settings));
        assertEquals(73,NormalMegaPoint.level(7,N3DSConstants.Type_SM,settings));
        assertEquals(72,NormalMegaPoint.level(7,N3DSConstants.Type_USUM,settings));
        settings.getYaoSettings().setEarlyPlayerMega(true);
        assertEquals(38,NormalMegaPoint.level(6,N3DSConstants.Type_XY,settings));
        settings.getYaoSettings().setLevelModifierPercent(300);
        assertEquals(100,NormalMegaPoint.level(6,N3DSConstants.Type_XY,settings));
    }
    @Test
    void individualTrainerScalingStillWorksWhenGlobalIsOff() {
        var settings = new SettingsSchema().build(Map.of("trainersLevelModified",true,"trainersLevelModifier",50),-1,"X");
        assertEquals(48,NormalMegaPoint.level(6,N3DSConstants.Type_XY,settings));
        settings.getYaoSettings().setLevelModifierPercent(-50);
        assertEquals(16,NormalMegaPoint.level(6,N3DSConstants.Type_XY,settings));
    }

    @Test
    void automaticModeSurvivesTextCopyAndInactiveTierSelection() {
        var yao = new YaoSettings();yao.setMegaNormalPoint(true);
        assertFalse(yao.isDefault());assertTrue(yao.copy().isMegaNormalPoint());
        assertTrue(YaoSettings.fromText(yao.toText()).isMegaNormalPoint());
        yao.setMegaFinaleTiers(false,false,false,true,false,75);
        var loaded = YaoSettings.fromBase64(yao.toBase64());
        assertTrue(loaded.isMegaNormalPoint());assertEquals(75,loaded.getMegaFromLevel());
    }
}
