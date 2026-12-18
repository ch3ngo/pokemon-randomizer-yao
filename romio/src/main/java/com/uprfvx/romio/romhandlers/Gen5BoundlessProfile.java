package com.uprfvx.romio.romhandlers;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 03/12/2026. */

import com.uprfvx.romio.constants.Gen5Constants;
import com.uprfvx.romio.gamedata.Effectiveness;
import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.gamedata.Type;
import com.uprfvx.romio.gamedata.TypeTable;
import com.uprfvx.romio.romhandlers.romentries.Gen5RomEntry;

import java.security.MessageDigest;
import java.util.*;

/**
 * Profile and binary codecs for Pokemon Boundless Black 2 (v1.0.8, ROM code {@code IMWE}).
 *
 * <p>Boundless Black 2 keeps the standard Gen 5 B2W2 76-byte personal, 42-byte evolution, 36-byte
 * move, 20-byte trdata, and 232-byte wild encounter record layouts, while expanding them to:
 * <ul>
 *   <li>1,025 playable base species: {@code 1..649} (Gen 1 to 5) and {@code 710..1085} (Gen 6 to 9).
 *       Slots {@code 650..709} are retail Pokestar Studios opponents, Eggs, legacy B2W2 form slots,
 *       and the legacy 2,172-byte index file at 709; they are skipped as base species.</li>
 *   <li>Alternate forms and Megas in {@code personal} files {@code 685..708} and {@code 1086..1546}.</li>
 *   <li>18 types: standard Gen 5 {@code 0..16} plus {@code 17 = Fairy}.</li>
 *   <li>414 abilities encoded as 16-bit split values: low bytes at {@code personal[0x18..0x1A]} and
 *       high bytes at {@code personal[0x35..0x37]} (verified unused by TMs; max used ID = 408).</li>
 *   <li>919 moves in {@code a/0/2/1} (with unused {@code -----} placeholders excluded from pools).</li>
 * </ul>
 */
final class Gen5BoundlessProfile {
    private Gen5BoundlessProfile() { }

    static final String ROM_CODE = "IMWE";
    static final String ARM9_SHA256_V108 = "b9fe008578f0de692392f20f63f2af8b3dfd14860753bac9c5d394f66d6c6e2b";
    static final int FAIRY_TYPE_BYTE = 17;
    static final int ABILITY_HI_OFFSET = 0x35;
    // Added 18/12/2026: Boundless Black 2's ITCM PML_PersonalGetParam hook (0x01FFA3B8) only
    // reads the ability high bytes at personal[0x35..0x37] when personal[0x39..0x3B] == {'B', '2', 0x01}.
    static final int ABILITY_HI_MAGIC_OFFSET = 0x39;
    static final byte ABILITY_HI_MAGIC_0 = 0x42; // 'B'
    static final byte ABILITY_HI_MAGIC_1 = 0x32; // '2'
    static final byte ABILITY_HI_MAGIC_2 = 0x01;
    static final int SKIP_START = 650;
    static final int SKIP_END = 709;

    record RawEvolution(int method, int extraInfo, int target) { }

    static boolean isBoundlessEntry(Gen5RomEntry entry) {
        return entry != null && ROM_CODE.equals(entry.getRomCode());
    }

