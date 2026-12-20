package com.uprfvx.random.web;

import com.uprfvx.random.Settings;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Readable, versioned presets in JSON and YAML containing every native and YAO option
 * (added 19/10/2026; YAML support added 28/11/2026).
 */
public final class SettingsDocument {
    private static final String FORMAT = "PokemonRandomizerYAO";
    public static final int CURRENT_VERSION = 2;

    /** Result of reading a preset or run sidecar (.yao.json), including optional seed and base ROM hash. */
    public record LoadedDocument(Settings settings, Long seed, String baseRomHash) {
    }

    /** Maps every YAO key to its (section, subsection) path in formatVersion 2 documents. */
    private static final Map<String, String[]> YAO_LOCATIONS = buildYaoLocations();

    private static Map<String, String[]> buildYaoLocations() {
        Map<String, String[]> m = new LinkedHashMap<>();
        // general
        m.put("independentSectionSeeds", new String[]{"general", "seeding"});
        m.put("starterReroll", new String[]{"general", "seeding"});
        // pokemon
        m.put("boostFloor", new String[]{"pokemon", "statBoost"});
        m.put("boostPercent", new String[]{"pokemon", "statBoost"});
        m.put("statEdits", new String[]{"pokemon", "pokemonModifier"});
        m.put("typeEdits", new String[]{"pokemon", "pokemonModifier"});
        m.put("excludedAbilities", new String[]{"pokemon", "abilities"});
        m.put("evolutions", new String[]{"pokemon", "customEvolutions"});
        m.put("removals", new String[]{"pokemon", "customEvolutions"});
        m.put("evolutionScale", new String[]{"pokemon", "evolutionTiming"});
        m.put("fullyEvolvedByLevel", new String[]{"pokemon", "evolutionTiming"});
        m.put("stoneEvolutionsAlsoLevel", new String[]{"pokemon", "evolutionTiming"});
        m.put("stoneEvolutionLearnsets", new String[]{"pokemon", "evolutionTiming"});
        m.put("earlyPlayerMega", new String[]{"pokemon", "megaEvolution"});
        m.put("earlyPlayerMegaMilestone", new String[]{"pokemon", "megaEvolution"});
        m.put("npcGiftItemsMode", new String[]{"items", "fieldItems"});
        m.put("allowBerriesInBadItems", new String[]{"items", "fieldItems"});
        m.put("disableEnemyMegas", new String[]{"difficulty", "megaFinale"});
        m.put("incrementalDifficulty", new String[]{"difficulty", "incrementalDifficulty"});
        m.put("incrementalDifficultyWild", new String[]{"difficulty", "incrementalDifficulty"});
        m.put("incrementalDifficultyRegularTrainers", new String[]{"difficulty", "incrementalDifficulty"});
        m.put("incrementalDifficultyBossTrainers", new String[]{"difficulty", "incrementalDifficulty"});
        m.put("incrementalDifficultyStatic", new String[]{"difficulty", "incrementalDifficulty"});
        m.put("incrementalDifficultyBands", new String[]{"difficulty", "incrementalDifficulty"});
        m.put("noPrematureEvosWild", new String[]{"general", "prematureEvolutions"});
        m.put("noPrematureEvosRegularTrainers", new String[]{"general", "prematureEvolutions"});
        m.put("noPrematureEvosBossTrainers", new String[]{"general", "prematureEvolutions"});
        m.put("noPrematureEvosStatic", new String[]{"general", "prematureEvolutions"});
        m.put("lockeReviveReplacements", new String[]{"gamemodes", "locke"});
        // moves
        m.put("moveEdits", new String[]{"moves", "moveModifier"});
        m.put("healingMovePp", new String[]{"moves", "movePpCaps"});
        m.put("boostingMovePp", new String[]{"moves", "movePpCaps"});
        m.put("protectingMovePp", new String[]{"moves", "movePpCaps"});
        m.put("excludedMovesAll", new String[]{"moves", "exclusions"});
        m.put("excludedMovesTms", new String[]{"moves", "exclusions"});
        m.put("excludedMovesTutors", new String[]{"moves", "exclusions"});
        m.put("excludedMovesLearnsets", new String[]{"moves", "exclusions"});
        // difficulty
        m.put("levelModifier", new String[]{"general", "globalLevels"});
        m.put("levelModifierMode", new String[]{"general", "globalLevels"});
        m.put("levelTargetLeague", new String[]{"general", "globalLevels"});
        m.put("levelCurveShape", new String[]{"general", "globalLevels"});
        m.put("levelFlatDelta", new String[]{"general", "globalLevels"});
        m.put("levelCustomCaps", new String[]{"general", "globalLevels"});
        m.put("levelScaleWildAndStatic", new String[]{"general", "globalLevels"});
        m.put("removeNativeLevelCaps", new String[]{"general", "globalLevels"});
        m.put("trainerMaxLevelSpread", new String[]{"general", "globalLevels"});
        m.put("trainerSpreadScope", new String[]{"general", "globalLevels"});
        m.put("incrementalMovesets", new String[]{"difficulty", "trainermoves"});
        m.put("movesetCurveMode", new String[]{"difficulty", "trainermoves"});
        m.put("movesetCurveBoss", new String[]{"difficulty", "trainermoves"});
        m.put("movesetCurveImportant", new String[]{"difficulty", "trainermoves"});
        m.put("movesetCurveRegular", new String[]{"difficulty", "trainermoves"});
        m.put("movesetEarlyCeiling", new String[]{"difficulty", "trainermoves"});
        m.put("movesetLateCeiling", new String[]{"difficulty", "trainermoves"});
        m.put("movesetEarlyFloor", new String[]{"difficulty", "trainermoves"});
        m.put("movesetLateFloor", new String[]{"difficulty", "trainermoves"});
        m.put("movesetCustomCurve", new String[]{"difficulty", "trainermoves"});
        m.put("movesetsMatchStats", new String[]{"difficulty", "trainermoves"});
        m.put("movesetsMatchStatsStartLevel", new String[]{"difficulty", "trainermoves"});
        m.put("movesetsDropWeakLate", new String[]{"difficulty", "trainermoves"});
        m.put("movesetsDropWeakStartLevel", new String[]{"difficulty", "trainermoves"});
        m.put("movesetsAllowStatus", new String[]{"difficulty", "trainermoves"});
        m.put("gauntletMode", new String[]{"difficulty", "gauntlet"});
        m.put("gauntletCap", new String[]{"difficulty", "gauntlet"});
        m.put("earlyGameTeamCap", new String[]{"difficulty", "gauntlet"});
        m.put("earlyGameTeamCapMode", new String[]{"difficulty", "gauntlet"});
        m.put("earlyGameProtectRival1", new String[]{"difficulty", "gauntlet"});
        m.put("earlyGameTrimOversized", new String[]{"difficulty", "gauntlet"});
        m.put("earlyGameCustomSteps", new String[]{"difficulty", "gauntlet"});
        m.put("trainerItems", new String[]{"difficulty", "bossItems"});
        m.put("regularTrainersKeepItems", new String[]{"difficulty", "bossItems"});
        m.put("battleStyleRules", new String[]{"difficulty", "battleRules"});
        m.put("megaFinale", new String[]{"difficulty", "megaFinale"});
        m.put("hardLevelCaps", new String[]{"difficulty", "levelCaps"});
        // wild
        m.put("staticNoLegendaries", new String[]{"wild", "static"});
        m.put("staticNoUltraBeasts", new String[]{"wild", "static"});
        m.put("eggBox", new String[]{"wild", "eggBox"});
        m.put("tradeNoLegendaries", new String[]{"wild", "trades"});
        m.put("tradeNoUltraBeasts", new String[]{"wild", "trades"});
        m.put("tradeAnyPokemon", new String[]{"wild", "trades"});
        m.put("shinyPercent", new String[]{"wild", "shiny"});
        // items
        m.put("shopItemCount", new String[]{"items", "shops"});
        m.put("tmShopItemCount", new String[]{"items", "shops"});
        m.put("keepBasicShopItems", new String[]{"items", "customShops"});
        m.put("protectedItems", new String[]{"items", "customShops"});
        m.put("shopItems", new String[]{"items", "customShops"});
        m.put("tmScope", new String[]{"items", "tmScope"});
        m.put("spoilerFreeAbilityCapsule", new String[]{"items", "abilityCapsule"});
        // gamemodes
        m.put("locke", new String[]{"gamemodes", "locke"});
        // misc
        m.put("playerSprites", new String[]{"misc", "playerSprites"});
        return m;
    }

