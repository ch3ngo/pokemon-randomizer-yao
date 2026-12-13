package com.uprfvx.romio.romhandlers;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 03/12/2026. */

import com.uprfvx.romio.constants.Gen5Constants;
import com.uprfvx.romio.gamedata.Effectiveness;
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

    static int readAbility(byte[] stats, int slot) {
        int lo = stats[Gen5Constants.bsAbility1Offset + slot] & 0xFF;
        int hi = stats[ABILITY_HI_OFFSET + slot] & 0xFF;
        return lo | (hi << 8);
    }

    static void writeAbility(byte[] stats, int slot, int abilityId) {
        stats[Gen5Constants.bsAbility1Offset + slot] = (byte) (abilityId & 0xFF);
        stats[ABILITY_HI_OFFSET + slot] = (byte) ((abilityId >> 8) & 0xFF);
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

    // Added (13/12/2026): Early player Mega access for Boundless Black 2 via non-shifting jump hook in story scripts.
    // Grants Key Stone (item 1001 / 0x03E9) and sets Work 0x5003 = 1 at the chosen verified milestone.
    private record MegaHookTarget(String id, String label, int scriptFile, int hookOffset, int origItem) {}

    private static final List<MegaHookTarget> MEGA_HOOK_TARGETS = List.of(
            new MegaHookTarget("start", "From the start (Aspertia City)", 854, 0xFD4, 442),
            new MegaHookTarget("gym1", "After Gym 1 (Cheren)", 978, 0x458, 410),
            new MegaHookTarget("gym2", "After Gym 2 (Roxie)", 1004, 0x334, 336)
    );

    private static byte[] expectedGiveItemBytes(int item) {
        return new byte[]{
                0x2A, 0x00, 0x00, (byte) 0x80, (byte) (item & 0xFF), (byte) ((item >> 8) & 0xFF),
                0x2A, 0x00, 0x01, (byte) 0x80, 0x01, 0x00,
                0x1C, 0x00, (byte) 0xF5, 0x0A
        };
    }

    private static boolean matchesTarget(com.uprfvx.romio.newnds.NARCArchive scriptNarc, MegaHookTarget t) {
        if (scriptNarc == null || scriptNarc.files == null || scriptNarc.files.size() <= t.scriptFile) {
            return false;
        }
        byte[] s = scriptNarc.files.get(t.scriptFile);
        byte[] expected = expectedGiveItemBytes(t.origItem);
        if (s == null || s.length < t.hookOffset + expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if (s[t.hookOffset + i] != expected[i]) {
                return false;
            }
        }
        return true;
    }

    static List<RomHandler.EarlyMegaMilestone> getEarlyPlayerMegaMilestones(
            com.uprfvx.romio.newnds.NARCArchive scriptNarc) {
        List<RomHandler.EarlyMegaMilestone> out = new ArrayList<>();
        for (MegaHookTarget t : MEGA_HOOK_TARGETS) {
            if (matchesTarget(scriptNarc, t)) {
                out.add(new RomHandler.EarlyMegaMilestone(t.id, t.label));
            }
        }
        return out;
    }

    static boolean canApplyEarlyPlayerMega(com.uprfvx.romio.newnds.NARCArchive scriptNarc) {
        return !getEarlyPlayerMegaMilestones(scriptNarc).isEmpty();
    }

    static String applyEarlyPlayerMega(com.uprfvx.romio.newnds.NARCArchive scriptNarc, String milestoneId) {
        String wanted = (milestoneId == null || milestoneId.isBlank()) ? "start" : milestoneId.trim().toLowerCase(java.util.Locale.ROOT);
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
        byte[] orig = scriptNarc.files.get(chosen.scriptFile);
        int oldLen = orig.length;
        // Trampoline appended at oldLen (34 bytes):
        //   SetVar(0x8000, 1001)  [6]  (Key Stone / Piedra Activadora)
        //   SetVar(0x8001, 1)     [6]
        //   CallStd(0x0AF5)       [4]  (GiveItem)
        //   SetWork(0x5003, 1)    [6]  (Mega Evolution unlock flag)
        //   SetVar(0x8000, item)  [6]  (original milestone SetVar)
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
                0x2A, 0x00, 0x00, (byte) 0x80, (byte) (chosen.origItem & 0xFF), (byte) ((chosen.origItem >> 8) & 0xFF)
        };
        System.arraycopy(payload, 0, out, p, payload.length);
        p += payload.length;
        int relBack = (chosen.hookOffset + 6) - (p + 6);
        out[p] = 0x1E;
        out[p + 1] = 0x00;
        writeI32LE(out, p + 2, relBack);

        scriptNarc.files.set(chosen.scriptFile, out);
        return "Early player Mega access (Boundless Black 2, " + chosen.label + "): hooked script " + chosen.scriptFile
                + " to grant Key Stone (item 1001) and Mega unlock work 0x5003.";
    }

    private static void writeI32LE(byte[] buf, int off, int val) {
        buf[off] = (byte) (val & 0xFF);
        buf[off + 1] = (byte) ((val >>> 8) & 0xFF);
        buf[off + 2] = (byte) ((val >>> 16) & 0xFF);
        buf[off + 3] = (byte) ((val >>> 24) & 0xFF);
    }
}
