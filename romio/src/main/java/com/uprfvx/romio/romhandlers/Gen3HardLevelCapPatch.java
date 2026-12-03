package com.uprfvx.romio.romhandlers;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 23/10/2026. */

import com.uprfvx.romio.gamedata.Trainer;
import java.security.MessageDigest;
import java.util.*;

/** Strict EXP/Candy cap hooks. Verified layouts are listed explicitly, with final randomized boss levels. */
final class Gen3HardLevelCapPatch {
    private Gen3HardLevelCapPatch() { }

    static final int[] TRAINERS = {265,266,267,268,269,270,271,272,261,262,263,264,335};
    record Layout(String code, int get, int set, int setSize, int flagCode, int flagSize, int flagGet,
                  int party, int stats, int experience, int daycareWrite, int clearFlag,
                  int[] callers, int[] flags, int[][] bosses, String[] hashes, String setPrologue) {
        int evFunction() { return switch (code) {
            case "BPEE" -> 0x6dadc; case "BPRE", "BPGE" -> 0x43890; case "BPRS" -> 0x4377c;
            case "AXVE", "AXPE" -> 0x3fe70; default -> throw new IllegalArgumentException(code);
        }; }
        int battleMons() { return code.equals("BPEE") ? 0x02024084 : code.startsWith("AX") ? 0x02024a80 : 0x02023be4; }
        int faintedBattler() { return code.equals("BPEE") ? 0x0202420d : code.startsWith("AX") ? 0x02024c09 : 0x02023d6d; }
        String evHash() { return switch (code) {
            case "BPEE" -> "4a275bdf78c18623dfd446c7b4813366a318beb7ed1d47b57ac44764113382cc";
            case "BPRE" -> "6dc16382aed4d9bb712c21f03741c0571a6e0ece5ddc3700d9a342b03127a23f";
            case "BPRS" -> "454a59c8c324f3ae0ec180e371b3ef4f7f9bf6aa43d11ba29d7eed75a170261c";
            case "BPGE" -> "8aef61d442e0edee73bd01c916bd29e82c76e942c6b949225d4f750daebabad2";
            case "AXVE" -> "cc6b0753b325f41de72c7feec74119aa42700cd4f96fbdff85852616fb8d6237";
            case "AXPE" -> "37c3494a27fc1c52e741f122851f49bddd25c3707169ebeac575216af7c1e655";
            default -> throw new IllegalArgumentException(code);
        }; }
        int getSize() { return code.startsWith("AX") ? 0x9a : 0x15c; }
        String getPrologue() { return code.startsWith("AX") ? "00b5031c081c3738" : "10b5041c0b1c181c"; }
        int daycareLevel() { return switch (code) { case "BPEE" -> 0x6fdec; case "BPRE", "BPGE" -> 0x4574c; case "BPRS" -> 0x45724; case "AXVE", "AXPE" -> 0x41664; default -> throw new IllegalArgumentException(code); }; }
        String daycareLevelHash() { return switch (code) {
            case "BPEE" -> "ce8cc0300468e38a916c9384d8001a1ef9825bb61a74d30aa87aa8a9a74f0ea9";
            case "BPRE" -> "113030bb4101c5787bd87bcdf6f828034883de6ec07deb7ac2df74348d7672b1";
            case "BPRS" -> "507dd485f647bfcf1da51a364223e23bc7fe67f537e76c9d65b84f96ac6f5d70";
            case "BPGE" -> "aced2a9701ae378348c4fce6296bce7bc076f67dc762ae93ff211bfcf9e5d44d";
            case "AXVE" -> "7c30a289a1f6abb1ad7ce680c7de0a09d324f4b5245ad441dc5b0b9597c74175";
            case "AXPE" -> "f751640300a9878c0e2ac6e2f1fea09e26474b40323734a46c1f3c91761d4ab8";
            default -> throw new IllegalArgumentException(code);
        }; }
    }
    private static int[][] singles(int... ids) { return Arrays.stream(ids).mapToObj(id -> new int[]{id}).toArray(int[][]::new); }
    static final Layout EMERALD = new Layout("BPEE", 0x6a518, 0x6acac, 0xf0, 0x9d6ec, 0xd0, 0x9d790,
            0x020244ec, 0x3203cc, 0x31f72c, 0x6fd3c, 0x864,
            new int[]{0x4a5ba,0x4a88a,0x5c546,0x1bdd1e,0x1b7436,0x6c178,0x6fd1c},
            new int[]{0x867,0x868,0x869,0x86a,0x86b,0x86c,0x86d,0x86e,0x4fb,0x4fc,0x4fd,0x4fe,0x864},
            singles(TRAINERS), new String[]{
                "bb352c6f7163dc1f1f23ab1799eb0d97544ad2c91fdfe0ae09f6435b0c3c1c29",
                "812d872d9d8a7f78d2a627644f699aeed55d1f6aaeb0ec6560e12a40242af867",
                "d7fd28b8ee5ceb66bce096b73c7b86ee3baba56a5741226816ff88ecda4e92f7"}, "00b5031c081c3738");
    private static final int[] FR_FLAGS = {0x820,0x821,0x822,0x823,0x824,0x825,0x826,0x827,0x4b8,0x4b9,0x4ba,0x4bb,0x82c};
    private static final int[][] FR_BOSSES = {{414},{415},{416},{417},{418},{420},{419},{350},{410},{411},{412},{413},{438,439,440}};
    static final Layout FIRERED_EN = new Layout("BPRE", 0x3fbe8, 0x4037c, 0x152, 0x6e5c0, 0x13c, 0x6e6d0,
            0x02024284, 0x254784, 0x253ae4, 0x456a0, 0x82c,
            new int[]{0x21cf6,0x21fb2,0x32f6a,0x1262ce,0x41830,0x45680}, FR_FLAGS, FR_BOSSES,
            new String[]{"690aafa2a47f51cefe61046596f66be0df5bf4cf65aff0933ce9435530b09d1b",
                "32c3c8105732f72b2e5e56a0a8eea9f22d8eea4f2afb945f8982b4ce2c3c4267",
                "79fc35a0f19f407f86ce602d1735af7b56d4f635a953924a793d6d1f6bed583c"}, "10b5031c0c1c201c");
    static final Layout FIRERED_ES = new Layout("BPRS", 0x3fad4, 0x40268, 0x152, 0x6e5f8, 0x13c, 0x6e708,
            0x02024284, 0x24ff4c, 0x24f2ac, 0x45678, 0x82c,
            new int[]{0x21c66,0x21f22,0x32e56,0x12644a,0x4171c,0x45658}, FR_FLAGS, FR_BOSSES,
            new String[]{"130a8dfef0330f244843d3c6cbe5396b7e6d62f2ad482b944bf934d3b46c3407",
                "d345b6231750745e25e21e3833953e44b27dffc2e5994a8c0abaa65119587b34",
                "b5ad2aef68ce21ad02edc8be8cc430950540be499f8e3b73925479699b1bc6d4"}, "10b5031c0c1c201c");

