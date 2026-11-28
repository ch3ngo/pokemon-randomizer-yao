package com.uprfvx.romio.romhandlers;

import com.uprfvx.romio.constants.Gen6Constants;
import com.uprfvx.romio.constants.MoveIDs;
import com.uprfvx.romio.ctr.ByteArrayFileInput;
import com.uprfvx.romio.ctr.GARCArchive;
import com.uprfvx.romio.ctr.Mini;
import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.romhandlers.romentries.Abstract3DSRomEntry;
import text.N3DSTextHandler;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Reads the physical LayeredFS output, rather than the live handler, for feedback regressions. */
public final class CtrFeedbackReadback {
    private CtrFeedbackReadback() { }

    private static Abstract3DSRomEntry entry(RomHandler rom) {
        return rom instanceof Gen6RomHandler gen6 ? gen6.getRomEntry() : ((Gen7RomHandler) rom).getRomEntry();
    }

    private static Path file(RomHandler rom, Path output, String key) {
        return output.resolve(((Abstract3DSRomHandler) rom).getTitleIdFromLoadedROM()).resolve("romfs")
                .resolve(entry(rom).getFile(key));
    }

    private static GARCArchive archive(RomHandler rom, Path output, String key) throws Exception {
        return new GARCArchive(new ByteArrayFileInput(Files.readAllBytes(file(rom, output, key))), true);
    }

    public static void verifyShops(RomHandler rom, Path output) throws Exception {
        var metadata=entry(rom);byte[] bytes;int start;
        if(rom.generationOfPokemon()==6) {
            bytes=Files.readAllBytes(output.resolve(((Abstract3DSRomHandler)rom).getTitleIdFromLoadedROM()).resolve("code.bin"));
            byte[] pattern=HexFormat.of().parseHex(Gen6Constants.getShopItemsLocator(rom.getROMType()));
            start=-1;
            outer:for(int i=0;i+pattern.length<=bytes.length;i++) {
                for(int j=0;j<pattern.length;j++)if(bytes[i+j]!=pattern[j])continue outer;
                start=i;break;
            }
        } else {
            bytes=Files.readAllBytes(file(rom,output,"ShopsAndTutors"));
            start=com.uprfvx.romio.constants.Gen7Constants.getShopItemsOffset(rom.getROMType());
        }
        assertTrue(start>=0);
        java.util.Set<Integer> fixed=new java.util.HashSet<>();
        for(int i:metadata.getArrayValue("RegularShops"))fixed.add(i);
        for(int i:metadata.getArrayValue("TMShops"))fixed.add(i);
        var plan=rom.generationOfPokemon()==6?CtrShopTable.code(bytes,start,metadata.getArrayValue("ShopItemSizes"),fixed)
                :CtrShopTable.cro(bytes,start,metadata.getArrayValue("ShopItemSizes"),fixed);
        assertNotNull(plan,"Saved native shop table");int[] counts=plan.sizes(bytes);int at=start;
        var expected=rom.getShops();
        for(int i=0;i<counts.length;i++) {
            List<Integer> ids=new ArrayList<>();
            for(int j=0;j<counts[i];j++){ids.add((bytes[at]&255)|(bytes[at+1]&255)<<8);at+=2;}
            assertEquals(expected.get(i).getItems().stream().map(item->item.getId()).toList(),ids,"Saved shop "+i);
        }
    }

    public static void verifyTrainerTeams(RomHandler rom, Path output) throws Exception {
        var archive = archive(rom,output,"TrainerPokemon");
        for (var trainer : rom.getTrainers()) {
            byte[] bytes = archive.getFile(trainer.getIndex());
            int stride = rom.generationOfPokemon() == 7 ? 32
                    : 8 + (trainer.pokemonHaveItems() ? 2 : 0) + (trainer.pokemonHaveCustomMoves() ? 8 : 0);
            assertEquals(stride * trainer.getPokemon().size(),bytes.length);
            for (int i = 0; i < trainer.getPokemon().size(); i++) {
                var mon = trainer.getPokemon().get(i);
                int at = i * stride;
                int level = at + (rom.generationOfPokemon() == 7 ? 14 : 2);
                assertEquals(mon.getLevel(),(bytes[level] & 255) | (bytes[level+1] & 255) << 8);
                int species = at + (rom.generationOfPokemon() == 7 ? 16 : 4);
                assertEquals(mon.getSpecies().getBaseNumber(),(bytes[species] & 255) | (bytes[species+1] & 255) << 8);
                if (rom.generationOfPokemon() == 7 || trainer.pokemonHaveItems()) {
                    int item = at + (rom.generationOfPokemon() == 7 ? 20 : 8);
                    assertEquals(mon.getHeldItem() == null ? 0 : mon.getHeldItem().getId(),
                            (bytes[item] & 255) | (bytes[item+1] & 255) << 8,"Saved held item for trainer " + trainer.getIndex());
                }
            }
        }
    }

