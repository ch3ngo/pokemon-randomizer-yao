package com.uprfvx.random.yao.guide;

/*----------------------------------------------------------------------------*/
/*--  GuideNames.java - English and Spanish game names for the HTML guide.  --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.random.web.Json;
import com.uprfvx.romio.romhandlers.RomHandler;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

/**
 * Added for YAO (12/10/2026). The guide can be read in English or Spanish whatever language the ROM is in, so every
 * game term (Pokemon, moves, abilities, items, places) needs both names. They come from {@code guide-names.json},
 * a bundled table built from PokeAPI's open CSV data (species, moves and abilities by their national id, items by
 * the game's own item id per generation, places by the location tags this program already uses).
 *
 * <p>Rules, in order, for one name in a target language:
 * <ol>
 *   <li>If the ROM itself is in the target language, the ROM's own text is used (it is what that game really
 *       calls the thing, including its abbreviations). Text the game stores in capitals is turned into normal
 *       capitalization, and if the bundled table has the same name once accents, case and punctuation are ignored
 *       the table spelling is used.</li>
 *   <li>Otherwise the table entry for the id is used.</li>
 *   <li>If the table has no entry, the ROM's name is used and the miss is counted, never a blank or a crash.</li>
 * </ol>
 */
public final class GuideNames {

    static final String RESOURCE = "/com/uprfvx/random/yao/guide/guide-names.json";
    private static GuideNames instance;

    private final Map<String, String[]> species = new HashMap<>();
    private final Map<String, String[]> speciesByNorm = new HashMap<>();
    private final Map<String, Integer> speciesIdByNorm = new HashMap<>();
    private final Map<String, String[]> moves = new HashMap<>();
    private final Map<String, String[]> abilities = new HashMap<>();
    private final List<String[]> itemPool = new ArrayList<>();
    private final Map<String, String[]> itemPoolByNorm = new HashMap<>();
    private final Map<String, Map<String, String[]>> itemsByGen = new HashMap<>();
    private final Map<String, String[]> places = new LinkedHashMap<>();
    private final Map<String, String> formes = new LinkedHashMap<>();

    @SuppressWarnings("unchecked")
    private GuideNames() throws IOException {
        Map<String, Object> data;
        try (InputStream in = GuideNames.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IOException("The guide names are missing from the program.");
            }
            data = Json.parseObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        readPairs((Map<String, Object>) data.get("species"), species);
        for (Map.Entry<String, String[]> e : species.entrySet()) {
            int natId;
            try { natId = Integer.parseInt(e.getKey()); } catch (NumberFormatException ex) { continue; }
            String[] pair = e.getValue();
            speciesByNorm.putIfAbsent(norm(pair[0]), pair);
            speciesByNorm.putIfAbsent(norm(pair[1]), pair);
            speciesIdByNorm.putIfAbsent(norm(pair[0]), natId);
            speciesIdByNorm.putIfAbsent(norm(pair[1]), natId);
        }
        if (data.get("speciesAliases") instanceof Map<?, ?> aliases) {
            for (Map.Entry<?, ?> e : aliases.entrySet()) {
                int natId = ((Number) e.getValue()).intValue();
                String key = String.valueOf(e.getKey());
                String[] pair = species.get(String.valueOf(natId));
                if (pair != null) {
                    speciesByNorm.put(key, pair);
                    speciesIdByNorm.put(key, natId);
                }
            }
        }
        readPairs((Map<String, Object>) data.get("moves"), moves);
        readPairs((Map<String, Object>) data.get("abilities"), abilities);
        readPairs((Map<String, Object>) data.get("places"), places);
        for (Object o : (List<Object>) data.get("itemPool")) {
            List<Object> p = (List<Object>) o;
            String[] pair = {String.valueOf(p.get(0)), String.valueOf(p.get(1))};
            itemPool.add(pair);
            itemPoolByNorm.putIfAbsent(norm(pair[0]), pair);
            itemPoolByNorm.putIfAbsent(norm(pair[1]), pair);
        }
        Map<String, Object> gens = (Map<String, Object>) data.get("itemsByGen");
        for (Map.Entry<String, Object> g : gens.entrySet()) {
            Map<String, String[]> table = new HashMap<>();
            for (Map.Entry<String, Object> e : ((Map<String, Object>) g.getValue()).entrySet()) {
                if (e.getValue() instanceof Number n) {
                    table.put(e.getKey(), itemPool.get(n.intValue()));
                } else {
                    List<Object> p = (List<Object>) e.getValue();
                    table.put(e.getKey(), new String[]{String.valueOf(p.get(0)), String.valueOf(p.get(1))});
                }
            }
            itemsByGen.put(g.getKey(), table);
        }
        for (Map.Entry<String, Object> e : ((Map<String, Object>) data.get("formes")).entrySet()) {
            formes.put(e.getKey(), String.valueOf(e.getValue()));
        }
    }

