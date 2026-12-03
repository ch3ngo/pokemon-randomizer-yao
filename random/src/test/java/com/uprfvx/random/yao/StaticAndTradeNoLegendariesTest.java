package com.uprfvx.random.yao;

import com.uprfvx.random.Settings;
import com.uprfvx.random.customnames.CustomNamesSet;
import com.uprfvx.random.randomizers.StaticPokemonRandomizer;
import com.uprfvx.random.randomizers.TradeRandomizer;
import com.uprfvx.random.web.SettingsDocument;
import com.uprfvx.random.web.SettingsSchema;
import com.uprfvx.romio.constants.SpeciesIDs;
import com.uprfvx.romio.gamedata.GenRestrictions;
import com.uprfvx.romio.gamedata.basestats.BaseStats;
import com.uprfvx.romio.gamedata.InGameTrade;
import com.uprfvx.romio.gamedata.Item;
import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.gamedata.SpeciesSet;
import com.uprfvx.romio.gamedata.StaticEncounter;
import com.uprfvx.romio.romhandlers.Gen7RomHandler;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Phase 18: excluding legendaries/mythicals and Ultra Beasts from
 * randomized static/gift Pokemon and in-game trades, including settings round-trip
 * and empty-pool auto-fallback.
 */
class StaticAndTradeNoLegendariesTest {

    @Test
    void yaoSettingsAndJsonRoundTripPreserveFlags() {
        YaoSettings original = new YaoSettings();
        assertTrue(original.isDefault());

        original.setStaticNoLegendaries(true);
        original.setStaticNoUltraBeasts(true);
        original.setTradeNoLegendaries(true);
        original.setTradeNoUltraBeasts(true);
        assertFalse(original.isDefault());

        YaoSettings copied = original.copy();
        assertTrue(copied.isStaticNoLegendaries());
        assertTrue(copied.isStaticNoUltraBeasts());
        assertTrue(copied.isTradeNoLegendaries());
        assertTrue(copied.isTradeNoUltraBeasts());

        YaoSettings parsed = YaoSettings.fromText(original.toText());
        assertTrue(parsed.isStaticNoLegendaries());
        assertTrue(parsed.isStaticNoUltraBeasts());
        assertTrue(parsed.isTradeNoLegendaries());
        assertTrue(parsed.isTradeNoUltraBeasts());
        assertTrue(parsed.getWarnings().isEmpty());

        Settings settings = new SettingsSchema().build(Map.of(), -1, "Test");
        settings.setYaoSettings(original);
        String json = SettingsDocument.write(settings);
        Settings loaded = SettingsDocument.read(json);
        YaoSettings fromJson = loaded.getYaoSettings();
        assertTrue(fromJson.isStaticNoLegendaries());
        assertTrue(fromJson.isStaticNoUltraBeasts());
        assertTrue(fromJson.isTradeNoLegendaries());
        assertTrue(fromJson.isTradeNoUltraBeasts());
    }