    static final Layout LEAFGREEN_EN = new Layout("BPGE", 0x3fbe8, 0x4037c, 0x152, 0x6e5c0, 0x13c, 0x6e6d0,
            0x02024284, 0x254760, 0x253ac0, 0x456a0, 0x82c,
            new int[]{0x21cf6,0x21fb2,0x32f6a,0x1262a6,0x41830,0x45680}, FR_FLAGS, FR_BOSSES,
            new String[]{"690aafa2a47f51cefe61046596f66be0df5bf4cf65aff0933ce9435530b09d1b",
                "32c3c8105732f72b2e5e56a0a8eea9f22d8eea4f2afb945f8982b4ce2c3c4267",
                "b4719bfadd32c5a6a21d3c4bfb71717f88873e1262071380b0518b9ecadc4600"}, "10b5031c0c1c201c");
    private static final int[] RS_FLAGS = {0x807,0x808,0x809,0x80a,0x80b,0x80c,0x80d,0x80e,0x4dd,0x4de,0x4df,0x4e0,0x804};
    static final Layout RUBY_EN = new Layout("AXVE", 0x3cb60, 0x3d1fc, 0xee, 0x692ac, 0xc0, 0x69340,
            0x03004360, 0x1fec18, 0x1fdf78, 0x415ce, 0x804,
            new int[]{0x202b0,0x20598,0x307b6,0x706a4,0x3e5f4,0x415aa}, RS_FLAGS, singles(TRAINERS),
            new String[]{"ee8f50c8087f1defb09aa819973e28a1214f2143a2579404ac4790e7939e5af8",
                "5af1581090d63b3340645afedd5945b18e6c76a24e03821429d1bfdea554bcbe",
                "81bbb85b1e0ffd354112fc40d50757a17555a80a3ec8ee3a66a344c29b0c497e"}, "00b5031c081c3738");
    static final Layout SAPPHIRE_EN = new Layout("AXPE", 0x3cb60, 0x3d1fc, 0xee, 0x692b0, 0xc0, 0x69344,
            0x03004360, 0x1feba8, 0x1fdf08, 0x415ce, 0x804,
            new int[]{0x202b0,0x20598,0x307b6,0x706a8,0x3e5f4,0x415aa}, RS_FLAGS, singles(TRAINERS),
            new String[]{"ee8f50c8087f1defb09aa819973e28a1214f2143a2579404ac4790e7939e5af8",
                "5af1581090d63b3340645afedd5945b18e6c76a24e03821429d1bfdea554bcbe",
                "81bbb85b1e0ffd354112fc40d50757a17555a80a3ec8ee3a66a344c29b0c497e"}, "00b5031c081c3738");

