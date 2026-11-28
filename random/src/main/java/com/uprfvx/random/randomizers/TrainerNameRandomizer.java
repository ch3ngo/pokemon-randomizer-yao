package com.uprfvx.random.randomizers;

import com.uprfvx.random.Settings;
import com.uprfvx.random.customnames.CustomNamesSet;
import com.uprfvx.random.exceptions.RandomizationException;
import com.uprfvx.romio.gamedata.Trainer;
import com.uprfvx.romio.gamedata.TrainerClass;
import com.uprfvx.romio.romhandlers.RomHandler;

import java.util.*;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

/**
 * Modified from FVX (15/10/2026): the names come from the list of the ROM's text language (English lists only
 * for English games, Spanish lists for Spanish games...), a language without a list is left untouched with a
 * warning, and the extra text banks of multi-language ROMs (3DS) are changed with names of their own language
 * from a separate random stream, so the English result of a seed does not depend on them.
 */
public class TrainerNameRandomizer extends Randomizer {

    private static final int MAX_TRIES = 10000;
    /** Guard for the class name pick loop, which used to be able to loop forever. */
    private static final int MAX_CLASS_PICKS = 1000;

    private static final int MAX_TRAINER_NAME_LEN = 10; // why this? should logically depend on the game
    private static final List<String> REPEATED_TRAINER_NAMES =
            Arrays.asList("GRUNT", "EXECUTIVE", "SHADOW", "ADMIN", "GOON", "EMPLOYEE");

    /** Hyphenated pair such as VITO-LETI, how the Spanish Gen 3 games write a doubles name. */
    private static final Pattern HYPHEN_PAIR = Pattern.compile("^\\p{L}{2,}-\\p{L}{2,}$");

    private record CustomNames(List<String> all, Map<Integer, List<String>> byLength) {}

    private final LongSupplier seedSupplier;
    private final List<String> warnings = new ArrayList<>();

    public TrainerNameRandomizer(RomHandler romHandler, Settings settings, Random random) {
        this(romHandler, settings, random, () -> 0L);
    }

    public TrainerNameRandomizer(RomHandler romHandler, Settings settings, Random random, LongSupplier seedSupplier) {
        super(romHandler, settings, random);
        this.seedSupplier = seedSupplier;
    }

    /** Warnings of the last randomizations (missing name lists, banks that could not be updated). */
    public List<String> getWarnings() {
        return Collections.unmodifiableList(warnings);
    }

    private void warn(String message) {
        warnings.add(message);
        System.err.println("Warning: " + message);
    }

    private boolean isEnglish(String language) {
        return CustomNamesSet.ENGLISH.equals(language);
    }

    /** A separate random stream for an extra language, derived from the seed, never the main one. */
    private Random secondaryRandom(String kind, String language) {
        long mix = seedSupplier.getAsLong() * 0x9E3779B97F4A7C15L + (kind + ":" + language).hashCode() * 0xBF58476D1CE4E5B9L;
        return new Random(mix);
    }