    @Test
    void staticRandomizerExcludesLegendariesAndUltraBeastsAcrossAllModes() {
        Species pikachu = species(SpeciesIDs.pikachu, "Pikachu", 320);
        Species eevee = species(SpeciesIDs.eevee, "Eevee", 325);
        Species snorlax = species(SpeciesIDs.snorlax, "Snorlax", 540);
        Species dragonite = species(SpeciesIDs.dragonite, "Dragonite", 600);
        Species mewtwo = species(SpeciesIDs.mewtwo, "Mewtwo", 680);
        Species mew = species(SpeciesIDs.mew, "Mew", 600);
        Species nihilego = species(SpeciesIDs.nihilego, "Nihilego", 570);
        Species buzzwole = species(SpeciesIDs.buzzwole, "Buzzwole", 570);

        List<Species> all = List.of(pikachu, eevee, snorlax, dragonite, mewtwo, mew, nihilego, buzzwole);

        for (Settings.StaticPokemonMod mod : List.of(
                Settings.StaticPokemonMod.COMPLETELY_RANDOM,
                Settings.StaticPokemonMod.SIMILAR_STRENGTH,
                Settings.StaticPokemonMod.RANDOM_MATCHING)) {
            StubGen7RomHandler rom = new StubGen7RomHandler(all,
                    List.of(encounter(mewtwo, 70), encounter(mew, 30), encounter(nihilego, 55), encounter(snorlax, 30)),
                    List.of());
            Settings settings = new SettingsSchema().build(Map.of("staticPokemonMod", mod.name()), -1, "Test");
            settings.getYaoSettings().setStaticNoLegendaries(true);
            settings.getYaoSettings().setStaticNoUltraBeasts(true);

            new StaticPokemonRandomizer(rom, settings, new Random(77)).randomizeStaticPokemon();

            assertEquals(4, rom.savedStatics.size(), mod.name());
            for (StaticEncounter se : rom.savedStatics) {
                assertFalse(se.getSpecies().isLegendary(), mod + " picked legendary " + se.getSpecies().getName());
                assertFalse(se.getSpecies().isUltraBeast(), mod + " picked Ultra Beast " + se.getSpecies().getName());
            }
            assertFalse(settings.getYaoSettings().getRunNotes().isEmpty());
        }
    }

    @Test
    void staticRandomizerFallsBackSafelyWhenFilterEmptiesPool() {
        Species mewtwo = species(SpeciesIDs.mewtwo, "Mewtwo", 680);
        Species mew = species(SpeciesIDs.mew, "Mew", 600);
        StubGen7RomHandler rom = new StubGen7RomHandler(List.of(mewtwo, mew),
                List.of(encounter(mewtwo, 70)), List.of());

        Settings settings = new SettingsSchema().build(
                Map.of("staticPokemonMod", Settings.StaticPokemonMod.COMPLETELY_RANDOM.name()), -1, "Test");
        settings.getYaoSettings().setStaticNoLegendaries(true);

        assertDoesNotThrow(() -> new StaticPokemonRandomizer(rom, settings, new Random(19)).randomizeStaticPokemon());
        assertEquals(1, rom.savedStatics.size());
        assertTrue(settings.getYaoSettings().getRunNotes().stream()
                .anyMatch(n -> n.toLowerCase(java.util.Locale.ROOT).contains("fell back")));
    }

    @Test
    void tradeRandomizerExcludesLegendariesAndUltraBeastsAndHandlesSmallPools() {
        Species pikachu = species(SpeciesIDs.pikachu, "Pikachu", 320);
        Species eevee = species(SpeciesIDs.eevee, "Eevee", 325);
        Species mewtwo = species(SpeciesIDs.mewtwo, "Mewtwo", 680);
        Species mew = species(SpeciesIDs.mew, "Mew", 600);
        Species nihilego = species(SpeciesIDs.nihilego, "Nihilego", 570);

        // 3 trades with only 2 non-legendary species tests both exclusion and small-pool non-looping.
        List<InGameTrade> trades = List.of(
                trade(pikachu, eevee),
                trade(mewtwo, mew),
                trade(nihilego, pikachu)
        );
        StubGen7RomHandler rom = new StubGen7RomHandler(
                List.of(pikachu, eevee, mewtwo, mew, nihilego), List.of(), trades);

        Settings settings = new SettingsSchema().build(
                Map.of("inGameTradesMod", Settings.InGameTradesMod.RANDOMIZE_GIVEN_AND_REQUESTED.name()), -1, "Test");
        settings.getYaoSettings().setTradeNoLegendaries(true);
        settings.getYaoSettings().setTradeNoUltraBeasts(true);

        new TradeRandomizer(rom, settings, new Random(101)).randomizeIngameTrades();

        assertEquals(3, rom.savedTrades.size());
        for (InGameTrade t : rom.savedTrades) {
            assertFalse(t.getGivenSpecies().isLegendary(), "trade given was legendary");
            assertFalse(t.getGivenSpecies().isUltraBeast(), "trade given was Ultra Beast");
            assertFalse(t.getRequestedSpecies().isLegendary(), "trade requested was legendary");
            assertFalse(t.getRequestedSpecies().isUltraBeast(), "trade requested was Ultra Beast");
            assertNotEquals(t.getGivenSpecies(), t.getRequestedSpecies());
        }
    }

