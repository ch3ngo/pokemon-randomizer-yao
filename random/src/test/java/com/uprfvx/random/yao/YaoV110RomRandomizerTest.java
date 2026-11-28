package com.uprfvx.random.yao;

import com.uprfvx.random.GameRandomizer;
import com.uprfvx.random.Settings;
import com.uprfvx.romio.gamedata.Item;
import com.uprfvx.random.yao.MoveDescriptionText;
import com.uprfvx.romio.gamedata.Shop;
import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.gamedata.Trainer;
import com.uprfvx.romio.gamedata.TrainerPokemon;
import com.uprfvx.romio.gamedata.Type;
import com.uprfvx.romio.romhandlers.RomHandler;
import com.uprfvx.romio.romio.RomOpener;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Added for YAO (15/10/2026, v1.1.0). ROM based checks (run with the {@code testROMs} task, skipped when a ROM is not
 * in {@code roms/}) of the v1.1.0 features that work on game data: type edits, the number of items of randomized
 * shops, the global level modifier and the TM scope.
 *
 * <p>For Game Boy, GBA and DS games the randomized ROM is written and reloaded, so what is checked is what the game
 * really contains; for the 3DS games (written as a folder of patches that cannot be reopened) the state of the
 * handler right after randomization is checked instead.
 */
public class YaoV110RomRandomizerTest {

    static final String[] ROMS = {"Crystal (U).gbc", "Emerald (U).gba", "FireRed (U).gba", "Diamond (E).nds",
            "Platinum (U).nds", "SoulSilver (U).nds", "SoulSilver (S).nds", "Black 2 (U).nds", "Black 2 (S).nds",
            "Omega Ruby (E).3ds", "X (E).3ds", "Ultra Sun (E).3ds"};

    private static RomHandler open(File f) {
        RomOpener opener = new RomOpener();
        opener.setExtraMemoryAvailable(Runtime.getRuntime().maxMemory() >= 3_800_000_000L);
        RomOpener.Results r = opener.openRomFile(f);
        assertTrue(r.wasOpeningSuccessful(), "could not open " + f);
        return r.getRomHandler();
    }

    private static File romFile(String name) {
        String romsPath = System.getProperty("romsPath");
        Assumptions.assumeTrue(romsPath != null, "no romsPath");
        File f = new File(romsPath, name);
        Assumptions.assumeTrue(f.isFile(), name + " is not in roms/");
        return f;
    }

    private static boolean is3ds(RomHandler rom) {
        return rom.generationOfPokemon() >= 6;
    }

    /** Randomizes {@code working} with the settings and the YAO block, returns the written ROM (or folder). */
    private static File randomize(RomHandler working, Map<String, Object> values, YaoSettings yao) throws Exception {
        Settings s = new com.uprfvx.random.web.SettingsSchema().build(values, -1, working.getROMName());
        s.setYaoSettings(yao);
        File dir = Files.createTempDirectory("yao-v110").toFile();
        boolean asDir = is3ds(working);
        File out = asDir ? dir : new File(dir, "out." + working.getDefaultExtension());
        GameRandomizer randomizer = new GameRandomizer(s, null, working,
                ResourceBundle.getBundle("com/uprfvx/random/gui/Bundle"), asDir);
        GameRandomizer.Results results = randomizer.randomize(out.getAbsolutePath(),
                new PrintStream(new java.io.ByteArrayOutputStream()), 4242L);
        assertTrue(results.wasSaveSuccessful(), () -> "randomization failed: " + results.getException());
        return out;
    }

    private static Species species(RomHandler rom, int number) {
        for (Species sp : rom.getSpeciesSetInclFormes()) {
            if (sp.getNumber() == number && sp.isBaseForme()) {
                return sp;
            }
        }
        return null;
    }