    public void randomizeTrainerNames() {

        if (!romHandler.canChangeTrainerText()) {
            return;
        }

        // Which language, and are there names for it?
        String language = textLanguage();
        boolean english = isEnglish(language);
        CustomNamesSet customNamesRaw = getCustomNames(language);
        if (!english) {
            if (language == null) {
                warn("Trainer names were not randomized: the language of this game could not be told, "
                        + "so no matching name list could be chosen.");
                return;
            }
            if (customNamesRaw.trainerNames().isEmpty() && customNamesRaw.doublesTrainerNames().isEmpty()) {
                warn("Trainer names were not randomized: there is no name list for the language '" + language
                        + "' (data/trainer_and_mon_names/TrainerNames_" + language + ".txt). "
                        + "English names are never put into a game of another language.");
                return;
            }
        }

        // RomHandler-dependent variables
        List<String> currentTrainerNames = getTrainerNames();
        boolean upperCase = !english && detectUpperCaseNames(currentTrainerNames);

        // Setup custom names
        CustomNames singlesCustomNames = readCustomNameList(customNamesRaw.trainerNames(), MAX_TRAINER_NAME_LEN,
                !english, upperCase);
        CustomNames doublesCustomNames = readCustomNameList(customNamesRaw.doublesTrainerNames(), MAX_TRAINER_NAME_LEN,
                !english, upperCase);

        RomHandler.TrainerNameMode mode = romHandler.trainerNameMode();
        int maxLength = romHandler.maxTrainerNameLength();
        int totalMaxLength = romHandler.maxSumOfTrainerNameLengths();
        List<Integer> tcNameLengths = romHandler.getTCNameLengthsByTrainer();

        // Init the translation map and new list
        Map<String, String> translation = new HashMap<>();
        List<String> newTrainerNames = new ArrayList<>();

        boolean success = false;
        int tries = 0;

        // loop until we successfully pick names that fit
        // should always succeed first attempt except for gen2.
        while (!success && tries < MAX_TRIES) {
            success = true;
            translation.clear();
            newTrainerNames.clear();
            int totalLength = 0;

            // Start choosing
            int tnIndex = -1;
            for (String trainerName : currentTrainerNames) {
                tnIndex++;
                if (translation.containsKey(trainerName) &&
                        !REPEATED_TRAINER_NAMES.contains(trainerName.toUpperCase())) {
                    // use an already picked translation
                    newTrainerNames.add(translation.get(trainerName));
                    totalLength += romHandler.internalStringLength(translation.get(trainerName));
                } else {
                    boolean doubles = english ? trainerName.contains("&") : isDoublesName(trainerName);
                    CustomNames customNames = doubles ? doublesCustomNames : singlesCustomNames;

                    List<String> pickFrom = customNames.all();
                    int intStrLen = romHandler.internalStringLength(trainerName);
                    if (mode == RomHandler.TrainerNameMode.SAME_LENGTH) {
                        pickFrom = customNames.byLength().get(intStrLen);
                    }
                    String changeTo = trainerName;
                    int ctl = intStrLen;
                    if (pickFrom != null && !pickFrom.isEmpty() && intStrLen > 0) {
                        int innerTries = 0;
                        changeTo = pickFrom.get(random.nextInt(pickFrom.size()));
                        ctl = romHandler.internalStringLength(changeTo);
                        while ((mode == RomHandler.TrainerNameMode.MAX_LENGTH && ctl > maxLength)
                                || (mode == RomHandler.TrainerNameMode.MAX_LENGTH_WITH_CLASS && ctl + tcNameLengths.get(tnIndex) > maxLength)) {
                            innerTries++;
                            if (innerTries == 100) {
                                changeTo = trainerName;
                                ctl = intStrLen;
                                break;
                            }
                            changeTo = pickFrom.get(random.nextInt(pickFrom.size()));
                            ctl = romHandler.internalStringLength(changeTo);
                        }
                    }
                    translation.put(trainerName, changeTo);
                    newTrainerNames.add(changeTo);
                    totalLength += ctl;
                }

                if (totalLength > totalMaxLength) {
                    success = false;
                    tries++;
                    break;
                }
            }
        }

        if (!success) {
            throw new RandomizationException("Could not randomize trainer names within " + MAX_TRIES + " tries."
                    + "\nPlease add some shorter names to your custom trainer names.");
        }

        if (detectUpperCaseNames(currentTrainerNames)) {
            newTrainerNames.replaceAll(String::toUpperCase);
        }

        // Names of the extra languages need the primary names before and after, aligned with the trainers.
        List<String> trainersBefore = trainerNamesByTrainer();

        // Done choosing, save
        setTrainerNames(newTrainerNames);
        changesMade = true;

        localizeSecondaryTrainerNames(trainersBefore, trainerNamesByTrainer());
    }

    /** Names aligned with {@link RomHandler#getTrainers()}, null where a trainer has no name. */
    private List<String> trainerNamesByTrainer() {
        List<String> names = new ArrayList<>();
        for (Trainer tr : romHandler.getTrainers()) {
            names.add(tr.getName());
        }
        return names;
    }

    private void localizeSecondaryTrainerNames(List<String> before, List<String> after) {
        for (String language : romHandler.getSecondaryTextLanguages()) {
            if (isEnglish(language) || !CustomNamesSet.hasNamesFor(language)) {
                continue; // no list for it, the bank keeps its own original names
            }
            try {
                List<String> local = romHandler.getSecondaryTrainerNames(language);
                if (local == null) {
                    continue;
                }
                CustomNamesSet names = getCustomNames(language);
                LocalizedNamePicker picker = new LocalizedNamePicker(names.trainerNames(),
                        names.doublesTrainerNames(), n -> REPEATED_TRAINER_NAMES.contains(n.toUpperCase()));
                List<String> result = picker.localize(before, after, local,
                        i -> before.get(i) != null && before.get(i).contains("&"),
                        romHandler.maxTrainerNameLength(), romHandler::internalStringLength,
                        romHandler::canEncodeText, secondaryRandom("trainerNames", language));
                romHandler.setSecondaryTrainerNames(language, result);
            } catch (RuntimeException e) {
                warn("The " + language + " trainer names keep their original values: " + e);
            }
        }
    }