    public static byte[] earlyMegaExpected(RomHandler rom) throws Exception {
        var ctr = (Abstract3DSRomHandler) rom;
        byte[] battle = ctr.readFile(entry(rom).getFile("Battle"));
        byte[] symbols = rom.generationOfPokemon() == 6 ? ctr.readFile("static.crs") : null;
        int calls = rom.generationOfPokemon() == 6 && rom.getROMType() == Gen6Constants.Type_XY ? 1 : 2;
        var plan = CtrEarlyMegaPatch.plan(battle, ctr.readCode(), symbols, rom.generationOfPokemon(), calls);
        assertNotNull(plan, "Verified battle Mega-unlock query import");
        return plan.apply(battle);
    }

    public static void verifyEarlyMega(RomHandler rom, Path output, byte[] expected) throws Exception {
        assertArrayEquals(expected, Files.readAllBytes(file(rom, output, "Battle")));
    }

    public static byte[][] gen7TradeOriginals(RomHandler rom) throws Exception {
        var ctr = (Abstract3DSRomHandler) rom;
        return new byte[][] { ctr.readCode(), ctr.readGARC(entry(rom).getFile("StaticPokemon"), true).getFile(4),
                ctr.readGARC(entry(rom).getFile("Scripts"), true).getFile(14) };
    }

    public static void verifyGen7AnySpeciesTrades(RomHandler rom, Path output, byte[][] before) throws Exception {
        Gen7TradeAcceptanceProbe.verify(before[2]);
        var plan = Gen7AnySpeciesTradePatch.plan(before[0]);
        assertNotNull(plan);
        Path codePath = output.resolve(((Abstract3DSRomHandler) rom).getTitleIdFromLoadedROM()).resolve("code.bin");
        byte[] savedCode = Files.readAllBytes(codePath);
        assertArrayEquals(java.util.Arrays.copyOfRange(plan.apply(before[0]), plan.filterCall(), plan.filterCall() + 4),
                java.util.Arrays.copyOfRange(savedCode, plan.filterCall(), plan.filterCall() + 4));
        byte[] trades = archive(rom, output, "StaticPokemon").getFile(4);
        assertArrayEquals(Gen7AnySpeciesTradePatch.anyOffers(before[1]), trades,
                "Every reward, nickname, trainer and IV byte is preserved");
        Path scripts = file(rom, output, "Scripts");
        if (Files.exists(scripts)) assertArrayEquals(before[2], archive(rom, output, "Scripts").getFile(14));
    }

    public static void verifyLearnsets(RomHandler rom, Path output,
                                       java.util.Map<Integer, List<com.uprfvx.romio.gamedata.MoveLearnt>> expected) throws Exception {
        GARCArchive saved = archive(rom, output, "PokemonMovesets");
        int count = 0;
        for (int index = 1; index < saved.size(); index++) {
            byte[] data = saved.getFile(index);
            if (data == null || data.length < 4) continue;
            List<com.uprfvx.romio.gamedata.MoveLearnt> moves = new ArrayList<>();
            for (int p = 0; p + 4 <= data.length; p += 4) {
                int move = (data[p] & 255) | (data[p + 1] & 255) << 8;
                int level = (data[p + 2] & 255) | (data[p + 3] & 255) << 8;
                if (move == 65535 && level == 65535) break;
                moves.add(new com.uprfvx.romio.gamedata.MoveLearnt(move, level));
            }
            if (expected.containsKey(index)) {
                assertEquals(expected.get(index), moves, "Saved species learnset " + index);
                count++;
            }
        }
        assertTrue(count >= 721, "Read all base-species learnsets from the physical output");
    }

    public static void verifyMovePpAndMegaSlots(RomHandler rom, Path output) throws Exception {
        GARCArchive moves = archive(rom, output, "MoveData");
        boolean packed = rom.generationOfPokemon() == 7 || rom.getROMType() == Gen6Constants.Type_ORAS;
        byte[][] unpacked = packed ? Mini.UnpackMini(moves.getFile(0), "WD") : null;
        assertEquals(5, (packed ? unpacked[MoveIDs.recover] : moves.getFile(MoveIDs.recover))[5] & 0xff);
        assertEquals(3, (packed ? unpacked[MoveIDs.swordsDance] : moves.getFile(MoveIDs.swordsDance))[5] & 0xff);
        GARCArchive stats = archive(rom, output, "PokemonStats");
        for (var mega : rom.getMegaEvolutions()) {
            byte[] base = stats.getFile(mega.getBaseNumber());
            int start = (base[28] & 0xff) | (base[29] & 0xff) << 8;
            byte[] data = stats.getFile(start + mega.getFormeNumber() - 1);
            assertEquals(mega.getAbility1(), data[24] & 0xff, mega.getFullName());
            assertEquals(data[24], data[25], mega.getFullName());
            assertEquals(data[24], data[26], mega.getFullName());
        }
        assertFalse(Files.exists(file(rom, output, "TextStringsEs")),
                "Name randomization off must not rewrite the Spanish text bank");
    }