    @ParameterizedTest
    @ValueSource(strings = {"Crystal (U).gbc", "Emerald (U).gba", "Diamond (E).nds", "SoulSilver (S).nds",
            "Black 2 (U).nds", "Omega Ruby (E).3ds"})
    public void typeEditsAreInTheGame(String romName) throws Exception {
        File romFile = romFile(romName);
        RomHandler working = open(romFile);
        boolean fairy = working.getTypeTable().getTypes().contains(Type.FAIRY);
        // Bulbasaur (Grass/Poison, number 1) becomes Fire, and a secondary of Fairy where the game has it, else none
        YaoSettings yao = new YaoSettings();
        yao.addTypeEdit(1, "FIRE", fairy ? "FAIRY" : "NONE");
        // Charmander (4): only the secondary type is set, the primary stays
        yao.addTypeEdit(4, "", "DARK");
        // Squirtle (7): its second type is removed in a game that has none anyway; the edit must not break anything
        yao.addTypeEdit(7, "", "NONE");
        File out = randomize(working, new LinkedHashMap<>(), yao);

        RomHandler check = is3ds(working) ? working : open(out);
        Species bulbasaur = species(check, 1);
        assertEquals(Type.FIRE, bulbasaur.getPrimaryType(false));
        assertEquals(fairy ? Type.FAIRY : null, bulbasaur.getSecondaryType(false), romName);
        Species charmander = species(check, 4);
        assertEquals(Type.FIRE, charmander.getPrimaryType(false));
        assertEquals(Type.DARK, charmander.getSecondaryType(false), romName);
        Species squirtle = species(check, 7);
        assertEquals(Type.WATER, squirtle.getPrimaryType(false));
        assertNull(squirtle.getSecondaryType(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Emerald (U).gba", "Diamond (E).nds", "SoulSilver (S).nds", "Black 2 (U).nds",
            "Omega Ruby (E).3ds", "Ultra Sun (E).3ds"})
    public void shopItemCountIsApplied(String romName) throws Exception {
        File romFile = romFile(romName);
        RomHandler working = open(romFile);
        Assumptions.assumeTrue(working.hasShopSupport());
        List<Shop> before = new ArrayList<>();
        for (Shop sh : working.getShops()) {
            before.add(new Shop(sh));
        }
        boolean canGrow = working.canChangeShopSizes();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("shopItemsMod", "RANDOM");
        YaoSettings yao = new YaoSettings();
        yao.setShopItemCount(5);
        File out = randomize(working, values, yao);

        RomHandler check = is3ds(working) ? working : open(out);
        List<Shop> after = check.getShops();
        assertEquals(before.size(), after.size());
        int checked = 0;
        for (int i = 0; i < before.size(); i++) {
            if (!before.get(i).isSpecialShop()) {
                assertEquals(before.get(i).getItems().size(), after.get(i).getItems().size(),
                        romName + ": regular shop " + before.get(i).getName() + " changed size");
                continue;
            }
            int size = after.get(i).getItems().size();
            if (canGrow) {
                assertEquals(5, size, romName + ": " + before.get(i).getName());
            } else {
                assertEquals(before.get(i).getItems().size(), size, romName + ": " + before.get(i).getName());
            }
            checked++;
        }
        assertTrue(checked > 0 || !working.getShops().stream().anyMatch(Shop::isSpecialShop));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Crystal (U).gbc", "Emerald (U).gba", "SoulSilver (U).nds", "Black 2 (U).nds",
            "Omega Ruby (E).3ds"})
    public void globalLevelModifierRaisesLevels(String romName) throws Exception {
        File romFile = romFile(romName);
        RomHandler working = open(romFile);
        Map<Integer, List<Integer>> original = new LinkedHashMap<>();
        int index = 0;
        for (Trainer t : working.getTrainers()) {
            List<Integer> levels = new ArrayList<>();
            for (TrainerPokemon tp : t.getPokemon()) {
                levels.add(tp.getLevel());
            }
            original.put(index++, levels);
        }
        YaoSettings yao = new YaoSettings();
        yao.setLevelModifierPercent(50);
        File out = randomize(working, new LinkedHashMap<>(), yao);

        RomHandler check = is3ds(working) ? working : open(out);
        index = 0;
        int raised = 0, total = 0;
        List<String> mismatches = new ArrayList<>();
        for (Trainer t : check.getTrainers()) {
            List<Integer> was = original.get(index++);
            if (was == null || was.size() != t.getPokemon().size()) {
                continue;
            }
            for (int i = 0; i < was.size(); i++) {
                int now = t.getPokemon().get(i).getLevel();
                assertTrue(now >= 1 && now <= 100);
                if (Math.min(100, Math.max(1, (int) Math.round(was.get(i) * 1.5))) != now && !t.isFirstRivalOrFriend()) {
                    mismatches.add(t.getName() + " " + t.getTag() + ": " + was.get(i) + " became " + now);
                }
                total++;
                if (now > was.get(i)) {
                    raised++;
                }
            }
        }
        assertTrue(total > 0);
        // a few trainers (for example the Pokemon World Tournament ones in Gen 5) have a level the game fixes itself
        assertTrue(mismatches.size() <= total / 10, romName + ": " + mismatches.size() + " of " + total
                + " trainer Pokemon have the wrong level, for example " + mismatches.subList(0, Math.min(5, mismatches.size())));
        assertTrue(raised > total / 2, romName + ": only " + raised + " of " + total + " trainer Pokemon were raised");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Emerald (U).gba", "SoulSilver (U).nds", "Black 2 (U).nds"})
    public void tmScopeFloorOnlyTouchesFloorTMs(String romName) throws Exception {
        File romFile = romFile(romName);
        RomHandler working = open(romFile);
        List<Item> fieldBefore = new ArrayList<>(working.getFieldItems());
        List<Shop> shopsBefore = new ArrayList<>();
        for (Shop sh : working.getShops()) {
            shopsBefore.add(new Shop(sh));
        }
        YaoSettings yao = new YaoSettings();
        yao.setTmScope("floor");
        // item settings stay "unchanged": only the scope may randomize anything
        File out = randomize(working, new LinkedHashMap<>(), yao);

        RomHandler check = is3ds(working) ? working : open(out);
        List<Item> fieldAfter = check.getFieldItems();
        assertEquals(fieldBefore.size(), fieldAfter.size());
        int tmSlots = 0, tmChanged = 0;
        for (int i = 0; i < fieldBefore.size(); i++) {
            if (fieldBefore.get(i).isTM()) {
                tmSlots++;
                assertTrue(fieldAfter.get(i).isTM(), "a TM slot stopped being a TM");
                if (!fieldBefore.get(i).equals(fieldAfter.get(i))) {
                    tmChanged++;
                }
            } else {
                assertEquals(fieldBefore.get(i), fieldAfter.get(i), "a non-TM field item changed");
            }
        }
        assertTrue(tmSlots == 0 || tmChanged > 0, romName + ": no TM on the floor changed");
        List<Shop> shopsAfter = check.getShops();
        for (int i = 0; i < shopsBefore.size(); i++) {
            assertEquals(shopsBefore.get(i).getItems(), shopsAfter.get(i).getItems(),
                    romName + ": shop " + shopsBefore.get(i).getName() + " changed although only the floor was in scope");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Emerald (U).gba", "SoulSilver (U).nds", "Black 2 (U).nds"})
    public void tmScopeShopsOnlyTouchesShopTMs(String romName) throws Exception {
        File romFile = romFile(romName);
        RomHandler working = open(romFile);
        List<Item> fieldBefore = new ArrayList<>(working.getFieldItems());
        List<Shop> shopsBefore = new ArrayList<>();
        for (Shop sh : working.getShops()) {
            shopsBefore.add(new Shop(sh));
        }
        YaoSettings yao = new YaoSettings();
        yao.setTmScope("shops");
        File out = randomize(working, new LinkedHashMap<>(), yao);

        RomHandler check = is3ds(working) ? working : open(out);
        assertEquals(fieldBefore, check.getFieldItems(), romName + ": field items changed although only shops were in scope");
        List<Shop> shopsAfter = check.getShops();
        int tmSlots = 0, tmChanged = 0;
        for (int i = 0; i < shopsBefore.size(); i++) {
            List<Item> was = shopsBefore.get(i).getItems();
            List<Item> now = shopsAfter.get(i).getItems();
            assertEquals(was.size(), now.size());
            for (int j = 0; j < was.size(); j++) {
                if (was.get(j).isTM()) {
                    tmSlots++;
                    assertTrue(now.get(j).isTM());
                    if (!was.get(j).equals(now.get(j))) {
                        tmChanged++;
                    }
                } else {
                    assertEquals(was.get(j), now.get(j));
                }
            }
        }
        assertTrue(tmSlots == 0 || tmChanged > 0, romName + ": no shop TM changed (" + tmSlots + " TM slots)");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Crystal (U).gbc", "Emerald (U).gba", "Diamond (E).nds", "SoulSilver (S).nds",
            "Black 2 (U).nds", "Omega Ruby (E).3ds"})
    public void moveEditsAreInTheGame(String romName) throws Exception {
        File romFile = romFile(romName);
        RomHandler working = open(romFile);
        // Flamethrower (53): power, PP, accuracy and the burn chance
        YaoSettings yao = new YaoSettings();
        Map<String, String> values = new LinkedHashMap<>();
        values.put("power", "100");
        values.put("pp", "20");
        values.put("accuracy", "90");
        values.put("statusChance", "30");
        assertTrue(yao.addMoveEdit(53, values));
        File out = randomize(working, new LinkedHashMap<>(), yao);

        RomHandler check = is3ds(working) ? working : open(out);
        com.uprfvx.romio.gamedata.Move m = check.getMoves().get(53);
        assertEquals(100, m.power, romName);
        assertEquals(20, m.pp, romName);
        assertEquals(90, m.hitratio, 1.0, romName);
        assertEquals(30, m.statusPercentChance, 1.5, romName);
        // the in-game text says so, in English and Spanish where the game has them
        for (String language : check.getMoveDescriptionLanguages()) {
            if (!com.uprfvx.random.yao.MoveDescriptionText.supports(language)) {
                continue;
            }
            String text = check.getMoveDescriptions(language).get(53);
            assertNotNull(text, romName + " " + language);
            assertTrue(text.contains("30%") || text.contains("30 percent") || text.contains("30 por ciento"), romName + " " + language + ": " + text);
            assertTrue(text.contains("100") || text.contains("burn") || text.contains("quema"), romName + " " + language + ": " + text);
            System.out.println("DESC " + romName + " [" + language + "] " + text);
        }
    }
}
