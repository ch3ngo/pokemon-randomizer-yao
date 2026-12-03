package com.uprfvx.random.web;

import com.uprfvx.random.Settings;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SettingsDocumentTest {
    @Test
    void everyExposedNativeAndYaoValueSurvivesReadableExport() {
        var schema = new SettingsSchema();
        Settings original = schema.build(Map.of("trainersMod", "RANDOM", "trainersLevelModifier", 20,
                "trainersLevelModified", true, "trainersEvolveTheirPokemon", true), -1, "Pokémon Zafiro");
        var yao = original.getYaoSettings();
        yao.addQuickStatEdit(721, 20);
        yao.addTypeEdit(721, "FIRE", "WATER");
        yao.addMoveEdit(105, Map.of("pp", "7", "power", "0"));
        yao.addCustomShopItem(50, 100);
        yao.setHealingMovePp(5);
        yao.setBoostingMovePp(3);
        yao.setTradeAnyPokemon(true);
        yao.setStoneEvolutionLearnsets(true);
        yao.setEarlyPlayerMega(true);
        yao.setMegaNormalPoint(true);
        yao.setLevelModifierPercent(20);
        yao.setFullyEvolvedByLevel(40);
        String text = SettingsDocument.write(original);
        assertTrue(text.contains("\"healingMovePp\": 5"));
        assertTrue(text.contains("\"sections\""));
        assertTrue(text.contains("Pokémon Zafiro"));
        Settings loaded = SettingsDocument.read(text);
        assertEquals(Json.write(schema.extract(original)), Json.write(schema.extract(loaded)));
        assertEquals(YaoJson.extract(yao), YaoJson.extract(loaded.getYaoSettings()));
        assertEquals(original.getRomName(), loaded.getRomName());
        assertTrue(loaded.getYaoSettings().isTradeAnyPokemon());
        assertTrue(loaded.getYaoSettings().isStoneEvolutionLearnsets());
        assertTrue(Settings.fromString(original.toString()).getYaoSettings().isTradeAnyPokemon());
        assertTrue(yao.copy().isTradeAnyPokemon());
        assertTrue(Settings.fromString(original.toString()).getYaoSettings().isMegaNormalPoint());
        assertTrue(loaded.getYaoSettings().isMegaNormalPoint());

        // YAML exact round-trip of all native and YAO options (including lists and nested maps)
        yao.setStaticNoLegendaries(true);
        yao.setTradeNoUltraBeasts(true);
        yao.setGauntletMode(com.uprfvx.random.yao.YaoSettings.GauntletMode.LAST_ONLY);
        yao.setGauntletCap(4);
        yao.setSpoilerFreeAbilityCapsule(true);
        String yaml = SettingsDocument.writeYaml(original);
        assertTrue(SettingsDocument.isReadableDocument(yaml));
        assertTrue(yaml.contains("format: PokemonRandomizerYAO"));
        Settings loadedYaml = SettingsDocument.read(yaml);
        assertEquals(Json.write(schema.extract(original)), Json.write(schema.extract(loadedYaml)));
        assertEquals(YaoJson.extract(yao), YaoJson.extract(loadedYaml.getYaoSettings()));
        assertEquals(original.getRomName(), loadedYaml.getRomName());
    }

    @Test
    void brokenYaoDoesNotBlockNativeSettingsAndWarns() {
        Settings loaded = SettingsDocument.read("{\"format\":\"PokemonRandomizerYAO\",\"formatVersion\":1,"
                + "\"values\":{\"trainersLevelModifier\":20},\"yao\":false}");
        assertEquals(20, loaded.getTrainersLevelModifier());
        assertFalse(loaded.getYaoSettings().getWarnings().isEmpty());
    }

    @Test
    void hardLevelCapsRoundTripsThroughJsonAndYaml() {
        Settings loaded = SettingsDocument.read("{\"format\":\"PokemonRandomizerYAO\",\"formatVersion\":1,"
                + "\"values\":{},\"yao\":{\"hardLevelCaps\":true}}");
        assertTrue(loaded.getYaoSettings().isHardLevelCaps());
        assertTrue(SettingsDocument.write(loaded).contains("\"hardLevelCaps\": true"));
        Settings fromYaml = SettingsDocument.read(SettingsDocument.writeYaml(loaded));
        assertTrue(fromYaml.getYaoSettings().isHardLevelCaps());
    }

    @Test
    void rejectsOtherDocumentsAndFutureVersionsRatherThanResettingSettings() {
        assertThrows(IllegalArgumentException.class, () -> SettingsDocument.read("{}"));
        assertThrows(IllegalArgumentException.class, () -> SettingsDocument.read(
                "{\"format\":\"PokemonRandomizerYAO\",\"formatVersion\":99,\"sections\":{}}"));
    }
}
