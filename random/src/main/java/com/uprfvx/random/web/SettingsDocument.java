package com.uprfvx.random.web;

import com.uprfvx.random.Settings;

import java.util.Map;

/** Readable, versioned presets alongside the legacy binary format (19/10/2026). */
public final class SettingsDocument {
    private static final String FORMAT = "PokemonRandomizerYAO";

    private SettingsDocument() { }

    public static String write(Settings settings) {
        SettingsSchema schema = new SettingsSchema();
        return "{\n  \"format\": \"" + FORMAT + "\",\n  \"formatVersion\": 1,\n  \"romName\": "
                + Json.write(settings.getRomName()) + ",\n  \"values\": " + fields(schema.extract(settings))
                + ",\n  \"yao\": " + fields(YaoJson.extract(settings.getYaoSettings())) + "\n}\n";
    }

    private static String fields(Map<String, Object> fields) {
        StringBuilder out = new StringBuilder("{\n");
        boolean first = true;
        for (var entry : fields.entrySet()) {
            if (!first) out.append(",\n");
            first = false;
            out.append("    ").append(Json.write(entry.getKey())).append(": ").append(Json.write(entry.getValue()));
        }
        return out.append("\n  }").toString();
    }

    public static Settings read(String text) {
        Json.Obj document = new Json.Obj(Json.parseObject(text.strip().replaceFirst("^\\uFEFF", "")));
        if (!FORMAT.equals(document.string("format", "")) || document.integer("formatVersion", 0) != 1) {
            throw new IllegalArgumentException("Unsupported settings document format or version.");
        }
        if (!document.has("values") || !(document.raw().get("values") instanceof Map<?, ?>)) {
            throw new IllegalArgumentException("The settings document has no values object.");
        }
        Settings settings = new SettingsSchema().build(document.object("values").raw(), -1, document.string("romName", ""));
        try {
            if (document.has("yao") && !(document.raw().get("yao") instanceof Map<?, ?>)) {
                throw new IllegalArgumentException("The YAO options are not an object.");
            }
            YaoJson.apply(settings.getYaoSettings(), document.object("yao"));
        } catch (RuntimeException e) {
            settings.getYaoSettings().addWarning("Some YAO options could not be read; the other settings were loaded: " + e.getMessage());
        }
        return settings;
    }
}
