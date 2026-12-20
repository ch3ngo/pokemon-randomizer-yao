package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  Part of "Universal Pokemon Randomizer ZX" by the UPR-ZX team          --*/
/*--  Originally part of "Universal Pokemon Randomizer" by Dabomstew        --*/
/*--  Pokemon and any associated names and the like are                     --*/
/*--  trademark and (C) Nintendo 1996-2020.                                 --*/
/*--                                                                        --*/
/*--  The custom code written here is licensed under the terms of the GPL:  --*/
/*--                                                                        --*/
/*--  This program is free software: you can redistribute it and/or modify  --*/
/*--  it under the terms of the GNU General Public License as published by  --*/
/*--  the Free Software Foundation, either version 3 of the License, or     --*/
/*--  (at your option) any later version.                                   --*/
/*--                                                                        --*/
/*--  This program is distributed in the hope that it will be useful,       --*/
/*--  but WITHOUT ANY WARRANTY; without even the implied warranty of        --*/
/*--  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the          --*/
/*--  GNU General Public License for more details.                          --*/
/*--                                                                        --*/
/*--  You should have received a copy of the GNU General Public License     --*/
/*--  along with this program. If not, see <http://www.gnu.org/licenses/>.  --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.GFXFunctions;
import com.uprfvx.romio.MiscTweak;
import com.uprfvx.romio.RomFunctions;
import com.uprfvx.romio.constants.*;
import com.uprfvx.romio.constants.enctaggers.Gen5EncounterAreaTagger;
import com.uprfvx.romio.exceptions.RomIOException;
import com.uprfvx.romio.gamedata.*;
import com.uprfvx.romio.gamedata.basestats.BaseStats;
import com.uprfvx.romio.gamedata.basestats.ShedinjaBaseStats;
import com.uprfvx.romio.graphics.palettes.Palette;
import com.uprfvx.romio.newnds.NARCArchive;
import com.uprfvx.romio.romhandlers.romentries.DSStaticPokemon;
import com.uprfvx.romio.romhandlers.romentries.Gen5RomEntry;
import com.uprfvx.romio.romhandlers.romentries.InFileEntry;
import compressors.DSDecmp;
import filefunctions.IOFunctions;
import text.PPTxtHandler;

import javax.naming.OperationNotSupportedException;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.io.PrintStream;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * {@link RomHandler} for Black, White, Black 2, White 2.
 */
public class Gen5RomHandler extends AbstractDSRomHandler {

    public static class Factory extends RomHandler.Factory {

        @Override
        public Gen5RomHandler create() {
            return new Gen5RomHandler();
        }

        public boolean isLoadable(String filename) {
            return detectNDSRomInner(getROMCodeFromFile(filename), getVersionFromFile(filename));
        }
    }

    private static List<Gen5RomEntry> roms;

    static {
        loadROMInfo();
    }

    private static void loadROMInfo() {
        try {
            roms = Gen5RomEntry.READER.readEntriesFromFile("gen5_offsets.ini");
        } catch (IOException e) {
            throw new RuntimeException("Could not read Rom Entries.", e);
        }
    }

    // This ROM
    private Species[] pokes;
    private final Map<Integer, FormeInfo> formeMappings = new TreeMap<>();
    private final Map<Species, Integer> formeGraphicsIndices = new HashMap<>();
    private final Map<Species, Integer> graphicalFormeCounts = new TreeMap<>(); // temporary until the form rewrite
    private Move[] moves;
    private List<Item> items;
    private Gen5RomEntry romEntry;
    private List<String> abilityNames;
    private List<String> shopNames;
    private boolean loadedWildMapNames;
    private Map<Integer, String> wildMapNames;
    private int hiddenHollowCount = 0;
    private boolean hiddenHollowCounted = false;
    private final List<Integer> originalDoubleTrainers = new ArrayList<>();
    private int pickupItemsTableOffset;
    private TypeTable typeTable;
    private long actualArm9CRC32;
    private Map<Integer, Long> actualOverlayCRC32s;
    private Map<String, Long> actualFileCRC32s;
    // Added for YAO (03/12/2026): Pokemon Boundless Black 2 v1.0.8 (IMWE) expanded Gen 5 profile.
    private boolean boundlessProfile = false;
    private int baseSpeciesLimit = Gen5Constants.pokemonCount;
    private int moveCount = Gen5Constants.moveCount;
    private int[] personalIndexBySlot;
    private final Map<Integer, List<Gen5BoundlessProfile.RawEvolution>> preservedRawEvolutions = new HashMap<>();
    private final Map<Evolution, Gen5BoundlessProfile.RawEvolution> boundlessRawByEvo = new IdentityHashMap<>();
    private final List<Integer> boundlessUnusedMoves = new ArrayList<>();

    private int personalIndexFor(int pokesIndex) {
        if (boundlessProfile && personalIndexBySlot != null && pokesIndex >= 0 && pokesIndex < personalIndexBySlot.length) {
            return personalIndexBySlot[pokesIndex];
        }
        int formeOffset = Gen5Constants.getFormeOffset(romEntry.getRomType());
        return pokesIndex > Gen5Constants.pokemonCount ? pokesIndex + formeOffset : pokesIndex;
    }
    
    private NARCArchive pokeNarc, moveNarc, stringsNarc, storyTextNarc, scriptNarc, shopNarc;

    @Override
    protected int getARM9Offset() {
        return Gen5Constants.arm9Offset;
    }

    @Override
    protected boolean detectNDSRom(String ndsCode, byte version) {
        return detectNDSRomInner(ndsCode, version);
    }

    private static boolean detectNDSRomInner(String ndsCode, byte version) {
        return entryFor(ndsCode, version) != null;
    }

    private static Gen5RomEntry entryFor(String ndsCode, byte version) {
        if (ndsCode == null) {
            return null;
        }

        for (Gen5RomEntry re : roms) {
            if (ndsCode.equals(re.getRomCode()) && re.getVersion() == version) {
                return re;
            }
        }
        return null;
    }

    @Override
    protected void loadedROM(String romCode, byte version) {
        this.romEntry = entryFor(romCode, version);
        this.boundlessProfile = Gen5BoundlessProfile.isBoundlessEntry(romEntry);
        if (boundlessProfile) {
            System.out.println("NDS: Boundless Black 2 profile active"
                    + (Gen5BoundlessProfile.matchesV108Arm9(arm9) ? " (v1.0.8 ARM9 hash confirmed)" : " (IMWE layout)"));
        }
        try {
            stringsNarc = readNARC(romEntry.getFile("TextStrings"));
            storyTextNarc = readNARC(romEntry.getFile("TextStory"));
        } catch (IOException e) {
            throw new RomIOException(e);
        }

        try {
            scriptNarc = readNARC(romEntry.getFile("Scripts"));
        } catch (IOException e) {
            throw new RomIOException(e);
        }
        if (romEntry.getRomType() == Gen5Constants.Type_BW2) {
            try {
                shopNarc = readNARC(romEntry.getFile("ShopItems"));
            } catch (IOException e) {
                throw new RomIOException(e);
            }
        }
        loadItems();
        loadSpeciesStats();
        if (boundlessProfile) {
            Gen5BoundlessProfile.tagBoundlessLegendaries(pokes);
            Gen5BoundlessProfile.linkMegaEvolutions(pokes, items);
        }
        loadMoves();
        loadTrainerClasses();
        loadTrainers();
        if (!boundlessProfile) {
            loadPokemonPalettes();
        }

        abilityNames = getStrings(false, romEntry.getIntValue("AbilityNamesTextOffset"));
        if (romEntry.getRomType() == Gen5Constants.Type_BW) {
            shopNames = Gen5Constants.bw1ShopNames;
        }
        else if (romEntry.getRomType() == Gen5Constants.Type_BW2) {
            shopNames = Gen5Constants.bw2ShopNames;
        }
        
        loadedWildMapNames = false;

        try {
            computeCRC32sForRom();
        } catch (IOException e) {
            throw new RomIOException(e);
        }

        // Do all ARM9 extension here to keep it simple.
        // Some of the extra space is ear-marked for patches, and some for repointing data.
        int patchExtendBy = romEntry.getIntValue("Arm9PatchExtensionSize");
        int repointExtendBy = romEntry.getIntValue("Arm9RepointExtensionSize");
        int extendBy = patchExtendBy + repointExtendBy;
        if (extendBy != 0 && !boundlessProfile) {
            byte[] prefix = RomFunctions.hexToBytes(romEntry.getStringValue("TCMCopyingPrefix"));
            extendARM9(extendBy, repointExtendBy, prefix);
        }
    }

    private void loadItems() {
        items = new ArrayList<>();
        items.add(null);
        List<String> names = getStrings(false, romEntry.getIntValue("ItemNamesTextOffset"));
        for (int i = 1; i < names.size(); i++) {
            items.add(new Item(i, names.get(i)));
        }

        // TODO: would some other system be better here; e.g. something similar to "tagTrainers"
        for (int id : Gen5Constants.bannedItems) {
            if (id < items.size()) {
                items.get(id).setAllowed(false);
            }
        }
        for (int i = ItemIDs.tm01; i <= ItemIDs.tm92; i++) {
            items.get(i).setTM(true);
        }
        for (int i = ItemIDs.tm93; i <= ItemIDs.tm95; i++) {
            items.get(i).setTM(true);
        }
        for (int id : Gen5Constants.getBadItems(romEntry.getRomType())) {
            if (id < items.size()) {
                items.get(id).setBad(true);
            }
        }
        if (boundlessProfile) {
            filterBoundlessItems();
        }
    }

    /**
     * Added (15/12/2026): Cleans Boundless Black 2's expanded item table (id > 638) using ItemData (a/0/2/4)
     * pocket bytes: bans "???" placeholders, Key Items (pocket 2), HMs, and Z-Crystals from all random pools
     * (shops, field items, pickup, held items), and tags extra TMs (pocket 1, MT/TM*) with isTM=true so they
     * only roll in dedicated TM shops and TM ground slots rather than regular secondary item shops.
     */
    private void filterBoundlessItems() {
        NARCArchive itemNarc;
        try {
            itemNarc = readNARC(romEntry.getFile("ItemData"));
        } catch (IOException | RuntimeException e) {
            return;
        }
        for (int id = 1; id < items.size(); id++) {
            Item item = items.get(id);
            if (item == null) continue;
            String rawName = item.getName() == null ? "" : item.getName().trim();
            String lower = rawName.toLowerCase(java.util.Locale.ROOT);
            if (rawName.isEmpty() || rawName.equals("???") || rawName.equals("---") || rawName.equals("--")) {
                item.setAllowed(false);
                continue;
            }
            if (lower.endsWith(" z") || lower.contains("stal z") || lower.contains("ium z")) {
                item.setAllowed(false);
                continue;
            }
            if (id < itemNarc.files.size()) {
                byte[] d = itemNarc.files.get(id);
                if (d != null && d.length >= 10) {
                    int fieldPocket = d[9] & 0x07;
                    if (fieldPocket == 2) {
                        // Key Items pocket (e.g. Piedra Activadora, Carta del Prof. Oak, Traje erudita)
                        item.setAllowed(false);
                    } else if (fieldPocket == 1) {
                        // TMs & HMs pocket
                        if (rawName.startsWith("HM") || rawName.startsWith("MO")) {
                            item.setAllowed(false);
                        } else if (rawName.startsWith("TM") || rawName.startsWith("MT")) {
                            item.setTM(true);
                        }
                    }
                }
            }
        }
    }

    @Override
    public List<Item> getItems() {
        return items;
    }