    @SuppressWarnings("unchecked")
    private static void readPairs(Map<String, Object> source, Map<String, String[]> into) {
        for (Map.Entry<String, Object> e : source.entrySet()) {
            List<Object> p = (List<Object>) e.getValue();
            into.put(e.getKey(), new String[]{String.valueOf(p.get(0)), String.valueOf(p.get(1))});
        }
    }

    public static synchronized GuideNames get() {
        if (instance == null) {
            try {
                instance = new GuideNames();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        return instance;
    }

    // ---- accessors for tests and the writer ----

    public Map<String, String[]> speciesTable() {
        return species;
    }

    public Map<String, String[]> moveTable() {
        return moves;
    }

    public Map<String, String[]> abilityTable() {
        return abilities;
    }

    public Map<String, Map<String, String[]>> itemTables() {
        return itemsByGen;
    }

    public Map<String, String[]> placeTable() {
        return places;
    }

    public Map<String, String> formeTable() {
        return formes;
    }

    /** The two names of a place tag, or null when the table does not know it. */
    public String[] place(String tag) {
        return tag == null ? null : places.get(tag);
    }

    // ---- text helpers ----

    /** Lower case, no accents, only letters and digits: the way names are compared. */
    public static String norm(String s) {
        if (s == null) {
            return "";
        }
        String d = Normalizer.normalize(s, Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            if (Character.getType(c) == Character.NON_SPACING_MARK) {
                continue;
            }
            char l = Character.toLowerCase(c);
            if ((l >= 'a' && l <= 'z') || (l >= '0' && l <= '9')) {
                sb.append(l);
            }
        }
        return sb.toString();
    }

    private static final Set<String> SMALL_WORDS = Set.of("de", "del", "la", "las", "los", "el", "y", "en", "al", "of", "the");

    /**
     * Text a game stores in capitals ("MR. MIME", "V. CORTANTE") gets normal capitalization ("Mr. Mime", "V. Cortante");
     * other text is kept. Words of one or two letters ("PP", "HM") and words with digits ("TM01") stay in capitals, and
     * short Spanish and English joining words ("DE", "OF") go to lower case after the first word.
     */
    public static String fixShouting(String s) {
        if (s == null) {
            return "";
        }
        boolean letters = false;
        for (int i = 0; i < s.length(); i++) {
            if (Character.isLetter(s.charAt(i))) {
                letters = true;
                break;
            }
        }
        if (!letters || !s.equals(s.toUpperCase(Locale.ROOT))) {
            return s;
        }
        StringBuilder out = new StringBuilder();
        StringBuilder word = new StringBuilder();
        boolean first = true;
        char before = ' ';
        for (int i = 0; i <= s.length(); i++) {
            char c = i < s.length() ? s.charAt(i) : ' ';
            boolean sep = i == s.length() || c == ' ' || c == '-' || c == '/' || c == '(';
            if (!sep) {
                word.append(c);
                continue;
            }
            // the parts of a hyphenated name ("HO-OH") are capitalized, not kept in capitals as short words are
            out.append(fixWord(word.toString(), first, before == '-' || c == '-'));
            if (word.length() > 0) {
                first = false;
            }
            word.setLength(0);
            before = c;
            if (i < s.length()) {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static final Set<String> TITLES = Set.of("MR.", "MS.", "MT.", "DR.", "JR.", "ST.");

    private static String fixWord(String w, boolean first, boolean hyphenated) {
        if (w.isEmpty()) {
            return w;
        }
        int letterCount = 0;
        boolean digits = false;
        for (int i = 0; i < w.length(); i++) {
            if (Character.isLetter(w.charAt(i))) {
                letterCount++;
            } else if (Character.isDigit(w.charAt(i))) {
                digits = true;
            }
        }
        String lower = w.toLowerCase(Locale.ROOT);
        if (!first && SMALL_WORDS.contains(lower)) {
            return lower;
        }
        if (TITLES.contains(w)) {
            return w.charAt(0) + w.substring(1).toLowerCase(Locale.ROOT);
        }
        if (digits || (letterCount <= 2 && !hyphenated)) {
            return w;
        }
        StringBuilder sb = new StringBuilder();
        boolean up = true;
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            sb.append(up && Character.isLetter(c) ? c : Character.toLowerCase(c));
            up = c == '.';
        }
        return sb.toString();
    }

    /** "en" or "es" for a ROM in that language, "other" for any other language (kept out of both). */
    public static String romLang(RomHandler rom) {
        if (rom.isEnglish()) {
            return "en";
        }
        String code = rom.getROMCode();
        if (code != null && code.endsWith("S")) {
            return "es";
        }
        // the 3DS handlers only tell English from "not English"; the program supports English and Spanish only
        return code != null && code.startsWith("CTR") ? "es" : "other";
    }

    // ---- per ROM resolver ----

    /** Resolves names for one loaded ROM and counts what the table could not match. */
    public static final class Resolver {
        private final GuideNames names = GuideNames.get();
        private final String romLang;
        private final int gen;
        private final Map<String, Set<String>> unmatched = new LinkedHashMap<>();
        private final Map<String, Integer> total = new LinkedHashMap<>();
        private final Map<String, Integer> romDiffers = new LinkedHashMap<>();
        private final Map<String, Set<String>> romDiffList = new LinkedHashMap<>();

        public Resolver(RomHandler rom) {
            this.romLang = GuideNames.romLang(rom);
            this.gen = rom.generationOfPokemon();
        }

        public String romLang() {
            return romLang;
        }

        public int generation() {
            return gen;
        }

        public Map<String, Set<String>> unmatched() {
            return unmatched;
        }

        public Map<String, Integer> totals() {
            return total;
        }

        /** Names where the ROM, in its own language, spells the thing differently from the table. */
        public Map<String, Set<String>> romDifferences() {
            return romDiffList;
        }

        private void miss(String category, String what) {
            unmatched.computeIfAbsent(category, k -> new LinkedHashSet<>()).add(what);
        }

        private void count(String category) {
            total.merge(category, 1, Integer::sum);
        }

        /** Both names for an entry whose table pair is {@code entry} (may be null) and whose ROM text is {@code romName}. */
        private String[] pick(String category, String[] entry, String romName) {
            String fixed = fixShouting(romName == null ? "" : romName.strip());
            // text with unconverted control codes ("TUBO [PO][Ke]...") is no use to a reader: the table name is used
            boolean garbled = fixed.contains("[") && fixed.contains("]");
            String[] out = new String[2];
            for (int l = 0; l < 2; l++) {
                String target = l == 0 ? "en" : "es";
                if (target.equals(romLang) && !fixed.isEmpty() && !(garbled && entry != null)) {
                    String tableName = entry == null ? null : entry[l];
                    if (tableName != null && norm(tableName).equals(norm(romName)) && !norm(romName).isEmpty()) {
                        out[l] = tableName;
                    } else {
                        out[l] = fixed;
                        if (tableName != null && !similar(tableName, romName)) {
                            romDiffList.computeIfAbsent(category, k -> new LinkedHashSet<>())
                                    .add(fixed + " | " + tableName);
                        }
                    }
                } else if (entry != null) {
                    out[l] = entry[l];
                } else {
                    out[l] = fixed;
                }
            }
            if (entry == null) {
                miss(category, fixed);
            }
            return out;
        }

        /** Abbreviations such as "Picotazo Ven" for "Picotazo Veneno" count as the same name. */
        private static boolean similar(String table, String rom) {
            String a = norm(table), b = norm(rom);
            if (a.equals(b)) {
                return true;
            }
            if (b.length() >= 3 && a.startsWith(b)) {
                return true;
            }
            // abbreviated words: every word of the ROM text starts a word of the table text
            String[] wa = table.toLowerCase(Locale.ROOT).split("[\\s.\\-/]+");
            String[] wb = rom.toLowerCase(Locale.ROOT).split("[\\s.\\-/]+");
            int ai = 0;
            for (String w : wb) {
                String nw = norm(w);
                if (nw.isEmpty()) {
                    continue;
                }
                boolean found = false;
                while (ai < wa.length) {
                    if (norm(wa[ai++]).startsWith(nw)) {
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    return false;
                }
            }
            return true;
        }

        /** National number based names; {@code suffix} is the program's forme suffix such as "-Attack" (or empty). */
        public String[] species(int baseNumber, String romBaseName, String suffix) {
            return species(baseNumber, romBaseName, suffix, false, 0);
        }

        /**
         * Added for YAO (17/12/2026): formats Mega and regional/alt form names cleanly instead of raw
         * "Name-Mega X" or "Name-Form1" strings when the ROM exposes Mega metadata or standard suffixes.
         */
        public int speciesNationalId(int baseNumber, String romBaseName) {
            String[] byId = names.species.get(String.valueOf(baseNumber));
            String fixed = fixShouting(romBaseName == null ? "" : romBaseName.strip());
            if (!fixed.isEmpty() && (byId == null || (!similar(byId[0], fixed) && !similar(byId[1], fixed)))) {
                Integer byName = names.speciesIdByNorm.get(norm(fixed));
                if (byName != null) {
                    return byName;
                }
            }
            return baseNumber;
        }

        public String[] species(int baseNumber, String romBaseName, String suffix, boolean isMega, int formeNum) {
            count("species");
            String[] entry = names.species.get(String.valueOf(baseNumber));
            String fixed = fixShouting(romBaseName == null ? "" : romBaseName.strip());
            // Added for YAO (18/12/2026): in expanded Gen 5 ROM hacks (e.g. Boundless Black 2), species IDs
            // above 649 do not match National Dex numbers (e.g. 713 is Fletchling, 714 is Fletchindr -> Fletchinder).
            // Match by normalized name / truncated alias whenever the ROM name disagrees with the ID table!
            boolean redirected = false;
            if (!fixed.isEmpty() && (entry == null || (!similar(entry[0], fixed) && !similar(entry[1], fixed)))) {
                String[] byName = names.speciesByNorm.get(norm(fixed));
                if (byName != null) {
                    entry = byName;
                    redirected = true;
                } else {
                    entry = null;
                }
            }
            // When matched via truncated alias (e.g. "Fletchindr" -> "Fletchinder"), prefer the full canonical name!
            String[] base = redirected ? new String[]{entry[0], entry[1]} : pick("species", entry, romBaseName);
            if (suffix == null || suffix.isEmpty()) {
                if (isMega) {
                    if (baseNumber == 6 || baseNumber == 150) {
                        String xy = formeNum == 2 ? " Y" : " X";
                        return new String[]{"Mega " + base[0] + xy, "Mega " + base[1] + xy};
                    }
                    return new String[]{"Mega " + base[0], "Mega " + base[1]};
                }
                return base;
            }
            if (suffix.equals("-Mega")) {
                return new String[]{"Mega " + base[0], "Mega " + base[1]};
            }
            if (suffix.equals("-Mega X") || suffix.equals("-Mega-X")) {
                return new String[]{"Mega " + base[0] + " X", "Mega " + base[1] + " X"};
            }
            if (suffix.equals("-Mega Y") || suffix.equals("-Mega-Y")) {
                return new String[]{"Mega " + base[0] + " Y", "Mega " + base[1] + " Y"};
            }
            if (suffix.equals("-Primal")) {
                return new String[]{"Primal " + base[0], base[1] + " Primigenio"};
            }
            if (suffix.equals("-Alola")) {
                return new String[]{"Alolan " + base[0], base[1] + " de Alola"};
            }
            if (suffix.equals("-Galar")) {
                return new String[]{"Galarian " + base[0], base[1] + " de Galar"};
            }
            if (suffix.equals("-Hisui")) {
                return new String[]{"Hisuian " + base[0], base[1] + " de Hisui"};
            }
            if (isMega && suffix.startsWith("-Form")) {
                int realNat = speciesNationalId(baseNumber, romBaseName);
                if (realNat == 6 || realNat == 150) {
                    String xy = formeNum == 2 ? " Y" : " X";
                    return new String[]{"Mega " + base[0] + xy, "Mega " + base[1] + xy};
                }
                if (realNat == 26) {
                    String xy = formeNum == 3 ? " Y" : " X";
                    return new String[]{"Mega " + base[0] + xy, "Mega " + base[1] + xy};
                }
                return new String[]{"Mega " + base[0], "Mega " + base[1]};
            }
            if (suffix.startsWith("-Form")) {
                int realNat = speciesNationalId(baseNumber, romBaseName);
                String known = knownAltFormSuffix(realNat, formeNum, base[0]);
                if (known != null) {
                    return formatKnownSuffix(base, known);
                }
            }
            if (suffix.equals("-Paldea") || suffix.equals("-Paldea-Combat") || suffix.equals("-Paldea-Blaze")
                    || suffix.equals("-Paldea-Aqua") || suffix.equals("-Gmax")
                    || (suffix.startsWith("-") && knownAltFormSuffix(speciesNationalId(baseNumber, romBaseName), formeNum, base[0]) != null
                        && suffix.equals(knownAltFormSuffix(speciesNationalId(baseNumber, romBaseName), formeNum, base[0])))) {
                return formatKnownSuffix(base, suffix);
            }
            String pattern = names.formes.get(suffix);
            if (pattern == null) {
                miss("forme", suffix);
                return new String[]{base[0] + suffix, base[1] + suffix};
            }
            return new String[]{base[0] + suffix, pattern.replace("{b}", base[1])};
        }

        private static String[] formatKnownSuffix(String[] base, String known) {
            return switch (known) {
                case "-Alola" -> new String[]{"Alolan " + base[0], base[1] + " de Alola"};
                case "-Galar" -> new String[]{"Galarian " + base[0], base[1] + " de Galar"};
                case "-Galar-Zen" -> new String[]{"Galarian " + base[0] + " (Zen)", base[1] + " de Galar (Daruma)"};
                case "-Hisui" -> new String[]{"Hisuian " + base[0], base[1] + " de Hisui"};
                case "-Paldea" -> new String[]{"Paldean " + base[0], base[1] + " de Paldea"};
                case "-Paldea-Combat" -> new String[]{"Paldean " + base[0] + " (Combat)", base[1] + " de Paldea (Combate)"};
                case "-Paldea-Blaze" -> new String[]{"Paldean " + base[0] + " (Blaze)", base[1] + " de Paldea (Ardiente)"};
                case "-Paldea-Aqua" -> new String[]{"Paldean " + base[0] + " (Aqua)", base[1] + " de Paldea (Acuática)"};
                case "-Gmax" -> new String[]{"Gigantamax " + base[0], base[1] + " Gigamax"};
                case "-Primal" -> new String[]{"Primal " + base[0], base[1] + " Primigenio"};
                case "-Mega" -> new String[]{"Mega " + base[0], "Mega " + base[1]};
                case "-Mega-Z" -> new String[]{"Mega " + base[0] + " Z", "Mega " + base[1] + " Z"};
                case "-Origin" -> new String[]{base[0] + " (Origin)", base[1] + " (Origen)"};
                case "-Therian" -> new String[]{base[0] + " (Therian)", base[1] + " (Tótem)"};
                case "-Female" -> new String[]{base[0] + " (Female)", base[1] + " (Hembra)"};
                case "-Blade" -> new String[]{base[0] + " (Blade)", base[1] + " (Filo)"};
                case "-Unbound" -> new String[]{base[0] + " Unbound", base[1] + " Desatado"};
                case "-Bloodmoon" -> new String[]{"Bloodmoon " + base[0], base[1] + " Luna Carmesí"};
                case "-Crowned" -> new String[]{base[0] + " (Crowned)", base[1] + " (Espada/Escudo Supremo)"};
                case "-Hero" -> new String[]{base[0] + " (Hero)", base[1] + " (Heroico)"};
                case "-Noice" -> new String[]{base[0] + " (Noice)", base[1] + " (Cara Deshielo)"};
                case "-School" -> new String[]{base[0] + " (School)", base[1] + " (Banco)"};
                case "-Busted" -> new String[]{base[0] + " (Busted)", base[1] + " (Descubierto)"};
                case "-Hangry" -> new String[]{base[0] + " (Hangry)", base[1] + " (Voraz)"};
                case "-Low-Key" -> new String[]{base[0] + " (Low Key)", base[1] + " (Grave)"};
                case "-Rapid-Strike" -> new String[]{base[0] + " (Rapid Strike)", base[1] + " (Fluido)"};
                case "-Rapid-Strike-Gmax" -> new String[]{"Gigantamax " + base[0] + " (Rapid Strike)", base[1] + " Gigamax (Fluido)"};
                case "-Dusk-Mane" -> new String[]{"Dusk Mane " + base[0], base[1] + " Melena Crepuscular"};
                case "-Dawn-Wings" -> new String[]{"Dawn Wings " + base[0], base[1] + " Alas del Alba"};
                case "-Ultra" -> new String[]{"Ultra " + base[0], "Ultra " + base[1]};
                case "-Ice-Rider" -> new String[]{base[0] + " (Ice Rider)", base[1] + " (Jinete Glacial)"};
                case "-Shadow-Rider" -> new String[]{base[0] + " (Shadow Rider)", base[1] + " (Jinete Espectral)"};
                case "-Wellspring" -> new String[]{base[0] + " (Wellspring)", base[1] + " (Máscara Fuente)"};
                case "-Hearthflame" -> new String[]{base[0] + " (Hearthflame)", base[1] + " (Máscara Horno)"};
                case "-Cornerstone" -> new String[]{base[0] + " (Cornerstone)", base[1] + " (Máscara Cimiento)"};
                case "-Stellar" -> new String[]{base[0] + " (Stellar)", base[1] + " (Astral)"};
                case "-Ash" -> new String[]{"Ash-" + base[0], base[1] + " Ash"};
                case "-Battle-Bond" -> new String[]{base[0] + " (Battle Bond)", base[1] + " (Fuerte Afecto)"};
                case "-White-Striped" -> new String[]{base[0] + " (White-Striped)", base[1] + " (Raya Blanca)"};
                case "-Eternal" -> new String[]{"Eternal " + base[0], base[1] + " Flor Eterna"};
                case "-Own-Tempo" -> new String[]{base[0] + " (Own Tempo)", base[1] + " (Ritmo Propio)"};
                case "-Dusk" -> new String[]{base[0] + " (Dusk)", base[1] + " (Crepuscular)"};
                case "-Midnight" -> new String[]{base[0] + " (Midnight)", base[1] + " (Nocturno)"};
                case "-10%" -> new String[]{base[0] + " (10%)", base[1] + " (10%)"};
                case "-Complete" -> new String[]{base[0] + " (Complete)", base[1] + " (Completo)"};
                default -> {
                    String clean = known.startsWith("-") ? known.substring(1).replace('-', ' ') : known;
                    yield new String[]{base[0] + " (" + clean + ")", base[1] + " (" + clean + ")"};
                }
            };
        }

        private static final String[] PLATE_TYPES = {
            "", "Fighting", "Flying", "Poison", "Ground", "Rock", "Bug", "Ghost", "Steel",
            "Fire", "Water", "Grass", "Electric", "Psychic", "Ice", "Dragon", "Dark", "Fairy"
        };
        private static final String[] PIKACHU_FORMS = {
            "", "Cosplay", "Rock Star", "Belle", "Pop Star", "Ph.D.", "Libre",
            "Original Cap", "Hoenn Cap", "Sinnoh Cap", "Unova Cap", "Kalos Cap", "Alola Cap", "Partner Cap", "World Cap", "Gmax"
        };
        private static final String[] VIVILLON_PATTERNS = {
            "", "Polar", "Tundra", "Continental", "Garden", "Elegant", "Meadow", "Modern", "Marine", "Archipelago",
            "High Plains", "Sandstorm", "River", "Monsoon", "Savanna", "Sun", "Ocean", "Jungle", "Fancy", "Poke Ball"
        };
        private static final String[] FLOWER_COLORS = {"", "Yellow", "Orange", "Blue", "White", "Eternal", "Eternal"};
        private static final String[] MINIOR_CORES = {"", "Red Core", "Orange Core", "Yellow Core", "Green Core", "Blue Core", "Indigo Core", "Violet Core"};

        /** Canonical Gen 6-9 regional, Gigantamax and alternate form suffix lookup for expanded ROM hacks. */
        public static String knownAltFormSuffix(int natId, int formeNum, String baseName) {
            if (formeNum <= 0) return null;
            // Handle ROM-truncated Gen 8/9 names whose natId couldn't be matched by exact string
            String bn = norm(baseName);
            if (bn.equals("corvknight") || bn.equals("centskorch") || bn.equals("drednaw") || bn.equals("coalossal")
                    || bn.equals("sandaconda") || bn.equals("copperajah") || bn.equals("grimmsnarl") || bn.equals("orbeetle")
                    || bn.equals("cinderace") || bn.equals("alcremie") || bn.equals("duraludon") || bn.equals("rillaboom")
                    || bn.equals("inteleon") || bn.equals("melmetal")) {
                return "-Gmax";
            }
            if (bn.equals("basculgion") || bn.equals("oinkologne") || bn.equals("indeedee")) return "-Female";
            if (bn.equals("crabmnable")) return "-Mega";
            if (bn.equals("squawkbily")) return formeNum == 1 ? "-Blue" : formeNum == 2 ? "-Yellow" : "-White";
            if (bn.equals("palafin")) return "-Hero";
            if (bn.equals("eiscue")) return "-Noice";
            if (bn.equals("morpeko")) return "-Hangry";
            if (bn.equals("cramorant")) return formeNum == 1 ? "-Gulping" : "-Gorging";
            if (bn.equals("tatsugiri")) return formeNum == 1 || formeNum == 4 ? "-Droopy" : "-Stretchy";
            if (bn.equals("toxtricity")) return formeNum == 1 ? "-Low-Key" : "-Gmax";
            if (bn.equals("urshifu")) return formeNum == 1 ? "-Rapid-Strike" : formeNum == 2 ? "-Gmax" : "-Rapid-Strike-Gmax";
            if (bn.equals("zacian") || bn.equals("zamazenta")) return "-Crowned";
            if (bn.equals("ursaluna")) return "-Bloodmoon";
            if (bn.equals("enamorus")) return "-Therian";
            if (bn.equals("calyrex")) return formeNum == 1 ? "-Ice-Rider" : "-Shadow-Rider";
            if (bn.equals("ogerpon")) return formeNum == 1 ? "-Wellspring" : formeNum == 2 ? "-Hearthflame" : "-Cornerstone";
            if (bn.equals("terapagos")) return formeNum == 1 ? "-Terastal" : "-Stellar";

            return switch (natId) {
                case 19, 20, 26, 27, 28, 37, 38, 50, 51, 53, 74, 75, 76, 88, 89, 103, 105 -> formeNum == 1 ? "-Alola" : null;
                case 25 -> formeNum < PIKACHU_FORMS.length ? "-" + PIKACHU_FORMS[formeNum].replace(' ', '-') : null;
                case 52 -> formeNum == 1 ? "-Alola" : formeNum == 2 ? "-Galar" : formeNum == 3 ? "-Gmax" : null;
                case 77, 78, 79, 80, 83, 110, 122, 144, 145, 146, 199, 222, 263, 264, 554, 562, 618 -> formeNum == 1 ? "-Galar" : null;
                case 555 -> formeNum == 2 ? "-Galar" : formeNum == 3 ? "-Galar-Zen" : null;
                case 58, 59, 100, 101, 157, 211, 215, 503, 549, 570, 571, 628, 705, 706, 713, 724 -> formeNum == 1 ? "-Hisui" : null;
                case 128 -> formeNum == 1 ? "-Paldea-Combat" : formeNum == 2 ? "-Paldea-Blaze" : formeNum == 3 ? "-Paldea-Aqua" : null;
                case 194 -> formeNum == 1 ? "-Paldea" : null;
                case 3, 9, 94 -> formeNum == 2 ? "-Gmax" : null;
                case 6 -> formeNum == 3 ? "-Gmax" : null;
                case 12, 68, 99, 131, 133, 143, 569, 809, 812, 815, 818, 823, 826, 834, 839, 841, 842, 844, 851, 858, 861, 869, 879, 884 -> formeNum == 1 ? "-Gmax" : null;
                case 359, 445, 448 -> formeNum == 2 ? "-Mega-Z" : null;
                case 382, 383 -> formeNum == 1 ? "-Primal" : null;
                case 384 -> formeNum == 1 ? "-Mega" : null;
                case 483, 484 -> formeNum == 1 ? "-Origin" : null;
                case 493, 773 -> formeNum < PLATE_TYPES.length ? "-" + PLATE_TYPES[formeNum] : null;
                case 550 -> formeNum == 2 ? "-White-Striped" : null;
                case 658 -> formeNum == 2 ? "-Battle-Bond" : formeNum == 3 ? "-Ash" : null;
                case 666 -> formeNum < VIVILLON_PATTERNS.length ? "-" + VIVILLON_PATTERNS[formeNum].replace(' ', '-') : null;
                case 669, 670, 671 -> formeNum < FLOWER_COLORS.length ? "-" + FLOWER_COLORS[formeNum] : null;
                case 678 -> formeNum == 1 ? "-Female" : formeNum == 3 ? "-Mega" : null;
                case 681 -> formeNum == 1 ? "-Blade" : null;
                case 718 -> formeNum == 1 || formeNum == 3 ? "-10%" : formeNum == 2 ? "-50%" : "-Complete";
                case 720 -> formeNum == 1 ? "-Unbound" : null;
                case 741 -> formeNum == 1 ? "-Pom-Pom" : formeNum == 2 ? "-Pau" : "-Sensu";
                case 744 -> formeNum == 1 ? "-Own-Tempo" : null;
                case 745 -> formeNum == 1 ? "-Midnight" : "-Dusk";
                case 746 -> formeNum == 1 ? "-School" : null;
                case 774 -> formeNum < MINIOR_CORES.length ? "-" + MINIOR_CORES[formeNum].replace(' ', '-') : null;
                case 778 -> formeNum == 1 ? "-Busted" : null;
                case 800 -> formeNum == 1 ? "-Dusk-Mane" : formeNum == 2 ? "-Dawn-Wings" : "-Ultra";
                case 849 -> formeNum == 1 ? "-Low-Key" : "-Gmax";
                case 892 -> formeNum == 1 ? "-Rapid-Strike" : formeNum == 2 ? "-Gmax" : "-Rapid-Strike-Gmax";
                default -> null;
            };
        }

        public String[] move(int id, String romName) {
            count("moves");
            return pick("moves", names.moves.get(String.valueOf(id)), romName);
        }

        public String[] ability(int id, String romName) {
            count("abilities");
            if (gen == 3) {
                // Generation 3 numbers its abilities differently from the table (national numbers of Gen 4 onwards): it has
                // the unused Cacophony at 76 and Air Lock at 77, where Gen 4 onwards has Air Lock at 76
                if (id == 76) {
                    return pick("abilities", new String[]{"Cacophony", "Cacofon\u00eda"}, romName);
                }
                if (id == 77) {
                    return pick("abilities", names.abilities.get("76"), romName);
                }
            }
            return pick("abilities", names.abilities.get(String.valueOf(id)), romName);
        }

        /**
         * Items have the game's own ids, so the table is per generation, built from the English games of that
         * generation (the item ids are the same in every language of a game). Gen 1 has no table and is matched by name.
         */
        public String[] item(int id, String romName) {
            count("items");
            Map<String, String[]> table = names.itemsByGen.get(String.valueOf(gen));
            String[] entry = table == null ? null : table.get(String.valueOf(id));
            if (entry == null) {
                // no table for this generation (Gen 1) or an id it does not know: try the name itself
                entry = names.itemPoolByNorm.get(norm(romName));
            }
            return pick("items", entry, romName);
        }
    }
}