    private SettingsDocument() { }

    public static boolean isReadableDocument(String text) {
        if (text == null) return false;
        String t = text.strip().replaceFirst("^\\uFEFF", "");
        if (t.startsWith("{")) return true;
        return t.startsWith("format:") || t.contains("\nformat:");
    }

    public static String write(Settings settings) {
        return writeWithMeta(settings, null, null);
    }

    public static String writeWithMeta(Settings settings, Long seed, String baseRomHash) {
        Map<String, Object> root = buildRootMap(settings, seed, baseRomHash);
        StringBuilder sb = new StringBuilder();
        writePrettyJson(sb, root, 0);
        return sb.append('\n').toString();
    }

    public static String writeYaml(Settings settings) {
        Map<String, Object> root = buildRootMap(settings, null, null);
        StringBuilder sb = new StringBuilder();
        writeYamlMap(sb, root, 0);
        return sb.toString();
    }

    private static Map<String, Object> buildRootMap(Settings settings, Long seed, String baseRomHash) {
        SettingsSchema schema = new SettingsSchema();
        Map<String, Map<String, Map<String, Object>>> sections = schema.extractBySections(settings);
        Map<String, Object> yaoFlat = YaoJson.extract(settings.getYaoSettings());
        for (Map.Entry<String, Object> entry : yaoFlat.entrySet()) {
            if ("warnings".equals(entry.getKey())) {
                continue;
            }
            String[] loc = YAO_LOCATIONS.getOrDefault(entry.getKey(), new String[]{"misc", "yaoOther"});
            sections.computeIfAbsent(loc[0], k -> new LinkedHashMap<>())
                    .computeIfAbsent(loc[1], k -> new LinkedHashMap<>())
                    .put(entry.getKey(), entry.getValue());
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", FORMAT);
        root.put("formatVersion", CURRENT_VERSION);
        root.put("romName", settings.getRomName() == null ? "" : settings.getRomName());
        if (seed != null) {
            root.put("seed", seed);
        }
        if (baseRomHash != null && !baseRomHash.isBlank()) {
            root.put("baseRomHash", baseRomHash);
        }
        root.put("sections", sections);
        return root;
    }

    private static void writePrettyJson(StringBuilder sb, Object value, int indent) {
        if (value instanceof Map<?, ?> map) {
            if (map.isEmpty()) {
                sb.append("{}");
                return;
            }
            String pad = " ".repeat(indent + 2);
            String closePad = " ".repeat(indent);
            sb.append("{\n");
            boolean first = true;
            for (var e : map.entrySet()) {
                if (!first) sb.append(",\n");
                first = false;
                sb.append(pad).append(Json.write(String.valueOf(e.getKey()))).append(": ");
                writePrettyJson(sb, e.getValue(), indent + 2);
            }
            sb.append('\n').append(closePad).append('}');
        } else if (value instanceof List<?> list) {
            if (list.isEmpty()) {
                sb.append("[]");
                return;
            }
            boolean allSimple = true;
            for (Object item : list) {
                if (item instanceof Map<?, ?> || item instanceof List<?>) {
                    allSimple = false;
                    break;
                }
            }
            if (allSimple) {
                sb.append(Json.write(list));
                return;
            }
            String pad = " ".repeat(indent + 2);
            String closePad = " ".repeat(indent);
            sb.append("[\n");
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(",\n");
                sb.append(pad);
                writePrettyJson(sb, list.get(i), indent + 2);
            }
            sb.append('\n').append(closePad).append(']');
        } else {
            sb.append(Json.write(value));
        }
    }

