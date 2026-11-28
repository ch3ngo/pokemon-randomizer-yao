package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  CtrForgettableHmsPatch.java - HM moves can be forgotten in X, Y,      --*/
/*--  Omega Ruby and Alpha Sapphire (Gen 6, 3DS).                           --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lets a Pokemon forget an HM move through the normal "which move should be forgotten?" prompt in the Gen 6 games
 * (X, Y, Omega Ruby, Alpha Sapphire), the same as FVX's "Forgettable HMs" tweak does for Gen 1 to 5.
 *
 * <p>How the games do it (found by static analysis of X (E) and Omega Ruby (E), 15/10/2026): the static code
 * ({@code code.bin}) has one small "is this move an HM?" function. In X/Y it compares the move against 15, 19, 57,
 * 70 and 127 (Cut, Fly, Surf, Strength, Waterfall). In ORAS it walks the HM part of the TM/HM move table
 * (6 entries from {@code table + 0xB8}) and then checks 291 (Dive). Nothing in {@code code.bin} calls it; it is
 * imported by four CRO modules: {@code DllWazaOboe.cro} (the move learning screen, used for level up, TMs, HMs and the
 * Move Reminder), {@code DllBattle.cro} (learning a move after a battle), {@code DllBag.cro} (it only picks the "HM"
 * label and numbering of the items) and {@code DllTradelist.cro}. In the move learning screen and in battle, every
 * call is {@code bl <import stub>} followed by {@code cmp r0, #0}: a non zero answer shows "HM moves can't be
 * forgotten now" (the move learning screen skips that when its own Move Deleter flag is set).
 *
 * <p>The patch changes only those call sites in {@code DllWazaOboe.cro} and {@code DllBattle.cro}: each
 * {@code bl <stub>} becomes {@code mov r0, #0} ("not an HM"), so the code goes on as for any other move. The function
 * itself is left alone, so the Bag still labels HMs as HMs. Everything is located by exact bytes, never by fixed
 * offsets: the function by its full instruction sequence (and, for ORAS, by its literal pointing at the TM/HM table),
 * the import stub through the CRO's own import table ({@code |static|} module, anonymous imports), and the call sites
 * by scanning the CRO's code segment. If anything is not exactly as expected (function missing or found twice, no
 * stub, a call site not followed by {@code cmp r0, #0}, a relocation touching a call site, no call site in one of the
 * two modules), nothing is changed and the result says why.
 *
 * <p>Gen 7 (Sun, Moon, Ultra Sun, Ultra Moon) has no HMs and no such check (checked in Sun and Ultra Sun), so this
 * class is not used there.
 */
public final class CtrForgettableHmsPatch {

    private CtrForgettableHmsPatch() {
    }

    /** Address the static module ({@code code.bin}) is loaded at. */
    static final int CODE_BASE = 0x100000;

    public static final String MOVE_LEARN_CRO = "DllWazaOboe.cro";
    public static final String DEFAULT_BATTLE_CRO = "DllBattle.cro";

    /**
     * X and Y: {@code cmp r0,#15; cmpne r0,#19; beq yes; cmp r0,#57; cmpne r0,#70; beq yes; cmp r0,#127; movne r0,#0;
     * bne end; yes: mov r0,#1; end: bx lr}.
     */
    static final int[] IS_HM_XY = {0xE350000F, 0x13500013, 0x0A000005, 0xE3500039, 0x13500046, 0x0A000002,
            0xE350007F, 0x13A00000, 0x1A000000, 0xE3A00001, 0xE12FFF1E};

    /**
     * Omega Ruby and Alpha Sapphire: {@code ldr r3,=table; mov r1,#0; loop: add r2,r3,r1,lsl#1; ldrh ip,[r2,#0xB8];
     * cmp ip,r0; ldrhne r2,[r2,#0xBA]; cmpne r2,r0; beq yes; add r1,r1,#2; cmp r1,#6; blo loop;
     * sub r1,r0,#0x100; subs r1,r1,#0x23; movne r0,#0; bne end; yes: mov r0,#1; end: bx lr}, followed by the literal
     * (the address of the TM/HM move table).
     */
    static final int[] IS_HM_ORAS = {0xE59F303C, 0xE3A01000, 0xE0832081, 0xE1D2CBB8, 0xE15C0000, 0x11D22BBA,
            0x11520000, 0x0A000006, 0xE2811002, 0xE3510006, 0x3AFFFFF6, 0xE2401C01, 0xE2511023, 0x13A00000,
            0x1A000000, 0xE3A00001, 0xE12FFF1E};