    static boolean matchesV108Arm9(byte[] arm9) {
        if (arm9 == null || arm9.length == 0) return false;
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(arm9)).equals(ARM9_SHA256_V108);
        } catch (Exception e) {
            return false;
        }
    }

    /** True for playable National Dex base species (1..649 and 710..maxBaseId). */
    static boolean isPlayableBaseSpecies(int id, int maxBaseId) {
        return id >= 1 && id <= maxBaseId && (id < SKIP_START || id > SKIP_END);
    }

    static Type typeFromByte(int b) {
        int u = b & 0xFF;
        if (u == FAIRY_TYPE_BYTE) return Type.FAIRY;
        if (u < Gen5Constants.typeTable.length && Gen5Constants.typeTable[u] != null) {
            return Gen5Constants.typeTable[u];
        }
        return Type.NORMAL;
    }

    static byte typeToByte(Type t) {
        if (t == Type.FAIRY) return (byte) FAIRY_TYPE_BYTE;
        return Gen5Constants.typeToByte(t);
    }

    static boolean hasAbilityHiMagic(byte[] stats) {
        return stats != null && stats.length > ABILITY_HI_MAGIC_OFFSET + 2
                && stats[ABILITY_HI_MAGIC_OFFSET] == ABILITY_HI_MAGIC_0
                && stats[ABILITY_HI_MAGIC_OFFSET + 1] == ABILITY_HI_MAGIC_1
                && stats[ABILITY_HI_MAGIC_OFFSET + 2] == ABILITY_HI_MAGIC_2;
    }

    static int readAbility(byte[] stats, int slot) {
        int lo = stats[Gen5Constants.bsAbility1Offset + slot] & 0xFF;
        int hi = hasAbilityHiMagic(stats) ? (stats[ABILITY_HI_OFFSET + slot] & 0xFF) : 0;
        return lo | (hi << 8);
    }

    static void writeAbility(byte[] stats, int slot, int abilityId) {
        stats[Gen5Constants.bsAbility1Offset + slot] = (byte) (abilityId & 0xFF);
        stats[ABILITY_HI_OFFSET + slot] = (byte) ((abilityId >> 8) & 0xFF);
        if (abilityId >= 256) {
            stats[ABILITY_HI_MAGIC_OFFSET] = ABILITY_HI_MAGIC_0;
            stats[ABILITY_HI_MAGIC_OFFSET + 1] = ABILITY_HI_MAGIC_1;
            stats[ABILITY_HI_MAGIC_OFFSET + 2] = ABILITY_HI_MAGIC_2;
        }
    }

    static void writeAbilities(byte[] stats, int a1, int a2, int a3) {
        stats[Gen5Constants.bsAbility1Offset] = (byte) (a1 & 0xFF);
        stats[Gen5Constants.bsAbility1Offset + 1] = (byte) (a2 & 0xFF);
        stats[Gen5Constants.bsAbility1Offset + 2] = (byte) (a3 & 0xFF);
        stats[ABILITY_HI_OFFSET] = (byte) ((a1 >> 8) & 0xFF);
        stats[ABILITY_HI_OFFSET + 1] = (byte) ((a2 >> 8) & 0xFF);
        stats[ABILITY_HI_OFFSET + 2] = (byte) ((a3 >> 8) & 0xFF);
        if (a1 >= 256 || a2 >= 256 || a3 >= 256) {
            stats[ABILITY_HI_MAGIC_OFFSET] = ABILITY_HI_MAGIC_0;
            stats[ABILITY_HI_MAGIC_OFFSET + 1] = ABILITY_HI_MAGIC_1;
            stats[ABILITY_HI_MAGIC_OFFSET + 2] = ABILITY_HI_MAGIC_2;
        } else {
            stats[ABILITY_HI_MAGIC_OFFSET] = 0;
            stats[ABILITY_HI_MAGIC_OFFSET + 1] = 0;
            stats[ABILITY_HI_MAGIC_OFFSET + 2] = 0;
        }
    }

    static int highestAbilityIndex(List<String> abilityNames) {
        if (abilityNames == null || abilityNames.isEmpty()) return Gen5Constants.highestAbilityIndex;
        int last = abilityNames.size() - 1;
        while (last > Gen5Constants.highestAbilityIndex) {
            String n = abilityNames.get(last);
            if (n != null && !n.isBlank() && !n.equals("--") && !n.equals("-----") && !n.equals("???")) {
                return last;
            }
            last--;
        }
        return Gen5Constants.highestAbilityIndex;
    }

    /** Standard Gen 6+ 18-type effectiveness chart (including Fairy) for read-only scoring and guides. */
    static TypeTable standardGen6PlusTypeTable() {
        TypeTable tt = new TypeTable(Type.getAllTypes(6));
        for (Type a : tt.getTypes()) {
            for (Type d : tt.getTypes()) {
                tt.setEffectiveness(a, d, Effectiveness.NEUTRAL);
            }
        }
        // Standard Gen 6+ matchups
        set(tt, Type.NORMAL, Effectiveness.HALF, Type.ROCK, Type.STEEL);
        set(tt, Type.NORMAL, Effectiveness.ZERO, Type.GHOST);
        set(tt, Type.FIRE, Effectiveness.DOUBLE, Type.GRASS, Type.ICE, Type.BUG, Type.STEEL);
        set(tt, Type.FIRE, Effectiveness.HALF, Type.FIRE, Type.WATER, Type.ROCK, Type.DRAGON);
        set(tt, Type.WATER, Effectiveness.DOUBLE, Type.FIRE, Type.GROUND, Type.ROCK);
        set(tt, Type.WATER, Effectiveness.HALF, Type.WATER, Type.GRASS, Type.DRAGON);
        set(tt, Type.ELECTRIC, Effectiveness.DOUBLE, Type.WATER, Type.FLYING);
        set(tt, Type.ELECTRIC, Effectiveness.HALF, Type.ELECTRIC, Type.GRASS, Type.DRAGON);
        set(tt, Type.ELECTRIC, Effectiveness.ZERO, Type.GROUND);
        set(tt, Type.GRASS, Effectiveness.DOUBLE, Type.WATER, Type.GROUND, Type.ROCK);
        set(tt, Type.GRASS, Effectiveness.HALF, Type.FIRE, Type.GRASS, Type.POISON, Type.FLYING, Type.BUG, Type.DRAGON, Type.STEEL);
        set(tt, Type.ICE, Effectiveness.DOUBLE, Type.GRASS, Type.GROUND, Type.FLYING, Type.DRAGON);
        set(tt, Type.ICE, Effectiveness.HALF, Type.FIRE, Type.WATER, Type.ICE, Type.STEEL);
        set(tt, Type.FIGHTING, Effectiveness.DOUBLE, Type.NORMAL, Type.ICE, Type.ROCK, Type.DARK, Type.STEEL);
        set(tt, Type.FIGHTING, Effectiveness.HALF, Type.POISON, Type.FLYING, Type.PSYCHIC, Type.BUG, Type.FAIRY);
        set(tt, Type.FIGHTING, Effectiveness.ZERO, Type.GHOST);
        set(tt, Type.POISON, Effectiveness.DOUBLE, Type.GRASS, Type.FAIRY);
        set(tt, Type.POISON, Effectiveness.HALF, Type.POISON, Type.GROUND, Type.ROCK, Type.GHOST);
        set(tt, Type.POISON, Effectiveness.ZERO, Type.STEEL);
        set(tt, Type.GROUND, Effectiveness.DOUBLE, Type.FIRE, Type.ELECTRIC, Type.POISON, Type.ROCK, Type.STEEL);
        set(tt, Type.GROUND, Effectiveness.HALF, Type.GRASS, Type.BUG);
        set(tt, Type.GROUND, Effectiveness.ZERO, Type.FLYING);
        set(tt, Type.FLYING, Effectiveness.DOUBLE, Type.GRASS, Type.FIGHTING, Type.BUG);
        set(tt, Type.FLYING, Effectiveness.HALF, Type.ELECTRIC, Type.ROCK, Type.STEEL);
        set(tt, Type.PSYCHIC, Effectiveness.DOUBLE, Type.FIGHTING, Type.POISON);
        set(tt, Type.PSYCHIC, Effectiveness.HALF, Type.PSYCHIC, Type.STEEL);
        set(tt, Type.PSYCHIC, Effectiveness.ZERO, Type.DARK);
        set(tt, Type.BUG, Effectiveness.DOUBLE, Type.GRASS, Type.PSYCHIC, Type.DARK);
        set(tt, Type.BUG, Effectiveness.HALF, Type.FIRE, Type.FIGHTING, Type.POISON, Type.FLYING, Type.GHOST, Type.STEEL, Type.FAIRY);
        set(tt, Type.ROCK, Effectiveness.DOUBLE, Type.FIRE, Type.ICE, Type.FLYING, Type.BUG);
        set(tt, Type.ROCK, Effectiveness.HALF, Type.FIGHTING, Type.GROUND, Type.STEEL);
        set(tt, Type.GHOST, Effectiveness.DOUBLE, Type.PSYCHIC, Type.GHOST);
        set(tt, Type.GHOST, Effectiveness.HALF, Type.DARK);
        set(tt, Type.GHOST, Effectiveness.ZERO, Type.NORMAL);
        set(tt, Type.DRAGON, Effectiveness.DOUBLE, Type.DRAGON);
        set(tt, Type.DRAGON, Effectiveness.HALF, Type.STEEL);
        set(tt, Type.DRAGON, Effectiveness.ZERO, Type.FAIRY);
        set(tt, Type.DARK, Effectiveness.DOUBLE, Type.PSYCHIC, Type.GHOST);
        set(tt, Type.DARK, Effectiveness.HALF, Type.FIGHTING, Type.DARK, Type.FAIRY);
        set(tt, Type.STEEL, Effectiveness.DOUBLE, Type.ICE, Type.ROCK, Type.FAIRY);
        set(tt, Type.STEEL, Effectiveness.HALF, Type.FIRE, Type.WATER, Type.ELECTRIC, Type.STEEL);
        set(tt, Type.FAIRY, Effectiveness.DOUBLE, Type.FIGHTING, Type.DRAGON, Type.DARK);
        set(tt, Type.FAIRY, Effectiveness.HALF, Type.FIRE, Type.POISON, Type.STEEL);
        return tt;
    }

    private static void set(TypeTable tt, Type atk, Effectiveness eff, Type... defs) {
        for (Type d : defs) tt.setEffectiveness(atk, d, eff);
    }

    /**
     * Added (13/12/2026): links Boundless Black 2 Mega Stone items (IDs >= 639, EN "-ite" / ES "-ita")
     * to their corresponding Mega Evolution altFormes so Mega Finale and mega-aware randomizers work natively.
     */
    static int linkMegaEvolutions(com.uprfvx.romio.gamedata.Species[] pokes,
                                  List<com.uprfvx.romio.gamedata.Item> items) {
        if (pokes == null || items == null) return 0;
        // Group candidate Mega altFormes by base species number (altFormes with BST >= base BST + 60)
        Map<Integer, List<com.uprfvx.romio.gamedata.Species>> megaCandidates = new LinkedHashMap<>();
        for (com.uprfvx.romio.gamedata.Species sp : pokes) {
            if (sp == null || sp.isBaseForme() || sp.getBaseForme() == null) continue;
            int baseBst = bstOf(sp.getBaseForme());
            int formBst = bstOf(sp);
            if (formBst >= baseBst + 60) {
                megaCandidates.computeIfAbsent(sp.getBaseNumber(), k -> new ArrayList<>()).add(sp);
            }
        }
        // Index base species that have at least one Mega candidate by normalized name
        List<com.uprfvx.romio.gamedata.Species> bases = new ArrayList<>();
        for (int baseId : megaCandidates.keySet()) {
            if (baseId > 0 && baseId < pokes.length && pokes[baseId] != null) {
                bases.add(pokes[baseId]);
            }
        }
        int linked = 0;
        for (com.uprfvx.romio.gamedata.Item it : items) {
            if (it == null || it.getId() < 639 || it.getName() == null) continue;
            String raw = it.getName().trim();
            String variant = "";
            String lower = raw.toLowerCase(Locale.ROOT);
            if (lower.endsWith(" x")) { variant = "x"; raw = raw.substring(0, raw.length() - 2).trim(); }
            else if (lower.endsWith(" y")) { variant = "y"; raw = raw.substring(0, raw.length() - 2).trim(); }
            else if (lower.endsWith(" g")) { continue; } // Gigantamax stone, not standard Mega
            String norm = normalizeName(raw);
            if (!norm.endsWith("ite") && !norm.endsWith("ita")) continue;
            String stem = norm.substring(0, norm.length() - 3);
            if (stem.length() < 3) continue;

            com.uprfvx.romio.gamedata.Species bestBase = null;
            int bestScore = 0;
            for (com.uprfvx.romio.gamedata.Species b : bases) {
                String bn = normalizeName(b.getName());
                int score = matchScore(stem, bn);
                if (score > bestScore) {
                    bestScore = score;
                    bestBase = b;
                }
            }
            if (bestBase == null || bestScore < 4) continue;
            List<com.uprfvx.romio.gamedata.Species> formes = megaCandidates.get(bestBase.getNumber());
            if (formes == null || formes.isEmpty()) continue;
            com.uprfvx.romio.gamedata.Species target = null;
            if ("y".equals(variant) && formes.size() >= 2) {
                target = formes.get(1);
            } else {
                for (com.uprfvx.romio.gamedata.Species cand : formes) {
                    if (!cand.isMegaEvolution()) { target = cand; break; }
                }
            }
            if (target != null && !target.isMegaEvolution()) {
                target.setMegaEvolution(it);
                linked++;
            }
        }
        return linked;
    }

    private static int bstOf(com.uprfvx.romio.gamedata.Species sp) {
        if (sp == null || sp.getBaseStats() == null) return 0;
        var b = sp.getBaseStats();
        return b.getHp() + b.getAttack() + b.getDefense() + b.getSpatk() + b.getSpdef() + b.getSpeed();
    }

    private static String normalizeName(String s) {
        if (s == null) return "";
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static int matchScore(String stem, String speciesName) {
        if (stem.equals(speciesName)) return 100;
        if (speciesName.startsWith(stem) && stem.length() >= 4) return 50 + stem.length();
        if (stem.startsWith(speciesName) && speciesName.length() >= 4) return 40 + speciesName.length();
        int common = 0;
        int lim = Math.min(stem.length(), speciesName.length());
        while (common < lim && stem.charAt(common) == speciesName.charAt(common)) common++;
        return (common >= 4 && common >= lim - 2) ? common * 4 : 0;
    }

    // Added (13/12/2026): Player Mega Evolution timing / disable patch for Boundless Black 2.
    // Supports all 8 Gyms + start via non-shifting script trampolines, plus skipping vanilla Route 4 Colress
    // (script 652 at 0x3C0..0x3E6) for later milestones (Gym 3..8) or full player Mega disable.
    private record MegaHookTarget(String id, String label, int scriptFile, int hookOffset, int origItem, boolean skipColress) {}

    private static final int COLRESS_SCRIPT_FILE = 652;
    private static final int COLRESS_SKIP_START = 0x3C0;
    private static final int COLRESS_SKIP_END = 0x3E6;
    private static final byte[] COLRESS_EXPECTED = new byte[]{
            0x09, 0x00, 0x00, (byte) 0x80,                         // PushVar(0x8000)
            0x09, 0x00, 0x01, (byte) 0x80,                         // PushVar(0x8001)
            0x2A, 0x00, 0x00, (byte) 0x80, (byte) 0xE9, 0x03,      // SetVar(0x8000, 1001)
            0x2A, 0x00, 0x01, (byte) 0x80, 0x01, 0x00,             // SetVar(0x8001, 1)
            0x1C, 0x00, (byte) 0xF5, 0x0A,                         // CallStd(0x0AF5)
            0x0A, 0x00, 0x01, (byte) 0x80,                         // PopVar(0x8001)
            0x0A, 0x00, 0x00, (byte) 0x80,                         // PopVar(0x8000)
            0x28, 0x00, 0x03, 0x50, 0x01, 0x00                     // SetWork(0x5003, 1)
    };

    private static final List<MegaHookTarget> MEGA_HOOK_TARGETS = List.of(
            new MegaHookTarget("start", "From the start (Aspertia City)", 854, 0xFD4, 442, false),
            new MegaHookTarget("gym1", "After Gym 1 (Cheren)", 978, 0x458, 410, false),
            new MegaHookTarget("gym2", "After Gym 2 (Roxie)", 1004, 0x334, 336, false),
            new MegaHookTarget("gym3", "After Gym 3 (Burgh)", 976, 0x24C, 403, true),
            new MegaHookTarget("gym4", "After Gym 4 (Elesa)", 126, 0x410, 399, true),
            new MegaHookTarget("gym5", "After Gym 5 (Clay)", 194, 0x1B9, 405, true),
            new MegaHookTarget("gym6", "After Gym 6 (Skyla)", 216, 0x1C6, 389, true),
            new MegaHookTarget("gym7", "After Gym 7 (Drayden)", 242, 0x6E0, 409, true),
            new MegaHookTarget("gym8", "After Gym 8 (Marlon)", 946, 0x16C, 382, true)
    );

    private static byte[] expectedGiveItemBytes(int item) {
        return new byte[]{
                0x2A, 0x00, 0x00, (byte) 0x80, (byte) (item & 0xFF), (byte) ((item >> 8) & 0xFF),
                0x2A, 0x00, 0x01, (byte) 0x80, 0x01, 0x00,
                0x1C, 0x00, (byte) 0xF5, 0x0A
        };
    }

    private static boolean matchesColress(com.uprfvx.romio.newnds.NARCArchive scriptNarc) {
        if (scriptNarc == null || scriptNarc.files == null || scriptNarc.files.size() <= COLRESS_SCRIPT_FILE) {
            return false;
        }
        byte[] s = scriptNarc.files.get(COLRESS_SCRIPT_FILE);
        if (s == null || s.length < COLRESS_SKIP_START + COLRESS_EXPECTED.length) {
            return false;
        }
        for (int i = 0; i < COLRESS_EXPECTED.length; i++) {
            if (s[COLRESS_SKIP_START + i] != COLRESS_EXPECTED[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean patchSkipColress(com.uprfvx.romio.newnds.NARCArchive scriptNarc) {
        if (!matchesColress(scriptNarc)) {
            return false;
        }
        byte[] orig = scriptNarc.files.get(COLRESS_SCRIPT_FILE);
        byte[] out = Arrays.copyOf(orig, orig.length);
        // 6-byte relative Jump at 0x3C0 -> 0x3E6 (skips balanced PushVar/GiveItem/PopVar/SetWork(0x5003,1))
        int rel = COLRESS_SKIP_END - (COLRESS_SKIP_START + 6);
        out[COLRESS_SKIP_START] = 0x1E;
        out[COLRESS_SKIP_START + 1] = 0x00;
        writeI32LE(out, COLRESS_SKIP_START + 2, rel);
        scriptNarc.files.set(COLRESS_SCRIPT_FILE, out);
        return true;
    }

    private static boolean matchesTarget(com.uprfvx.romio.newnds.NARCArchive scriptNarc, MegaHookTarget t) {
        if (t.skipColress && !matchesColress(scriptNarc)) {
            return false;
        }
        if (scriptNarc == null || scriptNarc.files == null || scriptNarc.files.size() <= t.scriptFile) {
            return false;
        }
        byte[] s = scriptNarc.files.get(t.scriptFile);
        if (s == null || s.length < t.hookOffset + 16) {
            return false;
        }
        // Match 16-byte GiveItem sequence regardless of current itemId at +4..+5 so Early Mega
        // still applies cleanly after scripted NPC gifts (e.g. Gym Leader TMs) are randomized.
        return s[t.hookOffset] == 0x2A && s[t.hookOffset + 1] == 0x00
                && s[t.hookOffset + 2] == 0x00 && s[t.hookOffset + 3] == (byte) 0x80
                && s[t.hookOffset + 6] == 0x2A && s[t.hookOffset + 7] == 0x00
                && s[t.hookOffset + 8] == 0x01 && s[t.hookOffset + 9] == (byte) 0x80
                && s[t.hookOffset + 10] == 0x01 && s[t.hookOffset + 11] == 0x00
                && s[t.hookOffset + 12] == 0x1C && s[t.hookOffset + 13] == 0x00
                && s[t.hookOffset + 14] == (byte) 0xF5 && s[t.hookOffset + 15] == 0x0A;
    }

    static List<RomHandler.EarlyMegaMilestone> getEarlyPlayerMegaMilestones(
            com.uprfvx.romio.newnds.NARCArchive scriptNarc) {
        List<RomHandler.EarlyMegaMilestone> out = new ArrayList<>();
        for (MegaHookTarget t : MEGA_HOOK_TARGETS) {
            if (matchesTarget(scriptNarc, t)) {
                out.add(new RomHandler.EarlyMegaMilestone(t.id, t.label));
            }
        }
        if (matchesColress(scriptNarc)) {
            out.add(new RomHandler.EarlyMegaMilestone("disabled", "Disable player Mega Evolution"));
        }
        return out;
    }

    static boolean canApplyEarlyPlayerMega(com.uprfvx.romio.newnds.NARCArchive scriptNarc) {
        return !getEarlyPlayerMegaMilestones(scriptNarc).isEmpty();
    }

    static String applyEarlyPlayerMega(com.uprfvx.romio.newnds.NARCArchive scriptNarc, String milestoneId) {
        String wanted = (milestoneId == null || milestoneId.isBlank()) ? "start" : milestoneId.trim().toLowerCase(java.util.Locale.ROOT);
        if ("disabled".equals(wanted)) {
            if (!patchSkipColress(scriptNarc)) {
                return null;
            }
            return "Player Mega Evolution disabled (Boundless Black 2): skipped Route 4 Colress Key Stone gift and Mega unlock work 0x5003 in script 652.";
        }
        MegaHookTarget chosen = null;
        for (MegaHookTarget t : MEGA_HOOK_TARGETS) {
            if (t.id.equals(wanted) && matchesTarget(scriptNarc, t)) {
                chosen = t;
                break;
            }
        }
        if (chosen == null) {
            for (MegaHookTarget t : MEGA_HOOK_TARGETS) {
                if (matchesTarget(scriptNarc, t)) {
                    chosen = t;
                    break;
                }
            }
        }
        if (chosen == null) {
            return null;
        }
        if (chosen.skipColress && !patchSkipColress(scriptNarc)) {
            return null;
        }
        byte[] orig = scriptNarc.files.get(chosen.scriptFile);
        int currentItem = (orig[chosen.hookOffset + 4] & 0xFF) | ((orig[chosen.hookOffset + 5] & 0xFF) << 8);
        int oldLen = orig.length;
        // Trampoline appended at oldLen (34 bytes):
        //   SetVar(0x8000, 1001)  [6]  (Key Stone / Piedra Activadora)
        //   SetVar(0x8001, 1)     [6]
        //   CallStd(0x0AF5)       [4]  (GiveItem)
        //   SetWork(0x5003, 1)    [6]  (Mega Evolution unlock flag)
        //   SetVar(0x8000, item)  [6]  (current milestone SetVar, preserving randomized TM/item)
        //   Jump(back to off+6)   [6]
        byte[] out = Arrays.copyOf(orig, oldLen + 34);
        int relFwd = oldLen - (chosen.hookOffset + 6);
        out[chosen.hookOffset] = 0x1E;
        out[chosen.hookOffset + 1] = 0x00;
        writeI32LE(out, chosen.hookOffset + 2, relFwd);

        int p = oldLen;
        byte[] payload = new byte[]{
                0x2A, 0x00, 0x00, (byte) 0x80, (byte) 0xE9, 0x03, // SetVar(0x8000, 1001)
                0x2A, 0x00, 0x01, (byte) 0x80, 0x01, 0x00,        // SetVar(0x8001, 1)
                0x1C, 0x00, (byte) 0xF5, 0x0A,                    // CallStd(0x0AF5)
                0x28, 0x00, 0x03, 0x50, 0x01, 0x00,               // SetWork(0x5003, 1)
                0x2A, 0x00, 0x00, (byte) 0x80, (byte) (currentItem & 0xFF), (byte) ((currentItem >> 8) & 0xFF)
        };
        System.arraycopy(payload, 0, out, p, payload.length);
        p += payload.length;
        int relBack = (chosen.hookOffset + 6) - (p + 6);
        out[p] = 0x1E;
        out[p + 1] = 0x00;
        writeI32LE(out, p + 2, relBack);

        scriptNarc.files.set(chosen.scriptFile, out);
        return "Player Mega access (Boundless Black 2, " + chosen.label + "): hooked script " + chosen.scriptFile
                + " to grant Key Stone (item 1001) and Mega unlock work 0x5003"
                + (chosen.skipColress ? " and skipped vanilla Route 4 Colress unlock (script 652)." : ".");
    }

    private static final Set<String> BOUNDLESS_LEGENDARY_NAMES = Set.of(
            // Gen 6
            "xerneas", "yveltal", "zygarde", "diancie", "hoopa", "volcanion",
            // Gen 7
            "typenull", "codigocero", "silvally", "tapukoko", "tapulele", "tapubulu", "tapufini",
            "cosmog", "cosmoem", "solgaleo", "lunala", "necrozma", "magearna", "marshadow",
            "zeraora", "meltan", "melmetal",
            // Gen 8
            "zacian", "zamazenta", "eternatus", "kubfu", "urshifu", "zarude", "regieleki",
            "regidrago", "glastrier", "spectrier", "calyrex", "enamorus",
            // Gen 9
            "wochien", "chienpao", "tinglu", "chiyu", "koraidon", "miraidon",
            "okidogi", "munkidori", "fezandipiti", "fezandipit", "ogerpon", "terapagos", "pecharunt"
    );

    private static final Set<String> BOUNDLESS_STRONG_LEGENDARY_NAMES = Set.of(
            "xerneas", "yveltal", "zygarde", "cosmog", "cosmoem", "solgaleo", "lunala", "necrozma",
            "zacian", "zamazenta", "eternatus", "calyrex", "koraidon", "miraidon", "terapagos"
    );

    private static final Set<String> BOUNDLESS_ULTRA_BEAST_NAMES = Set.of(
            "nihilego", "buzzwole", "pheromosa", "xurkitree", "celesteela", "kartana",
            "guzzlord", "poipole", "naganadel", "stakataka", "blacephalon", "blacephalo"
    );

    private static String normSpeciesName(String s) {
        if (s == null) return "";
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(java.util.Locale.ROOT);
        StringBuilder sb = new StringBuilder(n.length());
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) sb.append(c);
        }
        return sb.toString();
    }

    /**
     * Added (15/12/2026): Tags Gen 6-9 Legendaries, Mythicals, Strong Legendaries, and Ultra Beasts by name
     * on Boundless Black 2 (where internal species IDs > 649 do not match vanilla National Dex IDs).
     */
    static void tagBoundlessLegendaries(Species[] pokes) {
        if (pokes == null) return;
        for (int i = 650; i < pokes.length; i++) {
            Species sp = pokes[i];
            if (sp == null || !sp.isBaseForme()) continue;
            String key = normSpeciesName(sp.getName());
            boolean ub = BOUNDLESS_ULTRA_BEAST_NAMES.contains(key);
            boolean leg = BOUNDLESS_LEGENDARY_NAMES.contains(key);
            boolean strong = BOUNDLESS_STRONG_LEGENDARY_NAMES.contains(key);
            sp.setUltraBeastOverride(ub);
            sp.setLegendaryOverride(leg);
            sp.setStrongLegendaryOverride(strong);
        }
    }

    private static void writeI32LE(byte[] buf, int off, int val) {
        buf[off] = (byte) (val & 0xFF);
        buf[off + 1] = (byte) ((val >>> 8) & 0xFF);
        buf[off + 2] = (byte) ((val >>> 16) & 0xFF);
        buf[off + 3] = (byte) ((val >>> 24) & 0xFF);
    }
}