    public static Settings read(String text) {
        return readWithMeta(text).settings();
    }

    @SuppressWarnings("unchecked")
    public static LoadedDocument readWithMeta(String text) {
        String stripped = text.strip().replaceFirst("^\\uFEFF", "");
        Map<String, Object> parsed = stripped.startsWith("{")
                ? Json.parseObject(stripped)
                : parseYamlObject(stripped);
        Json.Obj document = new Json.Obj(parsed);
        if (!FORMAT.equals(document.string("format", ""))) {
            throw new IllegalArgumentException("Unsupported settings document format.");
        }
        int version = document.integer("formatVersion", 0);
        Long seed = null;
        if (document.has("seed") && document.raw().get("seed") instanceof Number n) {
            seed = n.longValue();
        }
        String baseRomHash = document.has("baseRomHash") ? document.string("baseRomHash", "") : null;
        String romName = document.string("romName", "");

        Map<String, Object> nativeValues = new LinkedHashMap<>();
        Map<String, Object> yaoValues = new LinkedHashMap<>();
        List<String> importWarnings = new ArrayList<>();

        if (version == 2) {
            Object secRaw = document.raw().get("sections");
            if (!(secRaw instanceof Map<?, ?> sectionsMap)) {
                importWarnings.add("Settings document has no valid \"sections\" object; using defaults.");
            } else {
                for (Map.Entry<?, ?> secEntry : sectionsMap.entrySet()) {
                    String secName = String.valueOf(secEntry.getKey());
                    if (!(secEntry.getValue() instanceof Map<?, ?> subMap)) {
                        importWarnings.add("Section \"" + secName + "\" is not an object and was skipped.");
                        continue;
                    }
                    for (Map.Entry<?, ?> subEntry : subMap.entrySet()) {
                        String subName = String.valueOf(subEntry.getKey());
                        if (!(subEntry.getValue() instanceof Map<?, ?> fieldsMap)) {
                            importWarnings.add("Subsection \"" + secName + "." + subName + "\" is not an object and was skipped.");
                            continue;
                        }
                        for (Map.Entry<?, ?> fieldEntry : fieldsMap.entrySet()) {
                            String key = String.valueOf(fieldEntry.getKey());
                            Object val = fieldEntry.getValue();
                            if (YAO_LOCATIONS.containsKey(key)) {
                                yaoValues.put(key, val);
                            } else {
                                nativeValues.put(key, val);
                            }
                        }
                    }
                }
            }
        } else if (version == 1) {
            if (document.raw().get("values") instanceof Map<?, ?> vals) {
                nativeValues.putAll((Map<String, Object>) vals);
            } else {
                importWarnings.add("The settings document has no valid values object; using defaults.");
            }
            if (document.has("yao")) {
                if (document.raw().get("yao") instanceof Map<?, ?> yaoMap) {
                    yaoValues.putAll((Map<String, Object>) yaoMap);
                } else {
                    importWarnings.add("The YAO options are not an object; using defaults.");
                }
            }
        } else {
            throw new IllegalArgumentException("Unsupported settings document version: " + version);
        }

        Settings settings = new SettingsSchema().build(nativeValues, -1, romName, importWarnings);
        for (String w : importWarnings) {
            settings.getYaoSettings().addWarning(w);
        }
        try {
            YaoJson.apply(settings.getYaoSettings(), new Json.Obj(yaoValues));
        } catch (RuntimeException e) {
            settings.getYaoSettings().addWarning("Some YAO options could not be read; defaults were used: " + e.getMessage());
        }
        return new LoadedDocument(settings, seed, baseRomHash);
    }

