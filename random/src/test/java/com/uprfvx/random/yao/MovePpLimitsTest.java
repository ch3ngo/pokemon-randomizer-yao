package com.uprfvx.random.yao;

import com.uprfvx.romio.constants.MoveIDs;
import com.uprfvx.romio.gamedata.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MovePpLimitsTest {
    private Move move(int id) {
        Move m = new Move();
        m.number = id;
        m.name = "Move " + id;
        m.pp = 20;
        m.category = MoveCategory.STATUS;
        return m;
    }

    @Test
    void recoveryAndSetupAreIndependentAndManualPpWins() {
        Move recovery = move(MoveIDs.recover), rest = move(MoveIDs.rest), manual = move(MoveIDs.softBoiled);
        manual.pp = 7;
        Move swords = move(MoveIDs.swordsDance), growl = move(MoveIDs.growl), attack = move(MoveIDs.drainPunch);
        Move protect = move(MoveIDs.protect), kingsShield = move(MoveIDs.kingsShield), obstruct = move(MoveIDs.obstruct);
        swords.statChangeMoveType = StatChangeMoveType.NO_DAMAGE_USER;
        swords.statChanges[0].stages = 2;
        attack.category = MoveCategory.PHYSICAL;
        var settings = new YaoSettings();
        settings.setHealingMovePp(5);
        settings.setBoostingMovePp(3);
        settings.setProtectingMovePp(5);
        settings.addMoveEdit(manual.number, Map.of("pp", "7"));
        MovePpLimits.apply(List.of(recovery, rest, manual, swords, growl, attack, protect, kingsShield, obstruct), settings);
        assertEquals(5, recovery.pp);
        assertEquals(5, rest.pp);
        assertEquals(7, manual.pp);
        assertEquals(3, swords.pp);
        assertEquals(5, protect.pp);
        assertEquals(5, kingsShield.pp);
        assertEquals(5, obstruct.pp);
        assertEquals(20, growl.pp);
        assertEquals(20, attack.pp);
    }

    @Test
    void mixedBoostsCountButDamagingSecondaryEffectsDoNot() {
        Move dance = move(MoveIDs.dragonDance);
        dance.statChangeMoveType = StatChangeMoveType.NO_DAMAGE_USER;
        dance.statChanges[0].stages = 1;
        dance.statChanges[1].stages = 1;
        assertTrue(MovePpLimits.isStrongBoost(dance));
        dance.category = MoveCategory.PHYSICAL;
        assertFalse(MovePpLimits.isStrongBoost(dance));
    }

    @Test
    void settingsRoundTripThroughTextBase64AndCopy() {
        var settings = new YaoSettings();
        settings.setHealingMovePp(500);
        settings.setBoostingMovePp(3);
        settings.setProtectingMovePp(5);
        assertEquals(63, settings.getHealingMovePp());
        assertFalse(settings.getWarnings().isEmpty());
        for (var result : List.of(settings.copy(), YaoSettings.fromText(settings.toText()),
                YaoSettings.fromBase64(settings.toBase64()))) {
            assertEquals(63, result.getHealingMovePp());
            assertEquals(3, result.getBoostingMovePp());
            assertEquals(5, result.getProtectingMovePp());
            assertFalse(result.isDefault());
        }
    }
}