    private List<String> getTrainerNames() {
        List<String> trainerNames = new ArrayList<>();
        for (Trainer tr : romHandler.getTrainers()) {
            if (tr.getName() == null) continue;
            trainerNames.add(tr.getName());
        }
        for (TrainerClass personalTC : romHandler.getPersonalTrainerClasses()) {
            trainerNames.add(personalTC.getName());
        }
        return trainerNames;
    }

    private void setTrainerNames(List<String> newTrainerNames) {
        int i = 0;
        for (Trainer tr : romHandler.getTrainers()) {
            if (tr.getName() == null) continue;
            tr.setName(newTrainerNames.get(i));
            i++;
        }
        for (TrainerClass personalTC : romHandler.getPersonalTrainerClasses()) {
            personalTC.setName(newTrainerNames.get(i));
            i++;
        }
    }

    /** Doubles entries of non-English games: "Ana&Eva", "Ana y Eva", "VITO-LETI". */
    private static boolean isDoublesName(String name) {
        return name.contains("&") || name.contains(" y ") || name.contains(" e ")
                || HYPHEN_PAIR.matcher(name).matches();
    }

    public void randomizeTrainerClassNames() {
        if (!romHandler.canChangeTrainerText()) {
            return;
        }

        // Which language, and are there names for it?
        String language = textLanguage();
        boolean english = isEnglish(language);
        CustomNamesSet customNamesRaw = getCustomNames(language);
        if (!english) {
            if (language == null) {
                warn("Trainer class names were not randomized: the language of this game could not be told, "
                        + "so no matching name list could be chosen.");
                return;
            }
            if (customNamesRaw.trainerClasses().isEmpty() && customNamesRaw.doublesTrainerClasses().isEmpty()) {
                warn("Trainer class names were not randomized: there is no name list for the language '" + language
                        + "' (data/trainer_and_mon_names/TrainerClasses_" + language + ".txt). "
                        + "English names are never put into a game of another language.");
                return;
            }
        }

        // RomHandler-dependent variables
        List<String> currentClassNames = getTrainerClassNames();
        int numTrainerClasses = currentClassNames.size();
        List<Integer> doublesClasses = romHandler.getDoublesTrainerClasses();
        boolean mustBeSameLength = romHandler.fixedTrainerClassNamesLength();
        int maxLength = romHandler.maxTrainerClassNameLength();
        if (!english) {
            // The game's own names are the truth about how long a class name can be.
            for (String name : currentClassNames) {
                if (name != null) {
                    maxLength = Math.max(maxLength, romHandler.internalStringLength(name));
                }
            }
        }
        boolean upperCase = !english && detectUpperCaseNames(currentClassNames);

        // Setup custom names
        CustomNames singlesCustomClasses = readCustomNameList(customNamesRaw.trainerClasses(),
                english ? Integer.MAX_VALUE : maxLength, !english, upperCase);
        CustomNames doublesCustomClasses = readCustomNameList(customNamesRaw.doublesTrainerClasses(),
                english ? Integer.MAX_VALUE : maxLength, !english, upperCase);

        // Init the translation map and new list
        Map<String, String> translation = new HashMap<>();
        List<String> newClassNames = new ArrayList<>();

        // Start choosing
        for (int i = 0; i < numTrainerClasses; i++) {
            String trainerClassName = currentClassNames.get(i);
            if (translation.containsKey(trainerClassName)) {
                // use an already picked translation
                newClassNames.add(translation.get(trainerClassName));
            } else {
                boolean doubles = doublesClasses.contains(i);
                CustomNames customClasses = doubles ? doublesCustomClasses : singlesCustomClasses;

                List<String> pickFrom = customClasses.all();
                int intStrLen = romHandler.internalStringLength(trainerClassName);
                if (mustBeSameLength) {
                    pickFrom = customClasses.byLength().get(intStrLen);
                }
                String changeTo = trainerClassName;
                if (pickFrom != null && !pickFrom.isEmpty()) {
                    changeTo = pickFrom.get(random.nextInt(pickFrom.size()));
                    int picks = 1;
                    while (changeTo.length() > maxLength) {
                        if (++picks > MAX_CLASS_PICKS) {
                            changeTo = trainerClassName; // no name fits, keep the original
                            break;
                        }
                        changeTo = pickFrom.get(random.nextInt(pickFrom.size()));
                    }
                }
                translation.put(trainerClassName, changeTo);
                newClassNames.add(changeTo);
            }
        }

        if (detectUpperCaseNames(currentClassNames)) {
            newClassNames.replaceAll(String::toUpperCase);
        }

        // Names of the extra languages need the primary names before and after, aligned with the classes.
        List<String> classesBefore = classNamesByClass();

        // Done choosing, save
        setTrainerClassNames(newClassNames);
        changesMade = true;

        localizeSecondaryClassNames(classesBefore, classNamesByClass(), doublesClasses);
    }

