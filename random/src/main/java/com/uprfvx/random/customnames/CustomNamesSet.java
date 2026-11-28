package com.uprfvx.random.customnames;

/*----------------------------------------------------------------------------*/
/*--  Part of "Universal Pokemon Randomizer ZX" by the UPR-ZX team          --*/
/*--  Originally part of "Universal Pokemon Randomizer" by Dabomstew        --*/
/*--  Pokemon and any associated names and the like are                     --*/
/*--  trademark and (C) Nintendo 1996-2020.                                 --*/
/*--                                                                        --*/
/*--  The custom code written here is licensed under the terms of the GPL:  --*/
/*--                                                                        --*/
/*--  This program is free software: you can redistribute it and/or modify  --*/
/*--  it under the terms of the GNU General Public License as published by  --*/
/*--  the Free Software Foundation, either version 3 of the License, or     --*/
/*--  (at your option) any later version.                                   --*/
/*--                                                                        --*/
/*--  This program is distributed in the hope that it will be useful,       --*/
/*--  but WITHOUT ANY WARRANTY; without even the implied warranty of        --*/
/*--  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the          --*/
/*--  GNU General Public License for more details.                          --*/
/*--                                                                        --*/
/*--  You should have received a copy of the GNU General Public License     --*/
/*--  along with this program. If not, see <http://www.gnu.org/licenses/>.  --*/
/*----------------------------------------------------------------------------*/

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

/**
 * A record for all lists of custom names; for trainers, trainer classes, and (gift/trade) Pokémon nicknames.
 * @param trainerNames
 * @param trainerClasses
 * @param doublesTrainerNames
 * @param doublesTrainerClasses
 * @param pokemonNicknames
 */
