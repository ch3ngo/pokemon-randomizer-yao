package com.uprfvx.romio.romhandlers;

import java.util.ArrayList;
import java.util.List;

/**
 * Validated NPC-trade script edits, modified from FVX (19/10/2026).
 * Keep the original requested species for dialogue, but reject eggs instead of other species.
 * References: pret/pokeemerald and pret/pokefirered trade scripts and GetTradeSpecies;
 * pret/pokeheartgold and pret/pokeplatinum NPC trade scripts and GetPartyMonSpecies.
 * Both species getters deliberately return zero for an egg. No branch offsets change.
 */
final class AnySpeciesTradePatch {
    private AnySpeciesTradePatch() { }

    static List<Integer> gbaSites(byte[] rom) {
        byte[] signature = {0x22, 0x0D, (byte) 0x80, 9, (byte) 0x80, 6, 5};
        List<Integer> sites = new ArrayList<>();
        for (int i = 0; i + 11 < rom.length; i++) {
            boolean match = true;
            for (int j = 0; j < signature.length && match; j++) match = rom[i+j] == signature[j];
            if (!match) continue;
            int pointer = (rom[i+7]&255) | (rom[i+8]&255)<<8 | (rom[i+9]&255)<<16 | (rom[i+10]&255)<<24;
            if (pointer >= 0x08000000 && pointer - 0x08000000 < rom.length) sites.add(i);
        }
        return sites;
    }

    static void applyGba(byte[] rom, List<Integer> sites) {
        for (int i : sites) {
            rom[i] = 0x21; // compare variable to immediate zero, rather than requested-species variable
            rom[i+3] = 0;
            rom[i+4] = 0;
            rom[i+6] = 1; // reject only equal-to-zero, which is the egg sentinel
        }
    }

    static int word(byte[] data, int at) { return (data[at]&255) | (data[at+1]&255)<<8; }

    static List<Integer> dsSites(byte[] data, int requestedCommand, int startCommand) {
        List<Integer> sites = new ArrayList<>();
        for (int i = 0; i + 21 <= data.length; i++) {
            if (word(data,i) != requestedCommand || word(data,i+4) != 18
                    || word(data,i+8) != word(data,i+2) || word(data,i+10) != 28
                    || data[i+12] != 5 || word(data,i+17) != startCommand) continue;
            int speciesVariable = word(data,i+6);
            if ((speciesVariable & 0xF000) != 0x8000) continue;
            int delta = (data[i+13]&255) | (data[i+14]&255)<<8 | (data[i+15]&255)<<16 | (data[i+16]&255)<<24;
            int destination = i+17+delta;
            if (destination < 0 || destination >= data.length) continue;
            sites.add(i);
        }
        return sites;
    }

    static boolean hgssGenderCheck(byte[] data, int at) {
        int i = at - 13;
        return i >= 0 && word(data,i) == 17 && word(data,i+2) == 0x8006 && word(data,i+4) == 0
                && word(data,i+6) == 28 && data[i+8] == 1;
    }

    static void applyDs(byte[] data, List<Integer> sites) {
        for (int i : sites) {
            if (hgssGenderCheck(data,i)) {
                // Blackthorn also asks for a female. Make this one rejection comparison always false.
                int gender = i-13;
                data[gender] = 18;
                data[gender+4] = 6;
                data[gender+5] = (byte)0x80;
                data[gender+8] = 5;
            }
            data[i+4] = 17; // compare selected species to immediate zero
            data[i+8] = 0;
            data[i+9] = 0;
            data[i+12] = 1; // reject eggs, not every species different from the requested one
        }
    }
    /**
     * BW2 FieldTradeCheck: only the status 2 (wrong species) and 3 (wrong gender) stores change.
     * Egg/fused-Kyurem statuses and all surrounding calls remain intact.
     * Primary source: fuddlesworth/pokebw2, src/ov036/scrcmd_pokemon_misc.c, s01B5_FieldTradeCheck.
     */
    static List<Integer> gen5RuntimeSites(byte[] code, boolean sequel) {
        int[] words = {0x1C30,0x2105,0x2200,-1,-1,0x1C04,0x1C38,-1,-1,0x4284,
                0xD001,0x2002,0x8028,0x8828,0x2800,0xD111,0x1C38,-1,-1,0x2802,
                0xD00C,0x1C30,0x216E,0x2200,-1,-1,0x1C04,0x1C38,-1,-1,0x4284,
                0xD001,0x2003,0x8028,0x1C38,-1,-1,0x2000,0xB003,0xBDF0};
        if (!sequel) {
            for (int i=0; i<words.length; i++) {
                words[i] = switch(words[i]) {
                    case 0x1C30 -> 0x1C38;
                    case 0x1C38 -> 0x1C30;
                    case 0x1C04 -> 0x1C05;
                    case 0x4284 -> 0x4285;
                    case 0x8028 -> 0x8020;
                    case 0x8828 -> 0x8820;
                    case 0xB003 -> 0xB002;
                    case 0xBDF0 -> 0xBDF8;
                    default -> words[i];
                };
            }
        }
        List<Integer> sites = new ArrayList<>();
        for (int at = 6; at + words.length*2 <= code.length; at += 2) {
            if (word(code,at-6) != (sequel ? 0x8828 : 0x8820) || word(code,at-4) != 0x2800 || word(code,at-2) != 0xD10C) continue;
            boolean valid = true;
            for (int j=0; j<words.length && valid; j++) {
                if (words[j] != -1) valid = word(code,at+j*2) == words[j];
            }
            for (int bl : new int[]{6,14,34,48,56,70}) {
                valid &= (word(code,at+bl)&0xF800) == 0xF000 && (word(code,at+bl+2)&0xF800) == 0xF800;
            }
            if (valid) sites.add(at);
        }
        return sites;
    }

    static void applyGen5Runtime(byte[] code, List<Integer> sites) {
        for (int at : sites) {
            code[at+22] = 0; // movs r0,#0, success instead of species failure 2
            code[at+64] = 0; // success instead of gender failure 3
        }
    }

}