    static Layout profile(byte[] rom) {
        if (rom == null || rom.length < 0x1000000) return null;
        String code = new String(rom, 0xac, 4, java.nio.charset.StandardCharsets.US_ASCII);
        for (var layout : List.of(EMERALD, FIRERED_EN, FIRERED_ES, LEAFGREEN_EN, RUBY_EN, SAPPHIRE_EN)) if (layout.code().equals(code)) return layout;
        return null;
    }
    // Compiled from patches/yao/gen3_hard_caps.s. No compiler is needed by the randomizer.
    private static final byte[] TEMPLATE = HexFormat.of().parseHex(
            "f0b5744600f0e4f8050049a630680436002806d0a042f9d100f04af8854200f0" +
            "d9f82800f0bc08bc1847f0b583b004000d0016007746192d31d13448844202d3" +
            "3348844202d33348874228d100f030f8642824d20130009020000b21002200f0" +
            "41f82d491c2250430918c97c052916d865225143009840188000284908580138" +
            "009020001921002200f02cf80099884200d3009030680099884200d96e462000" +
            "2900320000f028f803b0f0bc08bc184770b51b481b4b00f013f800280ad124a4" +
            "0d252088174b00f00bf8002804d00434013df6d1642000e0a07870bc08bc1847" +
            "1847c04610b5041c0b1c181c08b40e4b9c4608bc6047c04600b5031c081c3738" +
            "08b40a4b9c4608bc6047c046ec4402024447020241fd0608cc0332082cf73108" +
            "6408000091d7090821a50608b5ac060800000000000000000000000000000000" +
            "0000000000000000000000000000000000000000000000000000000000000000" +
            "0000000000000000000000000000000000000000000000000000000000000000" +
            "00000000f0b581b004000d00002100f013f806002000290000f00ef80700fff7" +
            "87ffb04200d23000874200d90700380001b0f0bc08bc184730b595b0041c0d1c" +
            "08b4024b9c4608bc6047c046f5fd0608070087e719d300b5642d13d20b488442" +
            "10d1380039210022fff77cff002809d007480078582250430649095a3800064b" +
            "fff76eff642508bc18477047bfa504080d42020284400202ddda0608");

    static int size() { return TEMPLATE.length; }

    static boolean verified(byte[] rom) {
        try {
            var layout = profile(rom);
            if (layout == null) return false;
            if (!digest(rom, layout.get(), layout.getSize(), layout.hashes()[0])
                    || !digest(rom, layout.set(), layout.setSize(), layout.hashes()[1])
                    || !digest(rom, layout.flagCode(), layout.flagSize(), layout.hashes()[2])
                    || !digest(rom, layout.evFunction(), 0x1b0, layout.evHash())
                    || !digest(rom, layout.daycareLevel(), 0x3a, layout.daycareLevelHash())
                    || !digest(rom, layout.experience(), 2424, "019648f612bed152144e49c1919b9551ed6556ac9ba6b510fcbe1c6156d3836f")) return false;
            for (int call : layout.callers()) {
                // Restrict this to LEVEL reads: friendship can also be compared with 100.
                if (blTarget(rom, call) != layout.get()
                        || half(rom, call - 2) != 0x2138 && half(rom, call - 4) != 0x2138
                        || half(rom, call + 4) != 0x2864 && half(rom, call + 4) != 0x2863) return false;
            }
            return blTarget(rom, layout.daycareWrite()) == layout.set();
        } catch (Exception malformed) { return false; }
    }

    record Program(byte[] bytes, List<Integer> levels, boolean descendingCaps, Layout layout) { }

    static Program program(List<Trainer> trainers) { return program(trainers, EMERALD); }