    // ---- minimal deterministic YAML emitter & parser for preset documents ----

    @SuppressWarnings("unchecked")
    private static void writeYamlMap(StringBuilder sb, Map<?, ?> map, int indent) {
        String pad = " ".repeat(indent);
        for (var entry : map.entrySet()) {
            String key = String.valueOf(entry.getKey());
            Object val = entry.getValue();
            sb.append(pad).append(yamlKey(key)).append(':');
            if (val instanceof Map<?, ?> m) {
                if (m.isEmpty()) {
                    sb.append(" {}\n");
                } else {
                    sb.append('\n');
                    writeYamlMap(sb, m, indent + 2);
                }
            } else if (val instanceof List<?> list) {
                if (list.isEmpty()) {
                    sb.append(" []\n");
                } else {
                    sb.append('\n');
                    writeYamlList(sb, list, indent + 2);
                }
            } else if (val instanceof int[] ints) {
                if (ints.length == 0) {
                    sb.append(" []\n");
                } else {
                    List<Object> asList = new ArrayList<>(ints.length);
                    for (int n : ints) asList.add(n);
                    sb.append('\n');
                    writeYamlList(sb, asList, indent + 2);
                }
            } else {
                sb.append(' ').append(yamlScalar(val)).append('\n');
            }
        }
    }

