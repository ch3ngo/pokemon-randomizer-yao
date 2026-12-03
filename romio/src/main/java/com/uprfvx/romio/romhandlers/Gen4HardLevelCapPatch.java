package com.uprfvx.romio.romhandlers;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 28/11/2026. */

import com.uprfvx.romio.gamedata.Trainer;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.*;

/**
 * Strict in-game EXP, Rare Candy, and Daycare level caps for verified Gen 4 DS games
 * (SoulSilver EN/ES, Platinum EN/ES).
 *
 * <p>Installs a 352-byte ARMv5TE Thumb-1 payload into the ITCM section (0x01FF8000+), which is
 * within +-4 MB of both ARM9 and every overlay so all 5 call sites are patched with direct 4-byte
 * Thumb BL instructions. Battle EVs remain unaffected at the cap, existing over-cap Pokemon are
 * never lowered, and beating the Champion (SYSFLAG_GAME_CLEAR = 0x964) unlocks level 100.
 */
public final class Gen4HardLevelCapPatch {
    private Gen4HardLevelCapPatch() { }

    /** Memory hooks needed from AbstractDSRomHandler / Gen4RomHandler. */
    public interface Memory {
        String romCode();
        int arm9Base();
        int itcmRamAddress(int arm9Offset);
        int overlayBase(int overlayNum);
        byte[] readOverlay(int overlayNum) throws IOException;
        void writeOverlay(int overlayNum, byte[] data) throws IOException;
    }

    static final int ENTRY_GET_LEVEL_CAP = 0x00;
    static final int ENTRY_DAYCARE_SET_EXP = 0x18;
    static final int ENTRY_BATTLE_EXP = 0x60;
    static final int ENTRY_GET_ACTIVE_CAP = 0xB4;
    static final int LITERALS_OFFSET = 0x108;
    static final int CAP_TABLE_OFFSET = 0x12C;
    static final int GAME_CLEAR_FLAG = 0x964;

    record Layout(
            String code,
            int getMonData, int setMonData, int getSpExp, int getCurLvlExp,
            int saveDataPtr, int getVarsFlags, int checkFlag, int getTrainerInfo,
            int candyCheckOff, int candyApplyOff,
            int daycareOvl, int daycareGetLvlOff, int daycareSetExpOff,
            int battleOvl, int battleExpOff,
            int[] badgeBits, int[] e4Flags, int[] bossTrainers,
            String candyCheckHash, String candyApplyHash, String daycareHash, String battleHash
    ) { }

    private static final int[] HGSS_BADGES = {0, 1, 2, 3, 4, 5, 6, 7};
    private static final int[] HGSS_E4_FLAGS = {0xE4, 0xE5, 0xE6, 0xE7};
    private static final int[] HGSS_BOSSES = {0x14, 0x15, 0x1E, 0x1F, 0x22, 0x21, 0x20, 0x23, 0xF5, 0xF7, 0x1A2, 0xF6, 0xF4};

    // Platinum story order: Fantina (Relic Badge, bit 4) is Gym 3; Maylene (bit 2) Gym 4; Crasher Wake (bit 3) Gym 5.
    private static final int[] PLAT_BADGES = {0, 1, 4, 2, 3, 5, 6, 7};
    private static final int[] PLAT_E4_FLAGS = {0xB0, 0xB1, 0xB2, 0xB3};
    private static final int[] PLAT_BOSSES = {0xF6, 0x13B, 0x13E, 0x13D, 0x13C, 0xFA, 0x13F, 0x140, 0x105, 0x106, 0x107, 0x108, 0x10B};

    static final Layout SOULSILVER_EN = new Layout(
            "IPGE",
            0x0206E540, 0x0206EC40, 0x0206FD00, 0x0206FCDC,
            0x020272B0, 0x020503D0, 0x020503DC, 0x02028EA8,
            0x8FEE6, 0x90424,
            -1, 0x6C00C, 0x6C032,
            12, 0xE220,
            HGSS_BADGES, HGSS_E4_FLAGS, HGSS_BOSSES,
            "f773041e4bf2f7fa584319df17a284bbf7a6b3454e59a5c14966749bb46b9940",
            "e2851bd01ec0b5ae1d48e63bf4d799d35dc38cd0ebe8939940a51a6c95824053",
            "1202bbdc59419a69a76541eb565f9e9ab20e6e58b64f81a465e7b9a2af098154",
            "7720376e0e78e2d19ce7011265a7d5590063d8e66f7b374f9602f5ffab8bb5aa"
    );

