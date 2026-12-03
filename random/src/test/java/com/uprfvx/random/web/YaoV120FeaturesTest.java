package com.uprfvx.random.web;

import com.uprfvx.random.Settings;
import com.uprfvx.random.yao.YaoSettings;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class YaoV120FeaturesTest {

    @Test
    void nestedV2JsonAndYamlRoundTripWithExclusionsAndMeta() {
        Settings s = new Settings();
        s.setRomName("Pokemon Ultra Sun");
        s.setStartersMod(Settings.StartersMod.COMPLETELY_RANDOM);
        s.setTrainersLevelModified(true);
        s.setTrainersLevelModifier(25);
        YaoSettings y = s.getYaoSettings();
        y.setExcludedAbilities(List.of(25, 37, 74));
        y.setExcludedMovesAll(List.of(49, 82));
        y.setExcludedMovesTms(List.of(153));
        y.setExcludedMovesTutors(List.of(120));
        y.setExcludedMovesLearnsets(List.of(150));
        y.setHardLevelCaps(true);
        y.setIndependentSectionSeeds(true);
        y.setStarterReroll(2);

        String json = SettingsDocument.writeWithMeta(s, 987654321L, "12345:abcdef01");
        assertTrue(json.contains("\"formatVersion\": 2"));
        assertTrue(json.contains("\"sections\""));
        assertTrue(json.contains("\"difficulty\""));
        assertTrue(json.contains("\"excludedAbilities\""));
        assertTrue(json.contains("\"excludedMovesTms\""));
        assertTrue(json.contains("\"seed\": 987654321"));

        SettingsDocument.LoadedDocument loadedJson = SettingsDocument.readWithMeta(json);
        assertEquals(987654321L, loadedJson.seed());
        assertEquals("12345:abcdef01", loadedJson.baseRomHash());
        assertEquals(Settings.StartersMod.COMPLETELY_RANDOM, loadedJson.settings().getStartersMod());
        assertTrue(loadedJson.settings().isTrainersLevelModified());
        assertEquals(25, loadedJson.settings().getTrainersLevelModifier());
        assertEquals(Set.of(25, 37, 74), loadedJson.settings().getYaoSettings().getExcludedAbilities());
        assertEquals(Set.of(49, 82), loadedJson.settings().getYaoSettings().getExcludedMovesAll());
        assertEquals(Set.of(153), loadedJson.settings().getYaoSettings().getExcludedMovesTms());
        assertEquals(Set.of(120), loadedJson.settings().getYaoSettings().getExcludedMovesTutors());
        assertEquals(Set.of(150), loadedJson.settings().getYaoSettings().getExcludedMovesLearnsets());
        assertTrue(loadedJson.settings().getYaoSettings().isHardLevelCaps());
        assertEquals(2, loadedJson.settings().getYaoSettings().getStarterReroll());
        assertTrue(loadedJson.settings().getYaoSettings().getWarnings().isEmpty(),
                "Expected no warnings on clean v2 round-trip: " + loadedJson.settings().getYaoSettings().getWarnings());

        String yaml = SettingsDocument.writeYaml(s);
        assertTrue(yaml.contains("formatVersion: 2"));
        assertTrue(yaml.contains("sections:"));
        Settings loadedYaml = SettingsDocument.read(yaml);
        assertEquals(Set.of(25, 37, 74), loadedYaml.getYaoSettings().getExcludedAbilities());
        assertEquals(Set.of(153), loadedYaml.getYaoSettings().getExcludedMovesTms());
        assertEquals(25, loadedYaml.getTrainersLevelModifier());
    }

    @Test
    void tamperedJsonFallsBackToDefaultsWithWarnings() {
        String tampered = """
                {
                  "format": "PokemonRandomizerYAO",
                  "formatVersion": 2,
                  "romName": "Tampered",
                  "sections": {
                    "starters": {
                      "starters": {
                        "startersMod": "TOTALLY_FAKE_ENUM"
                      }
                    },
                    "difficulty": {
                      "trainerlevels": {
                        "trainersLevelModified": "not_a_bool",
                        "trainersLevelModifier": 9999
                      }
                    },
                    "pokemon": {
                      "abilities": {
                        "excludedAbilities": [37, "bad_entry", -5]
                      }
                    },
                    "brokenSection": "not_an_object"
                  }
                }
                """;
        Settings loaded = SettingsDocument.read(tampered);
        assertEquals(Settings.StartersMod.UNCHANGED, loaded.getStartersMod());
        assertFalse(loaded.isTrainersLevelModified());
        assertEquals(50, loaded.getTrainersLevelModifier()); // clamped to max 50
        assertEquals(Set.of(37), loaded.getYaoSettings().getExcludedAbilities());
        List<String> warnings = loaded.getYaoSettings().getWarnings();
        assertTrue(warnings.size() >= 4, "Expected warnings for tampered fields, got: " + warnings);
    }

    @Test
    void v1FlatJsonStillImportsCleanly() {
        String v1 = """
                {
                  "format": "PokemonRandomizerYAO",
                  "formatVersion": 1,
                  "romName": "Legacy",
                  "values": {
                    "startersMod": "RANDOM_BASIC",
                    "trainersLevelModified": true,
                    "trainersLevelModifier": 15
                  },
                  "yao": {
                    "shinyPercent": 10
                  }
                }
                """;
        Settings loaded = SettingsDocument.read(v1);
        assertEquals(Settings.StartersMod.RANDOM_BASIC, loaded.getStartersMod());
        assertTrue(loaded.isTrainersLevelModified());
        assertEquals(15, loaded.getTrainersLevelModifier());
        assertEquals(10.0, loaded.getYaoSettings().getShinyChancePercent(), 0.01);
    }

    @Test
    void yaoSettingsTextRoundTripsNewFields() {
        YaoSettings y = new YaoSettings();
        y.setExcludedAbilities(List.of(25, 37));
        y.setExcludedMovesAll(List.of(82));
        y.setExcludedMovesTms(List.of(153));
        y.setExcludedMovesTutors(List.of(120));
        y.setExcludedMovesLearnsets(List.of(150));
        y.setHardLevelCaps(true);
        y.setIndependentSectionSeeds(false);
        y.setStarterReroll(4);

        YaoSettings restored = YaoSettings.fromBase64(y.toBase64());
        assertEquals(Set.of(25, 37), restored.getExcludedAbilities());
        assertEquals(Set.of(82), restored.getExcludedMovesAll());
        assertEquals(Set.of(153), restored.getExcludedMovesTms());
        assertEquals(Set.of(120), restored.getExcludedMovesTutors());
        assertEquals(Set.of(150), restored.getExcludedMovesLearnsets());
        assertTrue(restored.isHardLevelCaps());
        assertFalse(restored.isIndependentSectionSeeds());
        assertEquals(4, restored.getStarterReroll());
        assertTrue(restored.getWarnings().isEmpty());
    }
}
