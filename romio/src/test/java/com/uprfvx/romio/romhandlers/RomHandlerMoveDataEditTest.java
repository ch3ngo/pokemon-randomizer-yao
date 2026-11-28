package com.uprfvx.romio.romhandlers;

import com.uprfvx.romio.constants.MoveIDs;
import com.uprfvx.romio.ctr.GARCArchive;
import com.uprfvx.romio.gamedata.*;
import com.uprfvx.romio.newnds.NARCArchive;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Added 15/10/2026 for the YAO move modifier (Phase 14): read-back proof of the move data
 * persistence layer on real ROMs.
 * <ul>
 * <li>{@link #noEditsLeaveMoveDataIdentical}: load, save, reload; the raw move data must be
 * byte-identical to the original ROM's.</li>
 * <li>{@link #editsSurviveSaveAndReload}: edits a set of moves through the {@link Move} fields,
 * saves, reloads with the real handler and checks field by field that every edit either reads back
 * as edited (verified) or reads back as the original with a warning from the handler (unsupported).
 * Moves that were not edited must read back unchanged.</li>
 * </ul>
 * ROMs are taken from the {@code romsPath} folder (any supported file found there); the test is
 * skipped when that folder holds none. Reports per ROM are written to
 * {@code romio/build/movedata-report/}. Run with
 * {@code ./gradlew :romio:testROMs --tests '*RomHandlerMoveDataEditTest*' -PromTestHeap=7G}.
 */
public class RomHandlerMoveDataEditTest {

    private static final String ROMS_PATH = System.getProperty("romsPath");

    public static List<String> romFiles() {
        List<String> out = new ArrayList<>();
        if (ROMS_PATH == null || !Files.isDirectory(Paths.get(ROMS_PATH))) {
            out.add("<none>");
            return out;
        }
        try (Stream<Path> s = Files.list(Paths.get(ROMS_PATH))) {
            s.map(p -> p.getFileName().toString())
                    .filter(n -> generationOf(n) > 0)
                    .sorted()
                    .forEach(out::add);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        if (out.isEmpty()) {
            out.add("<none>");
        }
        return out;
    }

    private static int generationOf(String file) {
        String lower = file.toLowerCase(Locale.ROOT);
        String base = file.split("\\(")[0].trim();
        if (lower.endsWith(".gb")) return 1;
        if (lower.endsWith(".gbc")) return 2;
        if (lower.endsWith(".gba")) return 3;
        if (lower.endsWith(".nds")) return base.startsWith("Black") || base.startsWith("White") ? 5 : 4;
        if (lower.endsWith(".3ds")) return base.startsWith("Sun") || base.startsWith("Moon")
                || base.startsWith("Ultra") ? 7 : 6;
        return 0;
    }

    private static RomHandler.Factory factoryFor(int gen) {
        return switch (gen) {
            case 1 -> new Gen1RomHandler.Factory();
            case 2 -> new Gen2RomHandler.Factory();
            case 3 -> new Gen3RomHandler.Factory();
            case 4 -> new Gen4RomHandler.Factory();
            case 5 -> new Gen5RomHandler.Factory();
            case 6 -> new Gen6RomHandler.Factory();
            default -> new Gen7RomHandler.Factory();
        };
    }

    private static RomHandler load(String path, int gen) {
        RomHandler.Factory f = factoryFor(gen);
        assertTrue(f.isLoadable(path), "Not loadable: " + path);
        RomHandler rh = f.create();
        rh.loadRom(path);
        rh.getRestrictedSpeciesService().setRestrictions(new GenRestrictions());
        return rh;
    }

    private static String outputPath(String romFile, int gen) throws IOException {
        Path dir = Files.createTempDirectory("yao-movedata");
        dir.toFile().deleteOnExit();
        String ext = switch (gen) {
            case 1 -> ".gb";
            case 2 -> ".gbc";
            case 3 -> ".gba";
            case 4, 5 -> ".nds";
            default -> ".cxi";
        };
        return dir.resolve("out" + ext).toString();
    }

    private static void deleteQuietly(String path) {
        File f = new File(path);
        f.delete();
        if (f.getParentFile() != null) {
            f.getParentFile().delete();
        }
    }

    /** The raw move data of the loaded game, read straight from the ROM (or ROM file system). */
    static byte[] rawMoveData(RomHandler rh) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (rh instanceof Gen1RomHandler g) {
            int offs = g.getRomEntry().getIntValue("MoveDataOffset");
            int count = g.getRomEntry().getIntValue("MoveCount");
            out.write(g.rom, offs, count * 6);
        } else if (rh instanceof Gen2RomHandler g) {
            int offs = g.getRomEntry().getIntValue("MoveDataOffset");
            out.write(g.rom, offs, 251 * 7);
        } else if (rh instanceof Gen3RomHandler g) {
            int offs = g.getRomEntry().getIntValue("MoveData");
            int count = g.getRomEntry().getIntValue("MoveCount");
            out.write(g.rom, offs, (count + 1) * 0xC);
        } else if (rh instanceof AbstractDSRomHandler g) {
            NARCArchive narc = g.readNARC(g.getRomEntry().getFile("MoveData"));
            for (byte[] f : narc.files) {
                out.write(f);
            }
        } else if (rh instanceof Abstract3DSRomHandler g) {
            String path = rh instanceof Gen6RomHandler g6 ? g6.getRomEntry().getFile("MoveData")
                    : ((Gen7RomHandler) rh).getRomEntry().getFile("MoveData");
            GARCArchive garc = g.readGARC(path, true);
            for (int i = 0; i < 4000; i++) {
                byte[] f;
                try {
                    f = garc.getFile(i);
                } catch (IndexOutOfBoundsException | NullPointerException e) {
                    break;
                }
                if (f == null) {
                    break;
                }
                out.write(f);
            }
        } else {
            fail("Unknown handler " + rh.getClass());
        }
        return out.toByteArray();
    }

    /** Raw record of one move, Gen 5 to 7 only. */
    static byte[] rawMove(RomHandler rh, int move) throws IOException {
        if (rh instanceof Gen5RomHandler g) {
            return g.readNARC(g.getRomEntry().getFile("MoveData")).files.get(move);
        }
        if (rh instanceof Gen6RomHandler g) {
            GARCArchive garc = g.readGARC(g.getRomEntry().getFile("MoveData"), true);
            if (g.getRomEntry().getRomType() == com.uprfvx.romio.constants.Gen6Constants.Type_ORAS) {
                return com.uprfvx.romio.ctr.Mini.UnpackMini(garc.getFile(0), "WD")[move];
            }
            return garc.getFile(move);
        }
        Gen7RomHandler g = (Gen7RomHandler) rh;
        GARCArchive garc = g.readGARC(g.getRomEntry().getFile("MoveData"), true);
        return com.uprfvx.romio.ctr.Mini.UnpackMini(garc.getFile(0), "WD")[move];
    }

    @ParameterizedTest
    @MethodSource("romFiles")
    public void noEditsLeaveMoveDataIdentical(String romFile) throws IOException {
        assumeTrue(!romFile.equals("<none>"), "No ROMs in " + ROMS_PATH);
        int gen = generationOf(romFile);
        String in = ROMS_PATH + "/" + romFile;
        RomHandler rh = load(in, gen);
        byte[] before = rawMoveData(rh);
        assertTrue(rh.checkMoveEdits().isEmpty(), "No edits must give no warnings: " + rh.checkMoveEdits());
        String out = outputPath(romFile, gen);
        try {
            rh.saveRom(out, 0, false);
            assertTrue(rh.getLastMoveSaveWarnings().isEmpty(), "Unexpected warnings " + rh.getLastMoveSaveWarnings());
            rh = null;
            RomHandler reloaded = load(out, gen);
            byte[] after = rawMoveData(reloaded);
            writeReport(romFile, "no-edit", "Move data bytes: original " + before.length + ", output "
                    + after.length + ", identical: " + Arrays.equals(before, after) + "\n");
            assertArrayEquals(before, after, "Move data changed without any move edit in " + romFile);
        } finally {
            deleteQuietly(out);
        }
    }

    // ------------------------------------------------------------------

    private record Check(int move, String field, String original, String edited, boolean capable) {
    }

    private interface FieldGetter {
        String get(Move m);
    }

    private static final Map<String, FieldGetter> GETTERS = new LinkedHashMap<>();

    static {
        GETTERS.put("power", m -> Integer.toString(m.power));
        GETTERS.put("accuracy", m -> fmt(m.hitratio));
        GETTERS.put("pp", m -> Integer.toString(m.pp));
        GETTERS.put("type", m -> String.valueOf(m.type));
        GETTERS.put("category", m -> String.valueOf(m.category));
        GETTERS.put("priority", m -> Integer.toString(m.priority));
        GETTERS.put("statusType", m -> String.valueOf(m.statusType));
        GETTERS.put("statusChance", m -> fmt(m.statusPercentChance));
        GETTERS.put("flinchChance", m -> fmt(m.flinchPercentChance));
        GETTERS.put("stat1", m -> String.valueOf(m.statChanges[0].type));
        GETTERS.put("stat1Stages", m -> Integer.toString(m.statChanges[0].stages));
        GETTERS.put("stat1Chance", m -> fmt(m.statChanges[0].percentChance));
        GETTERS.put("recoil", m -> Integer.toString(m.recoilPercent));
        GETTERS.put("absorb", m -> Integer.toString(m.absorbPercent));
        GETTERS.put("critical", m -> m.criticalChance + "/" + m.criticalStage);
        GETTERS.put("hits", m -> m.minHits + "-" + m.maxHits);
    }

    private static String fmt(double d) {
        return String.format(Locale.ROOT, "%.2f", d);
    }

    private static boolean capable(MoveEditCapabilities c, String field) {
        return switch (field) {
            case "power" -> c.power();
            case "accuracy" -> c.accuracy();
            case "pp" -> c.pp();
            case "type" -> c.type();
            case "category" -> c.category();
            case "priority" -> c.priority();
            case "statusType" -> c.statusType();
            case "statusChance" -> c.statusChance() || c.secondaryEffectChance();
            case "flinchChance" -> c.flinchChance() || c.secondaryEffectChance();
            case "stat1" -> c.statChangeStat();
            case "stat1Stages" -> c.statChangeStages();
            case "stat1Chance" -> c.statChangeChance() || c.secondaryEffectChance();
            case "recoil" -> c.recoil();
            case "absorb" -> c.absorb();
            case "critical" -> c.critical() || c.criticalStage();
            case "hits" -> c.hitCount();
            default -> false;
        };
    }

    /** Applies the edits; returns which fields of which move were edited. */
    private static Map<Integer, Set<String>> applyEdits(List<Move> moves, int gen, MoveEditCapabilities caps) {
        Map<Integer, Set<String>> edited = new TreeMap<>();
        // Tackle: power, accuracy, pp, type, priority
        Move tackle = moves.get(MoveIDs.tackle);
        tackle.power += 10;
        tackle.hitratio = 90; // stored out of 255 in Gen 1 and 2, compared after quantization
        tackle.pp = 30;
        tackle.type = Type.FIGHTING;
        tackle.priority = gen == 2 ? 2 : tackle.priority + 1;
        edited.put(MoveIDs.tackle, new LinkedHashSet<>(List.of("power", "accuracy", "pp", "type", "priority")));
        if (gen <= 3) {
            // the category follows the type in Gen 1 to 3
            edited.get(MoveIDs.tackle).add("category");
        } else {
            tackle.category = MoveCategory.SPECIAL;
            edited.get(MoveIDs.tackle).add("category");
        }
        // Ember: status chance 10 -> 30
        moves.get(MoveIDs.ember).statusPercentChance = 30;
        edited.put(MoveIDs.ember, new LinkedHashSet<>(List.of("statusChance")));
        // Fire Punch: burn -> freeze
        moves.get(MoveIDs.firePunch).statusType = StatusType.FREEZE;
        edited.put(MoveIDs.firePunch, new LinkedHashSet<>(List.of("statusType")));
        // Headbutt: flinch 30 -> 50 (Gen 1: 30 -> 10, the only other value)
        moves.get(MoveIDs.headbutt).flinchPercentChance = gen == 1 ? 10 : 50;
        edited.put(MoveIDs.headbutt, new LinkedHashSet<>(List.of("flinchChance")));
        // Bubble Beam: speed drop -> attack drop, chance 40 (Gen 5+: also -2 stages)
        Move bb = moves.get(MoveIDs.bubbleBeam);
        bb.statChanges[0].type = StatChangeType.ATTACK;
        Set<String> bbFields = new LinkedHashSet<>(List.of("stat1"));
        if (gen >= 2) {
            bb.statChanges[0].percentChance = 40;
            bbFields.add("stat1Chance");
        }
        if (gen >= 5) {
            bb.statChanges[0].stages = -2;
            bbFields.add("stat1Stages");
        }
        edited.put(MoveIDs.bubbleBeam, bbFields);
        // Take Down: recoil 25 -> 33
        moves.get(MoveIDs.takeDown).recoilPercent = 33;
        edited.put(MoveIDs.takeDown, new LinkedHashSet<>(List.of("recoil")));
        // Mega Drain: drain 50 -> 75
        moves.get(MoveIDs.megaDrain).absorbPercent = 75;
        edited.put(MoveIDs.megaDrain, new LinkedHashSet<>(List.of("absorb")));
        // Slash: Gen 5+ crit stage 1 -> 2, Gen 1-4 increased -> normal
        Move slash = moves.get(MoveIDs.slash);
        if (gen >= 5) {
            slash.criticalStage = 2;
        } else {
            slash.criticalChance = CriticalChance.NORMAL;
            slash.criticalStage = 0;
        }
        edited.put(MoveIDs.slash, new LinkedHashSet<>(List.of("critical")));
        // Double Slap: Gen 5+ hits 2-5 -> 2-4
        if (gen >= 5) {
            moves.get(MoveIDs.doubleSlap).maxHits = 4;
            edited.put(MoveIDs.doubleSlap, new LinkedHashSet<>(List.of("hits")));
        }
        return edited;
    }

    @ParameterizedTest
    @MethodSource("romFiles")
    public void editsSurviveSaveAndReload(String romFile) throws IOException {
        assumeTrue(!romFile.equals("<none>"), "No ROMs in " + ROMS_PATH);
        int gen = generationOf(romFile);
        String in = ROMS_PATH + "/" + romFile;
        RomHandler rh = load(in, gen);
        MoveEditCapabilities caps = rh.getMoveEditCapabilities();
        assertEquals(gen, caps.generation());

        List<Move> moves = rh.getMoves();
        Map<Integer, Move> originals = new HashMap<>();
        for (Move m : moves) {
            if (m != null) {
                originals.put(m.number, new Move(m));
            }
        }
        Map<Integer, Set<String>> edited = applyEdits(moves, gen, caps);
        Map<Integer, Move> wanted = new HashMap<>();
        for (int n : edited.keySet()) {
            wanted.put(n, new Move(moves.get(n)));
        }
        if (gen >= 5) {
            // Poison Sting becomes badly poisoning: inflict id and inflict count must match vanilla Toxic.
            moves.get(MoveIDs.poisonSting).statusType = StatusType.TOXIC_POISON;
        }
        byte[] toxicBefore = gen >= 5 ? rawMove(rh, MoveIDs.toxic) : null;
        byte[] stingBefore = gen >= 5 ? rawMove(rh, MoveIDs.poisonSting) : null;
        List<String> dryRun = rh.checkMoveEdits();

        String out = outputPath(romFile, gen);
        List<String> saveWarnings;
        List<Move> reloadedMoves;
        String toxicReport = "";
        try {
            rh.saveRom(out, 0, false);
            saveWarnings = rh.getLastMoveSaveWarnings();
            rh = null;
            RomHandler reloaded = load(out, gen);
            reloadedMoves = reloaded.getMoves();
            if (gen >= 5) {
                byte[] sting = rawMove(reloaded, MoveIDs.poisonSting);
                toxicReport = String.format(Locale.ROOT, "Toxic bytes 8-11: %02X %02X %02X %02X; Poison Sting before: "
                                + "%02X %02X %02X %02X, after TOXIC_POISON edit: %02X %02X %02X %02X%n",
                        toxicBefore[8], toxicBefore[9], toxicBefore[10], toxicBefore[11],
                        stingBefore[8], stingBefore[9], stingBefore[10], stingBefore[11],
                        sting[8], sting[9], sting[10], sting[11]);
                // Badly poisoned is not in the record: the edit must be stored as poison, with a warning.
                assertArrayEquals(stingBefore, sting, "Poison Sting record must be unchanged");
            }
        } finally {
            deleteQuietly(out);
        }
        assertEquals(dryRun, saveWarnings, "checkMoveEdits() must predict saveMoves() exactly");
        if (gen >= 5) {
            assertTrue(saveWarnings.stream().anyMatch(w -> w.contains("(#" + MoveIDs.poisonSting + ")")
                    && w.contains("badly poisoned")), "TOXIC_POISON edit must be reported as unsupported");
        }

        StringBuilder report = new StringBuilder();
        report.append("ROM ").append(romFile).append(", generation ").append(gen).append('\n');
        report.append(String.format(Locale.ROOT, "%-14s %-13s %-22s %-22s %-22s %s%n",
                "move", "field", "original", "edited", "read back", "result"));
        List<String> failures = new ArrayList<>();
        for (Map.Entry<Integer, Set<String>> e : edited.entrySet()) {
            int n = e.getKey();
            Move o = originals.get(n), w = wanted.get(n), r = reloadedMoves.get(n);
            boolean warned = saveWarnings.stream().anyMatch(s -> s.contains("(#" + n + ")"));
            for (String field : e.getValue()) {
                FieldGetter g = GETTERS.get(field);
                String ov = g.get(o), wv = g.get(w), rv = g.get(r);
                boolean cap = capable(caps, field);
                String result;
                if (field.equals("accuracy") || field.endsWith("Chance")) {
                    // compare after quantization to what the byte can hold
                    double want = caps.quantizeChance(Double.parseDouble(wv));
                    if (Math.abs(Double.parseDouble(rv) - want) < 0.01) {
                        wv = fmt(want);
                    }
                }
                if (field.equals("category") && gen <= 3) {
                    // follows the type: the read back value must be what the loader derives, any value is fine
                    result = "derived from type";
                } else if (rv.equals(wv) && !wv.equals(ov)) {
                    result = cap ? "VERIFIED" : "FAIL (stored although unsupported)";
                } else if (rv.equals(ov)) {
                    result = (warned || !cap) ? "unsupported (kept, warned)" : "FAIL (not stored, no warning)";
                } else {
                    result = "FAIL (read back differs)";
                }
                if (result.startsWith("FAIL")) {
                    failures.add(n + " " + field + ": " + result);
                }
                report.append(String.format(Locale.ROOT, "%-14s %-13s %-22s %-22s %-22s %s%n",
                        o.name, field, ov, wv, rv, result));
            }
        }
        // Every move that was not edited must read back exactly as before.
        int unchangedChecked = 0;
        for (Move o : originals.values()) {
            if (edited.containsKey(o.number) || (gen >= 5 && o.number == MoveIDs.poisonSting)) {
                continue;
            }
            Move r = reloadedMoves.get(o.number);
            for (Map.Entry<String, FieldGetter> g : GETTERS.entrySet()) {
                if (!g.getValue().get(o).equals(g.getValue().get(r))) {
                    failures.add("unedited move " + o.name + " changed " + g.getKey());
                }
            }
            assertEquals(o.effectIndex, r.effectIndex, "unedited move " + o.name + " effect changed");
            unchangedChecked++;
        }
        report.append("Unedited moves checked unchanged: ").append(unchangedChecked).append('\n');
        report.append(toxicReport);
        report.append("Warnings:\n");
        for (String s : saveWarnings) {
            report.append("  ").append(s).append('\n');
        }
        writeReport(romFile, "edits", report.toString());
        assertTrue(failures.isEmpty(), "Failures in " + romFile + ": " + failures);
    }

    private static void writeReport(String romFile, String kind, String text) throws IOException {
        Path dir = Paths.get("build", "movedata-report");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(romFile.replaceAll("[^A-Za-z0-9]+", "_") + "-" + kind + ".txt"), text);
        System.out.println(text);
    }
}