    public static void verifySpanishNames(RomHandler rom, Path output) throws Exception {
        var entry = entry(rom);
        GARCArchive text = archive(rom, output, "TextStringsEs");
        var names = N3DSTextHandler.readTexts(text.getFile(entry.getIntValue("TrainerNamesTextOffset")), true, rom.getROMType());
        assertAlignedBank(rom.getSecondaryTrainerNames("es"), names, 1);
        assertAlignedBank(rom.getSecondaryTrainerClassNames("es"), N3DSTextHandler.readTexts(
                text.getFile(entry.getIntValue("TrainerClassesTextOffset")), true, rom.getROMType()), 0);
    }

    public static void verifySpeciesStatsAndTypes(RomHandler rom, Path output, Species species) throws Exception {
        GARCArchive stats = archive(rom, output, "PokemonStats");
        int index = species.getBaseNumber();
        if (!species.isBaseForme()) {
            byte[] base = stats.getFile(index);
            index = ((base[28] & 0xff) | (base[29] & 0xff) << 8) + species.getFormeNumber() - 1;
        }
        byte[] data = stats.getFile(index);
        var bs = species.getBaseStats();
        int[] expected = {bs.getHp(), bs.getAttack(), bs.getDefense(), bs.getSpeed(), bs.getSpatk(), bs.getSpdef()};
        for (int i = 0; i < expected.length; i++) assertEquals(expected[i], data[i] & 0xff, species.getFullName());
        assertEquals(Gen6Constants.typeToByte(species.getPrimaryType(false)), data[6]);
        var secondary = species.getSecondaryType(false);
        assertEquals(Gen6Constants.typeToByte(secondary == null ? species.getPrimaryType(false) : secondary), data[7]);
    }

    public static void verifySliggooWithoutRain(RomHandler rom, Path output) throws Exception {
        byte[] data = archive(rom, output, "PokemonEvolutions").getFile(705);
        int width = rom.generationOfPokemon() == 7 ? 8 : 6;
        boolean found = false;
        for (int p = 0; p + width <= data.length; p += width) {
            int target = (data[p + 4] & 255) | (data[p + 5] & 255) << 8;
            if (target != 706) continue;
            int method = (data[p] & 255) | (data[p + 1] & 255) << 8;
            int level = width == 8 ? data[p + 7] & 255 : (data[p + 2] & 255) | (data[p + 3] & 255) << 8;
            assertEquals(4, method, "Sliggoo must use ordinary level-up evolution in the physical output");
            assertEquals(40, level);
            found = true;
        }
        assertTrue(found, "Saved Sliggoo evolution must still lead to Goodra");
    }

    public static void verifyGen6AnySpeciesTrades(RomHandler rom, Path output, List<Integer> rewards) throws Exception {
        Path codeFile = output.resolve(((Abstract3DSRomHandler) rom).getTitleIdFromLoadedROM()).resolve("code.bin");
        byte[] code = Files.readAllBytes(codeFile);
        byte[] prefix = HexFormat.of().parseHex(Gen6Constants.getIngameTradesPrefix(rom.getROMType()));
        int start = -1;
        for (int i = 0; i + prefix.length <= code.length; i++) {
            boolean matches = true;
            for (int j = 0; j < prefix.length; j++) matches &= code[i + j] == prefix[j];
            if (matches) {
                assertEquals(-1, start, "Trade table prefix must be unique in saved code");
                start = i + prefix.length;
            }
        }
        assertTrue(start >= 0, "Saved code must contain the trade table");
        for (int i = 0; i < rewards.size(); i++) {
            int at = start + i * Gen6Constants.ingameTradeSize;
            assertEquals(0, (code[at + 0x20] & 255) | (code[at + 0x21] & 255) << 8);
            assertEquals(rewards.get(i).intValue(), (code[at] & 255) | (code[at + 1] & 255) << 8);
        }
    }

    private static void assertAlignedBank(List<String> expected, List<String> bank, int offset) {
        // XY has fewer name strings than trainer records. The API pads those missing names with null.
        List<String> actual = new ArrayList<>(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            actual.add(i + offset < bank.size() ? bank.get(i + offset) : null);
        }
        assertEquals(expected, actual);
    }
}