    static final Layout SOULSILVER_ES = new Layout(
            "IPGS",
            0x0206E540, 0x0206EC40, 0x0206FD00, 0x0206FCDC,
            0x020272B0, 0x020503D0, 0x020503DC, 0x02028EA8,
            0x8FEE6, 0x90424,
            -1, 0x6C00C, 0x6C032,
            12, 0xE220,
            HGSS_BADGES, HGSS_E4_FLAGS, HGSS_BOSSES,
            "f773041e4bf2f7fa584319df17a284bbf7a6b3454e59a5c14966749bb46b9940",
            "e2851bd01ec0b5ae1d48e63bf4d799d35dc38cd0ebe8939940a51a6c95824053",
            "1202bbdc59419a69a76541eb565f9e9ab20e6e58b64f81a465e7b9a2af098154",
            "143cf83ee7d1041f59fb6a05f0c4681154f013e086708afdca60496e07bb37ab"
    );

    static final Layout PLATINUM_EN = new Layout(
            "CPUE",
            0x02074470, 0x02074B30, 0x02075AD0, 0x02075AAC,
            0x020245A4, 0x020507E4, 0x020507F0, 0x02025E44,
            0x9656A, 0x96AA6,
            5, 0x1570C, 0x15732,
            16, 0xDF7C,
            PLAT_BADGES, PLAT_E4_FLAGS, PLAT_BOSSES,
            "059b2a0d35b2ee3a0fffd20cb4bdfd7e503609217334623760f7f72a2d101f3c",
            "5c2668c411470882d6a591bf77b3d5419dba45cc6a7cb2f59e7a993a233134e1",
            "e13ad598c4c39e4ebbcafdad19d37513401db705c02c772fe9d312a21e3c14c1",
            "eb1c0b58f2ac95323a76ff370b478c4798d2200c636def989114aef85500d695"
    );

    static final Layout PLATINUM_ES = new Layout(
            "CPUS",
            0x02074510, 0x02074BD0, 0x02075B70, 0x02075B4C,
            0x02024614, 0x02050888, 0x02050894, 0x02025EB4,
            0x9660A, 0x96B46,
            5, 0x1575C, 0x15782,
            16, 0xE084,
            PLAT_BADGES, PLAT_E4_FLAGS, PLAT_BOSSES,
            "c4fa75864ac952d17951f3028c2c39b9c2c4f9b1da8fc843ffc96b0e1be878df",
            "5c2668c411470882d6a591bf77b3d5419dba45cc6a7cb2f59e7a993a233134e1",
            "1296cf075c0c005cfbaaefb69e8d3c83b64432f5b6ec9b2fd9dd421822fb1ebc",
            "d3f52a13102622d511a1884d92a89cc924def507ef6bd37801e3a84f6d6c5f1d"
    );

    private static final List<Layout> LAYOUTS = List.of(SOULSILVER_EN, SOULSILVER_ES, PLATINUM_EN, PLATINUM_ES);

    // Assembled from patches/yao/gen4_hard_caps.s (352 bytes, pure ARMv5TE Thumb-1).
    private static final byte[] TEMPLATE = HexFormat.of().parseHex(
            "10b5414b9847044600f054f8844200db6424204610bdc046f0b504460d461646" +
            "00f048f8642815da471c204605210022354b98473946364b9847471e20460821" +
            "0022314b9847b84200d907463068b84200d937602046294632462c4b9847f0bd" +
            "f0b5044600f026f864281eda05462046a1210022244b9847a84202db00201390" +
            "13e02046052100221f4b9847691c204b9847461e18981399b04204d2321a9142" +
            "03d9139201e0002013902046194b9847f0bdc046f0b5184b984700281fd00446" +
            "164b984705461849154b9847002816d12046144b9847867e14a40d2721880029" +
            "05d1a2780120904006420ad004e028460b4b9847002804d00434013feed16420" +
            "f0bde078f0bdc04641e5060241ec060201fd0602ddfc0602b1720202d1030502" +
            "dd030502a98e0202640900000000000000000000000000000000000000000000" +
            "0000000000000000000000000000000000000000000000000000000000000000");

    public static int size() {
        return TEMPLATE.length;
    }

    static Layout profile(String romCode) {
        if (romCode == null) return null;
        for (Layout layout : LAYOUTS) {
            if (layout.code().equals(romCode)) return layout;
        }
        return null;
    }

    public static FeatureAvailability check(byte[] arm9, Memory mem) {
        Layout layout = profile(mem == null ? null : mem.romCode());
        if (layout == null) {
            return FeatureAvailability.no("Strict level caps require a verified Gen 4 layout. SoulSilver and Platinum (English and Spanish) are supported so far.");
        }
        try {
            if (!verified(arm9, mem, layout)) {
                return FeatureAvailability.no("This Gen 4 ROM's code layout does not match the verified clean ROM hashes for " + layout.code() + ".");
            }
            return FeatureAvailability.yes();
        } catch (Exception e) {
            return FeatureAvailability.no("Could not verify Gen 4 code layout: " + e.getMessage());
        }
    }

