package com.uprfvx.romio.romhandlers;

import java.util.ArrayList;
import java.util.List;

/** Validated GB trade-acceptance and animation patches, 19/10/2026. Cancellation and completion flags stay native. */
final class GbAnySpeciesTradePatch {
    private GbAnySpeciesTradePatch() { }

    record Plan(int generation, int check, int transfer, int selectedAddress) { }

    private static List<Integer> find(byte[] data, int... pattern) {
        List<Integer> hits = new ArrayList<>();
        for (int p = 0; p + pattern.length <= data.length; p++) {
            boolean match = true;
            for (int i = 0; i < pattern.length; i++) {
                if (pattern[i] >= 0 && (data[p + i] & 255) != pattern[i]) { match = false; break; }
            }
            if (match) hits.add(p);
        }
        return hits;
    }

    static Plan inspect(byte[] data, int generation) {
        List<Integer> checks = generation == 2
                ? find(data, 0x1e, 1, 0xcd, -1, -1, 0xfa, -1, -1, 0xbe, 0x3e, 2, 0x20, -1,
                        0xcd, -1, -1, 0x3e, 2, 0x38, -1, 6, 1)
                : find(data, 0xfa, -1, -1, 0x47, 0xfa, -1, -1, 0xb8, 0x3e, 2, 0x20, -1,
                        0xfa, -1, -1, 0x21, -1, -1, 1);
        if (checks.size() != 1) return null;
        int check = checks.getFirst();
        int selected = (data[check + (generation == 2 ? 6 : 5)] & 255)
                | (data[check + (generation == 2 ? 7 : 6)] & 255) << 8;
        if (selected < 0xc000 || selected > 0xdfff) return null;
        List<Integer> transfers = generation == 2
                ? find(data, 0x1e, 1, 0xcd, data[check + 3] & 255, data[check + 4] & 255,
                        0x7e, 0xea, -1, -1, 0x1e, 2, 0xcd, data[check + 3] & 255,
                        data[check + 4] & 255, 0x7e, 0xea)
                : find(data, 0x21, -1, -1, 0xfa, data[check + 1] & 255, data[check + 2] & 255,
                        0x22, 0xfa, -1, -1, 0x77, 0x21);
        transfers.removeIf(p -> p / 0x4000 != check / 0x4000);
        return transfers.size() == 1 ? new Plan(generation, check, transfers.getFirst(), selected) : null;
    }

    static void apply(byte[] data, Plan plan) {
        int p = plan.check();
        if (plan.generation() == 2) {
            // LD A,[selected]; CP EGG; NOPs; LD A,wrong; JR Z,original rejection.
            // Keep the relative branch at its original address, and reject eggs explicitly.
            byte[] guard = {(byte) 0xfa, (byte) plan.selectedAddress(), (byte) (plan.selectedAddress() >>> 8),
                    (byte) 0xfe, (byte) 253, 0, 0, 0, 0};
            System.arraycopy(guard, 0, data, p, guard.length);
            data[p + 11] = 0x28;
            // Any species also removes requested-gender restrictions. Clear carry for the later JR C.
            data[p + 13] = (byte) 0xaf;
            data[p + 14] = data[p + 15] = 0;
            int t = plan.transfer();
            data[t] = (byte) 0xfa;
            data[t + 1] = (byte) plan.selectedAddress();
            data[t + 2] = (byte) (plan.selectedAddress() >>> 8);
            data[t + 3] = data[t + 4] = data[t + 5] = 0;
        } else {
            data[p + 7] = (byte) 0xbf; // CP A: accept any selected species. Gen 1 has no eggs.
            data[plan.transfer() + 4] = (byte) plan.selectedAddress();
            data[plan.transfer() + 5] = (byte) (plan.selectedAddress() >>> 8);
        }
    }
}