    @Override
    public void loadSpeciesStats() {
        try {
            pokeNarc = this.readNARC(romEntry.getFile("PokemonStats"));
            formeMappings.clear();
            if (boundlessProfile) {
                List<String> nameList = getStrings(false, romEntry.getIntValue("PokemonNamesTextOffset"));
                baseSpeciesLimit = Math.min(nameList.size() - 1, pokeNarc.files.size() - 1);
                Species[] baseTmp = new Species[baseSpeciesLimit + 1];
                for (int i = 1; i <= baseSpeciesLimit; i++) {
                    if (!Gen5BoundlessProfile.isPlayableBaseSpecies(i, baseSpeciesLimit)) continue;
                    byte[] stats = pokeNarc.files.get(i);
                    if (stats.length < 76) continue;
                    String nm = nameList.get(i);
                    if (nm == null || nm.isBlank() || nm.equals("?????") || nm.equals("-----")) continue;
                    Species sp = new Species(i);
                    loadBasicPokeStats(sp, stats, formeMappings);
                    sp.setName(nm);
                    sp.setGeneration(generationOf(sp));
                    if (GlobalConstants.baseFormesWithFormeSuffixes.containsKey(i)) {
                        sp.setFormeSuffix(GlobalConstants.baseFormesWithFormeSuffixes.get(i));
                    }
                    baseTmp[i] = sp;
                }
                List<Integer> validFormeKeys = new ArrayList<>();
                for (int k : formeMappings.keySet()) {
                    if (k >= 1 && k < pokeNarc.files.size() && pokeNarc.files.get(k).length == 76) {
                        FormeInfo fi = formeMappings.get(k);
                        if (fi != null && fi.baseForme >= 1 && fi.baseForme <= baseSpeciesLimit && baseTmp[fi.baseForme] != null) {
                            validFormeKeys.add(k);
                        }
                    }
                }
                pokes = new Species[baseSpeciesLimit + validFormeKeys.size() + 1];
                personalIndexBySlot = new int[pokes.length];
                for (int i = 1; i <= baseSpeciesLimit; i++) {
                    pokes[i] = baseTmp[i];
                    personalIndexBySlot[i] = i;
                }
                int slot = baseSpeciesLimit + 1;
                for (int k : validFormeKeys) {
                    FormeInfo fi = formeMappings.get(k);
                    Species fsp = new Species(slot);
                    loadBasicPokeStats(fsp, pokeNarc.files.get(k), null);
                    fsp.setName(baseTmp[fi.baseForme].getName());
                    String suf = fi.baseForme <= Gen5Constants.pokemonCount
                            ? Gen5Constants.getFormeSuffixByBaseForme(fi.baseForme, fi.formeNumber)
                            : "-Form" + fi.formeNumber;
                    fsp.setFormeSuffix(suf == null || suf.isEmpty() ? "-Form" + fi.formeNumber : suf);
                    pokes[fi.baseForme].addAltForme(fi.formeNumber, fsp);
                    fsp.setGeneration(generationOf(fsp));
                    pokes[slot] = fsp;
                    personalIndexBySlot[slot] = k;
                    slot++;
                }
                populateEvolutions();
                return;
            }
            baseSpeciesLimit = Gen5Constants.pokemonCount;
            personalIndexBySlot = null;
            String[] pokeNames = readPokemonNames();
            int formeCount = Gen5Constants.getFormeCount(romEntry.getRomType());
            pokes = new Species[Gen5Constants.pokemonCount + formeCount + 1];
            for (int i = 1; i <= Gen5Constants.pokemonCount; i++) {
                pokes[i] = new Species(i);
                loadBasicPokeStats(pokes[i], pokeNarc.files.get(i), formeMappings);
                pokes[i].setName(pokeNames[i]);
                pokes[i].setGeneration(generationOf(pokes[i]));

                if (GlobalConstants.baseFormesWithFormeSuffixes.containsKey(i)) {
                    pokes[i].setFormeSuffix(GlobalConstants.baseFormesWithFormeSuffixes.get(i));
                }
            }

            int i = Gen5Constants.pokemonCount + 1;
            for (int k: formeMappings.keySet()) {
                pokes[i] = new Species(i);
                loadBasicPokeStats(pokes[i], pokeNarc.files.get(k), formeMappings);
                FormeInfo fi = formeMappings.get(k);
                pokes[i].setName(pokeNames[fi.baseForme]);
                pokes[i].setFormeSuffix(Gen5Constants.getFormeSuffixByBaseForme(fi.baseForme, fi.formeNumber));
                pokes[fi.baseForme].addAltForme(fi.formeNumber, pokes[i]);
                if (i == SpeciesIDs.Gen5Formes.keldeoCosmetic1) {
                    pokes[i].setEssentiallyCosmetic();
                }
                pokes[i].setGeneration(generationOf(pokes[i]));
                i = i + 1;
            }
            populateEvolutions();
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    private int generationOf(Species pk) {
        if (!pk.isBaseForme()) {
            return pk.getBaseForme().getGeneration();
        }
        if (pk.getNumber() >= SpeciesIDs.victini) {
            return 5;
        } else if (pk.getNumber() >= SpeciesIDs.turtwig) {
            return 4;
        } else if (pk.getNumber() >= SpeciesIDs.treecko) {
            return 3;
        } else if (pk.getNumber() >= SpeciesIDs.chikorita) {
            return 2;
        }
        return 1;
    }

    @Override
    public void loadMoves() {
        try {
            moveNarc = this.readNARC(romEntry.getFile("MoveData"));
            boundlessUnusedMoves.clear();
            moveCount = boundlessProfile ? moveNarc.files.size() - 1 : Gen5Constants.moveCount;
            moves = new Move[moveCount + 1];
            List<String> moveNames = getStrings(false, romEntry.getIntValue("MoveNamesTextOffset"));
            for (int i = 1; i <= moveCount; i++) {
                byte[] moveData = moveNarc.files.get(i);
                moves[i] = new Move();
                moves[i].name = i < moveNames.size() ? moveNames.get(i) : "-----";
                moves[i].number = i;
                moves[i].internalId = i;
                moves[i].effectIndex = readWord(moveData, 16);
                moves[i].hitratio = (moveData[4] & 0xFF);
                moves[i].power = moveData[3] & 0xFF;
                moves[i].pp = moveData[5] & 0xFF;
                moves[i].type = boundlessProfile
                        ? Gen5BoundlessProfile.typeFromByte(moveData[0])
                        : Gen5Constants.typeTable[moveData[0] & 0xFF];
                if (boundlessProfile && (moves[i].name.equals("-----") || moves[i].name.isBlank()
                        || (moves[i].pp == 0 && moves[i].power == 0 && moves[i].effectIndex == 0))) {
                    boundlessUnusedMoves.add(i);
                }
                moves[i].flinchPercentChance = moveData[15] & 0xFF;
                moves[i].target = moveData[20] & 0xFF;
                moves[i].category = Gen5Constants.moveCategoryIndices[moveData[2] & 0xFF];
                moves[i].priority = moveData[6];
                // Modified from FVX 15/10/2026: YAO move modifier fields.
                moves[i].criticalStage = moveData[14] & 0xFF;
                moves[i].minHits = moveData[7] & 0x0F;
                moves[i].maxHits = (moveData[7] & 0xFF) >> 4;
                if (i == MoveIDs.toxic) {
                    toxicInflictCount = moveData[11] & 0xFF;
                } else if (i == MoveIDs.poisonSting) {
                    poisonInflictCount = moveData[11] & 0xFF;
                }

                int critStages = moveData[14] & 0xFF;
                if (critStages == 6) {
                    moves[i].criticalChance = CriticalChance.GUARANTEED;
                } else if (critStages > 0) {
                    moves[i].criticalChance = CriticalChance.INCREASED;
                }

                int internalStatusType = readWord(moveData, 8);
                int flags = IOFunctions.readFullInt(moveData, 32);
                moves[i].makesContact = (flags & 0x001) != 0;
                moves[i].isChargeMove = (flags & 0x002) != 0;
                moves[i].isRechargeMove = (flags & 0x004) != 0;
                moves[i].isPunchMove = (flags & 0x080) != 0;
                moves[i].isSoundMove = (flags & 0x100) != 0;
                moves[i].isTrapMove = (moves[i].effectIndex == Gen5Constants.trappingEffect || internalStatusType == 8);
                int qualities = moveData[1];
                int recoilOrAbsorbPercent = moveData[18];
                if (qualities == Gen5Constants.damageAbsorbQuality) {
                    moves[i].absorbPercent = recoilOrAbsorbPercent;
                } else {
                    moves[i].recoilPercent = -recoilOrAbsorbPercent;
                }

                if (i == MoveIDs.swift) {
                    perfectAccuracy = (int)moves[i].hitratio;
                }

                // Modified from FVX (16/12/2026): read native minHits/maxHits nibbles first so Gen 6-9 multi-hit
                // moves in expanded hacks (e.g. Tachyon Cutter 50x2=100, Dragon Darts 50x2=100, Population Bomb
                // 20x10=200) are scored by their true total effective power.
                if (moves[i].maxHits > 1) {
                    int minH = Math.max(1, moves[i].minHits);
                    int maxH = moves[i].maxHits;
                    if (minH == 2 && maxH == 5) {
                        moves[i].hitCount = 19 / 6.0;
                    } else if (minH == maxH) {
                        moves[i].hitCount = minH;
                    } else {
                        moves[i].hitCount = (minH + maxH) / 2.0;
                    }
                } else if (GlobalConstants.normalMultihitMoves.contains(i)) {
                    moves[i].hitCount = 19 / 6.0;
                } else if (GlobalConstants.doubleHitMoves.contains(i)) {
                    moves[i].hitCount = 2;
                } else if (i == MoveIDs.tripleKick) {
                    moves[i].hitCount = 2.71; // this assumes the first hit lands
                }

                switch (qualities) {
                    case Gen5Constants.noDamageStatChangeQuality:
                    case Gen5Constants.noDamageStatusAndStatChangeQuality:
                        // All Allies or Self
                        if (moves[i].target == 6 || moves[i].target == 7) {
                            moves[i].statChangeMoveType = StatChangeMoveType.NO_DAMAGE_USER;
                        } else {
                            moves[i].statChangeMoveType = StatChangeMoveType.NO_DAMAGE_TARGET;
                        }
                        break;
                    case Gen5Constants.damageTargetDebuffQuality:
                        moves[i].statChangeMoveType = StatChangeMoveType.DAMAGE_TARGET;
                        break;
                    case Gen5Constants.damageUserBuffQuality:
                        moves[i].statChangeMoveType = StatChangeMoveType.DAMAGE_USER;
                        break;
                    default:
                        moves[i].statChangeMoveType = StatChangeMoveType.NONE_OR_UNKNOWN;
                        break;
                }

                for (int statChange = 0; statChange < 3; statChange++) {
                    moves[i].statChanges[statChange].type = StatChangeType.values()[moveData[21 + statChange]];
                    moves[i].statChanges[statChange].stages = moveData[24 + statChange];
                    moves[i].statChanges[statChange].percentChance = moveData[27 + statChange];
                }

                // Exclude status types that aren't in the StatusType enum.
                if (internalStatusType < 7) {
                    moves[i].statusType = StatusType.values()[internalStatusType];
                    if (moves[i].statusType == StatusType.POISON && (i == MoveIDs.toxic || i == MoveIDs.poisonFang)) {
                        moves[i].statusType = StatusType.TOXIC_POISON;
                    }
                    moves[i].statusPercentChance = moveData[10] & 0xFF;
                    if (moves[i].number == MoveIDs.chatter) {
                        moves[i].statusPercentChance = 1.0;
                    }
                    switch (qualities) {
                        case Gen5Constants.noDamageStatusQuality:
                        case Gen5Constants.noDamageStatusAndStatChangeQuality:
                            moves[i].statusMoveType = StatusMoveType.NO_DAMAGE;
                            break;
                        case Gen5Constants.damageStatusQuality:
                            moves[i].statusMoveType = StatusMoveType.DAMAGE;
                            break;
                    }
                }
            }
            snapshotLoadedMoves(moves); // modified from FVX 15/10/2026: YAO move modifier
        } catch (IOException e) {
            throw new RomIOException(e);
        }

    }

    private void loadBasicPokeStats(Species pkmn, byte[] stats, Map<Integer,FormeInfo> altFormes) {
        if (pkmn.getNumber() == SpeciesIDs.shedinja) {
            pkmn.setBaseStats(new ShedinjaBaseStats(
                stats[Gen5Constants.bsAttackOffset] & 0xFF,
                stats[Gen5Constants.bsDefenseOffset] & 0xFF,
                stats[Gen5Constants.bsSpAtkOffset] & 0xFF,
                stats[Gen5Constants.bsSpDefOffset] & 0xFF,
                stats[Gen5Constants.bsSpeedOffset] & 0xFF
            ));
        } else {
            pkmn.setBaseStats(new BaseStats(
                stats[Gen5Constants.bsHPOffset] & 0xFF,
                stats[Gen5Constants.bsAttackOffset] & 0xFF,
                stats[Gen5Constants.bsDefenseOffset] & 0xFF,
                stats[Gen5Constants.bsSpAtkOffset] & 0xFF,
                stats[Gen5Constants.bsSpDefOffset] & 0xFF,
                stats[Gen5Constants.bsSpeedOffset] & 0xFF
            ));
        }
        // Type
        pkmn.setPrimaryType(boundlessProfile
                ? Gen5BoundlessProfile.typeFromByte(stats[Gen5Constants.bsPrimaryTypeOffset])
                : Gen5Constants.typeTable[stats[Gen5Constants.bsPrimaryTypeOffset] & 0xFF]);
        pkmn.setSecondaryType(boundlessProfile
                ? Gen5BoundlessProfile.typeFromByte(stats[Gen5Constants.bsSecondaryTypeOffset])
                : Gen5Constants.typeTable[stats[Gen5Constants.bsSecondaryTypeOffset] & 0xFF]);
        // Only one type?
        if (pkmn.getSecondaryType(false) == pkmn.getPrimaryType(false)) {
            pkmn.setSecondaryType(null);
        }
        pkmn.setCatchRate(stats[Gen5Constants.bsCatchRateOffset] & 0xFF);
        pkmn.setEVYield(EVYield.fromWord(readWord(stats, Gen5Constants.bsEVYieldOffset)));
        pkmn.setGrowthCurve(ExpCurve.fromByte(stats[Gen5Constants.bsGrowthCurveOffset]));

        if (boundlessProfile) {
            pkmn.setAbility1(Gen5BoundlessProfile.readAbility(stats, 0));
            pkmn.setAbility2(Gen5BoundlessProfile.readAbility(stats, 1));
            pkmn.setAbility3(Gen5BoundlessProfile.readAbility(stats, 2));
        } else {
            pkmn.setAbility1(stats[Gen5Constants.bsAbility1Offset] & 0xFF);
            pkmn.setAbility2(stats[Gen5Constants.bsAbility2Offset] & 0xFF);
            pkmn.setAbility3(stats[Gen5Constants.bsAbility3Offset] & 0xFF);
        }

        // Held Items?
        int hi1 = readWord(stats, Gen5Constants.bsCommonHeldItemOffset);
        int hi2 = readWord(stats, Gen5Constants.bsRareHeldItemOffset);
        Item item1 = hi1 < items.size() ? items.get(hi1) : null;
        Item item2 = hi2 < items.size() ? items.get(hi2) : null;

        if (Objects.equals(item1, item2)) {
            // guaranteed
            pkmn.setGuaranteedHeldItem(item1);
        } else {
            pkmn.setCommonHeldItem(item1);
            pkmn.setRareHeldItem(item2);
            int hi3 = readWord(stats, Gen5Constants.bsDarkGrassHeldItemOffset);
            Item dgItem = hi3 < items.size() ? items.get(hi3) : null;
            pkmn.setDarkGrassHeldItem(dgItem);
        }

        pkmn.setGenderRatio(stats[Gen5Constants.bsGenderRatioOffset] & 0xFF);

        BreedingInfo bi = new BreedingInfo(
                EggGroup.fromID(stats[Gen5Constants.bsPrimaryEggGroupOffset] & 0xFF),
                EggGroup.fromID(stats[Gen5Constants.bsSecondaryEggGroupOffset] & 0xFF),
                stats[Gen5Constants.bsEggCyclesOffset] & 0xFF
        );
        pkmn.setBreedingInfo(bi);

        int formeCount = stats[Gen5Constants.bsFormeCountOffset] & 0xFF;
        if (formeCount > 1 && altFormes != null) {
            graphicalFormeCounts.put(pkmn, formeCount);
            formeGraphicsIndices.put(pkmn, romEntry.getIntValue("FormeGraphicsOffset") + readWord(stats, Gen5Constants.bsFormeSpriteOffset));
            int firstFormeOffset = readWord(stats, Gen5Constants.bsFormeOffset);
            if (firstFormeOffset != 0) {
                for (int i = 1; i < formeCount; i++) {
                    altFormes.put(firstFormeOffset + i - 1,new FormeInfo(pkmn.getNumber(),i)); // Assumes that formes are in memory in the same order as their numbers
                }
            } else {
                if (pkmn.getNumber() <= SpeciesIDs.genesect) {
                    boolean ignore = Gen5Constants.ignoreTrueCosmeticFormes.contains(pkmn.getNumber());
                    for (int i = 0; i < formeCount; i++) {
                        pkmn.addCosmeticAltForme(i + 1);
                        if (ignore) {
                            pkmn.setIgnoreCosmeticAltForme(i + 1);
                        }
                    }

                }
            }
        }
    }

    private String[] readPokemonNames() {
        String[] pokeNames = new String[Gen5Constants.pokemonCount + 1];
        List<String> nameList = getStrings(false, romEntry.getIntValue("PokemonNamesTextOffset"));
        for (int i = 1; i <= Gen5Constants.pokemonCount; i++) {
            pokeNames[i] = nameList.get(i);
        }
        return pokeNames;
    }

    @Override
    protected void prepareSaveRom() {
        super.prepareSaveRom();
        try {
            writeNARC(romEntry.getFile("TextStrings"), stringsNarc);
            writeNARC(romEntry.getFile("TextStory"), storyTextNarc);
        } catch (IOException e) {
            throw new RomIOException(e);
        }

        try {
            writeNARC(romEntry.getFile("Scripts"), scriptNarc);
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    // Modified from FVX 15/10/2026: YAO move modifier (Phase 14).
    private int toxicInflictCount = -1;
    private int poisonInflictCount = -1;

    @Override
    public MoveEditCapabilities getMoveEditCapabilities() {
        return MoveDataEditEncoder.gen5PlusCapabilities(5);
    }

    @Override
    public List<String> checkMoveEdits() {
        List<String> warnings = new ArrayList<>();
        for (int i = 1; i <= moveCount && i < moves.length; i++) {
            byte[] data = moveNarc.files.get(i).clone();
            data[3] = (byte) MoveDataEditEncoder.powerByte(moves[i], loadedMoveSnapshot(i), warnings);
            data[5] = (byte) MoveDataEditEncoder.ppByte(moves[i], loadedMoveSnapshot(i), warnings);
            MoveDataEditEncoder.safeEncodeGen5Plus(moves[i], loadedMoveSnapshot(i), data,
                    toxicInflictCount, poisonInflictCount, warnings);
        }
        return warnings;
    }

    @Override
    public void saveMoves() {
        List<String> moveEditWarnings = new ArrayList<>(); // modified from FVX 15/10/2026
        List<String> moveNames = getStrings(false, romEntry.getIntValue("MoveNamesTextOffset"));
        for (int i = 1; i <= moveCount; i++) {
            byte[] data = moveNarc.files.get(i);
            String newMoveName = moves[i].name;
            if (i < moveNames.size()) {
                moveNames.set(i, newMoveName);
            }
            data[2] = Gen5Constants.moveCategoryToByte(moves[i].category);
            data[3] = (byte) MoveDataEditEncoder.powerByte(moves[i], loadedMoveSnapshot(i), moveEditWarnings);
            data[0] = boundlessProfile
                    ? Gen5BoundlessProfile.typeToByte(moves[i].type)
                    : Gen5Constants.typeToByte(moves[i].type);
            int hitratio = (int) Math.round(moves[i].hitratio);
            if (hitratio < 0) {
                hitratio = 0;
            }
            if (hitratio > 101) {
                hitratio = 100;
            }
            data[4] = (byte) hitratio;
            data[5] = (byte) MoveDataEditEncoder.ppByte(moves[i], loadedMoveSnapshot(i), moveEditWarnings);
            // Modified from FVX 15/10/2026: YAO move modifier, write the other edited fields.
            MoveDataEditEncoder.safeEncodeGen5Plus(moves[i], loadedMoveSnapshot(i), data,
                    toxicInflictCount, poisonInflictCount, moveEditWarnings);
        }
        lastMoveSaveWarnings = moveEditWarnings;
        MoveDataEditEncoder.printWarnings(moveEditWarnings);
        // Update pre-composed battle messages with new move names
        List<String> battleMsgs = getStrings(false, romEntry.getIntValue("BattleMoveNamesTextOffset"));
        List<String> oldMoveNames = getStrings(false, romEntry.getIntValue("MoveNamesTextOffset"));
        for (int i = 1; i <= moveCount && i < oldMoveNames.size(); i++) {
            String oldName = oldMoveNames.get(i);
            String newName = moves[i].name;
            int base = i * 3;
            for (int j = 0; j < 3; j++) {
                if (base + j < battleMsgs.size()) {
                    battleMsgs.set(base + j, battleMsgs.get(base + j).replace(oldName, newName));
                }
            }
        }
        setStrings(false, romEntry.getIntValue("MoveNamesTextOffset"), moveNames);
        setStrings(false, romEntry.getIntValue("BattleMoveNamesTextOffset"), battleMsgs);

        try {
            this.writeNARC(romEntry.getFile("MoveData"), moveNarc);
        } catch (IOException e) {
            throw new RomIOException(e);
        }

    }

    @Override
    public void saveSpeciesStats() {
        List<String> nameList = getStrings(false, romEntry.getIntValue("PokemonNamesTextOffset"));

        for (int i = 1; i < pokes.length; i++) {
            if (pokes[i] == null) continue;
            int narcIdx = personalIndexFor(i);
            saveBasicPokeStats(pokes[i], pokeNarc.files.get(narcIdx));
            if (i <= baseSpeciesLimit && i < nameList.size()) {
                nameList.set(i, pokes[i].getName());
            }
        }

        setStrings(false, romEntry.getIntValue("PokemonNamesTextOffset"), nameList);

        try {
            this.writeNARC(romEntry.getFile("PokemonStats"), pokeNarc);
        } catch (IOException e) {
            throw new RomIOException(e);
        }

        writeEvolutions();
    }

    private void saveBasicPokeStats(Species pkmn, byte[] stats) {
        BaseStats bs = pkmn.getBaseStats();
        stats[Gen5Constants.bsHPOffset] = (byte) bs.getHp();
        stats[Gen5Constants.bsAttackOffset] = (byte) bs.getAttack();
        stats[Gen5Constants.bsDefenseOffset] = (byte) bs.getDefense();
        stats[Gen5Constants.bsSpeedOffset] = (byte) bs.getSpeed();
        stats[Gen5Constants.bsSpAtkOffset] = (byte) bs.getSpatk();
        stats[Gen5Constants.bsSpDefOffset] = (byte) bs.getSpdef();
        stats[Gen5Constants.bsPrimaryTypeOffset] = boundlessProfile
                ? Gen5BoundlessProfile.typeToByte(pkmn.getPrimaryType(false))
                : Gen5Constants.typeToByte(pkmn.getPrimaryType(false));
        if (pkmn.getSecondaryType(false) == null) {
            stats[Gen5Constants.bsSecondaryTypeOffset] = stats[Gen5Constants.bsPrimaryTypeOffset];
        } else {
            stats[Gen5Constants.bsSecondaryTypeOffset] = boundlessProfile
                    ? Gen5BoundlessProfile.typeToByte(pkmn.getSecondaryType(false))
                    : Gen5Constants.typeToByte(pkmn.getSecondaryType(false));
        }
        stats[Gen5Constants.bsCatchRateOffset] = (byte) pkmn.getCatchRate();
        writeWord(stats, Gen5Constants.bsEVYieldOffset, pkmn.getEVYield().toWord());
        stats[Gen5Constants.bsGrowthCurveOffset] = pkmn.getGrowthCurve().toByte();

        if (boundlessProfile) {
            Gen5BoundlessProfile.writeAbilities(stats, pkmn.getAbility1(), pkmn.getAbility2(), pkmn.getAbility3());
        } else {
            stats[Gen5Constants.bsAbility1Offset] = (byte) pkmn.getAbility1();
            stats[Gen5Constants.bsAbility2Offset] = (byte) pkmn.getAbility2();
            stats[Gen5Constants.bsAbility3Offset] = (byte) pkmn.getAbility3();
        }

        // Held items
        if (pkmn.getGuaranteedHeldItem() != null) {
            writeWord(stats, Gen5Constants.bsCommonHeldItemOffset, pkmn.getGuaranteedHeldItem().getId());
            writeWord(stats, Gen5Constants.bsRareHeldItemOffset, pkmn.getGuaranteedHeldItem().getId());
            writeWord(stats, Gen5Constants.bsDarkGrassHeldItemOffset, 0);
        } else {
            writeWord(stats, Gen5Constants.bsCommonHeldItemOffset,
                    pkmn.getCommonHeldItem() == null ? 0 : pkmn.getCommonHeldItem().getId());
            writeWord(stats, Gen5Constants.bsRareHeldItemOffset,
                    pkmn.getRareHeldItem() == null ? 0 : pkmn.getRareHeldItem().getId());
            writeWord(stats, Gen5Constants.bsDarkGrassHeldItemOffset,
                    pkmn.getDarkGrassHeldItem() == null ? 0 : pkmn.getDarkGrassHeldItem().getId());
        }

        BreedingInfo bi = pkmn.getBreedingInfo();
        stats[Gen5Constants.bsPrimaryEggGroupOffset] = (byte) bi.getPrimaryEggGroup().toID();
        byte secondaryEggGroupByte = (byte) (bi.getSecondaryEggGroup() == null ? bi.getPrimaryEggGroup().toID()
                : bi.getSecondaryEggGroup().toID());
        stats[Gen5Constants.bsSecondaryEggGroupOffset] = secondaryEggGroupByte;
        stats[Gen5Constants.bsEggCyclesOffset] = (byte) bi.getEggCycles();
    }

    @Override
    public List<Species> getSpecies() {
        return Arrays.asList(pokes).subList(0, baseSpeciesLimit + 1);
    }

    @Override
    public List<Species> getSpeciesInclFormes() {
        return Arrays.asList(pokes);
    }

	@Override
	public SpeciesSet getAltFormes() {
		return new SpeciesSet(Arrays.asList(pokes).subList(baseSpeciesLimit + 1, pokes.length));
	}

	@Override
	public SpeciesSet getIrregularFormes() {
		if (boundlessProfile) {
			return new SpeciesSet();
		}
		return Gen5Constants.getIrregularFormes(romEntry.getRomType())
				.stream().map(i -> pokes[i])
				.collect(Collectors.toCollection(SpeciesSet::new));
	}

    @Override
    public boolean hasFunctionalFormes() {
        return true;
    }

    @Override
    public List<Species> getStarters() {
        NARCArchive scriptNARC = scriptNarc;
        List<Species> starters = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            InFileEntry[] thisStarter = romEntry.getOffsetArrayEntry("StarterOffsets" + (i + 1));
            int spId = readWord(scriptNARC.files.get(thisStarter[0].getFile()), thisStarter[0].getOffset());
            if (spId <= 0 || spId >= pokes.length || pokes[spId] == null) {
                return List.of();
            }
            starters.add(pokes[spId]);
        }
        return starters;
    }

    @Override
    public boolean setStarters(List<Species> newStarters) {
        if (newStarters.size() != 3) {
            return false;
        }

        // Fix up starter offsets
        try {
            NARCArchive scriptNARC = scriptNarc;
            for (int i = 0; i < 3; i++) {
                int starter = newStarters.get(i).getNumber();
                InFileEntry[] thisStarter = romEntry.getOffsetArrayEntry("StarterOffsets" + (i + 1));
                for (InFileEntry entry : thisStarter) {
                    writeWord(scriptNARC.files.get(entry.getFile()), entry.getOffset(), starter);
                }
            }
            // GIVE ME BACK MY PURRLOIN
            // Modified from FVX (13/12/2026): do not overwrite Boundless Black 2's custom starter script 854.
            if (romEntry.getRomType() == Gen5Constants.Type_BW2 && !boundlessProfile) {
                byte[] newScript = Gen5Constants.bw2NewStarterScript;
                byte[] oldFile = scriptNARC.files.get(romEntry.getIntValue("PokedexGivenFileOffset"));
                byte[] newFile = new byte[oldFile.length + newScript.length];
                int offset = find(oldFile, Gen5Constants.bw2StarterScriptMagic);
                if (offset > 0) {
                    System.arraycopy(oldFile, 0, newFile, 0, oldFile.length);
                    System.arraycopy(newScript, 0, newFile, oldFile.length, newScript.length);
                    if (romEntry.getRomCode().charAt(3) == 'J') {
                        newFile[oldFile.length + 0x6] -= 4;
                    }
                    newFile[offset++] = 0x1E;
                    newFile[offset++] = 0x0;
                    writeRelativePointer(newFile, offset, oldFile.length);
                    scriptNARC.files.set(romEntry.getIntValue("PokedexGivenFileOffset"), newFile);
                }
            } else if (romEntry.getRomType() == Gen5Constants.Type_BW) {
                byte[] newScript = Gen5Constants.bw1NewStarterScript;

                byte[] oldFile = scriptNARC.files.get(romEntry.getIntValue("PokedexGivenFileOffset"));
                byte[] newFile = new byte[oldFile.length + newScript.length];
                int offset = find(oldFile, Gen5Constants.bw1StarterScriptMagic);
                if (offset > 0) {
                    System.arraycopy(oldFile, 0, newFile, 0, oldFile.length);
                    System.arraycopy(newScript, 0, newFile, oldFile.length, newScript.length);
                    if (romEntry.getRomCode().charAt(3) == 'J') {
                        newFile[oldFile.length + 0x4] -= 4;
                        newFile[oldFile.length + 0x8] -= 4;
                    }
                    newFile[offset++] = 0x04;
                    newFile[offset++] = 0x0;
                    writeRelativePointer(newFile, offset, oldFile.length);
                    scriptNARC.files.set(romEntry.getIntValue("PokedexGivenFileOffset"), newFile);
                }
            }

            // Starter sprites
            // Modified from FVX (13/12/2026): Boundless Black 2 shifts PokemonGraphics indices for Gen 8-9 species.
            if (!boundlessProfile) {
                NARCArchive starterNARC = this.readNARC(romEntry.getFile("StarterGraphics"));
                NARCArchive pokespritesNARC = this.readNARC(romEntry.getFile("PokemonGraphics"));
                replaceStarterFiles(starterNARC, pokespritesNARC, 0, newStarters.get(0).getNumber());
                replaceStarterFiles(starterNARC, pokespritesNARC, 1, newStarters.get(1).getNumber());
                replaceStarterFiles(starterNARC, pokespritesNARC, 2, newStarters.get(2).getNumber());
                writeNARC(romEntry.getFile("StarterGraphics"), starterNARC);
            }

            // Starter cries
            byte[] starterCryOverlay = this.readOverlay(romEntry.getIntValue("StarterCryOvlNumber"));
            String starterCryTablePrefix = romEntry.getStringValue("StarterCryTablePrefix");
            int offset = find(starterCryOverlay, starterCryTablePrefix);
            if (offset > 0) {
                offset += starterCryTablePrefix.length() / 2; // because it was a prefix
                for (Species newStarter : newStarters) {
                    writeWord(starterCryOverlay, offset, newStarter.getNumber());
                    offset += 2;
                }
                this.writeOverlay(romEntry.getIntValue("StarterCryOvlNumber"), starterCryOverlay);
            }
        } catch (IOException  ex) {
            throw new RomIOException(ex);
        }
        // Fix text depending on version
        String starterText = romEntry.getStoryText("Starter");
        if (romEntry.getRomType() == Gen5Constants.Type_BW) {
            String cherenText1 = romEntry.getStoryText("Cheren1");
            String cherenText2 = romEntry.getStoryText("Cheren2");

            List<String> yourHouseStrings = getStrings(true, romEntry.getIntValue("StarterLocationTextOffset"));
            if (!starterText.isEmpty()) {
                for (int i = 0; i < 3; i++) {
                    Species starter = newStarters.get(i);
                    yourHouseStrings.set(Gen5Constants.bw1StarterTextOffset - i, String.format(starterText,
                            starter.getPrimaryType(false).camelCase(), starter.getName()));
                }
            }

            if (!cherenText1.isEmpty()) {
                yourHouseStrings.set(Gen5Constants.bw1CherenText1Offset, cherenText1);
            }
            if (!cherenText2.isEmpty()) {
                yourHouseStrings.set(Gen5Constants.bw1CherenText2Offset, cherenText2);
            }

            setStrings(true, romEntry.getIntValue("StarterLocationTextOffset"), yourHouseStrings);
        } else {
            String rivalText = romEntry.getStoryText("Rival");

            List<String> starterTownStrings = getStrings(true, romEntry.getIntValue("StarterLocationTextOffset"));
            if (!starterText.isEmpty()) {
                for (int i = 0; i < 3; i++) {
                    Species starter = newStarters.get(i);
                    starterTownStrings.set(Gen5Constants.bw2StarterTextOffset - i, String.format(starterText,
                                    starter.getPrimaryType(false).camelCase(), starter.getName()));
                }
            }
            if (!rivalText.isEmpty()) {
                starterTownStrings.set(Gen5Constants.bw2RivalTextOffset, rivalText);
            }
            setStrings(true, romEntry.getIntValue("StarterLocationTextOffset"), starterTownStrings);
        }
        return true;
    }

    @Override
    public boolean hasStarterAltFormes() {
        return false;
    }

    @Override
    public int starterCount() {
        return 3;
    }

    @Override
    public boolean supportsStarterHeldItems() {
        return false;
    }

    @Override
    public List<Item> getStarterHeldItems() {
        // do nothing
        return new ArrayList<>();
    }

    @Override
    public void setStarterHeldItems(List<Item> items) {
        // do nothing
    }

    private void replaceStarterFiles(NARCArchive starterNARC, NARCArchive pokespritesNARC, int starterIndex,
            int pokeNumber) {
        starterNARC.files.set(starterIndex * 2, pokespritesNARC.files.get(pokeNumber * 20 + 18));
        // Get the picture...
        byte[] compressedPic = pokespritesNARC.files.get(pokeNumber * 20);
        // Decompress it with JavaDSDecmp
        byte[] uncompressedPic = DSDecmp.Decompress(compressedPic);
        starterNARC.files.set(12 + starterIndex, uncompressedPic);
    }

    @Override
    public List<Move> getMoves() {
        return Arrays.asList(moves);
    }

    @Override
    public List<EncounterArea> getEncounters(boolean useTimeOfDay) {
        if (!loadedWildMapNames) {
            loadWildMapNames();
        }
        try {
            NARCArchive encounterNARC = readNARC(romEntry.getFile("WildPokemon"));
            List<EncounterArea> encounterAreas = new ArrayList<>();
            int idx = -1;
            for (byte[] entry : encounterNARC.files) {
                idx++;
                if (entry.length > Gen5Constants.perSeasonEncounterDataLength && useTimeOfDay) {
                    for (int i = 0; i < 4; i++) {
                        int before = encounterAreas.size();
                        processEncounterEntry(encounterAreas, entry, i * Gen5Constants.perSeasonEncounterDataLength, idx);
                        // Modified for YAO (12/10/2026): remember the season, the HTML guide shows it
                        for (int a = before; a < encounterAreas.size(); a++) {
                            encounterAreas.get(a).setSeason(i);
                        }
                    }
                } else {
                    processEncounterEntry(encounterAreas, entry, 0, idx);
                }
            }

            if (!boundlessProfile) {
                new Gen5EncounterAreaTagger().tag(encounterAreas, romEntry.getRomType(), useTimeOfDay);
            }
            encounterAreas.forEach(this::banAltFormesIfNeeded);

            return encounterAreas;
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    private void processEncounterEntry(List<EncounterArea> encounterAreas, byte[] entry, int startOffset, int idx) {

        if (!wildMapNames.containsKey(idx)) {
            wildMapNames.put(idx, "? Unknown ?");
        }
        String mapName = wildMapNames.get(idx);

        int[] amounts = Gen5Constants.encountersOfEachType;

        int offset = 8;
        for (int i = 0; i < 7; i++) {
            int rate = entry[startOffset + i] & 0xFF;
            if (rate != 0) {
                List<Encounter> encounters = readEncounters(entry, startOffset + offset, amounts[i]);
                EncounterArea area = new EncounterArea(encounters);
                area.setRate(rate);
                area.setIdentifiers(mapName + " " + Gen5Constants.encounterTypeNames[i], idx,
                        Gen5Constants.encounterTypeValues[i]);
                encounterAreas.add(area);
            }
            offset += amounts[i] * 4;
        }

    }

    private List<Encounter> readEncounters(byte[] data, int offset, int number) {
        List<Encounter> encounters = new ArrayList<>();
        for (int i = 0; i < number; i++) {
            int speciesID = readWord(data, offset + i * 4) & 0x7FF;
            int forme = readWord(data, offset + i * 4) >> 11;
            int level = data[offset + 2 + i * 4] & 0xFF;
            int maxLevel = data[offset + 3 + i * 4] & 0xFF;
            Species pk = pokes[speciesID];
            // In Black 2, there is one (1) faulty encounter for Corphish "forme 1",
            // (probably because of Basculin data right next to it, it also has forme 1 only in Black 2).
            // In any case we don't want that GameFreak typo to crash the Randomizer,
            // so we ignore forme setting for Corphish.
            if (forme == 30 || forme == 31 || speciesID == SpeciesIDs.corphish) {
                forme = 0;
            }
            Encounter enc = new Encounter(pk, level);
            SpeciesHolder sh = enc.getSpeciesHolder();
            sh.setAltFormeAllowed();
            sh.setFormeNumber(forme);
            enc.setMaxLevel(maxLevel);
            encounters.add(enc);
        }
        return encounters;
    }

    @Override
    public List<EncounterArea> getSortedEncounters(boolean useTimeOfDay) {
        List<String> locationTagsTraverseOrder = Gen5Constants.getLocationTagsTraverseOrder(getROMType());
        return getEncounters(useTimeOfDay).stream()
                .sorted(Comparator.comparingInt(a -> a.getLocationTag() == null ? Integer.MAX_VALUE : locationTagsTraverseOrder.indexOf(a.getLocationTag())))
                .collect(Collectors.toList());
    }

    @Override
    public void setEncounters(boolean useTimeOfDay, List<EncounterArea> encounterAreas) {
        try {
            NARCArchive encounterNARC = readNARC(romEntry.getFile("WildPokemon"));
            Iterator<EncounterArea> areaIterator = encounterAreas.iterator();
            for (byte[] entry : encounterNARC.files) {
                writeEncounterEntry(areaIterator, entry, 0);
                if (entry.length > 232) {
                    if (useTimeOfDay) {
                        for (int i = 1; i < 4; i++) {
                            writeEncounterEntry(areaIterator, entry, i * 232);
                        }
                    } else {
                        // copy for other 3 seasons
                        System.arraycopy(entry, 0, entry, 232, 232);
                        System.arraycopy(entry, 0, entry, 464, 232);
                        System.arraycopy(entry, 0, entry, 696, 232);
                    }
                }
            }

            // Save
            writeNARC(romEntry.getFile("WildPokemon"), encounterNARC);

            this.updatePokedexAreaData(encounterNARC);

            // Habitat List
            // disabled: habitat list changes cause a crash if too many entries for now.
//            if (romEntry.getRomType() == Gen5Constants.Type_BW2) {
//                 NARCArchive habitatNARC = readNARC(romEntry.getFile("HabitatList"));
//                 for (int i = 0; i < habitatNARC.files.size(); i++) {
//                 byte[] oldEntry = habitatNARC.files.get(i);
//                 int[] encounterFiles = habitatListEntries[i];
//                 Map<Pokemon, byte[]> pokemonHere = new TreeMap<Pokemon, byte[]>();
//                 for (int encFile : encounterFiles) {
//                 byte[] encEntry = encounterNARC.files.get(encFile);
//                 if (encEntry.length > 232) {
//                 for (int s = 0; s < 4; s++) {
//                 addHabitats(encEntry, s * 232, pokemonHere, s);
//                 }
//                 } else {
//                 for (int s = 0; s < 4; s++) {
//                 addHabitats(encEntry, 0, pokemonHere, s);
//                 }
//                 }
//                 }
//                 // Make the new file
//                 byte[] habitatEntry = new byte[10 + pokemonHere.size() * 28];
//                 System.arraycopy(oldEntry, 0, habitatEntry, 0, 10);
//                 habitatEntry[8] = (byte) pokemonHere.size();
//                 // 28-byte entries for each pokemon
//                 int num = -1;
//                 for (Pokemon pkmn : pokemonHere.keySet()) {
//                 num++;
//                 writeWord(habitatEntry, 10 + num * 28, pkmn.getNumber());
//                 byte[] slots = pokemonHere.get(pkmn);
//                 System.arraycopy(slots, 0, habitatEntry, 12 + num * 28,
//                 12);
//                 }
//                 // Save
//                 habitatNARC.files.set(i, habitatEntry);
//                 }
//                 // Save habitat
//                 this.writeNARC(romEntry.getFile("HabitatList"),
//                 habitatNARC);
//            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }

    }

    private void updatePokedexAreaData(NARCArchive encounterNARC) throws IOException {
        if (boundlessProfile) {
            return;
        }
        NARCArchive areaNARC = this.readNARC(romEntry.getFile("PokedexAreaData"));
        int areaDataEntryLength = Gen5Constants.getAreaDataEntryLength(romEntry.getRomType());
        int encounterAreaCount = Gen5Constants.getEncounterAreaCount(romEntry.getRomType());
        List<byte[]> newFiles = new ArrayList<>();
        for (int i = 0; i < Gen5Constants.pokemonCount; i++) {
            byte[] nf = new byte[areaDataEntryLength];
            newFiles.add(nf);
        }
        // Get data now
        for (int i = 0; i < encounterNARC.files.size(); i++) {
            byte[] encEntry = encounterNARC.files.get(i);
            if (encEntry.length > Gen5Constants.perSeasonEncounterDataLength) {
                for (int season = 0; season < 4; season++) {
                    updateAreaDataFromEncounterEntry(encEntry, season * Gen5Constants.perSeasonEncounterDataLength, newFiles, season, i);
                }
            } else {
                for (int season = 0; season < 4; season++) {
                    updateAreaDataFromEncounterEntry(encEntry, 0, newFiles, season, i);
                }
            }
        }
        // Now update unobtainables, check for seasonal-dependent entries, & save
        for (int i = 0; i < Gen5Constants.pokemonCount; i++) {
            byte[] file = newFiles.get(i);
            for (int season = 0; season < 4; season++) {
                boolean unobtainable = true;
                for (int enc = 0; enc < encounterAreaCount; enc++) {
                    if (file[season * (encounterAreaCount + 1) + enc + 2] != 0) {
                        unobtainable = false;
                        break;
                    }
                }
                if (unobtainable) {
                    file[season * (encounterAreaCount + 1) + 1] = 1;
                }
            }
            boolean seasonalDependent = false;
            for (int enc = 0; enc < encounterAreaCount; enc++) {
                byte springEnc = file[enc + 2];
                byte summerEnc = file[(encounterAreaCount + 1) + enc + 2];
                byte autumnEnc = file[2 * (encounterAreaCount + 1) + enc + 2];
                byte winterEnc = file[3 * (encounterAreaCount + 1) + enc + 2];
                boolean allSeasonsAreTheSame = springEnc == summerEnc && springEnc == autumnEnc && springEnc == winterEnc;
                if (!allSeasonsAreTheSame) {
                    seasonalDependent = true;
                    break;
                }
            }
            if (!seasonalDependent) {
                file[0] = 1;
            }
            areaNARC.files.set(i, file);
        }
        // Save
        this.writeNARC(romEntry.getFile("PokedexAreaData"), areaNARC);
    }

    private void updateAreaDataFromEncounterEntry(byte[] entry, int startOffset, List<byte[]> areaData, int season, int fileNumber) {
        int[] amounts = Gen5Constants.encountersOfEachType;
        int encounterAreaCount = Gen5Constants.getEncounterAreaCount(romEntry.getRomType());
        int[] wildFileToAreaMap = Gen5Constants.getWildFileToAreaMap(romEntry.getRomType());

        int offset = 8;
        for (int i = 0; i < 7; i++) {
            int rate = entry[startOffset + i] & 0xFF;
            if (rate != 0) {
                for (int e = 0; e < amounts[i]; e++) {
                    Species pkmn = pokes[((entry[startOffset + offset + e * 4] & 0xFF) + ((entry[startOffset + offset
                            + 1 + e * 4] & 0x03) << 8))];
                    byte[] pokeFile = areaData.get(pkmn.getBaseNumber() - 1);
                    int areaIndex = wildFileToAreaMap[fileNumber];
                    // Route 4?
                    if (romEntry.getRomType() == Gen5Constants.Type_BW2 && areaIndex == Gen5Constants.bw2Route4AreaIndex) {
                        if ((fileNumber == Gen5Constants.b2Route4EncounterFile && romEntry.getRomCode().charAt(2) == 'D')
                                || (fileNumber == Gen5Constants.w2Route4EncounterFile && romEntry.getRomCode().charAt(2) == 'E')) {
                            areaIndex = -1; // wrong version
                        }
                    }
                    // Victory Road?
                    if (romEntry.getRomType() == Gen5Constants.Type_BW2 && areaIndex == Gen5Constants.bw2VictoryRoadAreaIndex) {
                        if (romEntry.getRomCode().charAt(2) == 'D') {
                            // White 2
                            if (fileNumber == Gen5Constants.b2VRExclusiveRoom1
                                    || fileNumber == Gen5Constants.b2VRExclusiveRoom2) {
                                areaIndex = -1; // wrong version
                            }
                        } else {
                            // Black 2
                            if (fileNumber == Gen5Constants.w2VRExclusiveRoom1
                                    || fileNumber == Gen5Constants.w2VRExclusiveRoom2) {
                                areaIndex = -1; // wrong version
                            }
                        }
                    }
                    // Reversal Mountain?
                    if (romEntry.getRomType() == Gen5Constants.Type_BW2 && areaIndex == Gen5Constants.bw2ReversalMountainAreaIndex) {
                        if (romEntry.getRomCode().charAt(2) == 'D') {
                            // White 2
                            if (fileNumber >= Gen5Constants.b2ReversalMountainStart
                                    && fileNumber <= Gen5Constants.b2ReversalMountainEnd) {
                                areaIndex = -1; // wrong version
                            }
                        } else {
                            // Black 2
                            if (fileNumber >= Gen5Constants.w2ReversalMountainStart
                                    && fileNumber <= Gen5Constants.w2ReversalMountainEnd) {
                                areaIndex = -1; // wrong version
                            }
                        }
                    }
                    // Skip stuff that isn't on the map or is wrong version
                    if (areaIndex != -1) {
                        pokeFile[season * (encounterAreaCount + 1) + 2 + areaIndex] |= (byte) (1 << i);
                    }
                }
            }
            offset += amounts[i] * 4;
        }
    }

    @SuppressWarnings("unused")
    private void addHabitats(byte[] entry, int startOffset, Map<Species, byte[]> pokemonHere, int season) {
        int[] amounts = Gen5Constants.encountersOfEachType;
        int[] type = Gen5Constants.habitatClassificationOfEachType;

        int offset = 8;
        for (int i = 0; i < 7; i++) {
            int rate = entry[startOffset + i] & 0xFF;
            if (rate != 0) {
                for (int e = 0; e < amounts[i]; e++) {
                    Species pkmn = pokes[((entry[startOffset + offset + e * 4] & 0xFF) + ((entry[startOffset + offset
                            + 1 + e * 4] & 0x03) << 8))];
                    if (pokemonHere.containsKey(pkmn)) {
                        pokemonHere.get(pkmn)[type[i] + season * 3] = 1;
                    } else {
                        byte[] locs = new byte[12];
                        locs[type[i] + season * 3] = 1;
                        pokemonHere.put(pkmn, locs);
                    }
                }
            }
            offset += amounts[i] * 4;
        }
    }

    private void writeEncounterEntry(Iterator<EncounterArea> areaIterator, byte[] entry, int startOffset) {
        int[] amounts = Gen5Constants.encountersOfEachType;

        int offset = 8;
        for (int i = 0; i < 7; i++) {
            int rate = entry[startOffset + i] & 0xFF;
            if (rate != 0) {
                Iterator<Encounter> encounterIterator = areaIterator.next().iterator();
                for (int j = 0; j < amounts[i]; j++) {
                    Encounter enc = encounterIterator.next();
                    int speciesAndFormeData = (enc.getSpeciesHolder().getFormeNumber() << 11)
                            + enc.getSpecies().getBaseNumber();
                    writeWord(entry, startOffset + offset + j * 4, speciesAndFormeData);
                    entry[startOffset + offset + j * 4 + 2] = (byte) enc.getLevel();
                    entry[startOffset + offset + j * 4 + 3] = (byte) enc.getMaxLevel();
                }
            }
            offset += amounts[i] * 4;
        }
    }

    @Override
    public Map<Integer, List<TrainerLocation>> getTrainerLocations() {
        if (!trainerLocations.isEmpty()) return trainerLocations;
        try {
            byte[] headers = readNARC(romEntry.getFile("MapTableFile")).files.getFirst();
            // modified from FVX (19/10/2026): native overworld archives differ between BW and BW2.
            NARCArchive events = readNARC(romEntry.getRomType() == Gen5Constants.Type_BW2 ? "a/1/2/6" : "a/1/2/5");
            List<String> names = getStrings(false, romEntry.getIntValue("MapNamesTextOffset"));
            for (int map = 0; (map + 1) * 48 <= headers.length; map++) {
                int event = readWord(headers, map * 48 + 22);
                int name = headers[map * 48 + 26] & 255;
                if (event >= events.files.size() || name >= names.size()) continue;
                for (int trainer : TrainerLocationReader.ds5Objects(events.files.get(event), trainers.size())) {
                    addTrainerLocation(trainer, map, names.get(name), null);
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("Trainer locations: could not read some map events: " + e.getMessage());
        }
        return trainerLocations;
    }

    private void loadWildMapNames() {
        try {
            wildMapNames = new HashMap<>();
            byte[] mapHeaderData = this.readNARC(romEntry.getFile("MapTableFile")).files.getFirst();
            int numMapHeaders = mapHeaderData.length / 48;
            List<String> allMapNames = getStrings(false, romEntry.getIntValue("MapNamesTextOffset"));
            for (int map = 0; map < numMapHeaders; map++) {
                int baseOffset = map * 48;
                int mapNameIndex = mapHeaderData[baseOffset + 26] & 0xFF;
                String mapName = allMapNames.get(mapNameIndex);
                if (romEntry.getRomType() == Gen5Constants.Type_BW2) {
                    int wildSet = mapHeaderData[baseOffset + 20] & 0xFF;
                    if (wildSet != 255) {
                        wildMapNames.put(wildSet, mapName);
                    }
                } else {
                    int wildSet = readWord(mapHeaderData, baseOffset + 20);
                    if (wildSet != 65535) {
                        wildMapNames.put(wildSet, mapName);
                    }
                }
            }
            loadedWildMapNames = true;
        } catch (IOException e) {
            throw new RomIOException(e);
        }

    }

    @Override
    public void loadTrainerClasses() {
        trainerClasses.clear();

        List<String> names = getStrings(false, romEntry.getIntValue("TrainerClassesTextOffset"));
        if (romEntry.getRomType() == Gen5Constants.Type_BW2) {
            names.addAll(getStrings(false, romEntry.getIntValue("PWTTrainerClassesTextOffset")));
        }

        for (int i = 0; i < names.size(); i++) {
            TrainerClass tc = new TrainerClass(i, names.get(i));
            trainerClasses.add(tc);
        }
    }

    @Override
    public void saveTrainerClasses() {
        List<String> names = trainerClasses.stream().map(TrainerClass::getName).collect(Collectors.toList());
        if (romEntry.getRomType() == Gen5Constants.Type_BW2) {
            int normalClassCount = getStrings(false, romEntry.getIntValue("TrainerClassesTextOffset")).size();
            setStrings(false, romEntry.getIntValue("TrainerClassesTextOffset"),
                    names.subList(0, normalClassCount));
            setStrings(false, romEntry.getIntValue("PWTTrainerClassesTextOffset"),
                    names.subList(normalClassCount, names.size()));
        } else {
            setStrings(false, romEntry.getIntValue("TrainerClassesTextOffset"), names);
        }
    }

    @Override
    public void loadTrainers() {
        trainers.clear();
        trainerLocations.clear();
        try {
            NARCArchive trs = readNARC(romEntry.getFile("TrainerData"));
            NARCArchive trpokes = readNARC(romEntry.getFile("TrainerPokemon"));
            int trainernum = trs.files.size();
            List<String> tnames = loadTrainerNames();
            for (int i = 1; i < trainernum; i++) {
                // Trainer entries are 20 bytes
                // Team flags; 1 byte; 0x01 = custom moves, 0x02 = held item
                // Class; 1 byte
                // Battle Mode; 1 byte; 0=single, 1=double, 2=triple, 3=rotation
                // Number of pokemon in team; 1 byte
                // Items; 2 bytes each, 4 item slots
                // AI Flags; 2 byte
                // 2 bytes not used
                // Healer; 1 byte; 0x01 means they will heal player's pokes after defeat.
                // Victory Money; 1 byte; The money given out after defeat =
                //         4 * this value * highest level poke in party
                // Victory Item; 2 bytes; The item given out after defeat (e.g. berries)
                byte[] trainer = trs.files.get(i);
                byte[] trpoke = trpokes.files.get(i);
                Trainer tr = new Trainer();
                tr.setIndex(i);
                if (boundlessProfile && trainer.length < 16) {
                    tr.setTrainerclass(trainerClasses.get(0));
                    tr.setName(i - 1 < tnames.size() ? tnames.get(i - 1) : ("Trainer " + i));
                    trainers.add(tr);
                    continue;
                }
                // Added for YAO (13/10/2026): the 4 battle item slots.
                int[] battleItems = new int[4];
                for (int slot = 0; slot < 4; slot++) {
                    battleItems[slot] = trainer.length >= 4 + slot * 2 + 2 ? readWord(trainer, 4 + slot * 2) : 0;
                }
                tr.setBattleItems(battleItems);
                boolean readMovesets = (trainer[0] & 1) != 0;
                boolean readItems = (trainer[0] & 2) != 0;
                int clsIdx = trainer[1] & 0xFF;
                TrainerClass tc = clsIdx < trainerClasses.size() ? trainerClasses.get(clsIdx) : trainerClasses.get(0);
                // Added for YAO (17/12/2026): decode Gen 5 [PK][MN] ligature for display without mutating ROM class table.
                if (tc.getName().contains("\\[PK]\\[MN]")) {
                    tc = new TrainerClass(tc.getID(), tc.getName().replace("\\[PK]\\[MN]", "Pokémon"));
                }
                tr.setTrainerclass(tc);
                int numPokes = trainer[3] & 0xFF;
                int monSize = 8 + (readItems ? 2 : 0) + (readMovesets ? 8 : 0);
                if (boundlessProfile && trpoke.length < numPokes * monSize) {
                    numPokes = trpoke.length / monSize;
                }
                int pokeOffs = 0;
                tr.setName(i - 1 < tnames.size() ? tnames.get(i - 1) : ("Trainer " + i));
                int battleType = trainer[2] & 0xFF;
                switch (battleType) {
                    case 0:
                        tr.getCurrBattleStyle().setStyle(BattleStyle.Style.SINGLE_BATTLE);
                        break;
                    case 1:
                        tr.getCurrBattleStyle().setStyle(BattleStyle.Style.DOUBLE_BATTLE);
                        originalDoubleTrainers.add(i);
                        break;
                    case 2:
                        tr.getCurrBattleStyle().setStyle(BattleStyle.Style.TRIPLE_BATTLE);
                        break;
                    case 3:
                        tr.getCurrBattleStyle().setStyle(BattleStyle.Style.ROTATION_BATTLE);
                        break;
                }
                for (int poke = 0; poke < numPokes; poke++) {
                    // Structure is
                    // IV SB LV LV SP SP FRM FRM
                    // (HI HI)
                    // (M1 M1 M2 M2 M3 M3 M4 M4)
                    // where SB = 0 0 Ab Ab 0 0 Fm Ml
                    // IV is a "difficulty" level between 0 and 255 to represent 0 to 31 IVs.
                    //     These IVs affect all attributes. For the vanilla games, the
                    //     vast majority of trainers have 0 IVs; Elite Four members will
                    //     have 30 IVs.
                    // Ab Ab = ability number, 0 for random
                    // Fm = 1 for forced female
                    // Ml = 1 for forced male
                    // There's also a trainer flag to force gender, but
                    // this allows fixed teams with mixed genders.

                    int difficulty = trpoke[pokeOffs] & 0xFF;
                    int level = readWord(trpoke, pokeOffs + 2);
                    int species = readWord(trpoke, pokeOffs + 4);
                    int formnum = readWord(trpoke, pokeOffs + 6);
                    Species trSpecies = species >= 0 && species < pokes.length ? pokes[species] : null;
                    if (trSpecies == null) {
                        pokeOffs += 8 + (readItems ? 2 : 0) + (readMovesets ? 8 : 0);
                        continue;
                    }
                    TrainerPokemon tpk = new TrainerPokemon(trSpecies, level);
                    tpk.setIVs((difficulty) * 31 / 255);
                    int abilityAndFlag = trpoke[pokeOffs + 1];
                    tpk.setAbilitySlot((abilityAndFlag >>> 4) & 0xF);
                    tpk.setForcedGenderFlag((abilityAndFlag & 0xF));
                    SpeciesHolder sh = tpk.getSpeciesHolder();
                    sh.setAltFormeAllowed();
                    sh.setFormeNumber(formnum);
                    pokeOffs += 8;
                    if (readItems) {
                        int itemId = readWord(trpoke, pokeOffs);
                        tpk.setHeldItem(itemId < items.size() ? items.get(itemId) : null);
                        pokeOffs += 2;
                    }
                    if (readMovesets) {
                        for (int move = 0; move < 4; move++) {
                            tpk.getMoves()[move] = readWord(trpoke, pokeOffs + (move*2));
                        }
                        pokeOffs += 8;
                    }
                    tr.getPokemon().add(tpk);
                }
                trainers.add(tr);
            }
            if (romEntry.getRomType() == Gen5Constants.Type_BW) {
                Gen5Constants.tagTrainersBW(trainers);
                Gen5Constants.setMultiBattleStatusBW(trainers);
                Gen5Constants.setForcedRivalStarterPositionsBW(trainers);
            } else {
                if (!boundlessProfile && !romEntry.getFile("DriftveilPokemon").isEmpty()) {
                    NARCArchive driftveil = this.readNARC(romEntry.getFile("DriftveilPokemon"));
                    int currentFile = 1;
                    for (int trno = 0; trno < 17; trno++) {
                        Trainer tr = new Trainer();
                        tr.setIndex(trainers.size() + 1);
                        int nameAndClassIndex = Gen5Constants.bw2DriftveilTrainerOffsets.get(trno);
                        tr.setTrainerclass(trainerClasses.get(Gen5Constants.normalTrainerClassLength + nameAndClassIndex));
                        tr.setName(tnames.get(Gen5Constants.normalTrainerNameLength + nameAndClassIndex));
                        tr.setRequiresUniqueHeldItems(true);
                        int pokemonNum = 6;
                        if (trno < 2) {
                            pokemonNum = 3;
                        }
                        for (int poke = 0; poke < pokemonNum; poke++) {
                            byte[] pkmndata = driftveil.files.get(currentFile);
                            int species = readWord(pkmndata, 0);
                            TrainerPokemon tpk = new TrainerPokemon(pokes[species], 25);
                            tpk.setIVs(31);
                            tpk.setHeldItem(items.get(readWord(pkmndata, 12)));
                            for (int move = 0; move < 4; move++) {
                                tpk.getMoves()[move] = readWord(pkmndata, 2 + (move*2));
                            }
                            tr.getPokemon().add(tpk);
                            currentFile++;
                        }
                        trainers.add(tr);
                    }
                }
                boolean isBlack2 = romEntry.getRomCode().startsWith("IRE");
                Gen5Constants.tagTrainersBW2(trainers);
                if (boundlessProfile) {
                    tagBoundlessCustomTrainers(trainers);
                }
                Gen5Constants.setMultiBattleStatusBW2(trainers, isBlack2);
                Gen5Constants.setForcedRivalStarterPositionsBW2(trainers);
            }
        } catch (IOException ex) {
            throw new RomIOException(ex);
        }
    }

    /**
     * Added for YAO (17/12/2026): Boundless Black 2 adds custom story rivals and bosses past vanilla
     * BW2 index 813 (e.g. Xana, Benigno, Trovato in Aspertia/early routes, Lt. Surge, Valeria).
     * Tag them so the guide, boss filters, and trainer moveset progression recognize them.
     */
    private void tagBoundlessCustomTrainers(List<Trainer> trainers) {
        for (Trainer tr : trainers) {
            if (tr.getIndex() <= 813 || tr.getTag() != null || tr.getPokemon().isEmpty()) {
                continue;
            }
            String name = tr.getName() == null ? "" : tr.getName().toLowerCase(java.util.Locale.ROOT);
            String cls = tr.getTrainerclass() == null ? "" : tr.getTrainerclass().getName().toLowerCase(java.util.Locale.ROOT);
            // Added 18/12/2026: Boundless Black 2 Kalos trio (Benigno/Trovato/Xana outside Aspertia Gym)
            // and Kimono Girls are back-to-back no-heal gauntlets; tag them so GauntletRules protects them.
            if (name.contains("xana") || name.contains("shauna")) {
                tr.setTag("RIVAL-GAUNTLET-KALOS-FINAL");
            } else if (name.contains("benigno") || name.contains("tierno")
                    || name.contains("trovato") || name.contains("trevor")) {
                tr.setTag("RIVAL-GAUNTLET-KALOS");
            } else if (cls.contains("chica kimono") || name.contains("sakura") || name.contains("umeko")
                    || name.contains("komomo") || name.contains("satsuki") || name.contains("tamao")) {
                tr.setTag("KIMONO");
            } else if (tr.getIndex() == 1237 || tr.getIndex() == 1238 || tr.getIndex() == 1239 || tr.getIndex() == 1242) {
                tr.setTag("ELITE-JOHTO");
            } else if (tr.getIndex() == 1243) {
                tr.setTag("CHAMPION-JOHTO");
            } else if (name.contains("serena") || name.contains("kalm") || name.contains("calem")
                    || name.contains("blasco") || name.contains("wally")
                    || name.contains("matís") || name.contains("hugh")
                    || name.contains("bel") || name.contains("bianca")
                    || name.contains("acromo") || name.contains("colress")
                    || name.contains("gladio") || name.contains("gladion")
                    || name.contains("plata") || name.contains("silver")
                    || name.contains("lira") || name.contains("lyra")
                    || name.contains("lucho") || name.contains("liza")
                    || name.contains("eusine") || name.equals("a. z.")
                    || name.equals("n") || name.contains("barry") || name.contains("hop")
                    || name.contains("marnie") || name.contains("bede")
                    || name.contains("aura") || name.contains("maya") || name.contains("león")) {
                tr.setTag("RIVAL-BOUNDLESS");
            } else if (cls.contains("líder") || cls.contains("leader") || cls.contains("teniente")
                    || cls.contains("alto mando") || cls.contains("elite")
                    || cls.contains("campeón") || cls.contains("campeona") || cls.contains("champion")
                    || cls.contains("jefe") || cls.contains("boss")
                    || cls.contains("comandante") || cls.contains("commander")
                    || cls.contains("admin") || cls.contains("sabio") || cls.contains("sage")
                    || cls.contains("chica kimono") || cls.contains("erico") || cls.contains("junco")
                    || cls.contains("inverna")
                    || name.contains("cintia") || name.contains("cynthia")
                    || name.contains("rojo") || name.equals("red") || name.contains("azul") || name.equals("blue")
                    || name.contains("mananti") || name.contains("erico") || name.contains("guzmán")
                    || name.contains("francine") || name.contains("samina") || name.contains("helio")
                    || name.contains("junco") || name.contains("misty") || name.contains("dianta")
                    || name.contains("cathy") || name.contains("lionel") || name.contains("e-nigma")
                    || name.contains("melia") || name.contains("begonia") || name.contains("protón")
                    || name.contains("lysson") || name.contains("mento") || name.contains("koga")
                    || name.contains("bruno") || name.contains("pippa") || name.contains("sakura")
                    || name.contains("umeko") || name.contains("komomo") || name.contains("satsuki")
                    || name.contains("tamao")
                    || (tr.pokemonHaveItems() && tr.pokemonHaveCustomMoves() && tr.getPokemon().size() >= 5)) {
                tr.setTag("LEADER");
            }
        }
    }

    private List<String> loadTrainerNames() {
        List<String> tnames = getStrings(false, romEntry.getIntValue("TrainerNamesTextOffset"));
        tnames.removeFirst(); // blank one
        if (romEntry.getRomType() == Gen5Constants.Type_BW2) {
            List<String> pwtNames = getStrings(false, romEntry.getIntValue("PWTTrainerNamesTextOffset"));
            tnames.addAll(pwtNames);
        }
        return tnames;
    }

    @Override
    public List<Integer> getMainPlaythroughTrainers() {
        if (romEntry.getRomType() == Gen5Constants.Type_BW) { // BW1
            return Gen5Constants.bw1MainPlaythroughTrainers;
        }
        else if (romEntry.getRomType() == Gen5Constants.Type_BW2) { // BW2
            if (boundlessProfile && trainers != null) {
                List<Integer> list = new ArrayList<>(Gen5Constants.bw2MainPlaythroughTrainers);
                for (Trainer tr : trainers) {
                    if (tr.getIndex() > 813 && tr.getTag() != null && !tr.getPokemon().isEmpty()
                            && !list.contains(tr.getIndex())) {
                        list.add(tr.getIndex());
                    }
                }
                return list;
            }
            return Gen5Constants.bw2MainPlaythroughTrainers;
        }
        else {
            return Gen5Constants.emptyPlaythroughTrainers;
        }
    }

    @Override
    public List<Integer> getEliteFourTrainers(boolean isChallengeMode) {
        if (isChallengeMode) {
            return Arrays.stream(romEntry.getArrayValue("ChallengeModeEliteFourIndices")).boxed().collect(Collectors.toList());
        } else {
            return Arrays.stream(romEntry.getArrayValue("EliteFourIndices")).boxed().collect(Collectors.toList());
        }
    }

    @Override
    public Map<String, Type> getGymAndEliteTypeThemes() {
        if(romEntry.getRomType() == Gen5Constants.Type_BW) {
            //This won't test correctly with TestRomHandler, but logically, it should be here.
            //(Another reason to split GameHandler off of RomHandler.)

            Map<String, Type> themes = new HashMap<>(Gen5Constants.gymAndEliteThemesBW);
            if(isTypeTriangleChanged()) {
                List<Type> triangle = getStarterTypeTriangle();
                themes.put("GYM1", triangle.get(0));
                themes.put("GYM9", triangle.get(1));
                themes.put("GYM10", triangle.get(2));
            }
            return themes;
        } else {
            return Gen5Constants.gymAndEliteThemesBW2;
        }
    }

    @Override
    public Set<Item> getEvolutionItems() {
        return itemIdsToSet(Gen5Constants.evolutionItems);
    }

    @Override
    public void saveTrainers() {
        Iterator<Trainer> allTrainers = trainers.iterator();
        try {
            NARCArchive trs = this.readNARC(romEntry.getFile("TrainerData"));
            NARCArchive trpokes = boundlessProfile
                    ? this.readNARC(romEntry.getFile("TrainerPokemon"))
                    : new NARCArchive();
            // Get current movesets in case we need to reset them for certain
            // trainer mons.
            Map<Integer, List<MoveLearnt>> movesets = this.getMovesLearnt();
            if (!boundlessProfile) {
                // empty entry
                trpokes.files.add(new byte[] { 0, 0, 0, 0, 0, 0, 0, 0 });
            }
            int trainernum = trs.files.size();
            for (int i = 1; i < trainernum; i++) {
                byte[] trainer = trs.files.get(i);
                Trainer tr = allTrainers.next();
                if (boundlessProfile && trainer.length < 16) {
                    continue;
                }
                // preserve original poketype for held item & moves
                trainer[0] = (byte) tr.getPoketype();
                // Added for YAO (13/10/2026): write the 4 battle item slots back.
                if (tr.getBattleItems() != null) {
                    for (int slot = 0; slot < 4; slot++) {
                        writeWord(trainer, 4 + slot * 2, tr.getBattleItems()[slot]);
                    }
                }
                int numPokes = tr.getPokemon().size();
                trainer[3] = (byte) numPokes;

                if (tr.isForcedDoubleBattle()) {
                    switch (tr.getCurrBattleStyle().getStyle()) {
                        case SINGLE_BATTLE:
                            if (trainer[2] != 0) {
                                trainer[2] = 0;
                                trainer[12] &= 0x7F; // convert AI back to single battles
                            }
                            break;
                        case DOUBLE_BATTLE:
                            if (trainer[2] != 1) {
                                trainer[2] = 1;
                                trainer[12] |= 0x80; // Flag that needs to be set for trainers not to attack their own pokes
                            }
                            break;
                        case TRIPLE_BATTLE:
                            if (trainer[2] != 2) {
                                trainer[2] = 2;
                                trainer[12] |= 0x80; // Flag that needs to be set for trainers not to attack their own pokes
                            }
                            break;
                        case ROTATION_BATTLE:
                            if (trainer[2] != 3) {
                                trainer[2] = 3;
                                trainer[12] |= 0x7F; // Rotation Battles use Single Battle Logic
                            }
                            break;
                    }
                }

                int bytesNeeded = 8 * numPokes;
                if (tr.pokemonHaveCustomMoves()) {
                    bytesNeeded += 8 * numPokes;
                }
                if (tr.pokemonHaveItems()) {
                    bytesNeeded += 2 * numPokes;
                }
                byte[] trpoke = new byte[bytesNeeded];
                int pokeOffs = 0;
                Iterator<TrainerPokemon> tpokes = tr.getPokemon().iterator();
                for (int poke = 0; poke < numPokes; poke++) {
                    TrainerPokemon tp = tpokes.next();
                    // Add 1 to offset integer division truncation
                    int difficulty = Math.min(255, 1 + (tp.getIVs() * 255) / 31);
                    byte abilityAndFlag = (byte)((tp.getAbilitySlot() << 4) | tp.getForcedGenderFlag());
                    writeWord(trpoke, pokeOffs, difficulty | abilityAndFlag << 8);
                    writeWord(trpoke, pokeOffs + 2, tp.getLevel());
                    writeWord(trpoke, pokeOffs + 4, tp.getSpecies().getBaseNumber());
                    writeWord(trpoke, pokeOffs + 6, tp.getSpeciesHolder().getFormeNumber());
                    // no form info, so no byte 6/7
                    pokeOffs += 8;
                    if (tr.pokemonHaveItems()) {
                        int itemId = tp.getHeldItem() == null ? 0 : tp.getHeldItem().getId();
                        writeWord(trpoke, pokeOffs, itemId);
                        pokeOffs += 2;
                    }
                    if (tr.pokemonHaveCustomMoves()) {
                        if (tp.isResetMoves()) {
                            int[] pokeMoves = getMovesAtLevel(tp.getSpecies(), movesets, tp.getLevel());
                            for (int m = 0; m < 4; m++) {
                                writeWord(trpoke, pokeOffs + m * 2, pokeMoves[m]);
                            }
                        } else {
                            writeWord(trpoke, pokeOffs, tp.getMoves()[0]);
                            writeWord(trpoke, pokeOffs + 2, tp.getMoves()[1]);
                            writeWord(trpoke, pokeOffs + 4, tp.getMoves()[2]);
                            writeWord(trpoke, pokeOffs + 6, tp.getMoves()[3]);
                        }
                        pokeOffs += 8;
                    }
                }
                if (boundlessProfile) {
                    trpokes.files.set(i, trpoke);
                } else {
                    trpokes.files.add(trpoke);
                }
            }
            this.writeNARC(romEntry.getFile("TrainerData"), trs);
            this.writeNARC(romEntry.getFile("TrainerPokemon"), trpokes);

            // Deal with PWT
            if (!boundlessProfile && romEntry.getRomType() == Gen5Constants.Type_BW2 && !romEntry.getFile("DriftveilPokemon").isEmpty()) {
                NARCArchive driftveil = this.readNARC(romEntry.getFile("DriftveilPokemon"));
                int currentFile = 1;
                for (int trno = 0; trno < 17; trno++) {
                    Trainer tr = allTrainers.next();
                    Iterator<TrainerPokemon> tpks = tr.getPokemon().iterator();
                    int pokemonNum = 6;
                    if (trno < 2) {
                        pokemonNum = 3;
                    }
                    for (int poke = 0; poke < pokemonNum; poke++) {
                        byte[] pkmndata = driftveil.files.get(currentFile);
                        TrainerPokemon tp = tpks.next();
                        // pokemon and held item
                        writeWord(pkmndata, 0, tp.getSpecies().getBaseForme().getNumber());
                        int itemId = tp.getHeldItem() == null ? 0 : tp.getHeldItem().getId();
                        writeWord(pkmndata, 12, itemId);
                        // handle moves
                        if (tp.isResetMoves()) {
                            int[] pokeMoves = getMovesAtLevel(tp.getSpecies().getBaseForme(), movesets, tp.getLevel());
                            for (int m = 0; m < 4; m++) {
                                writeWord(pkmndata, 2 + m * 2, pokeMoves[m]);
                            }
                        } else {
                            writeWord(pkmndata, 2, tp.getMoves()[0]);
                            writeWord(pkmndata, 4, tp.getMoves()[1]);
                            writeWord(pkmndata, 6, tp.getMoves()[2]);
                            writeWord(pkmndata, 8, tp.getMoves()[3]);
                        }
                        currentFile++;
                    }
                }
                this.writeNARC(romEntry.getFile("DriftveilPokemon"), driftveil);
            }
        } catch (IOException ex) {
            throw new RomIOException(ex);
        }

        saveTrainerNames();
    }

    private void saveTrainerNames() {
        List<String> tNames = trainers.stream().map(Trainer::getName).collect(Collectors.toList());
        List<String> oldTNames = getStrings(false, romEntry.getIntValue("TrainerNamesTextOffset"));
        tNames.addFirst(oldTNames.getFirst()); // restore 0-entry

        if (romEntry.getRomType() == Gen5Constants.Type_BW2) {
            int normalTrainerCount = getStrings(false, romEntry.getIntValue("TrainerNamesTextOffset")).size();
            setStrings(false, romEntry.getIntValue("TrainerNamesTextOffset"),
                    tNames.subList(0, normalTrainerCount));

            // Only a subset of the PWT trainer names get used for Trainer objects, and not simply the first ones.
            List<String> pwtNames = tNames.subList(normalTrainerCount, tNames.size());
            List<String> internalPWTNames = getStrings(false, romEntry.getIntValue("PWTTrainerNamesTextOffset"));
            for (int i = 0; i < pwtNames.size(); i++) {
                int internalIndex = Gen5Constants.bw2DriftveilTrainerOffsets.get(i);
                internalPWTNames.set(internalIndex, pwtNames.get(i));
            }
            setStrings(false, romEntry.getIntValue("PWTTrainerNamesTextOffset"), internalPWTNames);
        } else {
            setStrings(false, romEntry.getIntValue("TrainerNamesTextOffset"), tNames);
        }

        // Mugshot names are stored separately. Use the above list to write them too.
        List<String> mnames = getStrings(false, romEntry.getIntValue("TrainerMugshotsTextOffset"));
        Map<Integer, Integer> mugshotMap = Gen5Constants.getMugshotTrainerMap(getROMType());
        for (Map.Entry<Integer, Integer> entry : mugshotMap.entrySet()) {
            mnames.set(entry.getKey(), tNames.get(entry.getValue()));
        }
        setStrings(false, romEntry.getIntValue("TrainerMugshotsTextOffset"), mnames);
    }

    @Override
    public void makeDoubleBattleModePossible() {
        try {
            NARCArchive trainerTextBoxes = readNARC(romEntry.getFile("TrainerTextBoxes"));
            byte[] data = trainerTextBoxes.files.getFirst();
            for (int i = 0; i < data.length; i += 4) {
                int trainerIndex = readWord(data, i);
                if (originalDoubleTrainers.contains(trainerIndex)) {
                    int textBoxIndex = readWord(data, i+2);
                    if (textBoxIndex == 3) {
                        writeWord(data, i+2, 0);
                    } else if (textBoxIndex == 5) {
                        writeWord(data, i+2, 2);
                    } else if (textBoxIndex == 6) {
                        writeWord(data, i+2, 0x18);
                    }
                }
            }

            trainerTextBoxes.files.set(0, data);
            writeNARC(romEntry.getFile("TrainerTextBoxes"), trainerTextBoxes);


            try {
                byte[] fieldOverlay = readOverlay(romEntry.getIntValue("FieldOvlNumber"));
                String trainerOverworldTextBoxPrefix = romEntry.getStringValue("TrainerOverworldTextBoxPrefix");
                int offset = find(fieldOverlay, trainerOverworldTextBoxPrefix);
                if (offset > 0) {
                    offset += trainerOverworldTextBoxPrefix.length() / 2; // because it was a prefix
                    // Overwrite text box values for trainer 1 in a doubles pair to use the same as a single trainer
                    fieldOverlay[offset-2] = 0;
                    fieldOverlay[offset] = 2;
                    fieldOverlay[offset+2] = 0x18;
                } else {
                    throw new OperationNotSupportedException("Double Battle Mode not supported for this game");
                }

                String doubleBattleLimitPrefix = romEntry.getStringValue("DoubleBattleLimitPrefix");
                offset = find(fieldOverlay, doubleBattleLimitPrefix);
                if (offset > 0) {
                    offset += trainerOverworldTextBoxPrefix.length() / 2; // because it was a prefix
                    // No limit for doubles trainers, i.e. they will spot you even if you have a single Pokemon
                    writeWord(fieldOverlay, offset, 0x46C0);           // nop
                    writeWord(fieldOverlay, offset+2, 0x46C0);  // nop
                } else {
                    throw new OperationNotSupportedException("Double Battle Mode not supported for this game");
                }

                String doubleBattleGetPointerPrefix = romEntry.getStringValue("DoubleBattleGetPointerPrefix");
                int beqToSingleTrainer = romEntry.getIntValue("BeqToSingleTrainerNumber");
                offset = find(fieldOverlay, doubleBattleGetPointerPrefix);
                if (offset > 0) {
                    offset += trainerOverworldTextBoxPrefix.length() / 2; // because it was a prefix
                    // Move some instructions up
                    writeWord(fieldOverlay, offset + 0x10, readWord(fieldOverlay, offset + 0xE));
                    writeWord(fieldOverlay, offset + 0xE, readWord(fieldOverlay, offset + 0xC));
                    writeWord(fieldOverlay, offset + 0xC, readWord(fieldOverlay, offset + 0xA));
                    // Add a beq and cmp to go to the "single trainer" case if a certain pointer is 0
                    writeWord(fieldOverlay, offset + 0xA, beqToSingleTrainer);
                    writeWord(fieldOverlay, offset + 8, 0x2800);
                } else {
                    throw new OperationNotSupportedException("Double Battle Mode not supported for this game");
                }

                writeOverlay(romEntry.getIntValue("FieldOvlNumber"), fieldOverlay);
            } catch (IOException e) {
                e.printStackTrace();
            }

            String textBoxChoicePrefix = romEntry.getStringValue("TextBoxChoicePrefix");
            int offset = find(arm9,textBoxChoicePrefix);

            if (offset > 0) {
                // Change a branch destination in order to only check the relevant trainer instead of checking
                // every trainer in the game (will result in incorrect text boxes when being spotted by doubles
                // pairs, but this is better than the game freezing for half a second and getting a blank text box)
                offset += textBoxChoicePrefix.length() / 2;
                arm9[offset-4] = 2;
            } else {
                throw new OperationNotSupportedException("Double Battle Mode not supported for this game");
            }

        } catch (IOException ex) {
            throw new RomIOException(ex);
        } catch (OperationNotSupportedException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public Map<Integer, List<MoveLearnt>> getMovesLearnt() {
        Map<Integer, List<MoveLearnt>> movesets = new TreeMap<>();
        try {
            NARCArchive movesLearnt = this.readNARC(romEntry.getFile("PokemonMovesets"));
            for (int i = 1; i < pokes.length; i++) {
                Species pkmn = pokes[i];
                if (pkmn == null) continue;
                int narcIdx = personalIndexFor(i);
                if (narcIdx < 0 || narcIdx >= movesLearnt.files.size()) continue;
                byte[] movedata = movesLearnt.files.get(narcIdx);
                int moveDataLoc = 0;
                List<MoveLearnt> learnt = new ArrayList<>();
                while (moveDataLoc + 4 <= movedata.length
                        && (readWord(movedata, moveDataLoc) != 0xFFFF || readWord(movedata, moveDataLoc + 2) != 0xFFFF)) {
                    int move = readWord(movedata, moveDataLoc);
                    int level = readWord(movedata, moveDataLoc + 2);
                    learnt.add(new MoveLearnt(move, level));
                    moveDataLoc += 4;
                }
                movesets.put(pkmn.getNumber(), learnt);
            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }
        return movesets;
    }

    @Override
    public void setMovesLearnt(Map<Integer, List<MoveLearnt>> movesets) {
        try {
            NARCArchive movesLearnt = readNARC(romEntry.getFile("PokemonMovesets"));
            for (int i = 1; i < pokes.length; i++) {
                Species pkmn = pokes[i];
                if (pkmn == null) continue;
                List<MoveLearnt> learnt = movesets.get(pkmn.getNumber());
                if (learnt == null) continue;
                // Modified from FVX (20/12/2026): Gen 5's in-game learnset loader allocates 25 entries + 1 terminator.
                // Writing > 25 entries overflows the buffer on evolution/level-up and crashes to a black screen.
                if (learnt.size() > 25) {
                    List<MoveLearnt> trimmed = new ArrayList<>(learnt);
                    int lv1Count = 0;
                    for (MoveLearnt ml : trimmed) if (ml.level <= 1) lv1Count++;
                    int toTrim = Math.min(trimmed.size() - 25, Math.max(0, lv1Count - 4));
                    for (int idx = trimmed.size() - 1; idx >= 0 && toTrim > 0; idx--) {
                        if (trimmed.get(idx).level <= 1) {
                            trimmed.remove(idx);
                            toTrim--;
                        }
                    }
                    while (trimmed.size() > 25) {
                        trimmed.remove(trimmed.size() - 1);
                    }
                    learnt = trimmed;
                }
                int sizeNeeded = learnt.size() * 4 + 4;
                byte[] moveset = new byte[sizeNeeded];
                int j = 0;
                for (; j < learnt.size(); j++) {
                    MoveLearnt ml = learnt.get(j);
                    writeWord(moveset, j * 4, ml.move);
                    writeWord(moveset, j * 4 + 2, ml.level);
                }
                writeWord(moveset, j * 4, 0xFFFF);
                writeWord(moveset, j * 4 + 2, 0xFFFF);
                int narcIdx = personalIndexFor(i);
                if (narcIdx >= 0 && narcIdx < movesLearnt.files.size()) {
                    movesLearnt.files.set(narcIdx, moveset);
                }
            }
            // Save
            this.writeNARC(romEntry.getFile("PokemonMovesets"), movesLearnt);
        } catch (IOException e) {
            throw new RomIOException(e);
        }

    }

    @Override
    public Map<Integer, List<Integer>> getEggMoves() {
        Map<Integer, List<Integer>> eggMoves = new TreeMap<>();
        try {
            NARCArchive eggMovesNarc = this.readNARC(romEntry.getFile("EggMoves"));
            int limit = Math.min(baseSpeciesLimit, eggMovesNarc.files.size() - 1);
            for (int i = 1; i <= limit; i++) {
                Species pkmn = pokes[i];
                if (pkmn == null) continue;
                byte[] movedata = eggMovesNarc.files.get(i);
                if (movedata.length < 2) continue;
                int numberOfEggMoves = readWord(movedata, 0);
                List<Integer> moves = new ArrayList<>();
                for (int j = 0; j < numberOfEggMoves && 2 + (j * 2) + 2 <= movedata.length; j++) {
                    int move = readWord(movedata, 2 + (j * 2));
                    moves.add(move);
                }
                eggMoves.put(pkmn.getNumber(), moves);
            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }
        return eggMoves;
    }

    @Override
    public void setEggMoves(Map<Integer, List<Integer>> eggMoves) {
        try {
            NARCArchive eggMovesNarc = this.readNARC(romEntry.getFile("EggMoves"));
            int limit = Math.min(baseSpeciesLimit, eggMovesNarc.files.size() - 1);
            for (int i = 1; i <= limit; i++) {
                Species pkmn = pokes[i];
                if (pkmn == null) continue;
                byte[] movedata = eggMovesNarc.files.get(i);
                List<Integer> moves = eggMoves.get(pkmn.getNumber());
                if (moves == null) continue;
                for (int j = 0; j < moves.size() && 2 + (j * 2) + 2 <= movedata.length; j++) {
                    writeWord(movedata, 2 + (j * 2), moves.get(j));
                }
            }
            // Save
            this.writeNARC(romEntry.getFile("EggMoves"), eggMovesNarc);
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    public static class RoamingPokemon {
        private int[] speciesOverlayOffsets;
        private int[] levelOverlayOffsets;
        private InFileEntry[] speciesScriptOffsets;

        public RoamingPokemon(int[] speciesOverlayOffsets, int[] levelOverlayOffsets, InFileEntry[] speciesScriptOffsets) {
            this.speciesOverlayOffsets = speciesOverlayOffsets;
            this.levelOverlayOffsets = levelOverlayOffsets;
            this.speciesScriptOffsets = speciesScriptOffsets;
        }

        public Species getPokemon(Gen5RomHandler parent) throws IOException {
            byte[] overlay = parent.readOverlay(parent.romEntry.getIntValue("RoamerOvlNumber"));
            int species = parent.readWord(overlay, speciesOverlayOffsets[0]);
            return parent.pokes[species];
        }

        public void setPokemon(Gen5RomHandler parent, NARCArchive scriptNARC, Species pkmn) throws IOException {
            int value = pkmn.getNumber();
            byte[] overlay = parent.readOverlay(parent.romEntry.getIntValue("RoamerOvlNumber"));
            for (int speciesOverlayOffset : speciesOverlayOffsets) {
                parent.writeWord(overlay, speciesOverlayOffset, value);
            }
            parent.writeOverlay(parent.romEntry.getIntValue("RoamerOvlNumber"), overlay);
            for (InFileEntry speciesScriptOffset : speciesScriptOffsets) {
                byte[] file = scriptNARC.files.get(speciesScriptOffset.getFile());
                parent.writeWord(file, speciesScriptOffset.getOffset(), value);
            }
        }

        public int getLevel(Gen5RomHandler parent) throws IOException {
            if (levelOverlayOffsets.length == 0) {
                return 1;
            }
            byte[] overlay = parent.readOverlay(parent.romEntry.getIntValue("RoamerOvlNumber"));
            return overlay[levelOverlayOffsets[0]];
        }

        public void setLevel(Gen5RomHandler parent, int level) throws IOException {
            byte[] overlay = parent.readOverlay(parent.romEntry.getIntValue("RoamerOvlNumber"));
            for (int levelOverlayOffset : levelOverlayOffsets) {
                overlay[levelOverlayOffset] = (byte) level;
            }
            parent.writeOverlay(parent.romEntry.getIntValue("RoamerOvlNumber"), overlay);
        }
    }

    public static class TradeScript {
        private final int fileNum;
        private final int[] requestedOffsets;
        private final int[] givenOffsets;

        public TradeScript(int fileNum, int[] requestedOffsets, int[] givenOffsets) {
            this.fileNum = fileNum;
            this.requestedOffsets = requestedOffsets;
            this.givenOffsets = givenOffsets;
        }

        public void setPokemon(Gen5RomHandler parent, NARCArchive scriptNARC, Species requested, Species given) {
            int req = requested.getNumber();
            int giv = given.getNumber();
            for (int i = 0; i < requestedOffsets.length; i++) {
                byte[] file = scriptNARC.files.get(fileNum);
                parent.writeWord(file, requestedOffsets[i], req);
                parent.writeWord(file, givenOffsets[i], giv);
            }
        }
    }

    @Override
    public boolean hasStaticAltFormes() {
        return false;
    }

    @Override
    public boolean hasMainGameLegendaries() {
        return true;
    }

    @Override
    public List<Integer> getMainGameLegendaries() {
        return Arrays.stream(romEntry.getArrayValue("MainGameLegendaries")).boxed().collect(Collectors.toList());
    }

    @Override
    public List<Integer> getSpecialMusicStatics() {
        return Arrays.stream(romEntry.getArrayValue("SpecialMusicStatics")).boxed().collect(Collectors.toList());
    }

    @Override
    public void applyCorrectStaticMusic(Map<Integer, Integer> specialMusicStaticChanges) {

        try {
            byte[] fieldOverlay = readOverlay(romEntry.getIntValue("FieldOvlNumber"));
            genericIPSPatch(fieldOverlay, "NewIndexToMusicOvlTweak");
            writeOverlay(romEntry.getIntValue("FieldOvlNumber"), fieldOverlay);
        } catch (IOException e) {
            e.printStackTrace();
        }

        // Relies on arm9 already being extended, which it *should* have been in loadedROM
        genericIPSPatch(arm9, "NewIndexToMusicTweak");

        String newIndexToMusicPrefix = romEntry.getStringValue("NewIndexToMusicPrefix");
        int newIndexToMusicPoolOffset = find(arm9, newIndexToMusicPrefix);
        newIndexToMusicPoolOffset += newIndexToMusicPrefix.length() / 2;

        List<Integer> replaced = new ArrayList<>();
        int iMax = -1;

        switch(romEntry.getRomType()) {
            case Gen5Constants.Type_BW:
                for (int oldStatic: specialMusicStaticChanges.keySet()) {
                    int i = newIndexToMusicPoolOffset;
                    int index = readWord(arm9, i);
                    while (index != oldStatic || replaced.contains(i)) {
                        i += 4;
                        index = readWord(arm9, i);
                    }
                    writeWord(arm9, i, specialMusicStaticChanges.get(oldStatic));
                    replaced.add(i);
                    if (i > iMax) iMax = i;
                }
                break;
            case Gen5Constants.Type_BW2:
                for (int oldStatic: specialMusicStaticChanges.keySet()) {
                    int i = newIndexToMusicPoolOffset;
                    int index = readWord(arm9, i);
                    while (index != oldStatic || replaced.contains(i)) {
                        i += 4;
                        index = readWord(arm9, i);
                    }
                    // Special Kyurem-B/W handling
                    if (index > Gen5Constants.pokemonCount) {
                        writeWord(arm9, i - 0xFE, 0);
                        writeWord(arm9, i - 0xFC, 0);
                        writeWord(arm9, i - 0xFA, 0);
                        writeWord(arm9, i - 0xF8, 0x4290);
                    }
                    writeWord(arm9, i, specialMusicStaticChanges.get(oldStatic));
                    replaced.add(i);
                    if (i > iMax) iMax = i;
                }
                break;
        }

        List<Integer> specialMusicStatics = getSpecialMusicStatics();

        for (int i = newIndexToMusicPoolOffset; i <= iMax; i+= 4) {
            if (!replaced.contains(i)) {
                int pkID = readWord(arm9, i);

                // If a Pokemon is a "special music static" but the music hasn't been replaced, leave as is
                // Otherwise zero it out, because the original static encounter doesn't exist
                if (!specialMusicStatics.contains(pkID)) {
                    writeWord(arm9, i, 0);
                }
            }
        }

    }

    @Override
    public boolean hasStaticMusicFix() {
        String tweak = romEntry.getTweakFile("NewIndexToMusicTweak");
        return !boundlessProfile && tweak != null && !tweak.isEmpty();
    }

    @Override
    public List<TotemPokemon> getTotemPokemon() {
        return new ArrayList<>();
    }

    @Override
    public void setTotemPokemon(List<TotemPokemon> totemPokemon) {

    }

    @Override
    public List<StaticEncounter> getStaticPokemon() {
        List<StaticEncounter> sp = new ArrayList<>();
        if (!romEntry.hasStaticPokemonSupport()) {
            return sp;
        }
        int[] staticEggOffsets = romEntry.getArrayValue("StaticEggPokemonOffsets");

        // Regular static encounters
        NARCArchive scriptNARC = scriptNarc;
        for (int i = 0; i < romEntry.getStaticPokemon().size(); i++) {
            int currentOffset = i;
            DSStaticPokemon statP = romEntry.getStaticPokemon().get(i);
            Species basePK = statP.getPokemon(this, scriptNARC);
            int formeNumber = statP.getForme(scriptNARC);
            StaticEncounter se = new StaticEncounter(basePK);
            SpeciesHolder sh = se.getSpeciesHolder();
            sh.setAltFormeAllowed();
            sh.setFormeNumber(formeNumber);
            se.setLevel(statP.getLevel(scriptNARC, 0));
            se.setEgg(Arrays.stream(staticEggOffsets).anyMatch(x-> x == currentOffset));
            se.setKind(detectGen5StaticKind(statP, scriptNARC, se.isEgg()));
            for (int levelEntry = 1; levelEntry < statP.getLevelCount(); levelEntry++) {
                StaticEncounter linkedStatic = new StaticEncounter(basePK);
                SpeciesHolder linkedSH = linkedStatic.getSpeciesHolder();
                linkedSH.setAltFormeAllowed();
                linkedSH.setFormeNumber(formeNumber);
                linkedStatic.setLevel(statP.getLevel(scriptNARC, levelEntry));
                se.getLinkedEncounters().add(linkedStatic);
            }
            sp.add(se);
        }

        // Foongus/Amoongus fake ball encounters
        try {
            NARCArchive mapNARC = readNARC(romEntry.getFile("MapFiles"));
            for (int i = 0; i < romEntry.getStaticPokemonFakeBall().size(); i++) {
                DSStaticPokemon statP = romEntry.getStaticPokemonFakeBall().get(i);
                Species newPK = statP.getPokemon(this, scriptNARC);
                StaticEncounter se = new StaticEncounter(newPK);
                se.setLevel(statP.getLevel(mapNARC, 0));
                for (int levelEntry = 1; levelEntry < statP.getLevelCount(); levelEntry++) {
                    StaticEncounter linkedStatic = new StaticEncounter(newPK);
                    linkedStatic.setLevel(statP.getLevel(mapNARC, levelEntry));
                    se.getLinkedEncounters().add(linkedStatic);
                }
                sp.add(se);
            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }

        // BW2 hidden grotto encounters
        if (romEntry.getRomType() == Gen5Constants.Type_BW2) {
            List<Species> allowedHiddenHollowSpecies = new ArrayList<>();
            allowedHiddenHollowSpecies.addAll(Arrays.asList(Arrays.copyOfRange(pokes,1,494)));
            allowedHiddenHollowSpecies.addAll(
                    Gen5Constants.bw2HiddenHollowUnovaPokemon.stream().map(i -> pokes[i]).toList());

            try {
                NARCArchive hhNARC = this.readNARC(romEntry.getFile("HiddenHollows"));
                int hhNum = 0;
                for (byte[] hhEntry : hhNARC.files) {
                    hhNum++;
                    for (int version = 0; version < 2; version++) {
                        if (version != romEntry.getIntValue("HiddenHollowIndex")) continue;
                        for (int raritySlot = 0; raritySlot < 3; raritySlot++) {
                            List<StaticEncounter> encountersInGroup = new ArrayList<>();
                            for (int group = 0; group < 4; group++) {
                                Species newPK = pokes[readWord(hhEntry, version * 78 + raritySlot * 26 + group * 2)];
                                StaticEncounter se = new StaticEncounter(newPK);
                                se.setKind(StaticEncounter.Kind.HIDDEN_GROTTO);
                                se.setGrottoIndex(hhNum);
                                SpeciesHolder sh = se.getSpeciesHolder();
                                sh.setAltFormeAllowed();
                                sh.setFormeNumber(hhEntry[version * 78 + raritySlot * 26 + 20 + group]);
                                se.setLevel(hhEntry[version * 78 + raritySlot * 26 + 12 + group]);
                                se.setMaxLevel(hhEntry[version * 78 + raritySlot * 26 + 8 + group]);
                                se.setEgg(false);
                                se.setRestrictedPool(true);
                                se.setRestrictedList(allowedHiddenHollowSpecies);
                                boolean originalEncounter = true;
                                for (StaticEncounter encounterInGroup: encountersInGroup) {
                                    if (encounterInGroup.getSpecies().equals(se.getSpecies())) {
                                        encounterInGroup.getLinkedEncounters().add(se);
                                        originalEncounter = false;
                                        break;
                                    }
                                }
                                if (originalEncounter) {
                                    encountersInGroup.add(se);
                                    sp.add(se);
                                    if (!hiddenHollowCounted) {
                                        hiddenHollowCount++;
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (IOException e) {
                throw new RomIOException(e);
            }
        }
        hiddenHollowCounted = true;

        // Roaming encounters
        if (!romEntry.getRoamingPokemon().isEmpty()) {
            try {
                int firstSpeciesOffset = romEntry.getRoamingPokemon().getFirst().speciesOverlayOffsets[0];
                byte[] overlay = readOverlay(romEntry.getIntValue("RoamerOvlNumber"));
                if (readWord(overlay, firstSpeciesOffset) > pokes.length) {
                    // In the original code, this is "mov r0, #0x2", which read as a word is
                    // 0x2002, much larger than the number of species in the game.
                    applyBlackWhiteRoamerPatch();
                }
                for (int i = 0; i < romEntry.getRoamingPokemon().size(); i++) {
                    RoamingPokemon roamer = romEntry.getRoamingPokemon().get(i);
                    StaticEncounter se = new StaticEncounter(roamer.getPokemon(this));
                    se.setKind(StaticEncounter.Kind.ROAMER);
                    se.setLevel(roamer.getLevel(this));
                    sp.add(se);
                }
            } catch (Exception e) {
                throw new RomIOException(e);
            }
        }

        return sp;
    }

    /** Added for YAO (19/12/2026): classify Gen 5 script static encounters by their actual script opcode. */
    private StaticEncounter.Kind detectGen5StaticKind(DSStaticPokemon statP, NARCArchive scriptNARC, boolean isEgg) {
        if (isEgg) {
            return StaticEncounter.Kind.EGG;
        }
        InFileEntry[] entries = statP.getSpeciesEntries();
        if (entries != null && entries.length > 0) {
            int fIdx = entries[0].getFile();
            int off = entries[0].getOffset();
            // BW2 Nacrene Museum fossil revival script (1253) and BW1 (877)
            if ((romEntry.getRomType() == Gen5Constants.Type_BW2 && fIdx == 1253)
                    || (romEntry.getRomType() == Gen5Constants.Type_BW && fIdx == 877)) {
                return StaticEncounter.Kind.FOSSIL;
            }
            if (scriptNARC != null && fIdx >= 0 && fIdx < scriptNARC.files.size()) {
                byte[] b = scriptNARC.files.get(fIdx);
                if (b != null && off >= 4 && off <= b.length) {
                    int op4 = readWord(b, off - 4);
                    if (op4 == 0x010F) return StaticEncounter.Kind.EGG;
                    if (op4 == 0x010C || op4 == 0x010E) return StaticEncounter.Kind.GIFT;
                }
                if (b != null && off >= 2 && off <= b.length) {
                    int op2 = readWord(b, off - 2);
                    if (op2 == 0x0174) return StaticEncounter.Kind.STATIC;
                    // Zorua gift in BW2 uses custom script command before species
                    if (romEntry.getRomType() == Gen5Constants.Type_BW2 && fIdx == 208) return StaticEncounter.Kind.GIFT;
                }
            }
        }
        return StaticEncounter.Kind.STATIC;
    }

    @Override
    public boolean setStaticPokemon(List<StaticEncounter> staticPokemon) {
        if (!romEntry.hasStaticPokemonSupport()) {
            return false;
        }
        if (staticPokemon.size() != (romEntry.getStaticPokemon().size() + romEntry.getStaticPokemonFakeBall().size() +
                hiddenHollowCount + romEntry.getRoamingPokemon().size())) {
            return false;
        }
        Iterator<StaticEncounter> statics = staticPokemon.iterator();

        // Regular static encounters
        NARCArchive scriptNARC = scriptNarc;
        for (DSStaticPokemon statP : romEntry.getStaticPokemon()) {
            StaticEncounter se = statics.next();
            statP.setPokemon(this, scriptNARC, se.getSpecies().getBaseForme());
            statP.setForme(scriptNARC, se.getSpeciesHolder().getFormeNumber());
            statP.setLevel(scriptNARC, se.getLevel(), 0);
            for (int i = 0; i < se.getLinkedEncounters().size(); i++) {
                StaticEncounter linkedStatic = se.getLinkedEncounters().get(i);
                statP.setLevel(scriptNARC, linkedStatic.getLevel(), i + 1);
            }
        }

        // Foongus/Amoongus fake ball encounters
        try {
            NARCArchive mapNARC = readNARC(romEntry.getFile("MapFiles"));
            for (DSStaticPokemon statP : romEntry.getStaticPokemonFakeBall()) {
                StaticEncounter se = statics.next();
                statP.setPokemon(this, scriptNARC, se.getSpecies().getBaseForme());
                statP.setLevel(mapNARC, se.getLevel(), 0);
                for (int i = 0; i < se.getLinkedEncounters().size(); i++) {
                    StaticEncounter linkedStatic = se.getLinkedEncounters().get(i);
                    statP.setLevel(mapNARC, linkedStatic.getLevel(), i + 1);
                }
            }
            this.writeNARC(romEntry.getFile("MapFiles"), mapNARC);
        } catch (IOException e) {
            throw new RomIOException(e);
        }

        // BW2 hidden grotto encounters
        if (romEntry.getRomType() == Gen5Constants.Type_BW2) {
            try {
                NARCArchive hhNARC = this.readNARC(romEntry.getFile("HiddenHollows"));
                for (byte[] hhEntry : hhNARC.files) {
                    for (int version = 0; version < 2; version++) {
                        if (version != romEntry.getIntValue("HiddenHollowIndex")) continue;
                        for (int raritySlot = 0; raritySlot < 3; raritySlot++) {
                            for (int group = 0; group < 4; group++) {
                                StaticEncounter se = statics.next();
                                writeWord(hhEntry, version * 78 + raritySlot * 26 + group * 2, se.getSpecies().getBaseNumber());
                                // genderRatio here is a percentage from 0-100;
                                // this value overrides the genderRatio of the species.
                                // The vanilla grottoes have some variance in genderRatios, but for simplicity's sake
                                // we just set all Pokémon to 30% female, unless they are always female/male/genderless.
                                int genderRatio = switch (se.getSpecies().getBaseForme().getGenderRatio()) {
                                    case 0xFE -> // female
                                            100;
                                    case 0x00, 0xFF -> // male, genderless
                                            0;
                                    default -> 30;
                                };
                                hhEntry[version * 78 + raritySlot * 26 + 16 + group] = (byte) genderRatio;
                                hhEntry[version * 78 + raritySlot * 26 + 20 + group] = (byte) se.getSpeciesHolder().getFormeNumber();
                                hhEntry[version * 78 + raritySlot * 26 + 12 + group] = (byte) se.getLevel();
                                hhEntry[version * 78 + raritySlot * 26 + 8 + group] = (byte) se.getMaxLevel();
                                for (int i = 0; i < se.getLinkedEncounters().size(); i++) {
                                    StaticEncounter linkedStatic = se.getLinkedEncounters().get(i);
                                    group++;
                                    writeWord(hhEntry, version * 78 + raritySlot * 26 + group * 2, linkedStatic.getSpecies().getBaseNumber());
                                    hhEntry[version * 78 + raritySlot * 26 + 16 + group] = (byte) genderRatio;
                                    hhEntry[version * 78 + raritySlot * 26 + 20 + group] = (byte) linkedStatic.getSpeciesHolder().getFormeNumber();
                                    hhEntry[version * 78 + raritySlot * 26 + 12 + group] = (byte) linkedStatic.getLevel();
                                    hhEntry[version * 78 + raritySlot * 26 + 8 + group] = (byte) linkedStatic.getMaxLevel();
                                }
                            }
                        }
                    }
                }
                this.writeNARC(romEntry.getFile("HiddenHollows"), hhNARC);
            } catch (IOException e) {
                throw new RomIOException(e);
            }
        }

        // Roaming encounters
        try {
            for (int i = 0; i < romEntry.getRoamingPokemon().size(); i++) {
                RoamingPokemon roamer = romEntry.getRoamingPokemon().get(i);
                StaticEncounter roamerEncounter = statics.next();
                roamer.setPokemon(this, scriptNarc, roamerEncounter.getSpecies().getBaseForme());
                roamer.setLevel(this, roamerEncounter.getLevel());
            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }

        // In Black/White, the game has multiple hardcoded checks for Reshiram/Zekrom's species
        // ID in order to properly move it out of a box and into the first slot of the player's
        // party. We need to replace these checks with the species ID of whatever occupies
        // Reshiram/Zekrom's static encounter for the game to still function properly.
        if (romEntry.getRomType() == Gen5Constants.Type_BW) {
            int boxLegendaryIndex = romEntry.getIntValue("BoxLegendaryOffset");
            try {
                int boxLegendarySpecies = staticPokemon.get(boxLegendaryIndex).getSpecies().getBaseNumber();
                fixBoxLegendaryBW1(boxLegendarySpecies);
            } catch (IOException e) {
                throw new RomIOException(e);
            }
        }

        return true;
    }

    private void fixBoxLegendaryBW1(int boxLegendarySpecies) throws IOException {
        byte[] boxLegendaryOverlay = readOverlay(romEntry.getIntValue("FieldOvlNumber"));
        if (romEntry.isBlack()) {
            // In Black, Reshiram's species ID is always retrieved via a pc-relative
            // load to some constant. All we need to is replace these constants with
            // the new species ID.
            int firstConstantOffset = find(boxLegendaryOverlay, Gen5Constants.blackBoxLegendaryCheckPrefix1);
            if (firstConstantOffset > 0) {
                firstConstantOffset += Gen5Constants.blackBoxLegendaryCheckPrefix1.length() / 2; // because it was a prefix
                IOFunctions.writeFullInt(boxLegendaryOverlay, firstConstantOffset, boxLegendarySpecies);
            }
            int secondConstantOffset = find(boxLegendaryOverlay, Gen5Constants.blackBoxLegendaryCheckPrefix2);
            if (secondConstantOffset > 0) {
                secondConstantOffset += Gen5Constants.blackBoxLegendaryCheckPrefix2.length() / 2; // because it was a prefix
                IOFunctions.writeFullInt(boxLegendaryOverlay, secondConstantOffset, boxLegendarySpecies);
            }
        } else {
            // In White, Zekrom's species ID is always loaded by loading 161 into a register
            // and then shifting left by 2. Thus, we need to be more clever with how we
            // modify code in order to set up some pc-relative loads.
            int firstFunctionOffset = find(boxLegendaryOverlay, Gen5Constants.whiteBoxLegendaryCheckPrefix1);
            if (firstFunctionOffset > 0) {
                firstFunctionOffset += Gen5Constants.whiteBoxLegendaryCheckPrefix1.length() / 2; // because it was a prefix

                // First, nop the instruction that loads a pointer to the string
                // "scrcmd_pokemon_fld.c" into a register; this has seemingly no
                // effect on the game and was probably used strictly for debugging.
                boxLegendaryOverlay[firstFunctionOffset + 66] = 0x00;
                boxLegendaryOverlay[firstFunctionOffset + 67] = 0x00;

                // In the space that used to hold the address of the "scrcmd_pokemon_fld.c"
                // string, we're going to instead store the species ID of the box legendary
                // so that we can do a pc-relative load to it.
                IOFunctions.writeFullInt(boxLegendaryOverlay, firstFunctionOffset + 320, boxLegendarySpecies);

                // Zekrom's species ID is originally loaded by doing a mov into r1 and then a shift
                // on that same register four instructions later. This nops out the first instruction
                // and replaces the left shift with a pc-relative load to the constant we stored above.
                boxLegendaryOverlay[firstFunctionOffset + 18] = 0x00;
                boxLegendaryOverlay[firstFunctionOffset + 19] = 0x00;
                boxLegendaryOverlay[firstFunctionOffset + 26] = 0x49;
                boxLegendaryOverlay[firstFunctionOffset + 27] = 0x49;
            }

            int secondFunctionOffset = find(boxLegendaryOverlay, Gen5Constants.whiteBoxLegendaryCheckPrefix2);
            if (secondFunctionOffset > 0) {
                secondFunctionOffset += Gen5Constants.whiteBoxLegendaryCheckPrefix2.length() / 2; // because it was a prefix

                // A completely unrelated function below this one decides to pc-relative load 0x00000000 into r4
                // instead of just doing a mov. We can replace it with a simple "mov r4, #0x0", but we have to be
                // careful about where we put it. The original code calls a function, performs an "add r6, r0, #0x0",
                // then does the load into r4. This means that whether or not the Z bit is set depends on the result
                // of the function call. If we naively replace the load with our mov, we'll be forcibly setting the Z
                // bit to 1, which will cause the subsequent beq to potentially take us to the wrong place. To get
                // around this, we reorder the code so the "mov r4, #0x0" occurs *before* the "add r6, r0, #0x0".
                boxLegendaryOverlay[secondFunctionOffset + 502] = 0x00;
                boxLegendaryOverlay[secondFunctionOffset + 503] = 0x24;
                boxLegendaryOverlay[secondFunctionOffset + 504] = 0x06;
                boxLegendaryOverlay[secondFunctionOffset + 505] = 0x1C;

                // Now replace the 0x00000000 constant with the species ID
                IOFunctions.writeFullInt(boxLegendaryOverlay, secondFunctionOffset + 556, boxLegendarySpecies);

                // Lastly, replace the mov and lsl that originally puts Zekrom's species ID into r1
                // with a pc-relative of the above constant and a nop.
                boxLegendaryOverlay[secondFunctionOffset + 78] = 0x77;
                boxLegendaryOverlay[secondFunctionOffset + 79] = 0x49;
                boxLegendaryOverlay[secondFunctionOffset + 80] = 0x00;
                boxLegendaryOverlay[secondFunctionOffset + 81] = 0x00;
            }
        }
        writeOverlay(romEntry.getIntValue("FieldOvlNumber"), boxLegendaryOverlay);
    }

    private void applyBlackWhiteRoamerPatch() throws IOException {
        int offset = romEntry.getIntValue("GetRoamerFlagOffsetStartOffset");
        byte[] overlay = readOverlay(romEntry.getIntValue("RoamerOvlNumber"));

        // This function returns 0 for Thundurus, 1 for Tornadus, and 2 for any other species.
        // In testing, this 2 case is never used, so we can use the space for it to pc-relative
        // load Thundurus's ID. The original code compares to Tornadus and Thundurus then does
        // "bne #0xA" to the default case. Change it to "bne #0x4", which will just make this
        // case immediately return.
        overlay[offset + 10] = 0x00;

        // Now in the space that used to do "mov r0, #0x2" and return, write Thundurus's ID
        IOFunctions.writeFullInt(overlay, offset + 20, SpeciesIDs.thundurus);

        // Lastly, instead of computing Thundurus's ID as TornadusID + 1, pc-relative load it
        // from what we wrote earlier.
        overlay[offset + 6] = 0x03;
        overlay[offset + 7] = 0x49;
        writeOverlay(romEntry.getIntValue("RoamerOvlNumber"), overlay);
    }

    @Override
    public int miscTweaksAvailable() {
        int available = 0;
        // Modified from FVX (13/12/2026): Boundless Black 2 clears retail ARM9 IPS tweaks to empty strings.
        if (!boundlessProfile && romEntry.hasTweakFile("FastestTextTweak")
                && !romEntry.getTweakFile("FastestTextTweak").isEmpty()) {
            available |= MiscTweak.FASTEST_TEXT.getValue();
        }
        available |= MiscTweak.BAN_LUCKY_EGG.getValue();
        available |= MiscTweak.NO_FREE_LUCKY_EGG.getValue();
        available |= MiscTweak.BAN_BIG_MANIAC_ITEMS.getValue();
        if (romEntry.getRomType() == Gen5Constants.Type_BW) {
            available |= MiscTweak.BALANCE_STATIC_LEVELS.getValue();
        }
        if (!boundlessProfile && romEntry.hasTweakFile("NationalDexAtStartTweak")
                && !romEntry.getTweakFile("NationalDexAtStartTweak").isEmpty()) {
            available |= MiscTweak.NATIONAL_DEX_AT_START.getValue();
        }
        available |= MiscTweak.RUN_WITHOUT_RUNNING_SHOES.getValue();
        if (romEntry.getRomType() == Gen5Constants.Type_BW2) {
            available |= MiscTweak.FORCE_CHALLENGE_MODE.getValue();
        }
        available |= MiscTweak.DISABLE_LOW_HP_MUSIC.getValue();
        // Modified from FVX (15/10/2026): only offered when the function to patch is the expected one.
        if (forgettableHMsPatchable()) {
            available |= MiscTweak.FORGETTABLE_HMS.getValue();
        }
        available |= MiscTweak.FAST_EGG_HATCHING.getValue();
        available |= MiscTweak.NO_EV_YIELDS.getValue();
        return available;
    }

    @Override
    public void applyMiscTweak(MiscTweak tweak) {
        if (tweak == MiscTweak.FASTEST_TEXT) {
            applyFastestText();
        } else if (tweak == MiscTweak.BAN_LUCKY_EGG) {
            items.get(ItemIDs.luckyEgg).setAllowed(false);
        } else if (tweak == MiscTweak.NO_FREE_LUCKY_EGG) {
            removeFreeLuckyEgg();
        } else if (tweak == MiscTweak.BAN_BIG_MANIAC_ITEMS) {
            for (int i = 0; i < 4; i++) {
                // BalmMushroom, Big Nugget, Pearl String, Comet Shard
                items.get(ItemIDs.balmMushroom + i).setAllowed(false);
                // Relics
                items.get(ItemIDs.relicVase + i).setAllowed(false);
            }
            for (int i = 0; i < 7; i++) {
                // Rare berries
                items.get(ItemIDs.lansatBerry + i).setAllowed(false);
            }
        } else if (tweak == MiscTweak.BALANCE_STATIC_LEVELS) {
            byte[] fossilFile = scriptNarc.files.get(Gen5Constants.fossilPokemonFile);
            writeWord(fossilFile,Gen5Constants.fossilPokemonLevelOffset,20);
        } else if (tweak == MiscTweak.NATIONAL_DEX_AT_START) {
            patchForNationalDex();
        } else if (tweak == MiscTweak.RUN_WITHOUT_RUNNING_SHOES) {
            applyRunWithoutRunningShoesPatch();
        } else if (tweak == MiscTweak.FORCE_CHALLENGE_MODE) {
            forceChallengeMode();
        } else if (tweak == MiscTweak.DISABLE_LOW_HP_MUSIC) {
            disableLowHpMusic();
        } else if (tweak == MiscTweak.FORGETTABLE_HMS) {
            applyForgettableHMsPatch();
        } else if (tweak == MiscTweak.FAST_EGG_HATCHING) {
            getSpeciesSetInclFormes().forEach(pk -> pk.getBreedingInfo().setEggCycles(1));
        } else if (tweak == MiscTweak.NO_EV_YIELDS) {
            EVYield allZero = new EVYield(0, 0, 0, 0, 0, 0);
            getSpeciesSetInclFormes().forEach(pk -> pk.setEVYield(new EVYield(allZero)));
        }
    }

    // Removes the free lucky egg you receive from Professor Juniper and replaces it with a gooey mulch.
    private void removeFreeLuckyEgg() {
        int scriptFileGifts = romEntry.getIntValue("LuckyEggScriptOffset");
        int setVarGift = Gen5Constants.hiddenItemSetVarCommand;

        byte[] itemScripts = scriptNarc.files.get(scriptFileGifts);
        int offset = 0;
        int lookingForEggs = romEntry.getRomType() == Gen5Constants.Type_BW ? 1 : 2;
        while (lookingForEggs > 0) {
            int part1 = readWord(itemScripts, offset);
            if (part1 == Gen5Constants.scriptListTerminator) {
                // done
                break;
            }
            int offsetInFile = readRelativePointer(itemScripts, offset);
            offset += 4;
            if (offsetInFile > itemScripts.length) {
                break;
            }
            while (true) {
                offsetInFile++;
                // Gift items are not necessarily word aligned, so need to read one byte at a time
                int b = readByte(itemScripts, offsetInFile);
                if (b == setVarGift) {
                    int command = readWord(itemScripts, offsetInFile);
                    int variable = readWord(itemScripts,offsetInFile + 2);
                    int item = readWord(itemScripts, offsetInFile + 4);
                    if (command == setVarGift && variable == Gen5Constants.hiddenItemVarSet && item == ItemIDs.luckyEgg) {

                        writeWord(itemScripts, offsetInFile + 4, ItemIDs.gooeyMulch);
                        lookingForEggs--;
                    }
                }
                if (b == 0x2E) { // Beginning of a new block in the file
                    break;
                }
            }
        }
    }

    private void applyFastestText() {
        genericIPSPatch(arm9, "FastestTextTweak");
    }

    private void patchForNationalDex() {
        byte[] pokedexScript = scriptNarc.files.get(romEntry.getIntValue("NationalDexScriptOffset"));

        // Our patcher breaks if the output file is larger than the input file. In our case, we want
        // to expand the script by four bytes to add an instruction to enable the national dex. Thus,
        // the IPS patch was created with us adding four 0x00 bytes to the end of the script in mind.
        byte[] expandedPokedexScript = new byte[pokedexScript.length + 4];
        System.arraycopy(pokedexScript, 0, expandedPokedexScript, 0, pokedexScript.length);
        genericIPSPatch(expandedPokedexScript, "NationalDexAtStartTweak");
        scriptNarc.files.set(romEntry.getIntValue("NationalDexScriptOffset"), expandedPokedexScript);
    }

    private void applyRunWithoutRunningShoesPatch() {
        try {
            // In the overlay that handles field movement, there's a very simple function
            // that checks if the player has the Running Shoes by checking if flag 2403 is
            // set on the save file. If it isn't, the code branches to a separate code path
            // where the function returns 0. The below code simply nops this branch so that
            // this function always returns 1, regardless of the status of flag 2403.
            byte[] fieldOverlay = readOverlay(romEntry.getIntValue("FieldOvlNumber"));
            String prefix = Gen5Constants.runningShoesPrefix;
            int offset = find(fieldOverlay, prefix);
            if (offset != 0) {
                writeWord(fieldOverlay, offset, 0);
                writeOverlay(romEntry.getIntValue("FieldOvlNumber"), fieldOverlay);
            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    @Override
    public TypeTable getTypeTable() {
        if (typeTable == null) {
            typeTable = boundlessProfile ? Gen5BoundlessProfile.standardGen6PlusTypeTable() : readTypeTable();
        }
        return typeTable;
    }

    @Override
    public boolean hasTypeEffectivenessSupport() {
        return !boundlessProfile && super.hasTypeEffectivenessSupport();
    }

    @Override
    public boolean hasPokemonPaletteSupport() {
        return !boundlessProfile && super.hasPokemonPaletteSupport();
    }

    private TypeTable readTypeTable() {
        try {
            TypeTable typeTable = new TypeTable(Type.getAllTypes(5));
            byte[] battleOverlay = readOverlay(romEntry.getIntValue("BattleOvlNumber"));
            int tableOffset = romEntry.getIntValue("TypeEffectivenessOffset");
            int tableWidth = typeTable.getTypes().size();

            for (Type attacker : typeTable.getTypes()) {
                for (Type defender : typeTable.getTypes()) {
                    int offset = tableOffset + (Gen5Constants.typeToByte(attacker) * tableWidth) + Gen5Constants.typeToByte(defender);
                    int effectivenessInternal = battleOverlay[offset];
                    Effectiveness effectiveness = switch (effectivenessInternal) {
                        case 8 -> Effectiveness.DOUBLE;
                        case 4 -> Effectiveness.NEUTRAL;
                        case 2 -> Effectiveness.HALF;
                        case 0 -> Effectiveness.ZERO;
                        default -> null;
                    };
                    typeTable.setEffectiveness(attacker, defender, effectiveness);
                }
            }

            return typeTable;
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    @Override
    public void setTypeTable(TypeTable typeTable) {
        this.typeTable = typeTable;
        writeTypeTable(typeTable);
    }

    private void writeTypeTable(TypeTable typeTable) {
        try {
            byte[] battleOverlay = readOverlay(romEntry.getIntValue("BattleOvlNumber"));
            int tableOffset = romEntry.getIntValue("TypeEffectivenessOffset");
            int tableWidth = typeTable.getTypes().size();

            for (Type attacker : typeTable.getTypes()) {
                for (Type defender : typeTable.getTypes()) {
                    int offset = tableOffset + (Gen5Constants.typeToByte(attacker) * tableWidth) + Gen5Constants.typeToByte(defender);
                    Effectiveness effectiveness = typeTable.getEffectiveness(attacker, defender);
                    byte effectivenessInternal = switch (effectiveness) {
                        case DOUBLE -> 8;
                        case NEUTRAL -> 4;
                        case HALF -> 2;
                        case ZERO -> 0;
                        default -> 0;
                    };
                    battleOverlay[offset] = effectivenessInternal;
                }
            }
            writeOverlay(romEntry.getIntValue("BattleOvlNumber"), battleOverlay);
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    private void forceChallengeMode() {
        int offset = find(arm9, Gen5Constants.forceChallengeModeLocator);
        if (offset > 0) {
            // offset is now pointing at the start of sub_2010528, which is the function that
            // determines which difficulty the player currently has enabled. It returns 0 for
            // Easy Mode, 1 for Normal Mode, and 2 for Challenge Mode. Since we're just trying
            // to force Challenge Mode, all we need to do is:
            // mov r0, #0x2
            // bx lr
            arm9[offset] = 0x02;
            arm9[offset + 1] = 0x20;
            arm9[offset + 2] = 0x70;
            arm9[offset + 3] = 0x47;
        }
    }

    private void disableLowHpMusic() {
        try {
            byte[] lowHealthMusicOverlay = readOverlay(romEntry.getIntValue("LowHealthMusicOvlNumber"));
            int offset = find(lowHealthMusicOverlay, Gen5Constants.lowHealthMusicLocator);
            if (offset > 0) {
                // The game calls a function that returns 2 if the Pokemon has low HP. The ASM looks like this:
                // bl funcThatReturns2IfThePokemonHasLowHp
                // cmp r0, #0x2
                // bne pokemonDoesNotHaveLowHp
                // mov r7, #0x1
                // The offset variable is currently pointing at the bne instruction. If we change that bne to an unconditional
                // branch, the game will never think the player's Pokemon has low HP (for the purposes of changing the music).
                lowHealthMusicOverlay[offset + 1] = (byte)0xE0;
                writeOverlay(romEntry.getIntValue("LowHealthMusicOvlNumber"), lowHealthMusicOverlay);
            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    private void applyForgettableHMsPatch() {
        // thanks to totally_anonymous and drayano60
        int offset = romEntry.getIntValue("HMMovesForgettableFunctionOffset");
        if (offset == 0) {
            return;
        }

        // Modified from FVX (15/10/2026): an unexpected function leaves the ROM unchanged with a warning, no crash.
        if (!forgettableHMsPatchable()) {
            System.err.println("WARNING: Forgettable HMs was not applied to " + romEntry.getName()
                    + ": the code at HMMovesForgettableFunctionOffset is not the expected HM check."
                    + " The game is left unchanged.");
            return;
        }
        // The replacement is 4 bytes longer than the checked function: those 4 bytes are the function's own
        // literal (the HM table address loaded by its first instruction), which the new code no longer uses.
        writeBytes(arm9, offset, RomFunctions.hexToBytes(Gen5Constants.hmsForgettableAfter));
    }

    /** Added 15/10/2026: whether the ROM entry points at the expected HM check function in the ARM9. */
    private boolean forgettableHMsPatchable() {
        int offset = romEntry.getIntValue("HMMovesForgettableFunctionOffset");
        byte[] bytesBefore = RomFunctions.hexToBytes(Gen5Constants.hmsForgettableBefore);
        int afterLength = RomFunctions.hexToBytes(Gen5Constants.hmsForgettableAfter).length;
        if (offset <= 0 || offset + Math.max(bytesBefore.length, afterLength) > arm9.length) {
            return false;
        }
        for (int i = 0; i < bytesBefore.length; i++) {
            if (arm9[offset + i] != bytesBefore[i]) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void enableGuaranteedPokemonCatching() {
        try {
            byte[] battleOverlay = readOverlay(romEntry.getIntValue("BattleOvlNumber"));
            int offset = find(battleOverlay, Gen5Constants.perfectOddsBranchLocator);
            if (offset > 0) {
                // The game checks to see if your odds are greater then or equal to 255 using the following
                // code. Note that they compare to 0xFF000 instead of 0xFF; it looks like all catching code
                // probabilities are shifted like this?
                // mov r0, #0xFF
                // lsl r0, r0, #0xC
                // cmp r7, r0
                // blt oddsLessThanOrEqualTo254
                // The below code just nops the branch out so it always acts like our odds are 255, and
                // Pokemon are automatically caught no matter what.
                battleOverlay[offset] = 0x00;
                battleOverlay[offset + 1] = 0x00;
                writeOverlay(romEntry.getIntValue("BattleOvlNumber"), battleOverlay);
            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    private boolean genericIPSPatch(byte[] data, String ctName) {
        String patchName = romEntry.getTweakFile(ctName);
        if (patchName == null) {
            return false;
        }

        try {
            RomFunctions.applyPatch(data, patchName);
            return true;
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    // Added for YAO (13/12/2026): locate TM/HM table in ARM9, with Boundless Black 2 fallback via item-palette prefix.
    private int findTmDataOffset() {
        int offset = find(arm9, Gen5Constants.tmDataPrefix);
        if (offset > 0) {
            return offset + Gen5Constants.tmDataPrefix.length() / 2;
        }
        if (boundlessProfile) {
            int palOffset = find(arm9, Gen5Constants.bw2ItemPalettesPrefix);
            int candidate = palOffset - 204;
            if (palOffset > 204 && candidate + (Gen5Constants.tmCount + Gen5Constants.hmCount) * 2 <= arm9.length) {
                // Verify standard B2W2 HM01..HM04 (Cut=15, Fly=19, Surf=57, Strength=70) at +92*2
                int hmBase = candidate + Gen5Constants.tmBlockOneCount * 2;
                if (readWord(arm9, hmBase) == 15 && readWord(arm9, hmBase + 2) == 19
                        && readWord(arm9, hmBase + 4) == 57 && readWord(arm9, hmBase + 6) == 70) {
                    return candidate;
                }
            }
        }
        return -1;
    }

    @Override
    public List<Integer> getTMMoves() {
        int offset = findTmDataOffset();
        if (offset > 0) {
            List<Integer> tms = new ArrayList<>();
            for (int i = 0; i < Gen5Constants.tmBlockOneCount; i++) {
                tms.add(readWord(arm9, offset + i * 2));
            }
            // Skip past first 92 TMs and 6 HMs
            offset += (Gen5Constants.tmBlockOneCount + Gen5Constants.hmCount) * 2;
            for (int i = 0; i < (Gen5Constants.tmCount - Gen5Constants.tmBlockOneCount); i++) {
                tms.add(readWord(arm9, offset + i * 2));
            }
            return tms;
        } else {
            return null;
        }
    }

    @Override
    public List<Integer> getHMMoves() {
        int offset = findTmDataOffset();
        if (offset > 0) {
            offset += Gen5Constants.tmBlockOneCount * 2; // TM data
            List<Integer> hms = new ArrayList<>();
            for (int i = 0; i < Gen5Constants.hmCount; i++) {
                hms.add(readWord(arm9, offset + i * 2));
            }
            return hms;
        } else {
            return null;
        }
    }

    @Override
    public void setTMMoves(List<Integer> moveIndexes) {
        int offset = findTmDataOffset();
        if (offset > 0) {
            for (int i = 0; i < Gen5Constants.tmBlockOneCount; i++) {
                writeWord(arm9, offset + i * 2, moveIndexes.get(i));
            }
            // Skip past those 92 TMs and 6 HMs
            offset += (Gen5Constants.tmBlockOneCount + Gen5Constants.hmCount) * 2;
            for (int i = 0; i < (Gen5Constants.tmCount - Gen5Constants.tmBlockOneCount); i++) {
                writeWord(arm9, offset + i * 2, moveIndexes.get(i + Gen5Constants.tmBlockOneCount));
            }

            // Update TM item descriptions
            List<String> itemDescriptions = getStrings(false, romEntry.getIntValue("ItemDescriptionsTextOffset"));
            List<String> moveDescriptions = getStrings(false, romEntry.getIntValue("MoveDescriptionsTextOffset"));
            // TM01 is item 328 and so on
            for (int i = 0; i < Gen5Constants.tmBlockOneCount; i++) {
                itemDescriptions.set(i + Gen5Constants.tmBlockOneOffset, moveDescriptions.get(moveIndexes.get(i)));
            }
            // TM93-95 are 618-620
            for (int i = 0; i < (Gen5Constants.tmCount - Gen5Constants.tmBlockOneCount); i++) {
                itemDescriptions.set(i + Gen5Constants.tmBlockTwoOffset,
                        moveDescriptions.get(moveIndexes.get(i + Gen5Constants.tmBlockOneCount)));
            }
            // Added for YAO (17/12/2026): Boundless Black 2 stores extra TMs (MT96..MT194, items 1024..1122)
            // in a separate 8-byte struct table {u16 itemId, u16 moveId, u16 tmNum, u16 tmIdx} in ARM9.
            if (boundlessProfile) {
                randomizeBoundlessExtraTMs(moveIndexes, itemDescriptions, moveDescriptions);
            }
            // Save the new item descriptions
            setStrings(false, romEntry.getIntValue("ItemDescriptionsTextOffset"), itemDescriptions);
            // Palettes
            String baseOfPalettes;
            if (romEntry.getRomType() == Gen5Constants.Type_BW) {
                baseOfPalettes = Gen5Constants.bw1ItemPalettesPrefix;
            } else {
                baseOfPalettes = Gen5Constants.bw2ItemPalettesPrefix;
            }
            int offsPals = find(arm9, baseOfPalettes);
            if (offsPals > 0) {
                // Write pals
                for (int i = 0; i < Gen5Constants.tmBlockOneCount; i++) {
                    int itmNum = Gen5Constants.tmBlockOneOffset + i;
                    Move m = this.moves[moveIndexes.get(i)];
                    int pal = this.typeTMPaletteNumber(m.type);
                    writeWord(arm9, offsPals + itmNum * 4 + 2, pal);
                }
                for (int i = 0; i < (Gen5Constants.tmCount - Gen5Constants.tmBlockOneCount); i++) {
                    int itmNum = Gen5Constants.tmBlockTwoOffset + i;
                    Move m = this.moves[moveIndexes.get(i + Gen5Constants.tmBlockOneCount)];
                    int pal = this.typeTMPaletteNumber(m.type);
                    writeWord(arm9, offsPals + itmNum * 4 + 2, pal);
                }
            }
        }
    }

    private static RomFunctions.StringSizeDeterminer ssd = encodedText -> {
        int offs = 0;
        int len = encodedText.length();
        while (encodedText.indexOf("\\x", offs) != -1) {
            len -= 5;
            offs = encodedText.indexOf("\\x", offs) + 1;
        }
        return len;
    };

    // Move descriptions, modified from FVX (15/10/2026). One text bank in the language of the ROM; the TM/HM item
    // text is an exact copy of the move text (as FVX's setTMMoves already does), both boxes have 3 lines.
    private final MoveDescriptionBanks moveDescriptionBanks = new MoveDescriptionBanks() {
        @Override
        List<String> languages() {
            String lang = MoveDescriptionText.languageFromGameCode(romEntry.getRomCode());
            if (lang == null || romEntry.getIntValue("MoveDescriptionsTextOffset") <= 0
                    || romEntry.getIntValue("ItemDescriptionsTextOffset") <= 0) {
                return new ArrayList<>();
            }
            return new ArrayList<>(List.of(lang));
        }

        @Override
        List<String> readMoveBank(String language) {
            return languages().contains(language)
                    ? getStrings(false, romEntry.getIntValue("MoveDescriptionsTextOffset")) : null;
        }

        @Override
        void writeMoveBank(String language, List<String> bank) {
            setStrings(false, romEntry.getIntValue("MoveDescriptionsTextOffset"), new ArrayList<>(bank));
        }

        @Override
        List<String> readItemBank(String language) {
            return languages().contains(language)
                    ? getStrings(false, romEntry.getIntValue("ItemDescriptionsTextOffset")) : null;
        }

        @Override
        void writeItemBank(String language, List<String> bank) {
            setStrings(false, romEntry.getIntValue("ItemDescriptionsTextOffset"), new ArrayList<>(bank));
        }

        @Override
        String lineBreak() {
            return "\\xFFFE";
        }

        @Override
        int moveLines() {
            return 3;
        }

        @Override
        int itemLines() {
            return 3;
        }

        @Override
        int rewrappedItemLineWidth(String language) {
            return -1;
        }

        @Override
        List<int[]> tmItems() {
            List<int[]> pairs = new ArrayList<>();
            List<Integer> tms = getTMMoves();
            for (int i = 0; tms != null && i < tms.size(); i++) {
                int item = i < Gen5Constants.tmBlockOneCount ? Gen5Constants.tmBlockOneOffset + i
                        : Gen5Constants.tmBlockTwoOffset + i - Gen5Constants.tmBlockOneCount;
                pairs.add(new int[]{item, tms.get(i)});
            }
            return pairs;
        }

        @Override
        List<int[]> hmItems() {
            List<int[]> pairs = new ArrayList<>();
            List<Integer> hms = getHMMoves();
            for (int i = 0; hms != null && i < hms.size(); i++) {
                pairs.add(new int[]{ItemIDs.hm01 + i, hms.get(i)});
            }
            return pairs;
        }
    };

    @Override
    List<String> getTMHMItemDescriptions(String language) {
        return moveDescriptionBanks.getTMHMItemDescriptions(language);
    }

    @Override
    public List<String> getMoveDescriptionLanguages() {
        return moveDescriptionBanks.languages();
    }

    @Override
    public List<String> getMoveDescriptions(String language) {
        return moveDescriptionBanks.getMoveDescriptions(language);
    }

    @Override
    public int maxMoveDescriptionLength(String language) {
        return moveDescriptionBanks.maxMoveDescriptionLength(language);
    }

    @Override
    public Set<Integer> setMoveDescriptions(String language, Map<Integer, String> descriptionsByMoveNumber) {
        try {
            return moveDescriptionBanks.setMoveDescriptions(language, descriptionsByMoveNumber);
        } catch (RuntimeException e) {
            return new TreeSet<>();
        }
    }

    @Override
    public int getTMCount() {
        return Gen5Constants.tmCount;
    }

    @Override
    public int getHMCount() {
        return Gen5Constants.hmCount;
    }

    @Override
    public Map<Species, boolean[]> getTMHMCompatibility() {
        Map<Species, boolean[]> compat = new TreeMap<>();
        for (int i = 1; i < pokes.length; i++) {
            Species pkmn = pokes[i];
            if (pkmn == null) continue;
            byte[] data = pokeNarc.files.get(personalIndexFor(i));
            boolean[] flags = new boolean[Gen5Constants.tmCount + Gen5Constants.hmCount + 1];
            for (int j = 0; j < 13; j++) {
                readByteIntoFlags(data, flags, j * 8 + 1, Gen5Constants.bsTMHMCompatOffset + j);
            }
            compat.put(pkmn, flags);
        }
        return compat;
    }

    @Override
    public void setTMHMCompatibility(Map<Species, boolean[]> compatData) {
        for (Map.Entry<Species, boolean[]> compatEntry : compatData.entrySet()) {
            Species pkmn = compatEntry.getKey();
            boolean[] flags = compatEntry.getValue();
            int narcIdx = personalIndexFor(pkmn.getNumber());
            byte[] data = pokeNarc.files.get(narcIdx);
            for (int j = 0; j < 13; j++) {
                data[Gen5Constants.bsTMHMCompatOffset + j] = getByteFromFlags(flags, j * 8 + 1);
            }
        }
        // Added for YAO (17/12/2026): also update Boundless Black 2's extra TM compatibility table
        // (TML1 in a/0/2/5[1687]) for MT96..MT194 so Full and Random TM compatibility cover all 194 TMs.
        if (boundlessProfile) {
            updateBoundlessExtraTMCompatibility(compatData);
        }
    }

    /**
     * Added for YAO (17/12/2026): updates Boundless Black 2's "TML1" extra TM compatibility table
     * stored in a/0/2/5[1687] (8-byte header: "TML1" + u16 speciesCount + u16 rowBytes, followed by
     * TM-major bitmask rows starting at MT96 / tmIdx=101, where species pIdx is bit (pIdx & 7) of byte (pIdx >> 3)).
     */
    private void updateBoundlessExtraTMCompatibility(Map<Species, boolean[]> compatData) {
        if (compatData == null || compatData.isEmpty()) {
            return;
        }
        int tableOff = findBoundlessExtraTmTableOffset();
        if (tableOff < 0) {
            return;
        }
        List<Integer> extraMoveIds = new ArrayList<>();
        while (tableOff + (extraMoveIds.size() + 1) * 8 <= arm9.length && extraMoveIds.size() < 120) {
            int k = extraMoveIds.size();
            if (readWord(arm9, tableOff + k * 8) != 1024 + k || readWord(arm9, tableOff + k * 8 + 4) != 96 + k) {
                break;
            }
            extraMoveIds.add(readWord(arm9, tableOff + k * 8 + 2));
        }
        if (extraMoveIds.isEmpty()) {
            return;
        }
        try {
            NARCArchive tmlNarc = this.readNARC("a/0/2/5");
            if (tmlNarc == null || tmlNarc.files == null || tmlNarc.files.size() <= 1687) {
                return;
            }
            byte[] tml = tmlNarc.files.get(1687);
            if (tml == null || tml.length < 8
                    || tml[0] != 'T' || tml[1] != 'M' || tml[2] != 'L' || tml[3] != '1') {
                return;
            }
            int speciesCount = readWord(tml, 4);
            int rowBytes = readWord(tml, 6);
            int extraCount = extraMoveIds.size();
            if (speciesCount <= 0 || rowBytes <= 0 || tml.length < 8 + extraCount * rowBytes) {
                return;
            }

            // Measure overall and STAB vs non-STAB compatibility rates from compatData.
            List<Integer> stdTmMoves = getTMMoves();
            long totalSlots = 0, totalTrue = 0;
            long stabSlots = 0, stabTrue = 0, nonStabSlots = 0, nonStabTrue = 0;
            long seed = 0xD1B54A32D192ED03L;
            for (Map.Entry<Species, boolean[]> e : compatData.entrySet()) {
                Species sp = e.getKey();
                boolean[] fl = e.getValue();
                if (sp == null || fl == null) continue;
                int lim = Math.min(Gen5Constants.tmCount, fl.length - 1);
                for (int i = 1; i <= lim; i++) {
                    boolean can = fl[i];
                    totalSlots++;
                    if (can) totalTrue++;
                    seed = seed * 31L + (can ? 1 : 0);
                    if (stdTmMoves != null && i - 1 < stdTmMoves.size()) {
                        int mid = stdTmMoves.get(i - 1);
                        Move m = (mid > 0 && mid < moves.length) ? moves[mid] : null;
                        boolean isStab = m != null && m.type != null
                                && (m.type == sp.getPrimaryType(false) || m.type == sp.getSecondaryType(false));
                        if (isStab) {
                            stabSlots++;
                            if (can) stabTrue++;
                        } else {
                            nonStabSlots++;
                            if (can) nonStabTrue++;
                        }
                    }
                }
            }
            boolean isFull = totalSlots > 0 && (double) totalTrue / totalSlots >= 0.98;
            double stabRate = stabSlots > 0 ? (double) stabTrue / stabSlots : 0.90;
            double nonStabRate = nonStabSlots > 0 ? (double) nonStabTrue / nonStabSlots : 0.25;
            Random rng = new Random(seed);

            for (Map.Entry<Species, boolean[]> e : compatData.entrySet()) {
                Species sp = e.getKey();
                boolean[] fl = e.getValue();
                if (sp == null || fl == null) continue;
                int pIdx = personalIndexFor(sp.getNumber());
                if (pIdx <= 0 || pIdx >= speciesCount || (pIdx >> 3) >= rowBytes) continue;

                // Check if this species (e.g. Mew) has near-universal compatibility.
                int spTrue = 0;
                int lim = Math.min(Gen5Constants.tmCount, fl.length - 1);
                for (int i = 1; i <= lim; i++) {
                    if (fl[i]) spTrue++;
                }
                boolean spAll = isFull || (lim > 0 && (double) spTrue / lim >= 0.98);
                boolean spNone = !isFull && spTrue == 0;

                int byteIdx = pIdx >> 3;
                int bitMask = 1 << (pIdx & 7);
                for (int k = 0; k < extraCount; k++) {
                    boolean learn;
                    if (spAll) {
                        learn = true;
                    } else if (spNone) {
                        learn = false;
                    } else {
                        int mid = extraMoveIds.get(k);
                        Move m = (mid > 0 && mid < moves.length) ? moves[mid] : null;
                        boolean isStab = m != null && m.type != null
                                && (m.type == sp.getPrimaryType(false) || m.type == sp.getSecondaryType(false));
                        learn = rng.nextDouble() < (isStab ? stabRate : nonStabRate);
                    }
                    int off = 8 + k * rowBytes + byteIdx;
                    if (learn) {
                        tml[off] = (byte) (tml[off] | bitMask);
                    } else {
                        tml[off] = (byte) (tml[off] & ~bitMask);
                    }
                }
            }
            this.writeNARC("a/0/2/5", tmlNarc);
        } catch (IOException ex) {
            throw new RomIOException(ex);
        }
    }

    @Override
    public boolean hasMoveTutors() {
        return romEntry.getRomType() == Gen5Constants.Type_BW2;
    }

    @Override
    public List<Integer> getMoveTutorMoves() {
        if (!hasMoveTutors()) {
            return new ArrayList<>();
        }
        int baseOffset = romEntry.getIntValue("MoveTutorDataOffset");
        int amount = Gen5Constants.bw2MoveTutorCount;
        int bytesPer = Gen5Constants.bw2MoveTutorBytesPerEntry;
        List<Integer> mtMoves = new ArrayList<>();
        try {
            byte[] mtFile = readOverlay(romEntry.getIntValue("MoveTutorOvlNumber"));
            for (int i = 0; i < amount; i++) {
                mtMoves.add(readWord(mtFile, baseOffset + i * bytesPer));
            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }
        return mtMoves;
    }

    @Override
    public void setMoveTutorMoves(List<Integer> moves) {
        if (!hasMoveTutors()) {
            return;
        }
        int baseOffset = romEntry.getIntValue("MoveTutorDataOffset");
        int amount = Gen5Constants.bw2MoveTutorCount;
        int bytesPer = Gen5Constants.bw2MoveTutorBytesPerEntry;
        if (moves.size() != amount) {
            return;
        }
        try {
            byte[] mtFile = readOverlay(romEntry.getIntValue("MoveTutorOvlNumber"));
            for (int i = 0; i < amount; i++) {
                writeWord(mtFile, baseOffset + i * bytesPer, moves.get(i));
            }
            writeOverlay(romEntry.getIntValue("MoveTutorOvlNumber"), mtFile);
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    @Override
    public Map<Species, boolean[]> getMoveTutorCompatibility() {
        if (!hasMoveTutors()) {
            return new TreeMap<>();
        }
        Map<Species, boolean[]> compat = new TreeMap<>();
        int[] countsPersonalOrder = new int[] { 15, 17, 13, 15 };
        int[] countsMoveOrder = new int[] { 13, 15, 15, 17 };
        int[] personalToMoveOrder = new int[] { 1, 3, 0, 2 };
        int formeCount = Gen5Constants.getFormeCount(romEntry.getRomType());
        int formeOffset = Gen5Constants.getFormeOffset(romEntry.getRomType());
        int upper = boundlessProfile ? pokes.length - 1 : Gen5Constants.pokemonCount + formeCount;
        for (int i = 1; i <= upper; i++) {
            Species pkmn = pokes[i];
            if (pkmn == null) continue;
            byte[] data;
            if (boundlessProfile) {
                int pIdx = personalIndexFor(i);
                if (pIdx < 0 || pIdx >= pokeNarc.files.size()) continue;
                data = pokeNarc.files.get(pIdx);
            } else if (i > Gen5Constants.pokemonCount) {
                data = pokeNarc.files.get(i + formeOffset);
            } else {
                data = pokeNarc.files.get(i);
            }
            boolean[] flags = new boolean[Gen5Constants.bw2MoveTutorCount + 1];
            for (int mt = 0; mt < 4; mt++) {
                boolean[] mtflags = new boolean[countsPersonalOrder[mt] + 1];
                for (int j = 0; j < 4; j++) {
                    readByteIntoFlags(data, mtflags, j * 8 + 1, Gen5Constants.bsMTCompatOffset + mt * 4 + j);
                }
                int offsetOfThisData = 0;
                for (int cmoIndex = 0; cmoIndex < personalToMoveOrder[mt]; cmoIndex++) {
                    offsetOfThisData += countsMoveOrder[cmoIndex];
                }
                System.arraycopy(mtflags, 1, flags, offsetOfThisData + 1, countsPersonalOrder[mt]);
            }
            compat.put(pkmn, flags);
        }
        return compat;
    }

    @Override
    public void setMoveTutorCompatibility(Map<Species, boolean[]> compatData) {
        if (!hasMoveTutors()) {
            return;
        }
        int formeOffset = Gen5Constants.getFormeOffset(romEntry.getRomType());
        // BW2 move tutor flags aren't using the same order as the move tutor
        // move data.
        // We unscramble them from move data order to personal.narc flag order.
        int[] countsPersonalOrder = new int[] { 15, 17, 13, 15 };
        int[] countsMoveOrder = new int[] { 13, 15, 15, 17 };
        int[] personalToMoveOrder = new int[] { 1, 3, 0, 2 };
        for (Map.Entry<Species, boolean[]> compatEntry : compatData.entrySet()) {
            Species pkmn = compatEntry.getKey();
            boolean[] flags = compatEntry.getValue();
            int number = pkmn.getNumber();
            byte[] data;
            if (boundlessProfile) {
                int pIdx = personalIndexFor(number);
                if (pIdx < 0 || pIdx >= pokeNarc.files.size()) continue;
                data = pokeNarc.files.get(pIdx);
            } else {
                if (number > Gen5Constants.pokemonCount) {
                    number += formeOffset;
                }
                data = pokeNarc.files.get(number);
            }
            for (int mt = 0; mt < 4; mt++) {
                int offsetOfThisData = 0;
                for (int cmoIndex = 0; cmoIndex < personalToMoveOrder[mt]; cmoIndex++) {
                    offsetOfThisData += countsMoveOrder[cmoIndex];
                }
                boolean[] mtflags = new boolean[countsPersonalOrder[mt] + 1];
                System.arraycopy(flags, offsetOfThisData + 1, mtflags, 1, countsPersonalOrder[mt]);
                for (int j = 0; j < 4; j++) {
                    data[Gen5Constants.bsMTCompatOffset + mt * 4 + j] = getByteFromFlags(mtflags, j * 8 + 1);
                }
            }
        }
    }

    private List<String> getStrings(boolean isStoryText, int index) {
        NARCArchive baseNARC = isStoryText ? storyTextNarc : stringsNarc;
        byte[] rawFile = baseNARC.files.get(index);
        return new ArrayList<>(PPTxtHandler.readTexts(rawFile));
    }

    private void setStrings(boolean isStoryText, int index, List<String> strings) {
        NARCArchive baseNARC = isStoryText ? storyTextNarc : stringsNarc;
        byte[] oldRawFile = baseNARC.files.get(index);
        byte[] newRawFile = PPTxtHandler.saveEntry(oldRawFile, strings);
        baseNARC.files.set(index, newRawFile);
    }

    @Override
    public boolean hasEncounterLocations() {
        return true;
    }

    @Override
    public boolean hasMapIndices() {
        return true;
    }

    @Override
    public boolean hasTimeBasedEncounters() {
        return true; // All BW/BW2 do [seasons]
    }

    @Override
    public boolean hasWildAltFormes() {
        return true;
    }

    @Override
    public boolean hasDarkGrassHeldItems() {
        return true;
    }

    private void populateEvolutions() {
        for (Species pkmn : pokes) {
            if (pkmn != null) {
                pkmn.getEvolutionsFrom().clear();
                pkmn.getEvolutionsTo().clear();
            }
        }
        preservedRawEvolutions.clear();
        boundlessRawByEvo.clear();

        // Read NARC
        try {
            NARCArchive evoNARC = readNARC(romEntry.getFile("PokemonEvolutions"));
            int limit = boundlessProfile ? pokes.length - 1 : Math.min(baseSpeciesLimit, evoNARC.files.size() - 1);
            for (int i = 1; i <= limit; i++) {
                Species pk = pokes[i];
                if (pk == null) continue;
                int narcIdx = personalIndexFor(i);
                if (narcIdx < 0 || narcIdx >= evoNARC.files.size()) continue;
                byte[] evoEntry = evoNARC.files.get(narcIdx);
                if (evoEntry == null) continue;
                for (int evo = 0; evo < 7 && evo * 6 + 6 <= evoEntry.length; evo++) {
                    int method = readWord(evoEntry, evo * 6);
                    int extraInfo = readWord(evoEntry, evo * 6 + 2);
                    int species = readWord(evoEntry, evo * 6 + 4);
                    if (method >= 1 && method <= Gen5Constants.evolutionMethodCount && species >= 1) {
                        Species target = resolveEvolutionTarget(pk, species);
                        if (target != null) {
                            EvolutionType et = Gen5Constants.evolutionTypeFromIndex(method);
                            if (et.equals(EvolutionType.HIGH_BEAUTY)) continue; // Remove Feebas "split" evolution
                            Evolution evol = new Evolution(pk, target, et, extraInfo);
                            if (!pk.getEvolutionsFrom().contains(evol)) {
                                pk.getEvolutionsFrom().add(evol);
                                target.getEvolutionsTo().add(evol);
                                if (boundlessProfile && (species >= 2048 || i > baseSpeciesLimit)) {
                                    boundlessRawByEvo.put(evol, new Gen5BoundlessProfile.RawEvolution(method, extraInfo, species));
                                }
                            }
                        }
                    } else if (boundlessProfile && method > Gen5Constants.evolutionMethodCount && species >= 1) {
                        // Added (14/12/2026): load Boundless Black 2 Gen 6-9 custom evolution methods (32..45,
                        // e.g. Sylveon, Espeon, Umbreon, Crobat, Blissey, Lucario, Lycanroc, Goodra, Ursaluna,
                        // Toxtricity) as visible Evolution objects while keeping their exact raw bytes for save.
                        Species target = resolveEvolutionTarget(pk, species);
                        EvolutionType mapped = mapBoundlessCustomEvolutionType(method);
                        // Added (17/12/2026): unpack level byte for packed-param methods (34=Pancham, 45=Toxel)
                        // and clear step count (1000) for method 38 (Let's Go steps) so level logic never sees 4128/286/1000.
                        int decodedParam = (method == 34 || method == 45) ? (extraInfo & 0xFF)
                                : (method == 38 ? 0 : extraInfo);
                        if (mapped != null && target != null) {
                            Evolution evol = new Evolution(pk, target, mapped, decodedParam);
                            if (!pk.getEvolutionsFrom().contains(evol)) {
                                pk.getEvolutionsFrom().add(evol);
                                target.getEvolutionsTo().add(evol);
                                boundlessRawByEvo.put(evol, new Gen5BoundlessProfile.RawEvolution(method, extraInfo, species));
                            }
                        } else {
                            preservedRawEvolutions
                                    .computeIfAbsent(i, k -> new ArrayList<>())
                                    .add(new Gen5BoundlessProfile.RawEvolution(method, extraInfo, species));
                        }
                    }
                }
            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }
        addBurmyAltFormeEvolutions();
    }

    /**
     * Added for YAO (17/12/2026): resolves Boundless Black 2 form-encoded evolution targets
     * where bits 11..15 carry the target form number (e.g. Quilava + Dusk Stone -> Hisuian Typhlosion).
     */
    private Species resolveEvolutionTarget(Species from, int rawSpecies) {
        if (rawSpecies >= 1 && rawSpecies < pokes.length && pokes[rawSpecies] != null) {
            Species base = pokes[rawSpecies];
            // Regional alt forms (e.g. Alolan Vulpix -> Alolan Ninetales) preserve their form when
            // evolving into a target species that carries the same non-Mega form number.
            if (boundlessProfile && from != null && from.getFormeNumber() > 0 && !from.isMegaEvolution()) {
                int fn = from.getFormeNumber();
                if (base.isValidFormeNumber(fn)) {
                    Species f = base.getForme(fn);
                    if (f != null && !f.isMegaEvolution()) {
                        return f;
                    }
                }
            }
            return base;
        }
        if (boundlessProfile && rawSpecies >= 2048) {
            int baseSp = rawSpecies & 0x7FF;
            int targetForm = (rawSpecies >>> 11) & 0x1F;
            if (baseSp >= 1 && baseSp < pokes.length && pokes[baseSp] != null) {
                Species base = pokes[baseSp];
                if (targetForm > 0) {
                    if (base.isValidFormeNumber(targetForm)) {
                        return base.getForme(targetForm);
                    }
                    if (targetForm > 1 && base.isValidFormeNumber(targetForm - 1)) {
                        return base.getForme(targetForm - 1);
                    }
                }
                return base;
            }
        }
        return null;
    }

    private static EvolutionType mapBoundlessCustomEvolutionType(int method) {
        return switch (method) {
            case 32 -> EvolutionType.LEVEL_DAY;
            case 33 -> EvolutionType.LEVEL_NIGHT;
            case 34 -> EvolutionType.LEVEL_WITH_DARK;
            case 35 -> EvolutionType.LEVEL_RAIN;
            case 36 -> EvolutionType.HAPPINESS_DAY;
            case 37 -> EvolutionType.HAPPINESS_NIGHT;
            case 38, 39 -> EvolutionType.HAPPINESS;
            case 41, 44 -> EvolutionType.STONE;
            case 42 -> EvolutionType.FAIRY_AFFECTION;
            case 43 -> EvolutionType.LEVEL_DUSK;
            case 45 -> EvolutionType.LEVEL;
            default -> null;
        };
    }

    private void writeEvolutions() {
        splitLevelItemEvolutions();
        try {
            NARCArchive evoNARC = readNARC(romEntry.getFile("PokemonEvolutions"));
            int limit = Math.min(baseSpeciesLimit, evoNARC.files.size() - 1);
            for (int i = 1; i <= limit; i++) {
                Species pk = pokes[i];
                if (pk == null) continue;
                byte[] evoEntry = evoNARC.files.get(i);
                if (!boundlessProfile && pk.getNumber() == SpeciesIDs.nincada && romEntry.hasTweakFile("ShedinjaEvolutionTweak")) {
                    writeShedinjaEvolution();
                }
                int evosWritten = 0;
                for (Evolution evo : pk.getEvolutionsFrom()) {
                    if (evo.getType() == EvolutionType.NONE) continue;

                    Gen5BoundlessProfile.RawEvolution raw = boundlessProfile ? boundlessRawByEvo.get(evo) : null;
                    int typeIdx = Gen5Constants.evolutionTypeToIndex(evo.getType());
                    if (raw != null && (typeIdx < 0
                            || (raw.method() == 38 && evo.getType() == EvolutionType.HAPPINESS)
                            || (raw.method() == 45 && evo.getType() == EvolutionType.LEVEL)
                            || (evo.getExtraInfo() == raw.extraInfo()
                                && (evo.getTo().getNumber() == raw.target()
                                    || evo.getTo().getBaseNumber() == (raw.target() & 0x7FF))))) {
                        int targetWord = (evo.getTo().getBaseNumber() == (raw.target() & 0x7FF))
                                ? raw.target() : evo.getTo().getNumber();
                        int paramWord = (raw.method() == 34 || raw.method() == 45)
                                ? ((raw.extraInfo() & 0xFF00) | (evo.getExtraInfo() & 0xFF))
                                : (raw.method() == 38 ? raw.extraInfo() : evo.getExtraInfo());
                        writeWord(evoEntry, evosWritten * 6, raw.method());
                        writeWord(evoEntry, evosWritten * 6 + 2, paramWord);
                        writeWord(evoEntry, evosWritten * 6 + 4, targetWord);
                    } else if (typeIdx >= 0) {
                        writeWord(evoEntry, evosWritten * 6, typeIdx);
                        writeWord(evoEntry, evosWritten * 6 + 2, evo.getExtraInfo());
                        writeWord(evoEntry, evosWritten * 6 + 4, evo.getTo().getNumber());
                    } else {
                        continue;
                    }
                    evosWritten++;
                    if (evosWritten == 7) {
                        break;
                    }
                }
                if (boundlessProfile) {
                    List<Gen5BoundlessProfile.RawEvolution> preserved = preservedRawEvolutions.get(i);
                    if (preserved != null) {
                        for (Gen5BoundlessProfile.RawEvolution raw : preserved) {
                            if (evosWritten >= 7) break;
                            writeWord(evoEntry, evosWritten * 6, raw.method());
                            writeWord(evoEntry, evosWritten * 6 + 2, raw.extraInfo());
                            writeWord(evoEntry, evosWritten * 6 + 4, raw.target());
                            evosWritten++;
                        }
                    }
                }
                while (evosWritten < 7) {
                    writeWord(evoEntry, evosWritten * 6, 0);
                    writeWord(evoEntry, evosWritten * 6 + 2, 0);
                    writeWord(evoEntry, evosWritten * 6 + 4, 0);
                    evosWritten++;
                }
            }
            writeNARC(romEntry.getFile("PokemonEvolutions"), evoNARC);
        } catch (IOException e) {
            throw new RomIOException(e);
        }
        mergeLevelItemEvolutions();
    }

    private void writeShedinjaEvolution() throws IOException {
        Species nincada = pokes[SpeciesIDs.nincada];

        // When the "Limit Pokemon" setting is enabled and Gen 3 is disabled, or when
        // "Random Every Level" evolutions are selected, we end up clearing out Nincada's
        // vanilla evolutions. In that case, there's no point in even worrying about
        // Shedinja, so just return.
        if (nincada.getEvolutionsFrom().size() < 2) {
            return;
        }
        Species extraEvolution = nincada.getEvolutionsFrom().get(1).getTo();

        // Update the evolution overlay to point towards our custom code in the expanded arm9.
        byte[] evolutionOverlay = readOverlay(romEntry.getIntValue("EvolutionOvlNumber"));
        genericIPSPatch(evolutionOverlay, "ShedinjaEvolutionOvlTweak");
        writeOverlay(romEntry.getIntValue("EvolutionOvlNumber"), evolutionOverlay);

        // Relies on arm9 already being extended, which it *should* have been in loadedROM
        genericIPSPatch(arm9, "ShedinjaEvolutionTweak");

        // After applying the tweak, Shedinja's ID is simply pc-relative loaded, so just
        // update the constant
        int offset = romEntry.getIntValue("ShedinjaSpeciesOffset");
        if (offset > 0) {
            IOFunctions.writeFullInt(arm9, offset, extraEvolution.getNumber());
        }
    }

    @Override
    public void removeImpossibleEvolutions(boolean changeMoveEvos, boolean useEstimatedLevels) {

        Map<Integer, List<MoveLearnt>> movesets = this.getMovesLearnt();
        for (Species pkmn : pokes) {
            if (pkmn != null) {
                for (Evolution evo : pkmn.getEvolutionsFrom()) {
                    if (changeMoveEvos && evo.getType() == EvolutionType.WITH_MOVE) {
                        // read move
                        int move = evo.getExtraInfo();
                        int levelLearntAt = 1;
                        for (MoveLearnt ml : movesets.get(evo.getFrom().getNumber())) {
                            if (ml.move == move) {
                                levelLearntAt = ml.level;
                                break;
                            }
                        }
                        if (levelLearntAt == 1) {
                            // override for piloswine: Set to level 45 (or estimatedLevel if useEstimatedLevels)
                            levelLearntAt = useEstimatedLevels ? evo.getEstimatedEvoLvl() : 45;
                        }
                        // change to pure level evo (use levelLearntAt over the estimatedEvoLvl)
                        markImprovedEvolutions(pkmn);
                        evo.updateEvolutionMethod(EvolutionType.LEVEL, levelLearntAt);
                    }
                    // Pure Trade
                    if (evo.getType() == EvolutionType.TRADE) {
                        // Replace w/ level 37 (or estimated level is useEstimatedLevels)
                        markImprovedEvolutions(pkmn);
                        evo.updateEvolutionMethod(EvolutionType.LEVEL, 37, useEstimatedLevels);
                    }
                    // Trade w/ Item
                    if (evo.getType() == EvolutionType.TRADE_ITEM) {
                        markImprovedEvolutions(pkmn);
                        if (evo.getFrom().getNumber() == SpeciesIDs.slowpoke) {
                            // Slowpoke is awkward - it already has a level evo
                            // So we can't do Level up w/ Held Item
                            // Put Water Stone instead
                            evo.updateEvolutionMethod(EvolutionType.STONE, ItemIDs.waterStone, useEstimatedLevels);
                        } else {
                            evo.updateEvolutionMethod(EvolutionType.ITEM, evo.getExtraInfo(), useEstimatedLevels);
                        }
                    }
                    if (evo.getType() == EvolutionType.TRADE_SPECIAL) {
                        // This is the karrablast <-> shelmet trade
                        // Replace it with Level up w/ Other Species in Party
                        // (22)
                        // Based on what species we're currently dealing with
                        markImprovedEvolutions(pkmn);
                        evo.updateEvolutionMethod(EvolutionType.WITH_OTHER,
                                (evo.getFrom().getNumber() == SpeciesIDs.karrablast ? SpeciesIDs.shelmet : SpeciesIDs.karrablast),
                                useEstimatedLevels);
                    }
                }
            }
        }

    }

    @Override
    public void makeEvolutionsEasier(boolean changeWithOtherEvos, boolean useEstimatedLevels) {

        // Reduce the amount of happiness required to evolve.
        int offset = find(arm9, Gen5Constants.friendshipValueForEvoLocator);
        if (offset > 0) {
            // Amount of required happiness for HAPPINESS evolutions.
            if (arm9[offset] == (byte) GlobalConstants.vanillaHappinessToEvolve) {
                arm9[offset] = (byte) GlobalConstants.easierHappinessToEvolve;
            }
            // Amount of required happiness for HAPPINESS_DAY evolutions.
            if (arm9[offset + 20] == (byte) GlobalConstants.vanillaHappinessToEvolve) {
                arm9[offset + 20] = (byte) GlobalConstants.easierHappinessToEvolve;
            }
            // Amount of required happiness for HAPPINESS_NIGHT evolutions.
            if (arm9[offset + 38] == (byte) GlobalConstants.vanillaHappinessToEvolve) {
                arm9[offset + 38] = (byte) GlobalConstants.easierHappinessToEvolve;
            }
        }


        // modified from FVX (19/10/2026): easier evolution removes environmental restrictions.
        simplifyEvolutionRequirements(useEstimatedLevels);
    }

    @Override
    public List<String> getLocationNamesForEvolution(EvolutionType et) {
        if (!et.usesLocation()) {
            throw new IllegalArgumentException(et + " is not a location-based EvolutionType.");
        }
        if (!loadedWildMapNames) {
            loadWildMapNames();
        }
        int mapIndex = Gen5Constants.getMapIndexForLocationEvolution(et, romEntry.getRomType());
        return Collections.singletonList(wildMapNames.get(mapIndex));
    }

    @Override
    public boolean hasShopSupport() {
        return true;
    }

    @Override
    public boolean canChangeShopSizes() {
        return true;
    }

    @Override
    public boolean canChangeTrainerText() {
        return !boundlessProfile;
    }

    @Override
    public boolean canChangeStaticPokemon() {
        return super.canChangeStaticPokemon();
    }

    @Override
    public List<Integer> getMovesBannedFromLevelup() {
        if (!boundlessProfile || boundlessUnusedMoves.isEmpty()) {
            return super.getMovesBannedFromLevelup();
        }
        List<Integer> banned = new ArrayList<>(super.getMovesBannedFromLevelup());
        banned.addAll(boundlessUnusedMoves);
        return banned;
    }

    @Override
    public int maxTrainerNameLength() {
        return 10;// based off the english ROMs
    }

    @Override
    public TrainerNameMode trainerNameMode() {
        return TrainerNameMode.MAX_LENGTH;
    }

    @Override
    public List<Integer> getTCNameLengthsByTrainer() {
        // not needed
        return new ArrayList<>();
    }

    @Override
    public int maxTrainerClassNameLength() {
        return 12;// based off the english ROMs
    }

    @Override
    public boolean fixedTrainerClassNamesLength() {
        return false;
    }

    @Override
    public List<Integer> getDoublesTrainerClasses() {
        int[] doublesClasses = romEntry.getArrayValue("DoublesTrainerClasses");
        List<Integer> doubles = new ArrayList<>();
        for (int tClass : doublesClasses) {
            doubles.add(tClass);
        }
        return doubles;
    }

    @Override
    public String getDefaultExtension() {
        return "nds";
    }

    @Override
    public int abilitiesPerSpecies() {
        return 3;
    }

    @Override
    public int highestAbilityIndex() {
        return boundlessProfile
                ? Gen5BoundlessProfile.highestAbilityIndex(abilityNames)
                : Gen5Constants.highestAbilityIndex;
    }

    @Override
    public int internalStringLength(String string) {
        return ssd.lengthFor(string);
    }

    @Override
    public boolean setIntroPokemon(Species pk) {
        try {
            int introPokemon = pk.getNumber();
            // Assume alt formes can't be used. I haven't actually tested this, but it seemed like the safer guess.
            if (!pk.isBaseForme()) {
                return false;
            }
            byte[] introGraphicOverlay = readOverlay(romEntry.getIntValue("IntroGraphicOvlNumber"));
            int offset = find(introGraphicOverlay, Gen5Constants.introGraphicPrefix);
            if (offset > 0) {
                offset += Gen5Constants.introGraphicPrefix.length() / 2; // because it was a prefix
                // offset is now pointing at the species constant that gets pc-relative
                // loaded to determine what sprite to load.
                writeWord(introGraphicOverlay, offset, introPokemon);
                writeOverlay(romEntry.getIntValue("IntroGraphicOvlNumber"), introGraphicOverlay);
            }

            if (romEntry.getRomType() == Gen5Constants.Type_BW) {
                byte[] introCryOverlay = readOverlay(romEntry.getIntValue("IntroCryOvlNumber"));
                offset = find(introCryOverlay, Gen5Constants.bw1IntroCryPrefix);
                if (offset > 0) {
                    offset += Gen5Constants.bw1IntroCryPrefix.length() / 2; // because it was a prefix
                    // The function starting from the offset looks like this:
                    // mov r0, #0x8f
                    // str r1, [sp, #local_94]
                    // lsl r0, r0, #0x2
                    // mov r2, #0x40
                    // mov r3, #0x0
                    // bl PlayCry
                    // [rest of the function...]
                    // pop { r3, r4, r5, r6, r7, pc }
                    // C0 46 (these are useless padding bytes)
                    // To make this more extensible, we want to pc-relative load a species ID into r0 instead.
                    // Start by moving everything below the left shift up by 2 bytes. We won't need the left
                    // shift later, and it will give us 4 bytes after the pop to use for the ID.
                    for (int i = offset + 6; i < offset + 40; i++) {
                        introCryOverlay[i - 2] = introCryOverlay[i];
                    }

                    // The call to PlayCry needs to be adjusted as well, since it got moved.
                    introCryOverlay[offset + 10]++;

                    // Now write the species ID in the 4 bytes of space now available at the bottom,
                    // and then write a pc-relative load to this species ID at the offset.
                    IOFunctions.writeFullInt(introCryOverlay, offset + 38, introPokemon);
                    introCryOverlay[offset] = 0x9;
                    introCryOverlay[offset + 1] = 0x48;
                    writeOverlay(romEntry.getIntValue("IntroCryOvlNumber"), introCryOverlay);
                }
            } else {
                byte[] introCryOverlay = readOverlay(romEntry.getIntValue("IntroCryOvlNumber"));
                offset = find(introCryOverlay, Gen5Constants.bw2IntroCryLocator);
                if (offset > 0) {
                    // offset is now pointing at the species constant that gets pc-relative
                    // loaded to determine what cry to play.
                    writeWord(introCryOverlay, offset, introPokemon);
                    writeOverlay(romEntry.getIntValue("IntroCryOvlNumber"), introCryOverlay);
                }
            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }
        return true;
    }

    @Override
    public Set<Item> getOPShopItems() {
        return itemIdsToSet(Gen5Constants.opShopItems);
    }

    private List<String> abilityDescriptions;

    @Override
    public String abilityName(int number) {
        return abilityNames.get(number);
    }

    @Override
    public String abilityDescription(int number) {
        if (abilityDescriptions == null) {
            try {
                int offset = romEntry.getIntValue("AbilityNamesTextOffset");
                List<String> cand = offset > 0 ? getStrings(false, offset + 1) : List.of();
                abilityDescriptions = (cand != null && cand.size() >= 100) ? cand : List.of();
            } catch (RuntimeException e) {
                abilityDescriptions = List.of();
            }
        }
        return number >= 0 && number < abilityDescriptions.size() ? abilityDescriptions.get(number) : "";
    }

    @Override
    public Map<Integer, List<Integer>> getAbilityVariations() {
        return Gen5Constants.abilityVariations;
    }

    @Override
    public List<Integer> getUselessAbilities() {
        return new ArrayList<>(Gen5Constants.uselessAbilities);
    }

    @Override
    public boolean isTrainerPokemonUseBaseFormeAbilities() {
        return true;
    }

    @Override
    public boolean hasMegaEvolutions() {
        return boundlessProfile && !getMegaEvolutions().isEmpty();
    }

    private boolean earlyPlayerMegaApplied = false;

    @Override
    public FeatureAvailability checkEarlyPlayerMega() {
        if (!boundlessProfile) {
            return super.checkEarlyPlayerMega();
        }
        if (earlyPlayerMegaApplied || Gen5BoundlessProfile.canApplyEarlyPlayerMega(scriptNarc)) {
            return FeatureAvailability.yes();
        }
        return FeatureAvailability.no("Boundless Black 2 story scripts did not match any expected Mega unlock hook.");
    }

    @Override
    public List<EarlyMegaMilestone> getEarlyPlayerMegaMilestones() {
        if (!boundlessProfile) {
            return super.getEarlyPlayerMegaMilestones();
        }
        return Gen5BoundlessProfile.getEarlyPlayerMegaMilestones(scriptNarc);
    }

    @Override
    public PatchResult applyEarlyPlayerMega() {
        return applyEarlyPlayerMega("start");
    }

    @Override
    public PatchResult applyEarlyPlayerMega(String milestoneId) {
        if (!boundlessProfile) {
            return super.applyEarlyPlayerMega(milestoneId);
        }
        if (earlyPlayerMegaApplied) {
            return PatchResult.applied("Early player Mega access was already applied.");
        }
        String note = Gen5BoundlessProfile.applyEarlyPlayerMega(scriptNarc, milestoneId);
        if (note == null) {
            return PatchResult.notApplied("Boundless Black 2 story scripts did not match any expected Mega unlock hook.");
        }
        earlyPlayerMegaApplied = true;
        return PatchResult.applied(note);
    }

    private List<Integer> getFieldItemIds() {
        List<Integer> fieldItems = new ArrayList<>();
        // normal items
        int scriptFileNormal = romEntry.getIntValue("ItemBallsScriptOffset");
        int scriptFileHidden = romEntry.getIntValue("HiddenItemsScriptOffset");
        int[] skipTable = romEntry.getArrayValue("ItemBallsSkip");
        int[] skipTableH = romEntry.getArrayValue("HiddenItemsSkip");
        int setVarNormal = Gen5Constants.normalItemSetVarCommand;
        int setVarHidden = Gen5Constants.hiddenItemSetVarCommand;

        byte[] itemScripts = scriptNarc.files.get(scriptFileNormal);
        int offset = 0;
        int skipTableOffset = 0;
        while (true) {
            int part1 = readWord(itemScripts, offset);
            if (part1 == Gen5Constants.scriptListTerminator) {
                // done
                break;
            }
            int offsetInFile = readRelativePointer(itemScripts, offset);
            offset += 4;
            if (offsetInFile > itemScripts.length) {
                break;
            }
            if (skipTableOffset < skipTable.length && (skipTable[skipTableOffset] == (offset / 4) - 1)) {
                skipTableOffset++;
                continue;
            }
            int command = readWord(itemScripts, offsetInFile + 2);
            int variable = readWord(itemScripts, offsetInFile + 4);
            if (command == setVarNormal && variable == Gen5Constants.normalItemVarSet) {
                int item = readWord(itemScripts, offsetInFile + 6);
                fieldItems.add(item);
            }

        }

        // hidden items
        byte[] hitemScripts = scriptNarc.files.get(scriptFileHidden);
        offset = 0;
        skipTableOffset = 0;
        while (true) {
            int part1 = readWord(hitemScripts, offset);
            if (part1 == Gen5Constants.scriptListTerminator) {
                // done
                break;
            }
            int offsetInFile = readRelativePointer(hitemScripts, offset);
            if (offsetInFile > hitemScripts.length) {
                break;
            }
            offset += 4;
            if (skipTableOffset < skipTable.length && (skipTableH[skipTableOffset] == (offset / 4) - 1)) {
                skipTableOffset++;
                continue;
            }
            int command = readWord(hitemScripts, offsetInFile + 2);
            int variable = readWord(hitemScripts, offsetInFile + 4);
            if (command == setVarHidden && variable == Gen5Constants.hiddenItemVarSet) {
                int item = readWord(hitemScripts, offsetInFile + 6);
                fieldItems.add(item);
            }

        }

        return fieldItems;
    }

    private void setFieldItemIds(List<Integer> fieldItems) {
        Iterator<Integer> iterItems = fieldItems.iterator();

        // normal items
        int scriptFileNormal = romEntry.getIntValue("ItemBallsScriptOffset");
        int scriptFileHidden = romEntry.getIntValue("HiddenItemsScriptOffset");
        int[] skipTable = romEntry.getArrayValue("ItemBallsSkip");
        int[] skipTableH = romEntry.getArrayValue("HiddenItemsSkip");
        int setVarNormal = Gen5Constants.normalItemSetVarCommand;
        int setVarHidden = Gen5Constants.hiddenItemSetVarCommand;

        byte[] itemScripts = scriptNarc.files.get(scriptFileNormal);
        int offset = 0;
        int skipTableOffset = 0;
        while (true) {
            int part1 = readWord(itemScripts, offset);
            if (part1 == Gen5Constants.scriptListTerminator) {
                // done
                break;
            }
            int offsetInFile = readRelativePointer(itemScripts, offset);
            offset += 4;
            if (offsetInFile > itemScripts.length) {
                break;
            }
            if (skipTableOffset < skipTable.length && (skipTable[skipTableOffset] == (offset / 4) - 1)) {
                skipTableOffset++;
                continue;
            }
            int command = readWord(itemScripts, offsetInFile + 2);
            int variable = readWord(itemScripts, offsetInFile + 4);
            if (command == setVarNormal && variable == Gen5Constants.normalItemVarSet) {
                int item = iterItems.next();
                writeWord(itemScripts, offsetInFile + 6, item);
            }

        }

        // hidden items
        byte[] hitemScripts = scriptNarc.files.get(scriptFileHidden);
        offset = 0;
        skipTableOffset = 0;
        while (true) {
            int part1 = readWord(hitemScripts, offset);
            if (part1 == Gen5Constants.scriptListTerminator) {
                // done
                break;
            }
            int offsetInFile = readRelativePointer(hitemScripts, offset);
            offset += 4;
            if (offsetInFile > hitemScripts.length) {
                break;
            }
            if (skipTableOffset < skipTable.length && (skipTableH[skipTableOffset] == (offset / 4) - 1)) {
                skipTableOffset++;
                continue;
            }
            int command = readWord(hitemScripts, offsetInFile + 2);
            int variable = readWord(hitemScripts, offsetInFile + 4);
            if (command == setVarHidden && variable == Gen5Constants.hiddenItemVarSet) {
                int item = iterItems.next();
                writeWord(hitemScripts, offsetInFile + 6, item);
            }

        }
    }

    @Override
    public List<Item> getFieldItems() {
        List<Integer> fieldItemsIds = getFieldItemIds();
        List<Item> fieldItems = new ArrayList<>();

        for (int id : fieldItemsIds) {
            Item item = items.get(id);
            if (item.isAllowed()) {
                fieldItems.add(item);
            }
        }

        return fieldItems;
    }

    @Override
    public Map<Integer, String> getItemDescriptions() {
        Map<Integer, String> out = new LinkedHashMap<>();
        try {
            int offset = romEntry.getIntValue("ItemDescriptionsTextOffset");
            if (offset <= 0) return out;
            List<String> descs = getStrings(false, offset);
            if (descs == null) return out;
            for (int i = 1; i < descs.size(); i++) {
                String d = descs.get(i);
                if (d == null) continue;
                String clean = d.replace("\\xFFFE", " ").replace("\\xFFFF", " ").replace("\\n", " ")
                        .replace('\n', ' ').replace('\r', ' ').replaceAll("\\s+", " ").trim();
                if (!clean.isEmpty() && !clean.equals("???") && !clean.equals("---")) {
                    out.put(i, clean);
                }
            }
        } catch (RuntimeException ignored) {
        }
        return out;
    }

    @Override
    public void setFieldItems(List<Item> fieldItems) {
        checkFieldItemsTMsReplaceTMs(fieldItems);

        List<Integer> fieldItemsIds = getFieldItemIds();
        Iterator<Item> iterItems = fieldItems.iterator();

        for (int i = 0; i < fieldItemsIds.size(); i++) {
            Item current = items.get(fieldItemsIds.get(i));
            if (current.isAllowed()) {
                // Replace it
                fieldItemsIds.set(i, iterItems.next().getId());
            }
        }

        this.setFieldItemIds(fieldItemsIds);
        // Added for YAO (17/12/2026): also randomize safe scripted NPC item gifts (including NPC-given TMs)
        // while keeping Key Items, HMs, and tutorial Poke Balls untouched.
        randomizeSafeScriptedNpcGifts(fieldItems);
    }

    /**
     * Added for YAO (17/12/2026): Boundless Black 2 extra TM table {u16 itemId, u16 moveId, u16 tmNum, u16 tmIdx}
     * starting at itemId=1024 (MT96, tmIdx=101) through itemId=1122 (MT194, tmIdx=199) in ARM9.
     */
    private void randomizeBoundlessExtraTMs(List<Integer> standardMoveIndexes,
                                            List<String> itemDescriptions,
                                            List<String> moveDescriptions) {
        int tableOff = findBoundlessExtraTmTableOffset();
        if (tableOff < 0) {
            return;
        }
        int count = 0;
        while (tableOff + (count + 1) * 8 <= arm9.length && count < 120) {
            int itemId = readWord(arm9, tableOff + count * 8);
            int tmNum = readWord(arm9, tableOff + count * 8 + 4);
            if (itemId != 1024 + count || tmNum != 96 + count) {
                break;
            }
            count++;
        }
        if (count == 0) {
            return;
        }

        Set<Integer> excluded = new HashSet<>(standardMoveIndexes);
        excluded.addAll(getHMMoves());
        for (int b = 0; b < GlobalConstants.bannedRandomMoves.length; b++) {
            if (GlobalConstants.bannedRandomMoves[b]) {
                excluded.add(b);
            }
        }
        excluded.add(MoveIDs.struggle);
        excluded.add(MoveIDs.sketch);
        excluded.add(MoveIDs.chatter);

        List<Integer> candidates = new ArrayList<>();
        if (this.moves != null) {
            for (int id = 1; id < this.moves.length; id++) {
                Move m = this.moves[id];
                if (m == null || excluded.contains(id)) {
                    continue;
                }
                if (m.name == null || m.name.isBlank() || m.name.startsWith("---")) {
                    continue;
                }
                if (id >= moveDescriptions.size()) {
                    continue;
                }
                candidates.add(id);
            }
        }
        if (candidates.size() < count) {
            return;
        }

        long seed = 0x9E3779B97F4A7C15L;
        for (int m : standardMoveIndexes) {
            seed = seed * 31L + m;
        }
        Collections.shuffle(candidates, new Random(seed));

        for (int k = 0; k < count; k++) {
            int entryOff = tableOff + k * 8;
            int itemId = readWord(arm9, entryOff);
            int newMoveId = candidates.get(k);
            writeWord(arm9, entryOff + 2, newMoveId);
            if (itemId >= 0 && itemId < itemDescriptions.size() && newMoveId < moveDescriptions.size()) {
                itemDescriptions.set(itemId, moveDescriptions.get(newMoveId));
            }
        }
    }

    private int findBoundlessExtraTmTableOffset() {
        if (arm9 == null || arm9.length < 32) {
            return -1;
        }
        for (int off = 0; off + 16 <= arm9.length; off += 2) {
            if (readWord(arm9, off) == 1024
                    && readWord(arm9, off + 4) == 96
                    && readWord(arm9, off + 6) == 101
                    && readWord(arm9, off + 8) == 1025
                    && readWord(arm9, off + 12) == 97
                    && readWord(arm9, off + 14) == 102) {
                return off;
            }
        }
        return -1;
    }

    /**
     * Added for YAO (17/12/2026): randomize scripted NPC GiveItem calls across a/0/5/6 (skipping ground item
     * balls and hidden items, already handled above). Matches the 16-byte Gen 5 sequence:
     * 2A 00 00 80 [itemId:u16] 2A 00 01 80 [qty:u16] 1C 00 [0AF5|07E4|07E5].
     * Protects Key Items, HMs, disallowed items, and Poke Balls (id 4, used in catching tutorials).
     */
    private void randomizeSafeScriptedNpcGifts(List<Item> fieldItems) {
        String mode = getNpcGiftItemsMode();
        if ("off".equals(mode) || scriptNarc == null || scriptNarc.files == null || fieldItems == null || fieldItems.isEmpty()) {
            return;
        }
        boolean doTms = "tms_only".equals(mode) || "all".equals(mode);
        boolean doItems = "items_only".equals(mode) || "all".equals(mode);
        List<Item> tmPool = new ArrayList<>();
        List<Item> nonTmPool = new ArrayList<>();
        for (Item it : fieldItems) {
            if (it == null || !it.isAllowed()) {
                continue;
            }
            if (it.isTM()) {
                tmPool.add(it);
            } else {
                nonTmPool.add(it);
            }
        }
        if (tmPool.isEmpty()) {
            for (Item it : items) {
                if (it != null && it.isAllowed() && it.isTM()) {
                    tmPool.add(it);
                }
            }
        }
        if (nonTmPool.isEmpty()) {
            for (Item it : items) {
                if (it != null && it.isAllowed() && !it.isTM()) {
                    nonTmPool.add(it);
                }
            }
        }
        if (nonTmPool.isEmpty()) {
            return;
        }

        long seed = 0x517CC1B727220A95L;
        for (Item it : fieldItems) {
            seed = seed * 31L + (it == null ? 0 : it.getId());
        }
        Random rng = new Random(seed);
        Collections.shuffle(tmPool, rng);
        int tmCursor = 0;

        int scriptFileNormal = romEntry.getIntValue("ItemBallsScriptOffset");
        int scriptFileHidden = romEntry.getIntValue("HiddenItemsScriptOffset");

        for (int fileIdx = 0; fileIdx < scriptNarc.files.size(); fileIdx++) {
            if (fileIdx == scriptFileNormal || fileIdx == scriptFileHidden) {
                continue;
            }
            // Added for YAO (17/12/2026): Boundless Black 2 script file 856 is the player's room Wii
            // QoL menu (Infinite Rare Candy, Mints, Ability Capsules, etc.) and must never be modified.
            if (boundlessProfile && fileIdx == 856) {
                continue;
            }
            byte[] scr = scriptNarc.files.get(fileIdx);
            if (scr == null || scr.length < 16) {
                continue;
            }
            for (int pos = 0; pos <= scr.length - 16; pos++) {
                if (scr[pos] == 0x2A && scr[pos + 1] == 0x00
                        && scr[pos + 2] == 0x00 && scr[pos + 3] == (byte) 0x80
                        && scr[pos + 6] == 0x2A && scr[pos + 7] == 0x00
                        && scr[pos + 8] == 0x01 && scr[pos + 9] == (byte) 0x80
                        && scr[pos + 12] == 0x1C && scr[pos + 13] == 0x00) {
                    int func = readWord(scr, pos + 14);
                    if (func != 0x0AF5 && func != 0x07E4 && func != 0x07E5) {
                        continue;
                    }
                    int origId = readWord(scr, pos + 4);
                    int qty = readWord(scr, pos + 10);
                    if (origId <= 0 || origId >= items.size() || qty < 1 || qty > 99) {
                        continue;
                    }
                    // Keep Poke Balls (id 4) untouched so catching tutorials never break.
                    if (origId == 4) {
                        continue;
                    }
                    // Added for YAO (17/12/2026): never randomize Boundless Black 2 QoL items
                    // (Nature Mints 749-769, Ability Capsule 770, Ability Patch 771, Bottle Caps 811-812,
                    // Infinite Rare Candy 887) in scripted gifts.
                    if (boundlessProfile && ((origId >= 749 && origId <= 771)
                            || origId == 811 || origId == 812 || origId == 887)) {
                        continue;
                    }
                    Item orig = items.get(origId);
                    if (orig == null || !orig.isAllowed()) {
                        continue;
                    }
                    Item replacement;
                    if (orig.isTM()) {
                        if (!doTms || tmPool.isEmpty()) {
                            continue;
                        }
                        replacement = tmPool.get(tmCursor % tmPool.size());
                        tmCursor++;
                    } else {
                        if (!doItems) {
                            continue;
                        }
                        replacement = nonTmPool.get(rng.nextInt(nonTmPool.size()));
                    }
                    writeWord(scr, pos + 4, replacement.getId());
                    pos += 15;
                }
            }
        }
    }

    @Override
    public Set<Item> getRequiredFieldTMs() {
        return itemIdsToSet(romEntry.getRomType() == Gen5Constants.Type_BW ?
                Gen5Constants.bw1RequiredFieldTMs : Gen5Constants.bw2RequiredFieldTMs);
    }

    // modified from FVX (19/10/2026): preserve native egg and fused-form checks while accepting other species/genders.
    private int anySpeciesTradeOverlay() {
        return romEntry.getRomType() == Gen5Constants.Type_BW2 ? 36 : 21;
    }

    @Override
    public FeatureAvailability checkAnySpeciesInGameTrades() {
        if (anySpeciesInGameTradeEnabled) return FeatureAvailability.yes();
        try {
            byte[] overlay = readOverlay(anySpeciesTradeOverlay());
            return AnySpeciesTradePatch.gen5RuntimeSites(overlay, romEntry.getRomType() == Gen5Constants.Type_BW2).size() == 1
                    ? FeatureAvailability.yes()
                    : FeatureAvailability.no("The NPC trade validation function does not match the expected layout.");
        } catch (IOException | RuntimeException e) {
            return FeatureAvailability.no("Could not inspect NPC trade validation: " + e.getMessage());
        }
    }

    @Override
    public PatchResult applyAnySpeciesInGameTrades() {
        if (anySpeciesInGameTradeEnabled) return PatchResult.applied("NPC trades already accept any non-egg species.");
        FeatureAvailability support = checkAnySpeciesInGameTrades();
        if (!support.available()) return PatchResult.notApplied(support.reason());
        try {
            byte[] overlay = readOverlay(anySpeciesTradeOverlay()).clone();
            var sites = AnySpeciesTradePatch.gen5RuntimeSites(overlay, romEntry.getRomType() == Gen5Constants.Type_BW2);
            if (sites.size() != 1) return PatchResult.notApplied("NPC trade validation changed before patching; it was left untouched.");
            AnySpeciesTradePatch.applyGen5Runtime(overlay, sites);
            writeOverlay(anySpeciesTradeOverlay(), overlay);
            anySpeciesInGameTradeEnabled = true;
            return PatchResult.applied("NPC trades accept any species or gender. Eggs and unsafe fused forms remain rejected.");
        } catch (IOException | RuntimeException e) {
            return PatchResult.notApplied("NPC trade validation could not be saved: " + e.getMessage());
        }
    }

    @Override
    public List<InGameTrade> getInGameTrades() {
        List<InGameTrade> trades = new ArrayList<>();
        try {
            NARCArchive tradeNARC = this.readNARC(romEntry.getFile("InGameTrades"));
            List<String> tradeStrings = getStrings(false, romEntry.getIntValue("IngameTradesTextOffset"));
            int[] unused = romEntry.getArrayValue("TradesUnused");
            int unusedOffset = 0;
            int tableSize = tradeNARC.files.size();

            for (int entry = 0; entry < tableSize; entry++) {
                if (unusedOffset < unused.length && unused[unusedOffset] == entry) {
                    unusedOffset++;
                    continue;
                }
                byte[] tfile = tradeNARC.files.get(entry);
                Species requested = pokes[readLong(tfile, 0x5C)];
                Species given = pokes[readLong(tfile, 4)];
                InGameTrade trade = new InGameTrade(requested, given);
                trade.setNickname(tradeStrings.get(entry * 2));
                trade.setIVs(new int[6]);
                for (int iv = 0; iv < 6; iv++) {
                    trade.getIVs()[iv] = readLong(tfile, 0x10 + iv * 4);
                }
                trade.setOtId(readWord(tfile, 0x34));
                trade.setHeldItem(items.get(readLong(tfile, 0x4C)));
                trade.setOtName(tradeStrings.get(entry * 2 + 1));
                trades.add(trade);
            }
        } catch (Exception ex) {
            throw new RomIOException(ex);
        }

        return trades;

    }

    @Override
    public void setInGameTrades(List<InGameTrade> trades) {
        // info
        int tradeOffset = 0;
        List<InGameTrade> oldTrades = this.getInGameTrades();
        try {
            NARCArchive tradeNARC = this.readNARC(romEntry.getFile("InGameTrades"));
            List<String> tradeStrings = getStrings(false, romEntry.getIntValue("IngameTradesTextOffset"));
            int tradeCount = tradeNARC.files.size();
            int[] unused = romEntry.getArrayValue("TradesUnused");
            int unusedOffset = 0;
            for (int i = 0; i < tradeCount; i++) {
                if (unusedOffset < unused.length && unused[unusedOffset] == i) {
                    unusedOffset++;
                    continue;
                }
                byte[] tfile = tradeNARC.files.get(i);
                InGameTrade trade = trades.get(tradeOffset++);
                tradeStrings.set(i * 2, trade.getNickname());
                tradeStrings.set(i * 2 + 1, trade.getOtName());
                writeLong(tfile, 4, trade.getGivenSpecies().getNumber());
                writeLong(tfile, 8, 0); // disable forme
                for (int iv = 0; iv < 6; iv++) {
                    writeLong(tfile, 0x10 + iv * 4, trade.getIVs()[iv]);
                }
                writeLong(tfile, 0x2C, 0xFF); // random nature
                writeWord(tfile, 0x34, trade.getOtId());
                writeLong(tfile, 0x4C, trade.getHeldItem() == null ? 0 : trade.getHeldItem().getId());
                writeLong(tfile, 0x5C, trade.getRequestedSpecies().getNumber());
                if (!romEntry.getTradeScripts().isEmpty()) {
                    romEntry.getTradeScripts().get(i - unusedOffset).setPokemon(this,scriptNarc, trade.getRequestedSpecies(), trade.getGivenSpecies());
                }
            }
            this.writeNARC(romEntry.getFile("InGameTrades"), tradeNARC);
            this.setStrings(false, romEntry.getIntValue("IngameTradesTextOffset"), tradeStrings);
            // update what the people say when they talk to you
            unusedOffset = 0;
            int[] textOffsets = romEntry.getArrayValue("IngameTradePersonTextOffsets");
            for (int tr = 0; tr < textOffsets.length; tr++) {
                if (unusedOffset < unused.length && unused[unusedOffset] == tr+24) {
                    unusedOffset++;
                    continue;
                }
                if (textOffsets[tr] > 0) {
                    if (tr+24 >= oldTrades.size() || tr+24 >= trades.size()) {
                        break;
                    }
                    InGameTrade oldTrade = oldTrades.get(tr+24);
                    InGameTrade newTrade = trades.get(tr+24);
                    Map<String, String> replacements = new TreeMap<>();
                    replacements.put(oldTrade.getGivenSpecies().getName(), newTrade.getGivenSpecies().getName());
                    if (oldTrade.getRequestedSpecies() != newTrade.getRequestedSpecies()) {
                        replacements.put(oldTrade.getRequestedSpecies().getName(), newTrade.getRequestedSpecies().getName());
                    }
                    replaceAllStringsInEntry(textOffsets[tr], replacements);
                }
            }
        } catch (IOException ex) {
            throw new RomIOException(ex);
        }
    }

    private void replaceAllStringsInEntry(int entry, Map<String, String> replacements) {
        List<String> thisTradeStrings = this.getStrings(true, entry);
        int ttsCount = thisTradeStrings.size();
        for (int strNum = 0; strNum < ttsCount; strNum++) {
            String newString = thisTradeStrings.get(strNum);
            for (String old: replacements.keySet()) {
                newString = newString.replaceAll(old,replacements.get(old));
            }
            thisTradeStrings.set(strNum, newString);
        }
        this.setStrings(true, entry, thisTradeStrings);
    }

    @Override
    public boolean hasDVs() {
        return false;
    }

    @Override
    public int generationOfPokemon() {
        return 5;
    }

    @Override
    public void removeEvosForPokemonPool() {
        // slightly more complicated than gen2/3
        // we have to update a "baby table" too
        SpeciesSet pokemonIncluded = rPokeService.getAll(false);
        Set<Evolution> keepEvos = new HashSet<>();
        for (Species pk : pokes) {
            if (pk != null) {
                keepEvos.clear();
                for (Evolution evol : pk.getEvolutionsFrom()) {
                    if (pokemonIncluded.contains(evol.getFrom()) && pokemonIncluded.contains(evol.getTo())) {
                        keepEvos.add(evol);
                    } else {
                        evol.getTo().getEvolutionsTo().remove(evol);
                    }
                }
                pk.getEvolutionsFrom().retainAll(keepEvos);
            }
        }

        try {
            NARCArchive babyNARC = readNARC(romEntry.getFile("BabyPokemon"));
            // baby pokemon
            for (int i = 1; i <= Gen5Constants.pokemonCount; i++) {
                Species baby = pokes[i];
                while (!baby.getEvolutionsTo().isEmpty()) {
                    // Grab the first "to evolution" even if there are multiple
                    baby = baby.getEvolutionsTo().getFirst().getFrom();
                }
                writeWord(babyNARC.files.get(i), 0, baby.getNumber());
            }
            // finish up
            writeNARC(romEntry.getFile("BabyPokemon"), babyNARC);
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    @Override
    public boolean supportsFourStartingMoves() {
        return true;
    }

    @Override
    public List<Integer> getFieldMoves() {
        // cut, fly, surf, strength, flash, dig, teleport, waterfall,
        // sweet scent, dive
        return Gen5Constants.fieldMoves;
    }

    @Override
    public List<Integer> getEarlyRequiredHMMoves() {
        // BW1: cut
        // BW2: none
        if (romEntry.getRomType() == Gen5Constants.Type_BW2) {
            return Gen5Constants.bw2EarlyRequiredHMMoves;
        } else {
            return Gen5Constants.bw1EarlyRequiredHMMoves;
        }
    }

    @Override
    public List<Shop> getShops() {
        if (romEntry.getRomType() == Gen5Constants.Type_BW) {
            return getShopsBW();
        } else {
            return getShopsBW2();
        }
    }

    private List<Shop> getShopsBW() {
        int overlayNum = romEntry.getIntValue("ShopItemOvlNumber");
        int pointerTableOffset = romEntry.getIntValue("ShopPointerTableOffset");
        int sizeTableOffset = romEntry.getIntValue("ShopSizeTableOffset");
        int shopCount = romEntry.getIntValue("ShopCount");
        List<Shop> shops = new ArrayList<>();

        try {
            byte[] shopItemOverlay = readOverlay(overlayNum);

            for (int i = 0; i < shopCount; i++) {
                List<Item> shopItems = new ArrayList<>();

                int itemsSize = shopItemOverlay[sizeTableOffset + i];

                // In vanilla, the shop items are always stored in shopItemOverlay.
                // However, the RomHandler may repoint them to ARM9, in which case we need to read from there instead.
                int pointerOffset = pointerTableOffset + i * 4;
                int itemsOffset;
                byte[] itemsSource;
                if (isARM9Pointer(shopItemOverlay, pointerOffset)) {
                    itemsOffset = readARM9Pointer(shopItemOverlay, pointerOffset);
                    itemsSource = arm9;
                } else {
                    itemsOffset = readOverlayPointer(shopItemOverlay, overlayNum, pointerOffset);
                    itemsSource = shopItemOverlay;
                }

                for (int j = 0; j < itemsSize; j++) {
                    int id = readWord(itemsSource, itemsOffset + j * 2);
                    shopItems.add(items.get(id));
                }

                Shop shop = new Shop();
                shop.setItems(shopItems);
                shop.setName(shopNames.get(i));
                shop.setMainGame(Gen5Constants.getMainGameShops(romEntry.getRomType()).contains(i));
                shop.setSpecialShop(true);
                shops.add(shop);
            }

            int[] tmShops = romEntry.getArrayValue("TMShops");
            int[] regularShops = romEntry.getArrayValue("RegularShops");

            Arrays.stream(tmShops).forEach(i -> shops.get(i).setSpecialShop(false));
            Arrays.stream(regularShops).forEach(i -> shops.get(i).setSpecialShop(false));

            return shops;
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    private List<Shop> getShopsBW2() {
        int shopCount = romEntry.getIntValue("ShopCount");
        List<Shop> shops = new ArrayList<>();

        for (int i = 0; i < shopCount; i++) {
            List<Item> shopItems = new ArrayList<>();
            byte[] shopData = shopNarc.files.get(i);
            for (int j = 0; j < shopData.length; j += 2) {
                int id = readWord(shopData, j);
                shopItems.add(items.get(id));
            }

            Shop shop = new Shop();
            shop.setItems(shopItems);
            shop.setName(shopNames.get(i));
            shop.setMainGame(Gen5Constants.getMainGameShops(romEntry.getRomType()).contains(i));
            shop.setSpecialShop(true);
            shops.add(shop);
        }

        int[] tmShops = romEntry.getArrayValue("TMShops");
        int[] regularShops = romEntry.getArrayValue("RegularShops");

        Arrays.stream(tmShops).forEach(i -> shops.get(i).setSpecialShop(false));
        Arrays.stream(regularShops).forEach(i -> shops.get(i).setSpecialShop(false));

        return shops;
    }

    @Override
    public void setShops(List<Shop> shops) {
        if (romEntry.getRomType() == Gen5Constants.Type_BW) {
            setShopsBW(shops);
        } else {
            setShopsBW2(shops);
        }
    }

    private void setShopsBW(List<Shop> shops) {
        int overlayNum = romEntry.getIntValue("ShopItemOvlNumber");
        int pointerTableOffset = romEntry.getIntValue("ShopPointerTableOffset");
        int sizeTableOffset = romEntry.getIntValue("ShopSizeTableOffset");
        int shopCount = romEntry.getIntValue("ShopCount");
        if (shops.size() != shopCount) {
            throw new IllegalArgumentException("shops.size() must be: " + shopCount + ", is: " + shops.size());
        }

        try {
            byte[] shopItemOverlay = readOverlay(overlayNum);

            for (int i = 0; i < shopCount; i++) {
                List<Item> shopItems = shops.get(i).getItems();

                int oldItemsSize = shopItemOverlay[sizeTableOffset + i];
                shopItemOverlay[sizeTableOffset + i] = (byte) shopItems.size();

                // We always repoint to ARM9/ITCM.
                // This is wasteful memory-wise, since the overlay will keep the old (now unused) shop data.
                // It's an easier implementation though. If you want to fix it, I recommend writing a proper
                // data rewriting system, as the GameBoy RomHandler has. -- voliol 2025-06-15
                int pointerOffset = pointerTableOffset + i * 4;
                if (isARM9Pointer(shopItemOverlay, pointerOffset)) {
                    int oldItemsOffset = readARM9Pointer(shopItemOverlay, pointerOffset);
                    arm9FreedSpace.free(oldItemsOffset, oldItemsSize * 2);
                }
                int itemsOffset = arm9FreedSpace.findAndUnfree(shopItems.size() * 2);
                writeARM9Pointer(shopItemOverlay, pointerOffset, itemsOffset);

                for (int j = 0; j < shopItems.size(); j++) {
                    int id = shopItems.get(j).getId();
                    writeWord(arm9, itemsOffset + j * 2, id);
                }
            }
            writeOverlay(overlayNum, shopItemOverlay);
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    private void setShopsBW2(List<Shop> shops) {
        int shopCount = romEntry.getIntValue("ShopCount");
        if (shops.size() != shopCount) {
            throw new IllegalArgumentException("shops.size() must be: " + shopCount + ", is: " + shops.size());
        }

        writeBW2ShopSizes(shops);
        writeBW2ShopItems(shops);
    }

    private void writeBW2ShopSizes(List<Shop> shops) {
        // Shop sizes are stored separately (and redundantly) from the shop items,
        // in a file which also contains some other data of unknown purpose.
        // The sizes for the extant/vanilla shops are followed by a bunch of 0x00,
        // which could *possibly* be unused entries in the same table,
        // meaning they could be overwritten to add sizes for new shops.
        try {
            String fileName = romEntry.getFile("ShopSizes");
            int offset = romEntry.getIntValue("ShopSizesOffset");

            byte[] sizesFile = readFile(fileName);
            for (int i = 0; i < shops.size(); i++) {
                sizesFile[i + offset] = (byte) (shops.get(i).getItems().size());
            }
            writeFile(fileName, sizesFile);
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    private void writeBW2ShopItems(List<Shop> shops) {
        try {
            for (int i = 0; i < shops.size(); i++) {
                List<Item> shopContents = shops.get(i).getItems();
                Iterator<Item> iterItems = shopContents.iterator();
                byte[] shop = new byte[shopContents.size() * 2];
                for (int j = 0; j < shop.length; j += 2) {
                    writeWord(shop, j, iterItems.next().getId());
                }
                shopNarc.files.set(i, shop);
            }
            writeNARC(romEntry.getFile("ShopItems"), shopNarc);
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    @Override
    public List<Integer> getShopPrices() {
        List<Integer> prices = new ArrayList<>();
        prices.add(0);
        try {
            NARCArchive itemPriceNarc = this.readNARC(romEntry.getFile("ItemData"));
            for (int i = 1; i < itemPriceNarc.files.size(); i++) {
                prices.add(readWord(itemPriceNarc.files.get(i), 0) * 10);
            }
            writeNARC(romEntry.getFile("ItemData"), itemPriceNarc);
        } catch (IOException e) {
            throw new RomIOException(e);
        }
        return prices;
    }

    @Override
    protected Map<Integer, Integer> getBalancedShopPrices() {
        return Gen5Constants.balancedItemPrices;
    }

    @Override
    // Internally, item prices are stored as multiples of 10,
    // so the last digit of each input price will be ignored.
    public void setShopPrices(List<Integer> prices) {
        try {
            NARCArchive itemPriceNarc = this.readNARC(romEntry.getFile("ItemData"));
            for (int i = 1; i < itemPriceNarc.files.size(); i++) {
                writeWord(itemPriceNarc.files.get(i), 0, prices.get(i) / 10);
            }
            writeNARC(romEntry.getFile("ItemData"), itemPriceNarc);
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    @Override
    public List<PickupItem> getPickupItems() {
        List<PickupItem> pickupItems = new ArrayList<>();
        try {
            byte[] battleOverlay = readOverlay(romEntry.getIntValue("PickupOvlNumber"));

            // If we haven't found the pickup table for this ROM already, find it.
            if (pickupItemsTableOffset == 0) {
                int offset = find(battleOverlay, Gen5Constants.pickupTableLocator);
                if (offset > 0) {
                    pickupItemsTableOffset = offset;
                }
            }

            // Assuming we've found the pickup table, extract the items out of it.
            if (pickupItemsTableOffset > 0) {
                for (int i = 0; i < Gen5Constants.numberOfPickupItems; i++) {
                    int itemOffset = pickupItemsTableOffset + (2 * i);
                    int id = IOFunctions.read2ByteInt(battleOverlay, itemOffset);
                    PickupItem pickupItem = new PickupItem(items.get(id));
                    pickupItems.add(pickupItem);
                }
            }

            // Assuming we got the items from the last step, fill out the probabilities.
            if (!pickupItems.isEmpty()) {
                for (int levelRange = 0; levelRange < 10; levelRange++) {
                    int startingRareItemOffset = levelRange;
                    int startingCommonItemOffset = 11 + levelRange;
                    pickupItems.get(startingCommonItemOffset).getProbabilities()[levelRange] = 30;
                    for (int i = 1; i < 7; i++) {
                        pickupItems.get(startingCommonItemOffset + i).getProbabilities()[levelRange] = 10;
                    }
                    pickupItems.get(startingCommonItemOffset + 7).getProbabilities()[levelRange] = 4;
                    pickupItems.get(startingCommonItemOffset + 8).getProbabilities()[levelRange] = 4;
                    pickupItems.get(startingRareItemOffset).getProbabilities()[levelRange] = 1;
                    pickupItems.get(startingRareItemOffset + 1).getProbabilities()[levelRange] = 1;
                }
            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }
        return pickupItems;
    }

    @Override
    public void setPickupItems(List<PickupItem> pickupItems) {
        try {
            if (pickupItemsTableOffset > 0) {
                byte[] battleOverlay = readOverlay(romEntry.getIntValue("PickupOvlNumber"));
                for (int i = 0; i < Gen5Constants.numberOfPickupItems; i++) {
                    int itemOffset = pickupItemsTableOffset + (2 * i);
                    int id = pickupItems.get(i).getItem().getId();
                    IOFunctions.write2ByteInt(battleOverlay, itemOffset, id);
                }
                writeOverlay(romEntry.getIntValue("PickupOvlNumber"), battleOverlay);
            }
        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    private void computeCRC32sForRom() throws IOException {
        this.actualOverlayCRC32s = new HashMap<>();
        this.actualFileCRC32s = new HashMap<>();
        this.actualArm9CRC32 = IOFunctions.getCRC32(arm9);
        for (int overlayNumber : romEntry.getOverlayExpectedCRC32Keys()) {
            byte[] overlay = readOverlay(overlayNumber);
            long crc32 = IOFunctions.getCRC32(overlay);
            this.actualOverlayCRC32s.put(overlayNumber, crc32);
        }
        for (String fileKey : romEntry.getFileKeys()) {
            byte[] file = readFile(romEntry.getFile(fileKey));
            long crc32 = IOFunctions.getCRC32(file);
            this.actualFileCRC32s.put(fileKey, crc32);
        }
    }

    /** Modified from FVX (10/10/2026): Pokemon Centers that skip fainted Pokemon, see {@link DsHealPartyPatch}. */
    @Override
    public FeatureAvailability checkCentersSkipFainted() {
        return DsHealPartyPatch.check(arm9);
    }

    @Override
    public PatchResult applyCentersSkipFainted() {
        return DsHealPartyPatch.apply(arm9);
    }

    @Override
    public int replaceScriptedGiftItems(Set<Integer> targetItemIds, java.util.function.IntSupplier replacementSupplier) {
        if (scriptNarc == null || scriptNarc.files == null || targetItemIds == null || targetItemIds.isEmpty() || replacementSupplier == null) {
            return 0;
        }
        int replaced = 0;
        for (int fi = 0; fi < scriptNarc.files.size(); fi++) {
            byte[] b = scriptNarc.files.get(fi);
            if (b == null || b.length < 16) continue;
            boolean changed = false;
            for (int off = 0; off + 16 <= b.length; off++) {
                // Gen 5 GiveItem pattern: SetVar(0x8000, item) SetVar(0x8001, qty) CallStd(0x0AF5/0x07E4/0x07E5)
                if (b[off] == 0x2A && b[off + 1] == 0x00 && b[off + 2] == 0x00 && b[off + 3] == (byte) 0x80
                        && b[off + 6] == 0x2A && b[off + 7] == 0x00 && b[off + 8] == 0x01 && b[off + 9] == (byte) 0x80
                        && b[off + 12] == 0x1C && b[off + 13] == 0x00) {
                    int std = (b[off + 14] & 0xFF) | ((b[off + 15] & 0xFF) << 8);
                    if (std == 0x0AF5 || std == 0x07E4 || std == 0x07E5) {
                        int itemId = (b[off + 4] & 0xFF) | ((b[off + 5] & 0xFF) << 8);
                        if (targetItemIds.contains(itemId)) {
                            int nextId = replacementSupplier.getAsInt();
                            if (nextId > 0) {
                                b[off + 4] = (byte) (nextId & 0xFF);
                                b[off + 5] = (byte) ((nextId >> 8) & 0xFF);
                                replaced++;
                                changed = true;
                            }
                        }
                    }
                }
            }
            if (changed) {
                scriptNarc.files.set(fi, b);
            }
        }
        return replaced;
    }

    /** Modified from FVX (10/10/2026): adjustable shiny chance, see {@link DsShinyPatch}. */
    @Override
    public FeatureAvailability checkShinyChance() {
        return DsShinyPatch.check(arm9);
    }

    @Override
    public PatchResult applyShinyChance(double percent) {
        return DsShinyPatch.apply(arm9, percent, shinyPatchMemory());
    }

    /** Modified from FVX (10/10/2026): the detail behind {@link #isRomValid}. */
    @Override
    public RomIntegrityReport getIntegrityReport() {
        Map<Integer, Long> expectedOverlays = new HashMap<>();
        for (int overlayNumber : romEntry.getOverlayExpectedCRC32Keys()) {
            expectedOverlays.put(overlayNumber, romEntry.getOverlayExpectedCRC32(overlayNumber));
        }
        Map<String, Long> expectedFiles = new HashMap<>();
        for (String fileKey : romEntry.getFileKeys()) {
            expectedFiles.put(fileKey, romEntry.getFileExpectedCRC32(fileKey));
        }
        String variant = romEntry.getRomType() == Gen5Constants.Type_BW2 ? "BW2" : "BW";
        return RomIntegrityReport.forDSGame(5, variant, romEntry.getArm9ExpectedCRC32(), actualArm9CRC32,
                expectedOverlays, actualOverlayCRC32s, expectedFiles, actualFileCRC32s);
    }

    @Override
    public boolean isRomValid(PrintStream logStream) {
        // identical to Gen 4 implementation, could be moved up to AbstractDSRomHandler
        if (logStream != null) {
            System.out.println("Checking CRC32 validities");
            System.out.println("ARM9 expected:\t" + Long.toHexString(romEntry.getArm9ExpectedCRC32()));
            System.out.println("ARM9 actual:  \t" + Long.toHexString(actualArm9CRC32));
        }
        if (romEntry.getArm9ExpectedCRC32() != actualArm9CRC32) {
            System.out.println(actualArm9CRC32);
            return false;
        }

        System.out.println("Overlays");
        for (int overlayNumber : romEntry.getOverlayExpectedCRC32Keys()) {
            long expectedCRC32 = romEntry.getOverlayExpectedCRC32(overlayNumber);
            long actualCRC32 = actualOverlayCRC32s.get(overlayNumber);
            if (logStream != null) {
                System.out.println("#" + overlayNumber + "\texpected:\t" + Long.toHexString(expectedCRC32));
                System.out.println("#" + overlayNumber + "\tactual:  \t" + Long.toHexString(actualCRC32));
            }
            if (expectedCRC32 != actualCRC32) {
                return false;
            }
        }

        System.out.println("Filekeys");
        for (String fileKey : romEntry.getFileKeys()) {
            long expectedCRC32 = romEntry.getFileExpectedCRC32(fileKey);
            long actualCRC32 = actualFileCRC32s.get(fileKey);
            if (logStream != null) {
                System.out.println(fileKey + "\texpected:\t" + Long.toHexString(expectedCRC32));
                System.out.println(fileKey + "\tactual:  \t" + Long.toHexString(actualCRC32));
            }
            if (expectedCRC32 != actualCRC32) {
                return false;
            }
        }

        return true;
    }

    @Override
    public Set<Item> getAllHeldItems() {
        return itemIdsToSet(Gen5Constants.allHeldItems);
    }

    @Override
    public Set<Item> getAllConsumableHeldItems() {
        return itemIdsToSet(Gen5Constants.consumableHeldItems);
    }

    @Override
    public boolean canChangeTrainerBattleItems() {
        return true;
    }

    @Override
    public List<Item> getSensibleHeldItemsFor(TrainerPokemon tp, boolean consumableOnly, List<Move> moves, int[] pokeMoves) {
        List<Integer> ids = new ArrayList<>(Gen5Constants.generalPurposeConsumableItems);
        int frequencyBoostCount = 6; // Make some very good items more common, but not too common
        if (!consumableOnly) {
            frequencyBoostCount = 8; // bigger to account for larger item pool.
            ids.addAll(Gen5Constants.generalPurposeItems);
        }
        for (int moveIdx : pokeMoves) {
            Move move = moves.get(moveIdx);
            if (move == null) {
                continue;
            }
            if (move.category == MoveCategory.PHYSICAL) {
                ids.add(ItemIDs.liechiBerry);
                ids.add(Gen5Constants.consumableTypeBoostingItems.get(move.type));
                if (!consumableOnly) {
                    ids.addAll(Gen5Constants.typeBoostingItems.get(move.type));
                    ids.add(ItemIDs.choiceBand);
                    ids.add(ItemIDs.muscleBand);
                }
            }
            if (move.category == MoveCategory.SPECIAL) {
                ids.add(ItemIDs.petayaBerry);
                ids.add(Gen5Constants.consumableTypeBoostingItems.get(move.type));
                if (!consumableOnly) {
                    ids.addAll(Gen5Constants.typeBoostingItems.get(move.type));
                    ids.add(ItemIDs.wiseGlasses);
                    ids.add(ItemIDs.choiceSpecs);
                }
            }
            if (!consumableOnly && Gen5Constants.moveBoostingItems.containsKey(moveIdx)) {
                ids.addAll(Gen5Constants.moveBoostingItems.get(moveIdx));
            }
        }
        Map<Type, Effectiveness> byType = getTypeTable().against(tp.getSpecies().getPrimaryType(false), tp.getSpecies().getSecondaryType(false));
        for(Map.Entry<Type, Effectiveness> entry : byType.entrySet()) {
            Integer berry = Gen5Constants.weaknessReducingBerries.get(entry.getKey());
            if (entry.getValue() == Effectiveness.DOUBLE) {
                ids.add(berry);
            } else if (entry.getValue() == Effectiveness.QUADRUPLE) {
                for (int i = 0; i < frequencyBoostCount; i++) {
                    ids.add(berry);
                }
            }
        }
        if (byType.get(Type.NORMAL) == Effectiveness.NEUTRAL) {
            ids.add(ItemIDs.chilanBerry);
        }

        int ability = this.getAbilityForTrainerPokemon(tp);
        if (ability == AbilityIDs.levitate) {
            // we have to cast when removing, otherwise it defaults to removing by index
            ids.remove((Integer) ItemIDs.shucaBerry);
        } else if (byType.get(Type.GROUND) == Effectiveness.DOUBLE || byType.get(Type.GROUND) == Effectiveness.QUADRUPLE) {
            ids.add(ItemIDs.airBalloon);
        }

        if (!consumableOnly) {
            if (Gen5Constants.abilityBoostingItems.containsKey(ability)) {
                ids.addAll(Gen5Constants.abilityBoostingItems.get(ability));
            }
            if (tp.getSpecies().getPrimaryType(false) == Type.POISON || tp.getSpecies().getSecondaryType(false) == Type.POISON) {
                ids.add(ItemIDs.blackSludge);
            }
            List<Integer> speciesItems = Gen5Constants.speciesBoostingItems.get(tp.getSpecies().getNumber());
            if (speciesItems != null) {
                for (int i = 0; i < frequencyBoostCount; i++) {
                    ids.addAll(speciesItems);
                }
            }
            if (!tp.getSpecies().getEvolutionsFrom().isEmpty() && tp.getLevel() >= 20) {
                // eviolite can be too good for early game, so we gate it behind a minimum level.
                // We go with the same level as the option for "No early wonder guard".
                ids.add(ItemIDs.eviolite);
            }
        }
        return ids.stream().map(items::get).collect(Collectors.toList());
    }

    @Override
    public void loadPokemonPalettes() {
        try {
            String NARCpath = getRomEntry().getFile("PokemonGraphics");
            NARCArchive pokeGraphicsNARC = readNARC(NARCpath);

            for (Species pk : getSpeciesSetInclFormes()) {
                int gfxIndex = getGraphicsIndex(pk);
                pk.setNormalPalette(readPalette(pokeGraphicsNARC, gfxIndex * 20 + 18));
                pk.setShinyPalette(readPalette(pokeGraphicsNARC, gfxIndex * 20 + 19));
            }

        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    @Override
    public void savePokemonPalettes() {
        if (boundlessProfile) {
            return;
        }
        try {
            String NARCpath = getRomEntry().getFile("PokemonGraphics");
            NARCArchive pokeGraphicsNARC = readNARC(NARCpath);

            for (Species pk : getSpeciesSetInclFormes()) {
                int gfxIndex = getGraphicsIndex(pk);
                writePalette(pokeGraphicsNARC, gfxIndex * 20 + 18, pk.getNormalPalette());
                writePalette(pokeGraphicsNARC, gfxIndex * 20 + 19, pk.getShinyPalette());
            }
            writeNARC(NARCpath, pokeGraphicsNARC);

        } catch (IOException e) {
            throw new RomIOException(e);
        }
    }

    private int getGraphicsIndex(Species pk) {
        return pk.isBaseForme() ? pk.getNumber() : formeGraphicsIndices.get(pk.getBaseForme()) + pk.getFormeNumber() - 1;
    }

    @Override
    public Gen5PokemonImageGetter createPokemonImageGetter(Species pk) {
        return new Gen5PokemonImageGetter(pk);
    }

    public class Gen5PokemonImageGetter extends DSPokemonImageGetter {

        // TODO: getting the full animation sheets
        // These are 64x144 pixel images, stored 2 files after their respective non-animated image.
        // They are LZ11-compressed, and has what Tinke calls a "lineal" image pattern, as opposed to
        // the common "horizontal" one.
        // Methods for reading the "lineal" images are needed.

        public Gen5PokemonImageGetter(Species pk) {
            super(pk);
        }

        @Override
        public int getGraphicalFormeAmount() {
            return graphicalFormeCounts.getOrDefault(pk, 1) ;
        }

        @Override
        public BufferedImage get() {
            beforeGet();

            int imageIndex = getImageIndex();
            byte[] compressedPic = pokeGraphicsNARC.files.get(imageIndex);
            byte[] uncompressedPic = DSDecmp.Decompress(compressedPic);

            Palette palette = getPalette();
            int[] convPalette = palette.toARGB();
            if (transparentBackground) {
                convPalette[0] = 0;
            }

            // Output to 64x144 tiled image, then unscramble to a 96x96
            BufferedImage bim = GFXFunctions.drawTiledImage(uncompressedPic, convPalette, 48, 64, 144, 4);
            bim = unscramblePokemonSprite(bim);

            if (includePalette) {
                for (int j = 0; j < 16; j++) {
                    bim.setRGB(j, 0, convPalette[j]);
                }
            }

            return bim;
        }

        private int getImageIndex() {
            int gfxIndex;
            // Arceus doesn't have unique images for all of its forms, they are just palette swaps
            if (pk.isBaseForme() && forme != 0 && pk.getNumber() != SpeciesIDs.arceus) {
                gfxIndex = formeGraphicsIndices.get(pk) + forme - 1;
            } else {
                gfxIndex = getGraphicsIndex(pk);
            }

            int imageIndex = gfxIndex * 20;
            if (hasGenderedImages() && gender == FEMALE) {
                imageIndex++;
            }
            if (back) {
                imageIndex += 9;
            }
            return imageIndex;
        }

        private Palette getPalette() {
            // placeholder code, until the form rewrite comes along; then all palette reading will be centralized
            if (pk.isBaseForme() && forme != 0) {
                if (pk.getNumber() == SpeciesIDs.arceus) {
                    // Arceus doesn't have unique images for all of its forms, they are just palette swaps.
                    int palIndex = romEntry.getIntValue("ArceusPalettesOffset") + (forme - 1) * 2;
                    if (shiny) palIndex++;
                    return readPalette(pokeGraphicsNARC, palIndex);

                } else {
                    int gfxIndex = formeGraphicsIndices.get(pk) + forme - 1;
                    return readPalette(pokeGraphicsNARC, gfxIndex * 20 + (shiny ? 19 : 18));
                }
            } else {
                return shiny ? pk.getShinyPalette() : pk.getNormalPalette();
            }
        }

        private BufferedImage unscramblePokemonSprite(BufferedImage bim) {
            BufferedImage unscrambled = new BufferedImage(96, 96, BufferedImage.TYPE_BYTE_INDEXED,
                    (IndexColorModel) bim.getColorModel());
            Graphics g = unscrambled.getGraphics();
            g.drawImage(bim, 0, 0, 64, 64, 0, 0, 64, 64, null);
            g.drawImage(bim, 64, 0, 96, 8, 0, 64, 32, 72, null);
            g.drawImage(bim, 64, 8, 96, 16, 32, 64, 64, 72, null);
            g.drawImage(bim, 64, 16, 96, 24, 0, 72, 32, 80, null);
            g.drawImage(bim, 64, 24, 96, 32, 32, 72, 64, 80, null);
            g.drawImage(bim, 64, 32, 96, 40, 0, 80, 32, 88, null);
            g.drawImage(bim, 64, 40, 96, 48, 32, 80, 64, 88, null);
            g.drawImage(bim, 64, 48, 96, 56, 0, 88, 32, 96, null);
            g.drawImage(bim, 64, 56, 96, 64, 32, 88, 64, 96, null);
            g.drawImage(bim, 0, 64, 64, 96, 0, 96, 64, 128, null);
            g.drawImage(bim, 64, 64, 96, 72, 0, 128, 32, 136, null);
            g.drawImage(bim, 64, 72, 96, 80, 32, 128, 64, 136, null);
            g.drawImage(bim, 64, 80, 96, 88, 0, 136, 32, 144, null);
            g.drawImage(bim, 64, 88, 96, 96, 32, 136, 64, 144, null);
            return unscrambled;
        }

        @Override
        public boolean hasGenderedImages() {
            int imageIndex = pk.getNumber() * 20 + 1;
            byte[] imageData = pokeGraphicsNARC.files.get(imageIndex);
            return imageData.length != 0;
        }
    }
    
    public String getPaletteFilesID() {
        return switch (romEntry.getRomType()) {
            case Gen5Constants.Type_BW -> "BW";
            case Gen5Constants.Type_BW2 ->
                // TODO: check if this should be identical
                    "BW";
            default -> null;
        };
    }

    @Override
    public Gen5RomEntry getRomEntry() {
        return romEntry;
    }
    
    @Override
    public int getMaxMoveNameLength() {
        return 15;
    }

    @Override
    public boolean isEnglish() {
        String romCode = getRomEntry().getRomCode();
        return romCode.length() >= 4 && romCode.charAt(3) == 'O';
    }

    /** Modified from FVX (10/10/2026): the player's walking sprites, see {@link com.uprfvx.romio.graphics.ds.DsPlayerSprites}. */
    @Override
    public FeatureAvailability checkPlayerSprites() {
        if (!(romEntry.getRomType() == Gen5Constants.Type_BW2)) {
            return FeatureAvailability.no("Replacing the player's sprites is only available for HeartGold, SoulSilver and Black 2 so far.");
        }
        try {
            return com.uprfvx.romio.graphics.ds.DsPlayerSprites.looksRight(readNARC(com.uprfvx.romio.graphics.ds.DsPlayerSprites.BLACK2.narcPath()),
                    com.uprfvx.romio.graphics.ds.DsPlayerSprites.BLACK2)
                    ? FeatureAvailability.yes()
                    : FeatureAvailability.no("The player's sprites were not found where expected in this game (a modified ROM?).");
        } catch (java.io.IOException | RuntimeException e) {
            return FeatureAvailability.no("The player's sprites could not be read: " + e.getMessage());
        }
    }

    @Override
    public java.awt.image.BufferedImage exportPlayerSprites(boolean female) {
        if (!checkPlayerSprites().available()) {
            return null;
        }
        try {
            com.uprfvx.romio.graphics.ds.DsPlayerSprites.Location where = com.uprfvx.romio.graphics.ds.DsPlayerSprites.BLACK2;
            return com.uprfvx.romio.graphics.ds.DsPlayerSprites.export(readNARC(where.narcPath()),
                    female ? where.femaleMember() : where.maleMember());
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }

    @Override
    public PatchResult applyPlayerSprites(java.awt.image.BufferedImage male, java.awt.image.BufferedImage female) {
        FeatureAvailability available = checkPlayerSprites();
        if (!available.available()) {
            return PatchResult.notApplied(available.reason());
        }
        try {
            com.uprfvx.romio.graphics.ds.DsPlayerSprites.Location where = com.uprfvx.romio.graphics.ds.DsPlayerSprites.BLACK2;
            com.uprfvx.romio.newnds.NARCArchive narc = readNARC(where.narcPath());
            StringBuilder message = new StringBuilder();
            boolean any = false;
            if (male != null) {
                PatchResult r = com.uprfvx.romio.graphics.ds.DsPlayerSprites.apply(narc, where.maleMember(), male, "boy");
                any |= r.applied();
                message.append(r.message()).append(' ');
            }
            if (female != null) {
                PatchResult r = com.uprfvx.romio.graphics.ds.DsPlayerSprites.apply(narc, where.femaleMember(), female, "girl");
                any |= r.applied();
                message.append(r.message()).append(' ');
            }
            if (any) {
                writeNARC(where.narcPath(), narc);
            }
            return any ? PatchResult.applied(message.toString().strip()) : PatchResult.notApplied(message.toString().strip());
        } catch (java.io.IOException | RuntimeException e) {
            return PatchResult.notApplied("The player's sprites could not be replaced: " + e.getMessage());
        }
    }

    // Added (16/12/2026): scale Boundless Black 2's native ARM9 in-game hard level cap table when trainer/global
    // level modifiers are active, so the player's hard cap matches the scaled Gym and League levels.
    @Override
    public String scaleNativeLevelCaps(java.util.function.IntUnaryOperator scaler, String label) {
        if (!boundlessProfile || scaler == null || arm9 == null || arm9.length < 0x1000) {
            return null;
        }
        final byte[] sig = new byte[]{15, 21, 28, 34, 38, 45, 53, 58, 74, 0, 0, 0};
        int match = -1;
        for (int i = 0; i <= arm9.length - sig.length; i++) {
            boolean ok = true;
            for (int j = 0; j < sig.length; j++) {
                if (arm9[i + j] != sig[j]) { ok = false; break; }
            }
            if (ok) {
                if (match >= 0) return null; // ambiguous
                match = i;
            }
        }
        if (match < 0x20) return null;
        // Sanity check: confirm PML_UtilGetExpForLevel (0x0201D5B5) literal sits right before the table.
        boolean confirmed = false;
        int start = Math.max(0, match - 256);
        for (int i = start; i <= match - 4; i++) {
            if (arm9[i] == (byte) 0xB5 && arm9[i + 1] == (byte) 0xD5
                    && arm9[i + 2] == (byte) 0x01 && arm9[i + 3] == (byte) 0x02) {
                confirmed = true;
                break;
            }
        }
        if (!confirmed) return null;

        // Updated 19/12/2026: when scaling (not removing to 100), substitute the 9 ARM9 hard level cap bytes
        // directly with the actual final scaled Gym 1..8 + first-clear Champion ace levels so the unskippable
        // in-game hard cap matches the real Gym/League caps 1-to-1.
        int[] actualBossCaps = null;
        if (label == null || !label.contains("removed")) {
            List<Trainer> trs = getTrainers();
            if (trs != null && !trs.isEmpty()) {
                int[] gymMax = new int[8];
                int minChamp = Integer.MAX_VALUE;
                for (Trainer t : trs) {
                    String tag = t.getTag();
                    if (tag == null || t.getPokemon().isEmpty()) continue;
                    int maxLvl = t.getHighestLevel();
                    if (tag.startsWith("GYM") && tag.endsWith("-LEADER") && tag.length() >= 11) {
                        int g = tag.charAt(3) - '1';
                        if (g >= 0 && g < 8 && maxLvl > 0) {
                            gymMax[g] = gymMax[g] == 0 ? maxLvl : Math.min(gymMax[g], maxLvl);
                        }
                    } else if (tag.equals("CHAMPION") && maxLvl >= 20 && maxLvl < minChamp) {
                        minChamp = maxLvl;
                    }
                }
                boolean allFound = minChamp != Integer.MAX_VALUE;
                for (int g = 0; g < 8; g++) if (gymMax[g] <= 0) allFound = false;
                if (allFound) {
                    actualBossCaps = new int[]{gymMax[0], gymMax[1], gymMax[2], gymMax[3], gymMax[4], gymMax[5], gymMax[6], gymMax[7], minChamp};
                }
            }
        }

        StringBuilder before = new StringBuilder();
        StringBuilder after = new StringBuilder();
        boolean anyChanged = false;
        for (int j = 0; j < 9; j++) {
            int orig = sig[j] & 0xFF;
            int scaled = actualBossCaps != null
                    ? Math.clamp(actualBossCaps[j], 1, 100)
                    : Math.clamp(scaler.applyAsInt(orig), 1, 100);
            if (scaled != orig) anyChanged = true;
            arm9[match + j] = (byte) scaled;
            if (j > 0) { before.append(','); after.append(','); }
            before.append(orig);
            after.append(scaled);
        }
        if (!anyChanged) return null;
        String desc = (label != null && !label.isBlank()) ? " (" + label + ")" : "";
        return "Boundless Black 2 native in-game level caps scaled" + desc + ": "
                + before + " -> " + after + ".";
    }
}