    /** {@code ldr pc, [pc, #-4]}: the CRO import stub, followed by the word the loader fills in. */
    static final int IMPORT_STUB = 0xE51FF004;
    /** {@code cmp r0, #0}, expected right after each call. */
    static final int CMP_R0_0 = 0xE3500000;
    /** {@code mov r0, #0}, written over each call. */
    static final int MOV_R0_0 = 0xE3A00000;
    /** CRO patch type R_ARM_ABS32. */
    static final int PATCH_ABS32 = 2;

    /** What a successful check found: the function's address and, per CRO, the call sites (file offsets). */
    public record Plan(int functionAddress, List<Integer> moveLearnSites, List<Integer> battleSites) {
    }

    /** Either a plan or the reason there is none. */
    public record Check(Plan plan, String reason) {
        public boolean ok() {
            return plan != null;
        }
    }

    private static int word(byte[] data, int offset) {
        return ByteBuffer.wrap(data, offset, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
    }

    private static void putWord(byte[] data, int offset, int value) {
        ByteBuffer.wrap(data, offset, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(value);
    }

    /** Offsets (word aligned) where the whole sequence occurs. */
    private static List<Integer> findAll(byte[] code, int[] sequence) {
        List<Integer> found = new ArrayList<>();
        for (int i = 0; i + sequence.length * 4 <= code.length; i += 4) {
            if (word(code, i) != sequence[0]) {
                continue;
            }
            boolean match = true;
            for (int k = 1; k < sequence.length && match; k++) {
                match = word(code, i + 4 * k) == sequence[k];
            }
            if (match) {
                found.add(i);
            }
        }
        return found;
    }

    /**
     * The address of the "is this move an HM?" function, or a negative number if it is not found exactly once.
     *
     * @param tmTableOffset offset of the TM/HM move table in {@code code}, or a negative number if unknown (then the
     *                      ORAS version of the function cannot be confirmed and is not accepted)
     */
    static int findIsHmFunction(byte[] code, int tmTableOffset) {
        List<Integer> candidates = new ArrayList<>(findAll(code, IS_HM_XY));
        for (int offset : findAll(code, IS_HM_ORAS)) {
            int literalOffset = offset + IS_HM_ORAS.length * 4;
            if (tmTableOffset >= 0 && literalOffset + 4 <= code.length
                    && word(code, literalOffset) == CODE_BASE + tmTableOffset) {
                candidates.add(offset);
            }
        }
        return candidates.size() == 1 ? CODE_BASE + candidates.get(0) : -1;
    }

    /** Minimal reader of the parts of a CRO header needed here (layout per 3dbrew, "CRO0"). */
    private static final class Cro {
        final byte[] d;
        final int[] segOffset;
        final int[] segSize;

        Cro(byte[] d) {
            this.d = d;
            if (d.length < 0x138 || d[0x80] != 'C' || d[0x81] != 'R' || d[0x82] != 'O' || d[0x83] != '0') {
                throw new IllegalArgumentException("not a CRO module");
            }
            int tableOffset = word(d, 0xC8);
            int count = word(d, 0xCC);
            checkTable(tableOffset, count, 12);
            segOffset = new int[count];
            segSize = new int[count];
            for (int i = 0; i < count; i++) {
                segOffset[i] = word(d, tableOffset + 12 * i);
                segSize[i] = word(d, tableOffset + 12 * i + 4);
            }
        }

        void checkTable(int offset, int count, int entrySize) {
            if (offset < 0 || count < 0 || count > 0x100000 || (long) offset + (long) count * entrySize > d.length) {
                throw new IllegalArgumentException("CRO table out of range");
            }
        }

        /** File offset of a CRO "segment offset" (segment index in the low 4 bits), or -1. */
        int fileOffset(int segmentOffset) {
            int index = segmentOffset & 0xF;
            int offset = segmentOffset >>> 4;
            if (index >= segOffset.length || offset > segSize[index]) {
                return -1;
            }
            return segOffset[index] + offset;
        }

        String string(int offset) {
            int end = offset;
            while (end < d.length && d[end] != 0) {
                end++;
            }
            return new String(d, offset, end - offset, java.nio.charset.StandardCharsets.ISO_8859_1);
        }

        /** File offsets of the import stubs this module uses for a function of the static module. */
        List<Integer> stubsFor(int staticAddress) {
            List<Integer> stubs = new ArrayList<>();
            int moduleTable = word(d, 0xF0);
            int moduleCount = word(d, 0xF4);
            checkTable(moduleTable, moduleCount, 20);
            for (int m = 0; m < moduleCount; m++) {
                int base = moduleTable + 20 * m;
                if (!string(word(d, base)).equals("|static|")) {
                    continue;
                }
                int anonHead = word(d, base + 12);
                int anonCount = word(d, base + 16);
                checkTable(anonHead, anonCount, 8);
                for (int k = 0; k < anonCount; k++) {
                    int symbol = word(d, anonHead + 8 * k);
                    // the static module's code segment (index 0) starts at CODE_BASE
                    if ((symbol & 0xF) != 0 || CODE_BASE + (symbol >>> 4) != staticAddress) {
                        continue;
                    }
                    int batch = word(d, anonHead + 8 * k + 4);
                    for (int guard = 0; guard < 0x10000; guard++, batch += 12) {
                        checkTable(batch, 1, 12);
                        int target = fileOffset(word(d, batch));
                        int type = d[batch + 4] & 0xFF;
                        boolean last = d[batch + 5] != 0;
                        if (type != PATCH_ABS32 || target < 4 || word(d, target - 4) != IMPORT_STUB) {
                            throw new IllegalArgumentException("unexpected import patch");
                        }
                        stubs.add(target - 4);
                        if (last) {
                            break;
                        }
                    }
                }
            }
            return stubs;
        }

        /** File offsets of every word the loader rewrites (import patches and internal relocations). */
        Set<Integer> loaderPatchedWords() {
            Set<Integer> words = new HashSet<>();
            for (int[] table : new int[][]{{0xF8, 0xFC}, {0x128, 0x12C}}) {
                int offset = word(d, table[0]);
                int count = word(d, table[1]);
                checkTable(offset, count, 12);
                for (int i = 0; i < count; i++) {
                    int target = fileOffset(word(d, offset + 12 * i));
                    if (target >= 0) {
                        words.add(target & ~3);
                    }
                }
            }
            return words;
        }
    }

    /** Call sites ({@code bl stub; cmp r0,#0}) of the function in a CRO, or a reason in the exception message. */
    static List<Integer> callSites(byte[] cro, int functionAddress, String name) {
        Cro c;
        try {
            c = new Cro(cro);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(name + " could not be read (" + e.getMessage() + ")");
        }
        List<Integer> stubs;
        Set<Integer> patched;
        try {
            stubs = c.stubsFor(functionAddress);
            patched = c.loaderPatchedWords();
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(name + " has an unexpected layout (" + e.getMessage() + ")");
        }
        if (stubs.isEmpty()) {
            throw new IllegalStateException(name + " does not use the HM check.");
        }
        int start = c.segOffset[0];
        int end = Math.min(cro.length - 4, start + c.segSize[0]);
        List<Integer> sites = new ArrayList<>();
        for (int i = start; i + 8 <= end; i += 4) {
            int w = word(cro, i);
            if ((w & 0xFF000000) != 0xEB000000) {      // bl, condition "always"
                continue;
            }
            int destination = i + 8 + ((w << 8) >> 6);
            if (!stubs.contains(destination)) {
                continue;
            }
            if (word(cro, i + 4) != CMP_R0_0) {
                throw new IllegalStateException(name + ": a call to the HM check at 0x" + Integer.toHexString(i)
                        + " is not followed by the expected comparison.");
            }
            if (patched.contains(i)) {
                throw new IllegalStateException(name + ": a call to the HM check at 0x" + Integer.toHexString(i)
                        + " is rewritten by the loader.");
            }
            sites.add(i);
        }
        if (sites.isEmpty()) {
            throw new IllegalStateException(name + " never calls the HM check directly.");
        }
        return sites;
    }

    /** Checks everything and returns the plan, or why the patch cannot be applied. Changes nothing. */
    public static Check check(byte[] code, int tmTableOffset, byte[] moveLearnCro, byte[] battleCro) {
        if (code == null || moveLearnCro == null || battleCro == null) {
            return new Check(null, "The game files the patch needs were not found.");
        }
        int function = findIsHmFunction(code, tmTableOffset);
        if (function < 0) {
            return new Check(null, "The HM check was not found exactly once in this game's code (a different "
                    + "version, or a modified ROM).");
        }
        try {
            List<Integer> learn = callSites(moveLearnCro, function, MOVE_LEARN_CRO);
            List<Integer> battle = callSites(battleCro, function, "the battle module");
            return new Check(new Plan(function, learn, battle), "");
        } catch (IllegalStateException e) {
            return new Check(null, e.getMessage());
        }
    }

    /** Writes the plan into the two CROs (in place). Only call with a plan from {@link #check} on the same data. */
    public static void apply(Plan plan, byte[] moveLearnCro, byte[] battleCro) {
        for (int site : plan.moveLearnSites()) {
            putWord(moveLearnCro, site, MOV_R0_0);
        }
        for (int site : plan.battleSites()) {
            putWord(battleCro, site, MOV_R0_0);
        }
    }
}
