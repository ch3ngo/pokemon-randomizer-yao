package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  RomHandlerMoveDescriptionTest.java - readback of move descriptions    --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.gamedata.GenRestrictions;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ROM readback probes for {@link RomHandler#setMoveDescriptions(String, Map)} and the TM/HM bag text (15/10/2026).
 * Runs with the ROM tests ({@code ./gradlew :romio:testROMs --tests "*RomHandlerMoveDescriptionTest"}) on every ROM
 * in {@code roms/}, whatever its file name, and prints one evidence line per ROM and language ("EVIDENCE|...").
 * <p>
 * {@link #setDescriptionsWriteReloadAndCheck()}: for every language writes a test sentence (with Spanish accents,
 * n with tilde and inverted marks) to a few moves, in both orders around {@code setTMMoves}, saves the ROM, reloads it
 * and checks the move text and the bag text of the TMs/HMs teaching those moves.
 * <p>
 * {@link #randomizedRomsHaveMatchingTMText()}: for every ROM in {@code roms/randomized/} (for example CLI output
 * with TM randomization on) checks that every TM item text equals the description of its move, in every language.
 */
public class RomHandlerMoveDescriptionTest {

    private static final String ROMS_PATH = System.getProperty("romsPath");

    private static final Map<String, String> SENTENCES = Map.of(
            "en", "YAO probe: this move text was rewritten.",
            "es", "Prueba YAO: ¿daño? ¡Sí! Ñandú, acción.",
            "fr", "Test YAO : texte de capacité réécrit.",
            "de", "YAO Test: Attackentext geändert.",
            "it", "Prova YAO: testo della mossa riscritto.");

    private static String sentenceFor(String lang, int variant) {
        String base = SENTENCES.getOrDefault(lang, "YAO probe 123.");
        return base + " " + variant;
    }

    static RomHandler load(String fullPath) {
        RomHandler.Factory[] factories = {new Gen1RomHandler.Factory(), new Gen2RomHandler.Factory(),
                new Gen3RomHandler.Factory(), new Gen4RomHandler.Factory(), new Gen5RomHandler.Factory(),
                new Gen6RomHandler.Factory(), new Gen7RomHandler.Factory()};
        for (RomHandler.Factory f : factories) {
            if (f.isLoadable(fullPath)) {
                RomHandler rh = f.create();
                rh.loadRom(fullPath);
                rh.getRestrictedSpeciesService().setRestrictions(new GenRestrictions());
                return rh;
            }
        }
        return null;
    }

    private static List<File> romFiles(File dir) {
        File[] files = dir.listFiles(f -> f.isFile() && !f.getName().endsWith(".txt")
                && !f.getName().endsWith(".html") && !f.getName().endsWith(".log"));
        if (files == null) {
            return new ArrayList<>();
        }
        List<File> list = new ArrayList<>(Arrays.asList(files));
        list.sort(Comparator.comparing(File::getName));
        String only = System.getenv("YAO_MOVEDESC_ROMS");
        if (only != null && !only.isBlank()) {
            Set<String> wanted = new HashSet<>(Arrays.asList(only.split(";")));
            list.removeIf(f -> !wanted.contains(f.getName()));
        }
        return list;
    }

    /** Compares bag and move text ignoring white space and hyphens (FVX's re-wrap joins hyphenated words). */
    static String loose(String s) {
        return s == null ? null : s.replaceAll("[\\s\\-]", "");
    }

    @Test
    public void setDescriptionsWriteReloadAndCheck() throws IOException {
        List<String> failures = new ArrayList<>();
        Path out = Files.createTempDirectory("yao-movedesc");
        for (File rom : romFiles(new File(ROMS_PATH))) {
            RomHandler rh = load(rom.getPath());
            if (rh == null) {
                System.out.println("EVIDENCE|" + rom.getName() + "|-|not loadable");
                continue;
            }
            List<String> langs = rh.getMoveDescriptionLanguages();
            if (rh.generationOfPokemon() <= 2) {
                System.out.println("EVIDENCE|" + rom.getName() + "|-|no descriptions in ROM, languages=" + langs);
                if (!langs.isEmpty()) {
                    failures.add(rom.getName() + ": Gen 1/2 should have no description languages");
                }
                continue;
            }
            if (langs.isEmpty()) {
                failures.add(rom.getName() + ": no description languages");
                continue;
            }
            List<Integer> tms = new ArrayList<>(rh.getTMMoves());
            List<Integer> hms = rh.getHMMoves() == null ? new ArrayList<>() : new ArrayList<>(rh.getHMMoves());
            // TMs rotated by 7 positions: a different move for every TM
            List<Integer> newTms = new ArrayList<>(tms);
            Collections.rotate(newTms, 7);
            int moveA = newTms.get(0); // written before setTMMoves
            int moveB = newTms.get(1); // written after setTMMoves
            Integer moveH = hms.isEmpty() ? null : hms.get(0);

            Map<String, List<String>> expected = new LinkedHashMap<>();
            Map<String, Set<Integer>> writtenByLang = new LinkedHashMap<>();
            for (String lang : langs) {
                Map<Integer, String> first = new HashMap<>();
                first.put(moveA, sentenceFor(lang, 1));
                if (moveH != null) {
                    first.put(moveH, sentenceFor(lang, 3));
                }
                writtenByLang.put(lang, new TreeSet<>(rh.setMoveDescriptions(lang, first)));
            }
            rh.setTMMoves(newTms);
            for (String lang : langs) {
                writtenByLang.get(lang).addAll(rh.setMoveDescriptions(lang, Map.of(moveB, sentenceFor(lang, 2))));
                expected.put(lang, rh.getMoveDescriptions(lang));
            }
            String outName = out.resolve(rom.getName().replaceAll("\\.[^.]+$", "")
                    + (rh.generationOfPokemon() >= 6 ? ".cxi" : rom.getName().substring(rom.getName().lastIndexOf('.'))))
                    .toString();
            rh.saveRom(outName, 0, false);
            rh = null;
            System.gc();

            RomHandler back = load(outName);
            if (back == null) {
                failures.add(rom.getName() + ": output not loadable");
                continue;
            }
            List<Integer> backTms = back.getTMMoves();
            if (!backTms.equals(newTms)) {
                failures.add(rom.getName() + ": TM moves not written");
            }
            for (String lang : langs) {
                List<String> descs = back.getMoveDescriptions(lang);
                List<String> items = ((AbstractRomHandler) back).getTMHMItemDescriptions(lang);
                Set<Integer> written = writtenByLang.get(lang);
                StringBuilder note = new StringBuilder();
                boolean ok = true;
                for (int move : written) {
                    String d = descs.get(move);
                    if (!d.equals(expected.get(lang).get(move)) || !d.contains("YAO")) {
                        ok = false;
                        note.append(" move ").append(move).append(" reads [").append(d).append("]");
                    }
                }
                Set<Integer> wanted = new TreeSet<>(List.of(moveA, moveB));
                if (moveH != null) {
                    wanted.add(moveH);
                }
                if (!written.containsAll(wanted)) {
                    ok = false;
                    note.append(" written only ").append(written).append(" of ").append(wanted);
                }
                int tmMismatch = 0;
                for (int i = 0; i < backTms.size(); i++) {
                    if (!Objects.equals(loose(items.get(i)), loose(descs.get(backTms.get(i))))) {
                        tmMismatch++;
                        if (tmMismatch <= 2) {
                            note.append(" TM").append(i + 1).append(" bag [").append(items.get(i))
                                    .append("] move [").append(descs.get(backTms.get(i))).append("]");
                        }
                    }
                }
                if (tmMismatch > 0) {
                    ok = false;
                }
                String hmNote = "no HMs";
                if (moveH != null) {
                    String bag = items.get(backTms.size());
                    boolean hmOk = written.contains(moveH) && Objects.equals(loose(bag), loose(descs.get(moveH)));
                    hmNote = "HM01 bag " + (hmOk ? "matches" : "DIFFERS [" + bag + "]");
                    ok &= hmOk;
                }
                String sample = descs.get(moveB);
                System.out.println("EVIDENCE|" + rom.getName() + "|" + lang + "|" + (ok ? "OK" : "FAIL")
                        + "|written=" + written + "|TM bag mismatches=" + tmMismatch + "/" + backTms.size()
                        + "|" + hmNote + "|max=" + back.maxMoveDescriptionLength(lang) + "|sample=[" + sample + "]"
                        + note);
                if (!ok) {
                    failures.add(rom.getName() + " " + lang + ":" + note);
                }
            }
            back = null;
            System.gc();
            Files.deleteIfExists(Path.of(outName));
        }
        try (Stream<Path> s = Files.list(out)) {
            s.forEach(p -> p.toFile().delete());
        }
        Files.deleteIfExists(out);
        assertTrue(failures.isEmpty(), String.join("\n", failures));
    }

    @Test
    public void randomizedRomsHaveMatchingTMText() {
        File dir = new File(ROMS_PATH, "randomized");
        List<String> failures = new ArrayList<>();
        for (File rom : romFiles(dir)) {
            RomHandler rh = load(rom.getPath());
            if (rh == null || rh.generationOfPokemon() <= 2) {
                continue;
            }
            List<Integer> tms = rh.getTMMoves();
            for (String lang : rh.getMoveDescriptionLanguages()) {
                List<String> descs = rh.getMoveDescriptions(lang);
                List<String> items = ((AbstractRomHandler) rh).getTMHMItemDescriptions(lang);
                int mismatch = 0;
                StringBuilder note = new StringBuilder();
                for (int i = 0; i < tms.size(); i++) {
                    if (!Objects.equals(loose(items.get(i)), loose(descs.get(tms.get(i))))) {
                        mismatch++;
                        if (mismatch <= 2) {
                            note.append(" TM").append(i + 1).append(" bag [").append(items.get(i))
                                    .append("] move [").append(descs.get(tms.get(i))).append("]");
                        }
                    }
                }
                System.out.println("RANDOMIZED|" + rom.getName() + "|" + lang + "|" + (mismatch == 0 ? "OK" : "FAIL")
                        + "|TM bag mismatches=" + mismatch + "/" + tms.size() + "|TM01 move=" + tms.get(0)
                        + " bag=[" + items.get(0) + "]" + note);
                if (mismatch > 0) {
                    failures.add(rom.getName() + " " + lang + note);
                }
            }
            rh = null;
            System.gc();
        }
        assertTrue(failures.isEmpty(), String.join("\n", failures));
    }
}
