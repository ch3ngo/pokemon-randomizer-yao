package com.uprfvx.romio.romhandlers;

import com.uprfvx.romio.gamedata.CriticalChance;
import com.uprfvx.romio.gamedata.Move;
import com.uprfvx.romio.gamedata.MoveCategory;
import com.uprfvx.romio.gamedata.StatChangeType;
import com.uprfvx.romio.gamedata.StatusType;
import com.uprfvx.romio.gamedata.Type;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Added for YAO (24/11/2026): the restricted write for a move whose effect belongs to the ROM's own table. Only the
 * fields that never depend on the effect may change; the effect-dependent bytes are left as the ROM stores them and
 * one warning names what was skipped.
 */
public class MoveDataEditEncoderSafeFieldsTest {

    private static Move move() {
        Move m = new Move();
        m.name = "Custom";
        m.number = 860;
        m.power = 20;
        m.pp = 10;
        m.hitratio = 90;
        m.type = Type.NORMAL;
        m.category = MoveCategory.PHYSICAL;
        m.effectIndex = 454;
        m.minHits = 1;
        m.maxHits = 1;
        return m;
    }

    private static byte[] record(long effectIndex) {
        byte[] d = new byte[40];
        d[0] = 1;                                    // normal type
        d[2] = 1;                                    // physical
        d[3] = 20;                                   // power
        d[4] = 90;                                   // accuracy
        d[5] = 10;                                   // PP
        d[6] = 0;                                    // priority
        d[7] = (byte) 0x11;                          // hits 1/1
        d[8] = 0;                                    // no status
        d[14] = 0;                                   // critical stage
        d[16] = (byte) (effectIndex & 0xFF);         // effect id low
        d[17] = (byte) ((effectIndex >> 8) & 0xFF);  // effect id high
        return d;
    }

    @Test
    public void restrictedWriteKeepsEveryEffectDependentByteAndWarns() {
        Move orig = move();
        Move cur = new Move(orig);
        cur.statusType = StatusType.BURN;
        cur.statusPercentChance = 30;
        cur.minHits = 2;
        cur.maxHits = 5;
        cur.criticalChance = CriticalChance.GUARANTEED;
        cur.statChanges[0].type = StatChangeType.ATTACK;
        cur.statChanges[0].stages = -1;
        cur.statChanges[0].percentChance = 100;
        cur.statChangeMoveType = com.uprfvx.romio.gamedata.StatChangeMoveType.DAMAGE_TARGET;
        byte[] d = record(454);
        byte[] before = d.clone();
        List<String> warnings = new ArrayList<>();

        MoveDataEditEncoder.safeEncodeGen5Plus(cur, orig, d, -1, -1, warnings, true);

        assertArrayEquals(before, d, "an effect-dependent edit must not touch the restricted record");
        assertEquals(1, warnings.size(), "the skipped edits must be reported once");
        assertTrue(warnings.get(0).contains("effect (id 454)"), warnings.get(0));
        assertTrue(warnings.get(0).contains("power, accuracy, PP, type, category and priority"), warnings.get(0));
    }

    @Test
    public void restrictedWriteStillAcceptsPriorityAndLeavesPowerToTheHandler() {
        Move orig = move();
        Move cur = new Move(orig);
        cur.priority = 2;
        cur.power = 120;
        byte[] d = record(454);
        List<String> warnings = new ArrayList<>();

        MoveDataEditEncoder.safeEncodeGen5Plus(cur, orig, d, -1, -1, warnings, true);

        assertEquals(2, d[6], "priority is an always-safe field");
        assertEquals(20, d[3], "the encoder never writes power; the handler's own code does");
        assertTrue(warnings.isEmpty(), "a priority-only edit has nothing to warn about");
    }

    @Test
    public void theFullWriteStillWritesEffectDependentFieldsWhenAllowed() {
        Move orig = move();
        Move cur = new Move(orig);
        cur.minHits = 2;
        cur.maxHits = 5;
        byte[] d = record(454);
        List<String> warnings = new ArrayList<>();

        MoveDataEditEncoder.safeEncodeGen5Plus(cur, orig, d, -1, -1, warnings, false);

        assertEquals((byte) 0x52, d[7], "the unrestricted path stores the edited hit nibbles");
        assertTrue(warnings.isEmpty());
    }
}
