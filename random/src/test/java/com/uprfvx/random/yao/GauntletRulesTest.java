package com.uprfvx.random.yao;

import com.uprfvx.random.Settings;
import com.uprfvx.random.web.SettingsDocument;
import com.uprfvx.random.web.SettingsSchema;
import com.uprfvx.romio.gamedata.BattleStyle;
import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.gamedata.Trainer;
import com.uprfvx.romio.gamedata.TrainerPokemon;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class GauntletRulesTest {

    @Test
    void defaultsAndRoundTripPreserveGauntletModeAndCap() {
        YaoSettings defaults = new YaoSettings();
        assertTrue(defaults.isDefault());
        assertEquals(YaoSettings.GauntletMode.CAP, defaults.getGauntletMode());
        assertEquals(3, defaults.getGauntletCap());

        YaoSettings custom = new YaoSettings();
        custom.setGauntletMode(YaoSettings.GauntletMode.LAST_ONLY);
        custom.setGauntletCap(4);
        assertFalse(custom.isDefault());

        YaoSettings parsed = YaoSettings.fromText(custom.toText());
        assertEquals(YaoSettings.GauntletMode.LAST_ONLY, parsed.getGauntletMode());
        assertEquals(4, parsed.getGauntletCap());

        Settings s = new SettingsSchema().build(Map.of(), -1, "Test");
        s.setYaoSettings(custom);
        Settings loaded = SettingsDocument.read(SettingsDocument.write(s));
        assertEquals(YaoSettings.GauntletMode.LAST_ONLY, loaded.getYaoSettings().getGauntletMode());
        assertEquals(4, loaded.getYaoSettings().getGauntletCap());

        // Clamping out-of-range cap
        YaoSettings clamped = new YaoSettings();
        clamped.setGauntletCap(99);
        assertEquals(6, clamped.getGauntletCap());
        assertFalse(clamped.getWarnings().isEmpty());
    }

    @Test
    void effectiveMaxPokemonHandlesCapSkipLastOnlyAndOff() {
        Trainer kimono1 = trainer("KIMONO1", 1, Trainer.MultiBattleStatus.NEVER);
        Trainer kimono5 = trainer("KIMONO5", 1, Trainer.MultiBattleStatus.NEVER);
        Trainer elite1 = trainer("ELITE1", 5, Trainer.MultiBattleStatus.NEVER);
        Trainer champion = trainer("CHAMPION", 5, Trainer.MultiBattleStatus.NEVER);
        Trainer multi = trainer("THEMED:GALACTIC-STRONG", 2, Trainer.MultiBattleStatus.ALWAYS);
        Trainer ordinary = trainer("", 2, Trainer.MultiBattleStatus.NEVER);
        List<Trainer> all = List.of(kimono1, kimono5, elite1, champion, multi, ordinary);

        // CAP at 3: kimono1 capped at 3, elite1 already has 5 so never shrunk (stays 5), ordinary unaffected (6)
        assertEquals(3, GauntletRules.effectiveMaxPokemon(kimono1, all, 1, 6, YaoSettings.GauntletMode.CAP, 3));
        assertEquals(5, GauntletRules.effectiveMaxPokemon(elite1, all, 5, 6, YaoSettings.GauntletMode.CAP, 3));
        assertEquals(2, GauntletRules.effectiveMaxPokemon(multi, all, 2, 3, YaoSettings.GauntletMode.CAP, 2));
        assertEquals(6, GauntletRules.effectiveMaxPokemon(ordinary, all, 2, 6, YaoSettings.GauntletMode.CAP, 3));

        // SKIP: gauntlet members keep original size
        assertEquals(1, GauntletRules.effectiveMaxPokemon(kimono1, all, 1, 6, YaoSettings.GauntletMode.SKIP, 3));
        assertEquals(5, GauntletRules.effectiveMaxPokemon(champion, all, 5, 6, YaoSettings.GauntletMode.SKIP, 3));

        // LAST_ONLY: kimono5 and champion get full 6; kimono1, elite1 and multi stay at original size
        assertEquals(1, GauntletRules.effectiveMaxPokemon(kimono1, all, 1, 6, YaoSettings.GauntletMode.LAST_ONLY, 3));
        assertEquals(6, GauntletRules.effectiveMaxPokemon(kimono5, all, 1, 6, YaoSettings.GauntletMode.LAST_ONLY, 3));
        assertEquals(5, GauntletRules.effectiveMaxPokemon(elite1, all, 5, 6, YaoSettings.GauntletMode.LAST_ONLY, 3));
        assertEquals(6, GauntletRules.effectiveMaxPokemon(champion, all, 5, 6, YaoSettings.GauntletMode.LAST_ONLY, 3));
        assertEquals(2, GauntletRules.effectiveMaxPokemon(multi, all, 2, 3, YaoSettings.GauntletMode.LAST_ONLY, 3));

        // OFF: full base max for everyone
        assertEquals(6, GauntletRules.effectiveMaxPokemon(kimono1, all, 1, 6, YaoSettings.GauntletMode.OFF, 3));
    }

    @Test
    void battleStyleRulesSkipGauntletsWhenProtected() {
        Trainer kimono = trainer("KIMONO1", 2, Trainer.MultiBattleStatus.NEVER);
        Trainer regular = trainer("", 2, Trainer.MultiBattleStatus.NEVER);
        List<YaoSettings.BattleStyleRule> rules = List.of(
                new YaoSettings.BattleStyleRule(TrainerGroups.Group.EVERYONE, YaoSettings.RuleStyle.DOUBLE, 100));

        BattleStyleRules.apply(List.of(kimono, regular), rules, 5, 0, new Random(1), true);
        assertEquals(BattleStyle.Modification.UNCHANGED, kimono.getCurrBattleStyle().getModification());
        assertEquals(BattleStyle.Style.DOUBLE_BATTLE, regular.getCurrBattleStyle().getStyle());
    }

    @Test
    void oversizedKimonoGauntletEmitsValidatorWarning() {
        List<Trainer> oversized = List.of(
                trainer("KIMONO1", 4, Trainer.MultiBattleStatus.NEVER),
                trainer("KIMONO2", 4, Trainer.MultiBattleStatus.NEVER),
                trainer("KIMONO3", 4, Trainer.MultiBattleStatus.NEVER),
                trainer("KIMONO4", 4, Trainer.MultiBattleStatus.NEVER),
                trainer("KIMONO5", 4, Trainer.MultiBattleStatus.NEVER));
        assertFalse(GauntletRules.checkOversizedGauntlets(oversized).isEmpty());
    }

    private static Trainer trainer(String tag, int count, Trainer.MultiBattleStatus multi) {
        Trainer t = new Trainer();
        t.setTag(tag);
        t.setMultiBattleStatus(multi);
        Species pikachu = new Species(25);
        pikachu.setName("Pikachu");
        for (int i = 0; i < count; i++) {
            t.getPokemon().add(new TrainerPokemon(pikachu, 30));
        }
        return t;
    }
}
