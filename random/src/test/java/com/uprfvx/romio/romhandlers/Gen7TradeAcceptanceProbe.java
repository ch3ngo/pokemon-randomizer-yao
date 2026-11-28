package com.uprfvx.romio.romhandlers;

import com.uprfvx.romio.ctr.AMX;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Executes the retail AMX acceptance branch with stubbed UI natives, without distributing cartridge scripts. */
final class Gen7TradeAcceptanceProbe {
    private Gen7TradeAcceptanceProbe() { }

    static void verify(byte[] script) throws Exception {
        assertTrue(Gen7AnySpeciesTradePatch.verifiedScript(script));
        for (int species : new int[]{1, 25, 150, 721, 800}) {
            var offered = new Machine(script, species, false, false).run();
            assertTrue(offered.accepted, "Non-egg species " + species);
            assertEquals(1, offered.eggChecks);
            assertFalse(new Machine(script, species, true, false).run().accepted, "Egg rejected");
        }
        var cancel = new Machine(script, 25, false, true).run();
        assertFalse(cancel.accepted);
        assertEquals(0, cancel.eggChecks, "Cancellation exits before inspecting a Pokemon");
    }

    private static int word(byte[] data, int p) {
        return (data[p] & 255) | (data[p + 1] & 255) << 8 | (data[p + 2] & 255) << 16 | data[p + 3] << 24;
    }

    private static int hash(String name) {
        int value = 0;
        for (char c : name.toCharArray()) value = value * 131 ^ c;
        return value;
    }

    private static final class Machine {
        final byte[] code;
        final Map<Integer, Integer> memory = new HashMap<>();
        final Map<Integer, Integer> natives = new HashMap<>();
        final int frame = 0x10000, species;
        final boolean egg, cancel;
        int pc, pri, alt, sp = frame - 176, eggChecks;
        boolean accepted;

        Machine(byte[] script, int species, boolean egg, boolean cancel) throws Exception {
            this.species = species; this.egg = egg; this.cancel = cancel;
            code = new AMX(script).decData;
            int table = word(script, 36), end = word(script, 40);
            for (int p = table; p < end; p += 8) natives.put((p - table) / 8, word(script, p + 4));
            int start = word(script, 12), codeLength = word(script, 16) - start;
            List<Integer> selections = new ArrayList<>();
            for (int p = 0; p + 12 <= codeLength; p += 4) {
                if (word(code, p) == 135 && natives.getOrDefault(word(code, p + 4), 0) == hash("CallBoxFieldTrade")
                        && word(code, p + 8) == 8) selections.add(p + 12);
            }
            assertEquals(1, selections.size());
            pc = selections.getFirst();
            memory.put(frame - 152 + 116, 0); // any species
            memory.put(frame - 152 + 120, 3); // any gender
            memory.put(frame - 152 + 124, 255); // any nature
            memory.put(frame - 152 + 128, -1); // any origin
            memory.put(frame - 152 + 132, -1); // any move
        }

        int read(int p) { return memory.getOrDefault(p, 0); }
        void push(int value) { sp -= 4; memory.put(sp, value); }
        int pop() { int result = read(sp); sp += 4; return result; }

        Machine run() {
            for (int step = 0; step < 10000; step++) {
                int raw = word(code, pc), op = raw & 65535, packed = raw >> 16;
                pc += 4;
                switch (op) {
                    case 9 -> pri = read(pri);
                    case 11 -> { pri = word(code, pc); pc += 4; }
                    case 12 -> { alt = word(code, pc); pc += 4; }
                    case 35 -> { int old = pri; pri = alt; alt = old; }
                    case 36 -> push(pri);
                    case 37 -> push(alt);
                    case 39 -> { push(word(code, pc)); pc += 4; }
                    case 43 -> alt = pop();
                    case 48 -> { assertEquals(2, pri, "The script's normal rejected/cancelled return"); return this; }
                    case 49 -> {
                        // Camera/message helpers have no role in the acceptance decision.
                        pc += 4;
                        int bytes = pop(); assertTrue(bytes >= 0 && bytes <= 256);
                        sp += bytes; pri = 0;
                    }
                    case 51, 53, 54, 55, 56, 61, 62, 63, 64 -> {
                        int target = pc - 4 + word(code, pc); pc += 4;
                        boolean jump = switch (op) {
                            case 51 -> true; case 53 -> pri == 0; case 54 -> pri != 0;
                            case 55 -> pri == alt; case 56 -> pri != alt;
                            case 61 -> pri < alt; case 62 -> pri <= alt;
                            case 63 -> pri > alt; default -> pri >= alt;
                        };
                        if (jump) pc = target;
                    }
                    case 89 -> pri = 0;
                    case 90 -> alt = 0;
                    case 135 -> {
                        int nativeId = natives.getOrDefault(word(code, pc), 0), bytes = word(code, pc + 4);
                        pc += 8;
                        if (nativeId == hash("PokeTradeLoad")) { accepted = true; return this; }
                        if (nativeId == hash("GetSelectMonsIsEgg")) { eggChecks++; pri = egg ? 1 : 0; }
                        else if (nativeId == hash("GetSelectMonsNo")) pri = species;
                        else if (nativeId == hash("WorkGet")) pri = read(sp) == 0x800c && cancel ? 254 : 0;
                        else if (nativeId == hash("GetSelectMonsWazaNum")) pri = 4;
                        else pri = 0;
                        assertTrue(bytes >= 0 && bytes <= 256);
                        sp += bytes;
                    }
                    case 155 -> { pri = read(frame + word(code, pc)); alt = read(frame + word(code, pc + 4)); pc += 8; }
                    case 157 -> { memory.put(frame + word(code, pc), word(code, pc + 4)); pc += 8; }
                    case 164 -> pri = read(frame + packed);
                    case 165 -> alt = read(frame + packed);
                    case 171 -> pri = packed;
                    case 172 -> alt = packed;
                    case 173 -> pri = frame + packed;
                    case 174 -> alt = frame + packed;
                    case 177 -> memory.put(frame + packed, pri);
                    case 188 -> push(packed);
                    case 190 -> push(read(frame + packed));
                    case 191 -> sp += packed;
                    case 197 -> pri += packed;
                    default -> fail("Unmodelled acceptance opcode " + op + " at " + Integer.toHexString(pc - 4));
                }
            }
            return fail("Acceptance branch did not terminate");
        }
    }
}