    static Program program(List<Trainer> trainers, Layout layout) {
        Map<Integer, Trainer> byId = new HashMap<>();
        for (Trainer trainer : trainers) byId.put(trainer.getIndex(), trainer);
        byte[] blob = TEMPLATE.clone();
        System.arraycopy(HexFormat.of().parseHex(layout.getPrologue()), 0, blob, 0xe4, 8);
        System.arraycopy(HexFormat.of().parseHex(layout.setPrologue()), 0, blob, 0xf8, 8);
        put(blob, 0x10c, layout.party()); put(blob, 0x110, layout.party() + 600);
        put(blob, 0x114, 0x08000005 + layout.daycareWrite());
        put(blob, 0x118, 0x08000000 + layout.stats()); put(blob, 0x11c, 0x08000000 + layout.experience());
        put(blob, 0x120, layout.clearFlag()); put(blob, 0x124, 0x08000001 + layout.flagGet());
        put(blob, 0x20c, 0x08000005 + layout.callers()[0]);
        put(blob, 0x210, layout.faintedBattler()); put(blob, 0x214, layout.battleMons());
        put(blob, 0x218, 0x08000001 + layout.evFunction());
        put(blob, 0x1cc, 0x08000009 + layout.daycareLevel());
        put(blob, 0x128, 0x08000009 + layout.get()); put(blob, 0x12c, 0x08000009 + layout.set());
        for (int i = 0; i < layout.callers().length; i++) put(blob, 0x130 + i * 4, 0x08000005 + layout.callers()[i]);
        List<Integer> levels = new ArrayList<>();
        int prior = 1;
        boolean descending = false;
        for (int i = 0; i < layout.bosses().length; i++) {
            int requested = 1;
            for (int id : layout.bosses()[i]) {
                Trainer trainer = byId.get(id);
                if (trainer == null || trainer.getPokemon().isEmpty()) throw new IllegalArgumentException("Missing cap boss " + id);
                requested = Math.max(requested, Math.clamp(trainer.getHighestLevel(), 1, 100));
            }
            int cap = requested;
            descending |= cap < prior;
            prior = cap;
            levels.add(cap);
            int p = 0x150 + 4 * i, flag = layout.flags()[i];
            blob[p] = (byte) flag; blob[p + 1] = (byte) (flag >> 8); blob[p + 2] = (byte) cap;
        }
        return new Program(blob, List.copyOf(levels), descending, layout);
    }

    /** Caller checkpoints and restores bytes/allocator if any part of the optional patch fails. */
    static void write(byte[] rom, int offset, Program program) {
        var layout = profile(rom);
        if (!verified(rom) || layout != program.layout() || offset < 0 || (offset & 3) != 0
                || offset + (long) size() > rom.length) throw new IllegalArgumentException("Hard-cap code or free-space layout is not verified");
        for (int i = offset; i < offset + size(); i++) if ((rom[i] & 255) != 255)
            throw new IllegalArgumentException("Hard-cap insertion space is occupied");
        System.arraycopy(program.bytes(), 0, rom, offset, size());
        for (int[] entry : new int[][]{{layout.get(), offset}, {layout.set(), offset + 0x2a}, {layout.daycareLevel(), offset + 0x184}}) {
            put(rom, entry[0], 0x47184b00); // ldr r3,[pc]; bx r3
            put(rom, entry[0] + 4, 0x08000001 + entry[1]);
        }
    }

    private static boolean digest(byte[] rom, int offset, int size, String expected) throws Exception {
        var sha = MessageDigest.getInstance("SHA-256"); sha.update(rom, offset, size);
        return HexFormat.of().formatHex(sha.digest()).equals(expected);
    }

    private static int blTarget(byte[] rom, int p) {
        int hi = half(rom, p), lo = half(rom, p + 2);
        if ((hi & 0xf800) != 0xf000 || (lo & 0xf800) != 0xf800) return -1;
        int immediate = ((hi & 0x7ff) << 12) | ((lo & 0x7ff) << 1);
        return p + 4 + (immediate << 9 >> 9);
    }
    private static int half(byte[] data, int p) { return (data[p] & 255) | (data[p + 1] & 255) << 8; }
    private static int word(byte[] data, int p) { return half(data, p) | half(data, p + 2) << 16; }
    private static void put(byte[] data, int p, int value) {
        for (int i = 0; i < 4; i++) data[p + i] = (byte) (value >>> (i * 8));
    }
}