    static boolean verified(byte[] arm9, Memory mem, Layout layout) throws Exception {
        if (arm9 == null || mem == null || layout == null) return false;
        int arm9Base = mem.arm9Base();
        if (!digest(arm9, layout.candyCheckOff() - 8, 32, layout.candyCheckHash())) return false;
        if (!digest(arm9, layout.candyApplyOff() - 8, 32, layout.candyApplyHash())) return false;
        if (decodeBl(arm9, layout.candyCheckOff(), arm9Base) != layout.getMonData()) return false;
        if (decodeBl(arm9, layout.candyApplyOff(), arm9Base) != layout.getMonData()) return false;

        byte[] dcBuf = layout.daycareOvl() < 0 ? arm9 : mem.readOverlay(layout.daycareOvl());
        int dcBase = layout.daycareOvl() < 0 ? arm9Base : mem.overlayBase(layout.daycareOvl());
        if (!digest(dcBuf, layout.daycareGetLvlOff() - 8, 64, layout.daycareHash())) return false;
        if (decodeBl(dcBuf, layout.daycareGetLvlOff(), dcBase) != layout.getMonData()) return false;
        if (decodeBl(dcBuf, layout.daycareSetExpOff(), dcBase) != layout.setMonData()) return false;

        byte[] btBuf = mem.readOverlay(layout.battleOvl());
        int btBase = mem.overlayBase(layout.battleOvl());
        if (!digest(btBuf, layout.battleExpOff() - 16, 64, layout.battleHash())) return false;
        if (decodeBl(btBuf, layout.battleExpOff(), btBase) != layout.getCurLvlExp()) return false;
        return true;
    }

    public record Program(byte[] bytes, List<Integer> levels, boolean descendingCaps, Layout layout) { }

    static Program program(List<Trainer> trainers, Layout layout) {
        if (layout == null) throw new IllegalArgumentException("Unknown Gen 4 layout");
        Map<Integer, Trainer> byId = new HashMap<>();
        for (Trainer t : trainers) byId.put(t.getIndex(), t);

        byte[] out = TEMPLATE.clone();
        // Fill 9 literal words (Thumb bit |1 for all 8 function pointers)
        putWord(out, LITERALS_OFFSET + 0x00, layout.getMonData() | 1);
        putWord(out, LITERALS_OFFSET + 0x04, layout.setMonData() | 1);
        putWord(out, LITERALS_OFFSET + 0x08, layout.getSpExp() | 1);
        putWord(out, LITERALS_OFFSET + 0x0C, layout.getCurLvlExp() | 1);
        putWord(out, LITERALS_OFFSET + 0x10, layout.saveDataPtr() | 1);
        putWord(out, LITERALS_OFFSET + 0x14, layout.getVarsFlags() | 1);
        putWord(out, LITERALS_OFFSET + 0x18, layout.checkFlag() | 1);
        putWord(out, LITERALS_OFFSET + 0x1C, layout.getTrainerInfo() | 1);
        putWord(out, LITERALS_OFFSET + 0x20, GAME_CLEAR_FLAG);

        List<Integer> levels = new ArrayList<>(13);
        boolean descending = false;
        for (int i = 0; i < 13; i++) {
            int trainerId = layout.bossTrainers()[i];
            Trainer t = byId.get(trainerId);
            if (t == null || t.getPokemon().isEmpty()) {
                throw new IllegalArgumentException("Missing cap boss trainer 0x" + Integer.toHexString(trainerId));
            }
            int cap = Math.clamp(t.getHighestLevel(), 1, 100);
            if (!levels.isEmpty() && cap < levels.get(levels.size() - 1)) descending = true;
            levels.add(cap);

            int entryOff = CAP_TABLE_OFFSET + i * 4;
            if (i < 8) {
                putHalf(out, entryOff, 0);
                out[entryOff + 2] = (byte) layout.badgeBits()[i];
                out[entryOff + 3] = (byte) cap;
            } else if (i < 12) {
                putHalf(out, entryOff, layout.e4Flags()[i - 8]);
                out[entryOff + 2] = 0;
                out[entryOff + 3] = (byte) cap;
            } else {
                putHalf(out, entryOff, GAME_CLEAR_FLAG);
                out[entryOff + 2] = 0;
                out[entryOff + 3] = (byte) cap;
            }
        }
        return new Program(out, List.copyOf(levels), descending, layout);
    }