    @Test
    void tradeRandomizerFallsBackSafelyWhenFilterEmptiesPool() {
        Species mewtwo = species(SpeciesIDs.mewtwo, "Mewtwo", 680);
        Species mew = species(SpeciesIDs.mew, "Mew", 600);
        StubGen7RomHandler rom = new StubGen7RomHandler(
                List.of(mewtwo, mew), List.of(), List.of(trade(mewtwo, mew)));

        Settings settings = new SettingsSchema().build(
                Map.of("inGameTradesMod", Settings.InGameTradesMod.RANDOMIZE_GIVEN_AND_REQUESTED.name()), -1, "Test");
        settings.getYaoSettings().setTradeNoLegendaries(true);

        assertDoesNotThrow(() -> new TradeRandomizer(rom, settings, new Random(55)).randomizeIngameTrades());
        assertEquals(1, rom.savedTrades.size());
        assertTrue(settings.getYaoSettings().getRunNotes().stream()
                .anyMatch(n -> n.toLowerCase(java.util.Locale.ROOT).contains("fell back")));
    }

    private static Species species(int number, String name, int bst) {
        Species sp = new Species(number);
        sp.setName(name);
        int each = bst / 6;
        sp.setBaseStats(new BaseStats(each, each, each, each, each, bst - each * 5));
        return sp;
    }

    private static StaticEncounter encounter(Species sp, int level) {
        StaticEncounter se = new StaticEncounter(sp);
        se.setLevel(level);
        return se;
    }

    private static InGameTrade trade(Species requested, Species given) {
        InGameTrade t = new InGameTrade(requested, given);
        t.setNickname(given.getName());
        t.setOtName("NPC");
        return t;
    }

    private static final class StubGen7RomHandler extends Gen7RomHandler {
        private final SpeciesSet speciesSet;
        private final List<StaticEncounter> statics;
        private final List<InGameTrade> trades;
        List<StaticEncounter> savedStatics = List.of();
        List<InGameTrade> savedTrades = List.of();

        StubGen7RomHandler(List<Species> species, List<StaticEncounter> statics, List<InGameTrade> trades) {
            this.speciesSet = new SpeciesSet(species);
            this.statics = new ArrayList<>(statics);
            this.trades = new ArrayList<>(trades);
            getRestrictedSpeciesService().setRestrictions(null);
        }

        @Override public SpeciesSet getSpeciesSetInclFormes() { return speciesSet; }
        @Override public SpeciesSet getSpeciesSet() { return speciesSet; }
        @Override public List<Species> getSpecies() { return new ArrayList<>(speciesSet); }
        @Override public SpeciesSet getAltFormes() { return new SpeciesSet(); }
        @Override public int generationOfPokemon() { return 7; }
        @Override public String getTextLanguage() { return CustomNamesSet.ENGLISH; }
        @Override public SpeciesSet getBannedForStaticPokemon() { return new SpeciesSet(); }
        @Override public SpeciesSet getIrregularFormes() { return new SpeciesSet(); }
        @Override public boolean forceSwapStaticMegaEvos() { return false; }
        @Override public List<Integer> getMainGameLegendaries() { return List.of(); }
        @Override public List<Integer> getSpecialMusicStatics() { return List.of(); }
        @Override public List<StaticEncounter> getStaticPokemon() { return statics; }
        @Override public boolean setStaticPokemon(List<StaticEncounter> staticPokemon) {
            this.savedStatics = new ArrayList<>(staticPokemon);
            return true;
        }
        @Override public List<InGameTrade> getInGameTrades() { return trades; }
        @Override public void setInGameTrades(List<InGameTrade> trades) {
            this.savedTrades = new ArrayList<>(trades);
        }
        @Override public java.util.Set<Item> getAllowedItems() { return java.util.Set.of(); }
    }
}