    private List<String> classNamesByClass() {
        List<String> names = new ArrayList<>();
        for (TrainerClass tc : romHandler.getTrainerClasses()) {
            names.add(tc.getName());
        }
        return names;
    }

    private void localizeSecondaryClassNames(List<String> before, List<String> after, List<Integer> doublesClasses) {
        for (String language : romHandler.getSecondaryTextLanguages()) {
            if (isEnglish(language) || !CustomNamesSet.hasNamesFor(language)) {
                continue; // no list for it, the bank keeps its own original names
            }
            try {
                List<String> local = romHandler.getSecondaryTrainerClassNames(language);
                if (local == null) {
                    continue;
                }
                int maxLength = romHandler.maxTrainerClassNameLength();
                for (String name : local) {
                    if (name != null) {
                        maxLength = Math.max(maxLength, name.length());
                    }
                }
                CustomNamesSet names = getCustomNames(language);
                LocalizedNamePicker picker = new LocalizedNamePicker(names.trainerClasses(),
                        names.doublesTrainerClasses(), n -> false);
                List<String> result = picker.localize(before, after, local, doublesClasses::contains,
                        maxLength, String::length, romHandler::canEncodeText,
                        secondaryRandom("trainerClasses", language));
                romHandler.setSecondaryTrainerClassNames(language, result);
            } catch (RuntimeException e) {
                warn("The " + language + " trainer class names keep their original values: " + e);
            }
        }
    }

    private List<String> getTrainerClassNames() {
        List<String> trainerClassNames = new ArrayList<>();
        List<TrainerClass> personal = romHandler.getPersonalTrainerClasses();
        for (TrainerClass tc : romHandler.getTrainerClasses()) {
            if (personal.contains(tc)) continue;
            trainerClassNames.add(tc.getName());
        }

        return trainerClassNames;
    }

    private void setTrainerClassNames(List<String> newClassNames) {
        List<TrainerClass> personal = romHandler.getPersonalTrainerClasses();
        int i = 0;
        for (TrainerClass tc : romHandler.getTrainerClasses()) {
            if (personal.contains(tc)) continue;
            tc.setName(newClassNames.get(i));
            i++;
        }
    }

    /**
     * @param filterEncodable drop names the game text cannot encode (non-English games)
     * @param upperCase       write the names in ALL CAPS first, so the encodability and length checks see the
     *                        real text (non-English games with an ALL CAPS charset)
     */
    private CustomNames readCustomNameList(List<String> customNames, int limit, boolean filterEncodable,
                                           boolean upperCase) {
        List<String> allNames = new ArrayList<>();
        Map<Integer, List<String>> byLength = new TreeMap<>();
        for (String trainername : customNames) {
            if (upperCase) {
                trainername = trainername.toUpperCase(Locale.ROOT);
            }
            if (filterEncodable && (trainername.isEmpty() || !romHandler.canEncodeText(trainername)
                    || allNames.contains(trainername))) {
                continue;
            }
            int len = romHandler.internalStringLength(trainername);
            if (len <= limit) {
                allNames.add(trainername);
                byLength.putIfAbsent(len, new ArrayList<>());
                byLength.get(len).add(trainername);
            }
        }
        return new CustomNames(allNames, byLength);
    }

}