    private static void writeYamlList(StringBuilder sb, List<?> list, int indent) {
        String pad = " ".repeat(indent);
        for (Object item : list) {
            if (item instanceof Map<?, ?> m) {
                if (m.isEmpty()) {
                    sb.append(pad).append("- {}\n");
                } else {
                    boolean first = true;
                    for (var e : m.entrySet()) {
                        String key = String.valueOf(e.getKey());
                        Object val = e.getValue();
                        sb.append(first ? pad + "- " : pad + "  ").append(yamlKey(key)).append(':');
                        first = false;
                        if (val instanceof Map<?, ?> childMap) {
                            if (childMap.isEmpty()) sb.append(" {}\n");
                            else { sb.append('\n'); writeYamlMap(sb, childMap, indent + 4); }
                        } else if (val instanceof List<?> childList) {
                            if (childList.isEmpty()) sb.append(" []\n");
                            else { sb.append('\n'); writeYamlList(sb, childList, indent + 4); }
                        } else {
                            sb.append(' ').append(yamlScalar(val)).append('\n');
                        }
                    }
                }
            } else if (item instanceof List<?> nested) {
                if (nested.isEmpty()) sb.append(pad).append("- []\n");
                else { sb.append(pad).append("-\n"); writeYamlList(sb, nested, indent + 2); }
            } else {
                sb.append(pad).append("- ").append(yamlScalar(item)).append('\n');
            }
        }
    }

    private static String yamlKey(String key) {
        return key.matches("[A-Za-z0-9_.-]+") ? key : Json.write(key);
    }

    private static String yamlScalar(Object val) {
        if (val == null) return "null";
        if (val instanceof Boolean || val instanceof Number) return String.valueOf(val);
        String s = String.valueOf(val);
        if (s.isEmpty() || s.equals("true") || s.equals("false") || s.equals("null")
                || s.matches("[-+]?\\d+(\\.\\d+)?")
                || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0 || s.indexOf(':') >= 0
                || s.indexOf('#') >= 0 || s.startsWith(" ") || s.endsWith(" ")
                || s.startsWith("\"") || s.startsWith("'") || s.startsWith("[") || s.startsWith("{")
                || s.startsWith("-") || s.startsWith("*") || s.startsWith("&") || s.startsWith("!")) {
            return Json.write(s);
        }
        return s;
    }

    private static final class YamlLine {
        final int indent;
        final String text;
        YamlLine(int indent, String text) { this.indent = indent; this.text = text; }
    }

    private static Map<String, Object> parseYamlObject(String text) {
        List<YamlLine> lines = new ArrayList<>();
        for (String raw : text.split("\\R")) {
            int indent = 0;
            while (indent < raw.length() && raw.charAt(indent) == ' ') indent++;
            String trimmed = stripYamlComment(raw.substring(indent)).strip();
            if (trimmed.isEmpty()) continue;
            lines.add(new YamlLine(indent, trimmed));
        }
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("Empty YAML settings document.");
        }
        int[] idx = {0};
        Object parsed = parseYamlBlock(lines, idx, lines.get(0).indent);
        if (!(parsed instanceof Map<?, ?>)) {
            throw new IllegalArgumentException("YAML settings document root must be a mapping.");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> out = (Map<String, Object>) parsed;
        return out;
    }

    private static Object parseYamlBlock(List<YamlLine> lines, int[] idx, int baseIndent) {
        if (idx[0] >= lines.size()) return new LinkedHashMap<String, Object>();
        if (lines.get(idx[0]).text.startsWith("-")) {
            return parseYamlList(lines, idx, baseIndent);
        }
        return parseYamlMap(lines, idx, baseIndent);
    }

    private static Map<String, Object> parseYamlMap(List<YamlLine> lines, int[] idx, int baseIndent) {
        Map<String, Object> map = new LinkedHashMap<>();
        while (idx[0] < lines.size()) {
            YamlLine line = lines.get(idx[0]);
            if (line.indent < baseIndent || line.text.startsWith("-")) break;
            if (line.indent > baseIndent) break;
            int colon = findKeyColon(line.text);
            if (colon < 0) {
                throw new IllegalArgumentException("Invalid YAML line: " + line.text);
            }
            String key = unquoteKey(line.text.substring(0, colon).strip());
            String rest = line.text.substring(colon + 1).strip();
            idx[0]++;
            if (!rest.isEmpty()) {
                map.put(key, parseYamlInline(rest));
            } else if (idx[0] < lines.size() && lines.get(idx[0]).indent > baseIndent) {
                map.put(key, parseYamlBlock(lines, idx, lines.get(idx[0]).indent));
            } else {
                map.put(key, "");
            }
        }
        return map;
    }