    static void apply(byte[] arm9, int itcmArm9Offset, Memory mem, Program program) throws Exception {
        Layout layout = program.layout();
        if (!verified(arm9, mem, layout)) {
            throw new IllegalArgumentException("Gen 4 ROM layout failed verification");
        }
        if ((itcmArm9Offset & 3) != 0) {
            throw new IllegalArgumentException("ITCM offset must be 4-byte aligned: 0x" + Integer.toHexString(itcmArm9Offset));
        }
        int itcmRam = mem.itcmRamAddress(itcmArm9Offset);
        int arm9Base = mem.arm9Base();

        byte[] arm9Backup = arm9.clone();
        byte[] btOvl = mem.readOverlay(layout.battleOvl()).clone();
        byte[] dcOvl = layout.daycareOvl() >= 0 ? mem.readOverlay(layout.daycareOvl()).clone() : null;

        try {
            // 1. Write 352-byte payload into ITCM area of ARM9
            System.arraycopy(program.bytes(), 0, arm9, itcmArm9Offset, program.bytes().length);

            // 2. Patch Rare Candy check & apply in ARM9
            writeBl(arm9, layout.candyCheckOff(), arm9Base, itcmRam + ENTRY_GET_LEVEL_CAP);
            writeBl(arm9, layout.candyApplyOff(), arm9Base, itcmRam + ENTRY_GET_LEVEL_CAP);

            // 3. Patch Daycare GetLvl & SetExp (ARM9 in HGSS, ov05 in Platinum)
            if (layout.daycareOvl() < 0) {
                writeBl(arm9, layout.daycareGetLvlOff(), arm9Base, itcmRam + ENTRY_GET_LEVEL_CAP);
                writeBl(arm9, layout.daycareSetExpOff(), arm9Base, itcmRam + ENTRY_DAYCARE_SET_EXP);
            } else {
                int dcBase = mem.overlayBase(layout.daycareOvl());
                writeBl(dcOvl, layout.daycareGetLvlOff(), dcBase, itcmRam + ENTRY_GET_LEVEL_CAP);
                writeBl(dcOvl, layout.daycareSetExpOff(), dcBase, itcmRam + ENTRY_DAYCARE_SET_EXP);
                mem.writeOverlay(layout.daycareOvl(), dcOvl);
            }

            // 4. Patch Battle EXP in Battle overlay (ov12 in HGSS, ov16 in Platinum)
            int btBase = mem.overlayBase(layout.battleOvl());
            writeBl(btOvl, layout.battleExpOff(), btBase, itcmRam + ENTRY_BATTLE_EXP);
            mem.writeOverlay(layout.battleOvl(), btOvl);
        } catch (Exception failure) {
            System.arraycopy(arm9Backup, 0, arm9, 0, arm9.length);
            throw failure;
        }
    }

    static int decodeBl(byte[] buf, int off, int base) {
        int h1 = half(buf, off);
        int h2 = half(buf, off + 2);
        if ((h1 & 0xF800) != 0xF000 || (h2 & 0xF800) != 0xF800) return -1;
        int hi = h1 & 0x7FF;
        if ((hi & 0x400) != 0) hi -= 0x800;
        int lo = h2 & 0x7FF;
        return base + off + 4 + (hi << 12) + (lo << 1);
    }

    static void writeBl(byte[] buf, int off, int base, int targetRam) {
        int delta = targetRam - (base + off + 4);
        if ((delta & 1) != 0 || delta < -0x400000 || delta > 0x3FFFFE) {
            throw new IllegalArgumentException(String.format(
                    "Thumb BL out of range: from 0x%08X to 0x%08X (delta=0x%X)", base + off, targetRam, delta));
        }
        int hi = 0xF000 | ((delta >> 12) & 0x7FF);
        int lo = 0xF800 | ((delta >> 1) & 0x7FF);
        putHalf(buf, off, hi);
        putHalf(buf, off + 2, lo);
    }

    private static int half(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8);
    }

    private static void putHalf(byte[] b, int off, int v) {
        b[off] = (byte) v;
        b[off + 1] = (byte) (v >> 8);
    }

    private static void putWord(byte[] b, int off, int v) {
        b[off] = (byte) v;
        b[off + 1] = (byte) (v >> 8);
        b[off + 2] = (byte) (v >> 16);
        b[off + 3] = (byte) (v >> 24);
    }

    private static boolean digest(byte[] buf, int off, int len, String expected) throws Exception {
        if (off < 0 || off + len > buf.length) return false;
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        sha.update(buf, off, len);
        return HexFormat.of().formatHex(sha.digest()).equals(expected);
    }
}
