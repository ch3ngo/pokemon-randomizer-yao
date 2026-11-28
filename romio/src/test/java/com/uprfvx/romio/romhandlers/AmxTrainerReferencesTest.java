package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.io.ByteArrayOutputStream;
import java.nio.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AmxTrainerReferencesTest {
    private int packed(int op, int argument) { return op | argument << 16; }

    private byte[] script(int trainerPush) {
        int[] cells = {
                46, packed(162, 296), 129, 52,
                packed(188, 0), packed(188, 0), packed(188, 0), packed(188, 0), packed(188, 0), packed(188, 0),
                trainerPush, packed(188, 28), 49, 32, 48,
                130, 1, -8, 31120, -56,
                46, packed(190, 36), packed(190, 32), packed(190, 28), packed(190, 24), packed(190, 20),
                packed(190, 16), packed(190, 12), packed(188, 0), 135, 0, 32, 48
        };
        return encode(cells, "CallTrainerBattleCore");
    }

    private byte[] encode(int[] cells, String nativeName) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (int cell : cells) {
            List<Integer> groups = new ArrayList<>();
            int value = cell;
            while (true) {
                int group = value & 127; groups.add(group); value >>= 7;
                if (value == 0 && (group & 64) == 0 || value == -1 && (group & 64) != 0) break;
            }
            for (int i = groups.size() - 1; i >= 0; i--) body.write(groups.get(i) | (i > 0 ? 128 : 0));
        }
        int hash = 0;
        for (char c : nativeName.toCharArray()) hash = hash * 131 ^ c;
        var header = ByteBuffer.allocate(68).order(ByteOrder.LITTLE_ENDIAN);
        header.putInt(68 + body.size()).putInt(0x0a0af1e0).putShort((short) 28).putShort((short) 8);
        header.putInt(68).putInt(68 + cells.length * 4).putInt(68 + cells.length * 4).putInt(4096).putInt(0);
        header.putInt(60).putInt(60).putInt(68).putInt(68).putInt(68).putInt(68).putInt(68);
        header.putInt(0).putInt(hash);
        var raw = new ByteArrayOutputStream(); raw.writeBytes(header.array()); raw.writeBytes(body.toByteArray());
        return raw.toByteArray();
    }

    @Test
    void followsTheBattleWrapperAndKeepsScriptCaseIdentity() {
        var refs = AmxTrainerReferences.analyze(script(packed(188, 25)), 800);
        assertEquals(Set.of(25), refs.trainers());
        assertEquals(Map.of(31120, Set.of(25)), refs.scripts());
        assertEquals(Set.of(), AmxTrainerReferences.analyze(script(packed(188, 25)), 20).trainers());
    }

    @Test
    void resolvesOnlyLiteralGlobalCallsAndTerminatesRecursiveDispatch() {
        var refs = AmxTrainerReferences.analyze(encode(new int[]{46, packed(188, 31120), 135, 0, 4, 48},
                "GlobalCall"), 800);
        assertEquals(Set.of(31120), refs.globalCalls());
        assertEquals(Set.of(), refs.trainers());
        assertEquals(Set.of(23), AmxTrainerReferences.resolveScripts(refs.globalCalls(), Map.of(31121, Set.of(23)),
                Map.of(31120, Set.of(31121), 31121, Set.of(31120))));
        assertEquals(Set.of(), AmxTrainerReferences.analyze(encode(new int[]{46, packed(190, 31120), 135, 0, 4, 48},
                "GlobalCall"), 800).globalCalls());
    }

    @Test
    @Timeout(2)
    void refusesDynamicArgumentsAndMalformedScriptsInsteadOfScanningLiterals() {
        assertEquals(Set.of(), AmxTrainerReferences.analyze(script(packed(190, 25)), 800).trainers());
        assertEquals(Set.of(), AmxTrainerReferences.analyze(new byte[64], 800).trainers());
        byte[] embedded = new byte[script(packed(188, 25)).length + 8];
        System.arraycopy(script(packed(188, 25)), 0, embedded, 4, script(packed(188, 25)).length);
        assertEquals(Set.of(25), AmxTrainerReferences.inContainer(embedded, 800).getFirst().trainers());
    }
}