public record CustomNamesSet(List<String> trainerNames, List<String> trainerClasses, List<String> doublesTrainerNames,
                             List<String> doublesTrainerClasses, List<String> pokemonNicknames) {

    public static final String FOLDER_PATH = "data/trainer_and_mon_names";
    public static final String ENGLISH = "en";
    private static final String TRAINER_NAMES_PATH = FOLDER_PATH + "/TrainerNames.txt";
    private static final String TRAINER_CLASSES_PATH = FOLDER_PATH + "/TrainerClasses.txt";
    private static final String DOUBLES_TRAINER_NAMES_PATH = FOLDER_PATH + "/DoublesTrainerNames.txt";
    private static final String DOUBLES_TRAINER_CLASSES_PATH = FOLDER_PATH + "/DoublesTrainerClasses.txt";
    private static final String POKEMON_NICKNAMES_PATH = FOLDER_PATH + "/PokemonNicknames.txt";

    public static CustomNamesSet readNamesFromFile() throws IOException {
        List<String> trainerNames = readLines(TRAINER_NAMES_PATH);
        List<String> trainerClasses = readLines(TRAINER_CLASSES_PATH);
        List<String> doublesTrainerNames = readLines(DOUBLES_TRAINER_NAMES_PATH);
        List<String> doublesTrainerClasses = readLines(DOUBLES_TRAINER_CLASSES_PATH);
        List<String> pokemonNicknames = readLines(POKEMON_NICKNAMES_PATH);
        return new CustomNamesSet(trainerNames, trainerClasses,
                doublesTrainerNames, doublesTrainerClasses,
                pokemonNicknames);
    }

    /**
     * Modified from FVX (15/10/2026): the names for a given game text language. English (or null) reads the
     * plain files, any other language reads the files with the language code appended to the name, for
     * example {@code TrainerClasses_es.txt}. A file that does not exist gives an empty list. Blank lines
     * and lines with text codes ({@code [}, {@code ]}, backslash) are skipped for non-English languages.
     */
    public static CustomNamesSet readNamesFromFile(String language) throws IOException {
        return readNamesFromFolder(FOLDER_PATH, language);
    }

    /** Same as {@link #readNamesFromFile(String)} but with a given folder (used by tests). */
    public static CustomNamesSet readNamesFromFolder(String folder, String language) throws IOException {
        if (language == null || language.equals(ENGLISH)) {
            return new CustomNamesSet(
                    readLines(folder + "/TrainerNames.txt"),
                    readLines(folder + "/TrainerClasses.txt"),
                    readLines(folder + "/DoublesTrainerNames.txt"),
                    readLines(folder + "/DoublesTrainerClasses.txt"),
                    readLines(folder + "/PokemonNicknames.txt"));
        }
        String suffix = "_" + language + ".txt";
        return new CustomNamesSet(
                readOptionalLines(folder + "/TrainerNames" + suffix),
                readOptionalLines(folder + "/TrainerClasses" + suffix),
                readOptionalLines(folder + "/DoublesTrainerNames" + suffix),
                readOptionalLines(folder + "/DoublesTrainerClasses" + suffix),
                readOptionalLines(folder + "/PokemonNicknames" + suffix));
    }

    /** Whether any name file exists for the language (English always counts). */
    public static boolean hasNamesFor(String language) {
        return hasNamesFor(FOLDER_PATH, language);
    }

    public static boolean hasNamesFor(String folder, String language) {
        if (language == null) {
            return false;
        }
        if (language.equals(ENGLISH)) {
            return true;
        }
        String suffix = "_" + language + ".txt";
        for (String base : new String[]{"TrainerNames", "TrainerClasses", "DoublesTrainerNames",
                "DoublesTrainerClasses", "PokemonNicknames"}) {
            if (hasNamesFile(folder + "/" + base + suffix)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> readOptionalLines(String path) throws IOException {
        if (!hasNamesFile(path)) {
            return List.of();
        }
        return readLines(path).stream()
                .filter(s -> !s.isEmpty())
                .filter(s -> s.indexOf('[') < 0 && s.indexOf(']') < 0 && s.indexOf('\\') < 0)
                .toList();
    }

    private static List<String> readLines(String path) throws IOException {
        // modified from FVX (19/10/2026): user files override bundled defaults, including language lists.
        // A source checkout or an older external data folder need not already contain the new Spanish files.
        List<String> lines;
        if (Files.isRegularFile(Path.of(path))) {
            lines = Files.readAllLines(Path.of(path), StandardCharsets.UTF_8);
        } else if (path.startsWith(FOLDER_PATH + "/")) {
            try (var in = CustomNamesSet.class.getResourceAsStream("/" + path)) {
                if (in == null) throw new IOException("Name list not found: " + path);
                lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
            }
        } else {
            throw new IOException("Name list not found: " + path);
        }
        return lines.stream()
                .map(String::trim).map(String::strip).toList();
    }

    private static boolean hasNamesFile(String path) {
        return Files.isRegularFile(Path.of(path)) || path.startsWith(FOLDER_PATH + "/")
                && CustomNamesSet.class.getResource("/" + path) != null;
    }

    public static void writeNamesToFile(CustomNamesSet customNamesSet) throws IOException {
        Files.write(Path.of(TRAINER_NAMES_PATH), customNamesSet.trainerNames, StandardCharsets.UTF_8);
        Files.write(Path.of(TRAINER_CLASSES_PATH), customNamesSet.trainerClasses, StandardCharsets.UTF_8);
        Files.write(Path.of(DOUBLES_TRAINER_NAMES_PATH), customNamesSet.doublesTrainerNames, StandardCharsets.UTF_8);
        Files.write(Path.of(DOUBLES_TRAINER_CLASSES_PATH), customNamesSet.doublesTrainerClasses, StandardCharsets.UTF_8);
        Files.write(Path.of(POKEMON_NICKNAMES_PATH), customNamesSet.pokemonNicknames, StandardCharsets.UTF_8);
    }

    @Override
    public List<String> trainerNames() {
        return Collections.unmodifiableList(trainerNames);
    }

    @Override
    public List<String> trainerClasses() {
        return Collections.unmodifiableList(trainerClasses);
    }

    @Override
    public List<String> doublesTrainerNames() {
        return Collections.unmodifiableList(doublesTrainerNames);
    }

    @Override
    public List<String> doublesTrainerClasses() {
        return Collections.unmodifiableList(doublesTrainerClasses);
    }

    @Override
    public List<String> pokemonNicknames() {
        return Collections.unmodifiableList(pokemonNicknames);
    }

}