    private static List<Object> parseYamlList(List<YamlLine> lines, int[] idx, int baseIndent) {
        List<Object> list = new ArrayList<>();
        while (idx[0] < lines.size()) {
            YamlLine line = lines.get(idx[0]);
            if (line.indent < baseIndent || !line.text.startsWith("-")) break;
            if (line.indent > baseIndent) break;
            String rest = line.text.length() == 1 ? "" : line.text.substring(1).strip();
            idx[0]++;
            if (rest.isEmpty()) {
                if (idx[0] < lines.size() && lines.get(idx[0]).indent > baseIndent) {
                    list.add(parseYamlBlock(lines, idx, lines.get(idx[0]).indent));
                } else {
                    list.add(null);
                }
            } else {
                int colon = findKeyColon(rest);
                if (colon > 0 && !rest.startsWith("{") && !rest.startsWith("[") && !rest.startsWith("\"") && !rest.startsWith("'")) {
                    // Inline first entry of a list-of-maps item: "- key: val"
                    Map<String, Object> itemMap = new LinkedHashMap<>();
                    String k = unquoteKey(rest.substring(0, colon).strip());
                    String v = rest.substring(colon + 1).strip();
                    int itemIndent = baseIndent + 2;
                    if (!v.isEmpty()) {
                        itemMap.put(k, parseYamlInline(v));
                    } else if (idx[0] < lines.size() && lines.get(idx[0]).indent > itemIndent) {
                        itemMap.put(k, parseYamlBlock(lines, idx, lines.get(idx[0]).indent));
                    } else {
                        itemMap.put(k, "");
                    }
                    if (idx[0] < lines.size() && lines.get(idx[0]).indent >= itemIndent && !lines.get(idx[0]).text.startsWith("-")) {
                        itemMap.putAll(parseYamlMap(lines, idx, lines.get(idx[0]).indent));
                    }
                    list.add(itemMap);
                } else {
                    list.add(parseYamlInline(rest));
                }
            }
        }
        return list;
    }

    private static Object parseYamlInline(String s) {
        if (s.equals("{}")) return new LinkedHashMap<String, Object>();
        if (s.equals("[]")) return new ArrayList<Object>();
        if (s.startsWith("{") || s.startsWith("[") || s.startsWith("\"")) {
            return Json.parse(s);
        }
        if (s.startsWith("'") && s.endsWith("'") && s.length() >= 2) {
            return s.substring(1, s.length() - 1).replace("''", "'");
        }
        if (s.equals("true")) return Boolean.TRUE;
        if (s.equals("false")) return Boolean.FALSE;
        if (s.equals("null") || s.equals("~")) return null;
        if (s.matches("[-+]?\\d+")) {
            try { return Long.parseLong(s); } catch (NumberFormatException ignored) {}
        }
        if (s.matches("[-+]?\\d+\\.\\d+")) {
            try { return Double.parseDouble(s); } catch (NumberFormatException ignored) {}
        }
        return s;
    }

    private static String unquoteKey(String key) {
        if (key.startsWith("\"") && key.endsWith("\"") && key.length() >= 2) {
            return String.valueOf(Json.parse(key));
        }
        if (key.startsWith("'") && key.endsWith("'") && key.length() >= 2) {
            return key.substring(1, key.length() - 1).replace("''", "'");
        }
        return key;
    }

    private static int findKeyColon(String text) {
        boolean inDouble = false, inSingle = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\' && inDouble) { i++; continue; }
            if (c == '"' && !inSingle) inDouble = !inDouble;
            else if (c == '\'' && !inDouble) inSingle = !inSingle;
            else if (c == ':' && !inDouble && !inSingle && (i + 1 == text.length() || text.charAt(i + 1) == ' ')) {
                return i;
            }
        }
        return -1;
    }

    private static String stripYamlComment(String line) {
        boolean inDouble = false, inSingle = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && inDouble) { i++; continue; }
            if (c == '"' && !inSingle) inDouble = !inDouble;
            else if (c == '\'' && !inDouble) inSingle = !inSingle;
            else if (c == '#' && !inDouble && !inSingle && (i == 0 || line.charAt(i - 1) == ' ')) {
                return line.substring(0, i);
            }
        }
        return line;
    }
}
