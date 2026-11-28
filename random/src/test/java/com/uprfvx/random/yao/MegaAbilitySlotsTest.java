package com.uprfvx.random.yao;

import com.uprfvx.random.randomizers.SpeciesAbilityRandomizer;
import com.uprfvx.random.web.SettingsSchema;
import com.uprfvx.romio.gamedata.Item;
import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.gamedata.SpeciesSet;
import com.uprfvx.romio.romhandlers.Gen6RomHandler;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class MegaAbilitySlotsTest {
    @Test
    void megaHasOneAbilityWithAndWithoutFollowingBaseWhileBaseKeepsItsSlots() {
        for (boolean follow : List.of(false, true)) {
            Species base = new Species(6), mega = new Species(1000);
            base.setName("Charizard");
            mega.setName("Charizard");
            base.addAltForme(1, mega);
            mega.setMegaEvolution(new Item(660, "Stone"));
            base.setAbility1(1);
            mega.setAbility1(2);
            var rom = new Gen6RomHandler() {
                @Override public SpeciesSet getSpeciesSetInclFormes() { return new SpeciesSet(List.of(base, mega)); }
                @Override public int highestAbilityIndex() { return 100; }
            };
            var settings = new SettingsSchema().build(Map.of("ensureTwoAbilities", true,
                    "abilitiesFollowMegaEvolutions", follow), -1, "Test");
            new SpeciesAbilityRandomizer(rom, settings, new Random(123)).randomizeAbilities();
            assertNotEquals(base.getAbility1(), base.getAbility2());
            assertEquals(mega.getAbility1(), mega.getAbility2());
            assertEquals(mega.getAbility1(), mega.getAbility3());
            assertTrue(mega.getAbility1() > 0);
        }
    }
}
