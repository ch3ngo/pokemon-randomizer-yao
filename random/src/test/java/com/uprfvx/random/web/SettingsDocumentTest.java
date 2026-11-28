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
        assertTrue(text.contains("\n    \"healingMovePp\": 5"));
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
    }

    @Test
    void brokenYaoDoesNotBlockNativeSettingsAndWarns() {
        Settings loaded = SettingsDocument.read("{\"format\":\"PokemonRandomizerYAO\",\"formatVersion\":1,"
                + "\"values\":{\"trainersLevelModifier\":20},\"yao\":false}");
        assertEquals(20, loaded.getTrainersLevelModifier());
        assertFalse(loaded.getYaoSettings().getWarnings().isEmpty());
    }

    @Test
    void readableDevelopmentPresetCannotReenableDeferredHardCaps() {
        Settings loaded = SettingsDocument.read("{\"format\":\"PokemonRandomizerYAO\",\"formatVersion\":1,"
                + "\"values\":{},\"yao\":{\"hardLevelCaps\":true}}");
        assertFalse(SettingsDocument.write(loaded).contains("hardLevelCaps"));
    }

    @Test
    void rejectsOtherDocumentsAndFutureVersionsRatherThanResettingSettings() {
        assertThrows(IllegalArgumentException.class, () -> SettingsDocument.read("{}"));
        assertThrows(IllegalArgumentException.class, () -> SettingsDocument.read(
                "{\"format\":\"PokemonRandomizerYAO\",\"formatVersion\":2,\"values\":{}}"));
    }
}
