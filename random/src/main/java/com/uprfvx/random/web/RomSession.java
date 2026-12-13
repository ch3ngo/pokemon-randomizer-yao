package com.uprfvx.random.web;

/*----------------------------------------------------------------------------*/
/*--  RomSession.java - the game the web interface is working with.         --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.gamedata.EvolutionType;
import com.uprfvx.romio.gamedata.Item;
import com.uprfvx.romio.gamedata.Move;
import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.gamedata.Type;
import com.uprfvx.romio.gamedata.basestats.BaseStats;
import com.uprfvx.romio.constants.EvolutionSupport;
import com.uprfvx.romio.romhandlers.FeatureAvailability;
import com.uprfvx.romio.romhandlers.RomHandler;
import com.uprfvx.romio.romhandlers.RomIntegrityReport;
import com.uprfvx.romio.romio.RomOpener;
import com.uprfvx.random.yao.EggBoxSelector;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Opens a game once, writes down everything the interface needs to know about it (what it is, which extra options it
 * supports, the names of its items, Pokemon and moves, which options apply) and lets the game go again. The real work
 * is done later by a separate program run, so a large 3DS game is not kept in memory next to it.
 */
final class RomSession {

    private final SettingsSchema schema;
    private final RomOpener opener;

    private String path;
    private Map<String, Object> info = new LinkedHashMap<>();
    private Map<String, Object> described;
    private List<Object> items = new ArrayList<>();
    private List<Object> species = new ArrayList<>();
    private List<Object> moves = new ArrayList<>();
    private List<Object> abilities = new ArrayList<>();
    private List<Object> evolutionTypes = new ArrayList<>();
    private List<Object> trainerProgress = new ArrayList<>();
    private int generation;
    private int miscTweaks = -1;
    private String romName = "";
    private boolean loaded;

    RomSession(SettingsSchema schema, RomOpener opener) {
        this.schema = schema;
        this.opener = opener;
    }

    synchronized boolean isLoaded() {
        return loaded;
    }

    synchronized String path() {
        return path;
    }

    synchronized int generation() {
        return generation;
    }

    synchronized int miscTweaksAvailable() {
        return miscTweaks;
    }

    synchronized String romName() {
        return romName;
    }

    synchronized Map<String, Object> info() {
        return info;
    }

    synchronized Map<String, Object> schemaForRom() {
        return described;
    }

    synchronized List<Object> items() {
        return items;
    }

    synchronized List<Object> species() {
        return species;
    }

    synchronized List<Object> moves() {
        return moves;
    }

    /** Added (03/12/2026): localized ability list from the loaded ROM for pool exclusions. */
    synchronized List<Object> abilities() {
        return abilities;
    }

    /** Added (12/10/2026): the loaded game's gym leaders, league and bosses with their vanilla top level, in story order. */
    synchronized List<Object> trainerProgress() {
        return trainerProgress;
    }

    synchronized List<Object> evolutionTypes() {
        return evolutionTypes;
    }

    /** Opens a game and records what is needed. Returns an object with {@code ok} and either the info or an error. */
    synchronized Map<String, Object> load(String romPath) {
        Map<String, Object> result = new LinkedHashMap<>();
        loaded = false;
        File file = new File(romPath == null ? "" : romPath);
        if (!file.isFile()) {
            return failure("That file does not exist: " + romPath);
        }
        RomOpener.Results opened;
        try {
            opened = opener.openRomFile(file);
        } catch (Exception | OutOfMemoryError e) {
            return failure("The game could not be opened: " + e);
        }
        if (!opened.wasOpeningSuccessful()) {
            String reason = String.valueOf(opened.getFailType());
            String hint = switch (reason) {
                case "EXTRA_MEMORY_NOT_AVAILABLE" -> " This is a 3DS game and needs more memory: start the program with the "
                        + "launcher (it asks Java for 6 GB) or run it with -Xmx6g.";
                case "UNRECOGNIZED_FILE" -> " The file is not a game this program knows (check the region and that it is "
                        + "an unmodified dump).";
                case "UNSUPPORTED_ROM", "UNSUPPORTED_VERSION" -> " This version of the game is not supported.";
                default -> "";
            };
            return failure("The game could not be opened (" + reason + ")." + hint);
        }
        RomHandler rom = opened.getRomHandler();
        try {
            describe(rom, romPath);
        } catch (RuntimeException | StackOverflowError e) {
            return failure("The game was opened but could not be described: " + e);
        } finally {
            try {
                rom.closeResources();
            } catch (Exception ignored) {
                // nothing useful to do
            }
        }
        loaded = true;
        result.put("ok", true);
        result.put("game", info);
        return result;
    }

    private static Map<String, Object> failure(String message) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", false);
        result.put("error", message);
        return result;
    }

    private static Map<String, Object> rangeMap(com.uprfvx.random.yao.PerSpeciesStatEditor.StatRange r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("min", r.min());
        m.put("max", r.max());
        return m;
    }

    private static Map<String, Object> availability(FeatureAvailability a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("available", a.available());
        m.put("reason", a.available() ? "" : a.reason());
        return m;
    }

    private void describe(RomHandler rom, String romPath) {
        this.path = romPath;
        this.generation = rom.generationOfPokemon();
        this.miscTweaks = rom.miscTweaksAvailable();
        this.romName = rom.getROMName();
        Map<String, Object> game = new LinkedHashMap<>();
        game.put("name", rom.getROMName());
        game.put("code", rom.getROMCode());
        game.put("generation", generation);
        game.put("extension", rom.getDefaultExtension());
        game.put("english", rom.isEnglish());
        game.put("textLanguage", rom.getTextLanguage());
        game.put("threeDs", generation == 6 || generation == 7);
        game.put("path", romPath);
        RomIntegrityReport report = rom.getIntegrityReport();
        boolean expanded = rom.isExpandedDataLayout();
        boolean boundless = "IMWE".equalsIgnoreCase(rom.getROMCode())
                || (rom.getROMName() != null && rom.getROMName().toLowerCase(java.util.Locale.ROOT).contains("boundless"));
        boolean knownHack = expanded || boundless;
        Map<String, Object> integrity = new LinkedHashMap<>();
        if (knownHack) {
            integrity.put("clean", true);
            integrity.put("knownHack", true);
            integrity.put("hackLabel", boundless ? "Boundless Black 2 profile (beta)" : "UltraSol Nexus profile (beta)");
            integrity.put("text", boundless
                    ? "Recognized Boundless Black 2 v1.0.8 layout (1,025 species, 414 abilities, 920 moves). Stats, types, abilities, evolutions, movesets, egg moves, TMs, move tutors, starters, static and gift Pokemon (including Hidden Hollows), shops, in-game trades, field and pickup items, trainers and wilds are supported. Only Pokemon palettes, type-chart edits, trainer text and retail ARM9 code patches are disabled to protect custom hack scripts."
                    : "Recognized UltraSol Nexus expanded Gen 7 layout (1,025 species, 304 forms, 920 moves). Supported randomizers run using the verified expanded profile; incompatible retail-only tweaks are skipped automatically.");
        } else {
            integrity.put("clean", report.isClean());
            integrity.put("knownHack", false);
            integrity.put("text", report.isClean() ? "" : report.describe());
        }
        game.put("integrity", integrity);
        String coverUrl = resolveCoverUrl(rom, boundless, expanded);
        if (coverUrl != null) {
            game.put("coverUrl", coverUrl);
        }

        // Added 28/11/2026: structured ROM health and diagnostics for the pre-randomization inspector.
        Map<String, Object> health = new LinkedHashMap<>();
        health.put("expanded", expanded);
        health.put("profile", boundless ? "Boundless Black 2 v1.0.8 (beta)" : expanded ? "Expanded Gen 7 layout (beta)" : "Retail ROM");
        health.put("fileSizeBytes", new File(romPath).length());
        health.put("speciesCount", rom.getSpeciesSetInclFormes().size());
        health.put("movesCount", rom.getMoves() == null ? 0 : Math.max(0, rom.getMoves().size() - 1));
        int trainersCount = 0;
        try { if (rom.getTrainers() != null) trainersCount = rom.getTrainers().size(); } catch (RuntimeException ignored) {}
        int staticsCount = 0;
        try { if (rom.canChangeStaticPokemon() && rom.getStaticPokemon() != null) staticsCount = rom.getStaticPokemon().size(); } catch (RuntimeException ignored) {}
        int tradesCount = 0;
        try { if (rom.getInGameTrades() != null) tradesCount = rom.getInGameTrades().size(); } catch (RuntimeException ignored) {}
        health.put("trainersCount", trainersCount);
        health.put("staticsCount", staticsCount);
        health.put("tradesCount", tradesCount);
        String catalog = rom.abilityCatalogSummary();
        health.put("abilityCatalog", catalog == null ? "" : catalog);
        health.put("needsRomfsSidecar", expanded && new File(romPath).length() > 2_000_000_000L);
        game.put("health", health);

        Map<String, Object> features = new LinkedHashMap<>();
        features.put("shiny", availability(rom.checkShinyChance()));
        features.put("lockeCenters", availability(rom.checkCentersSkipFainted()));
        features.put("eggBox", availability(rom.checkEggBoxes()));
        features.put("tradeAnyPokemon", availability(rom.checkAnySpeciesInGameTrades()));
        features.put("earlyPlayerMega", availability(rom.checkEarlyPlayerMega()));
        List<Map<String, Object>> megaMilestones = new ArrayList<>();
        for (var m : rom.getEarlyPlayerMegaMilestones()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m.id());
            row.put("label", m.label());
            megaMilestones.add(row);
        }
        features.put("earlyPlayerMegaMilestones", megaMilestones);
        features.put("hardLevelCaps", availability(rom.checkHardLevelCaps()));
        features.put("spoilerFreeAbilityCapsule", rom.supportsSpoilerFreeAbilityCapsule());
        features.put("normalMegaLevel", com.uprfvx.random.yao.NormalMegaPoint.baseLevel(rom.generationOfPokemon(),rom.getROMType()));
        features.put("playerSprites", availability(rom.checkPlayerSprites()));
        features.put("shopsResizable", rom.canChangeShopSizes());
        features.put("randomShopSizeLimit", rom.getRandomShopSizeLimit());
        // Added (12/10/2026): shop randomization never touches the regular shops, so in some games it has nothing to
        // change. Broadened (13/10/2026, web UI feedback): a plain TM slot in any shop also counts, since TM slots
        // are now always randomized too, mirroring ItemRandomizer.hasRandomizableShops.
        boolean shopsRandomizable = false;
        try {
            List<com.uprfvx.romio.gamedata.Shop> shops = rom.hasShopSupport() ? rom.getShops() : null;
            shopsRandomizable = shops != null && shops.stream().anyMatch(sh -> sh.isSpecialShop()
                    || sh.getItems() != null && sh.getItems().stream().anyMatch(i -> i != null && i.isTM()));
        } catch (RuntimeException e) {
            // leave it false, the notice only informs
        }
        features.put("shopsRandomizable", shopsRandomizable);
        features.put("evolutionEditing", true);
        features.put("maxEvolutions", com.uprfvx.romio.constants.EvolutionSupport.maxEvolutions(generation));
        // Added (13/10/2026): Gen 3 to 7 read and write the battle items of trainers, Gen 1 and 2 do not.
        features.put("trainerItems", rom.canChangeTrainerBattleItems());
        features.put("megas", rom.hasMegaEvolutions());
        // Added (12/10/2026): the styles battle style rules can use in this game (none in Gen 1 and 2).
        List<Object> battleStyles = new ArrayList<>();
        for (com.uprfvx.random.yao.YaoSettings.RuleStyle style : com.uprfvx.random.yao.BattleStyleRules.supportedStyles(generation)) {
            battleStyles.add(style.name());
        }
        features.put("battleStyles", battleStyles);
        // Added 11/10/2026 (web UI feedback item 14): the custom shop item price field needs this
        // game's actual limits (ShopPriceLimits), instead of a hardcoded range in the frontend.
        Map<String, Object> shopPriceLimits = new LinkedHashMap<>();
        shopPriceLimits.put("min", com.uprfvx.random.yao.ShopPriceLimits.minPrice(generation));
        shopPriceLimits.put("max", com.uprfvx.random.yao.ShopPriceLimits.maxPrice(generation));
        shopPriceLimits.put("step", com.uprfvx.random.yao.ShopPriceLimits.pricesAreMultiplesOfTen(generation) ? 10 : 1);
        features.put("shopPriceLimits", shopPriceLimits);
        // Added for YAO (11/10/2026): the per-species stat editor's fine-tune mode needs the real minimum and
        // maximum of each stat in this game (e.g. Shedinja's HP of 1), not a guessed range.
        com.uprfvx.random.yao.PerSpeciesStatEditor.Bounds bounds =
                com.uprfvx.random.yao.PerSpeciesStatEditor.computeBounds(rom.getSpeciesSetInclFormes());
        Map<String, Object> statBounds = new LinkedHashMap<>();
        statBounds.put("hp", rangeMap(bounds.hp()));
        statBounds.put("attack", rangeMap(bounds.attack()));
        statBounds.put("defense", rangeMap(bounds.defense()));
        statBounds.put("spatk", rangeMap(bounds.spatk()));
        statBounds.put("spdef", rangeMap(bounds.spdef()));
        statBounds.put("speed", rangeMap(bounds.speed()));
        features.put("statBounds", statBounds);
        // Added (15/10/2026, v1.1.0): the types this game has, for the type editor of the Pokemon modifier
        // (no Fairy before Gen 6, no Dark and Steel in Gen 1).
        List<Object> gameTypes = new ArrayList<>();
        for (com.uprfvx.romio.gamedata.Type type : rom.getTypeTable().getTypes()) {
            gameTypes.add(type.name());
        }
        features.put("types", gameTypes);
        // Added (15/10/2026, v1.1.0): which move fields this game can store (see MoveEditCapabilities)
        com.uprfvx.romio.gamedata.MoveEditCapabilities mc = rom.getMoveEditCapabilities();
        Map<String, Object> moveEdit = new LinkedHashMap<>();
        moveEdit.put("power", mc.power());
        moveEdit.put("accuracy", mc.accuracy());
        moveEdit.put("pp", mc.pp());
        moveEdit.put("type", mc.type());
        moveEdit.put("category", mc.category());
        moveEdit.put("priority", mc.priority());
        moveEdit.put("statusType", mc.statusType());
        moveEdit.put("statusChance", mc.statusChance() || mc.secondaryEffectChance());
        moveEdit.put("flinchChance", mc.flinchChance() || mc.secondaryEffectChance());
        moveEdit.put("statChangeStat", mc.statChangeStat());
        moveEdit.put("statChangeStages", mc.statChangeStages());
        moveEdit.put("statChangeChance", mc.statChangeChance() || mc.secondaryEffectChance());
        moveEdit.put("statChangeSlots", mc.statChangeSlots());
        moveEdit.put("recoil", mc.recoil());
        moveEdit.put("absorb", mc.absorb());
        moveEdit.put("critical", mc.critical());
        moveEdit.put("hitCount", mc.hitCount());
        moveEdit.put("viaEffectIndex", mc.viaEffectIndex());
        moveEdit.put("sharedChance", mc.secondaryEffectChance());
        moveEdit.put("note", mc.note() == null ? "" : mc.note());
        features.put("moveEdit", moveEdit);
        // Added for YAO (11/10/2026): a real, median level-up evolution level from this game's own vanilla
        // species data, so the evolution level scale control can show a live "Level X -> approximately Level Y"
        // preview instead of an abstract percentage. Null when the game has no level-up evolutions at all.
        List<Integer> levelThresholds = new ArrayList<>();
        // Added for YAO (11/10/2026): the real evolution-stone items of this game, collected from its own
        // vanilla STONE-family evolutions (not a hardcoded per-generation item id table, which could drift).
        // Item.java has no general item-category field (isAllowed()/isBad()/isTM() only), so there is no
        // direct "is this a stone" flag to read; the vanilla evolution data itself is the reliable source.
        // STONE, STONE_MALE_ONLY, STONE_FEMALE_ONLY and STONE_ULTRA are all genuinely stone-triggered; the
        // other usesItem() types (TRADE_ITEM, ITEM_DAY/NIGHT, ITEM) are held or traded items, not stones.
        java.util.Set<Integer> stoneItemIds = new java.util.HashSet<>();
        for (Species sp : rom.getSpeciesSet()) {
            for (com.uprfvx.romio.gamedata.Evolution evo : sp.getEvolutionsFrom()) {
                EvolutionType type = evo.getType();
                if (type != null && type.name().startsWith("STONE") && evo.getExtraInfo() > 0) {
                    stoneItemIds.add(evo.getExtraInfo());
                }
                if (type != null && type.usesLevelThreshold() && evo.getExtraInfo() > 0) {
                    levelThresholds.add(evo.getExtraInfo());
                }
            }
        }
        Integer exampleEvolutionLevel = null;
        if (!levelThresholds.isEmpty()) {
            java.util.Collections.sort(levelThresholds);
            exampleEvolutionLevel = levelThresholds.get(levelThresholds.size() / 2);
        }
        features.put("exampleEvolutionLevel", exampleEvolutionLevel);
        game.put("features", features);
        this.info = game;

        List<Object> itemList = new ArrayList<>();
        List<Item> romItems = rom.getItems();
        for (int id = 0; id < romItems.size(); id++) {
            Item item = romItems.get(id);
            if (item != null && isUsableItemName(item.getName())) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", id);
                m.put("name", item.getName());
                m.put("allowed", item.isAllowed());
                m.put("stone", stoneItemIds.contains(id));
                itemList.add(m);
            }
        }
        this.items = itemList;

        List<Object> speciesList = new ArrayList<>();
        // Include independently editable forms, including Mega Evolutions (19/10/2026).
        List<Species> sorted = new ArrayList<>(rom.getSpeciesSetInclFormes());
        sorted.sort(java.util.Comparator.comparingInt(Species::getNumber));
        for (Species sp : sorted) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("n", sp.getNumber());
            m.put("form", sp.getNumber() != sp.getBaseNumber());
            m.put("name", sp.getFullName());
            m.put("legendary", sp.isLegendary());
            m.put("basic", EggBoxSelector.isBasic(sp));
            m.put("stages", EggBoxSelector.lineLength(sp));
            // Added (12/10/2026): lets the interface count how many Pokemon an automatic stat floor would touch.
            m.put("final", sp.getEvolutionsFrom().isEmpty());
            // Added (28/11/2026, Phase 19): current evolutions for the species evolution inspector.
            List<Object> evos = new ArrayList<>();
            for (com.uprfvx.romio.gamedata.Evolution evo : sp.getEvolutionsFrom()) {
                if (evo.getType() == com.uprfvx.romio.gamedata.EvolutionType.NONE || evo.getTo() == null) continue;
                Map<String, Object> em = new LinkedHashMap<>();
                em.put("to", evo.getTo().getNumber());
                em.put("toName", evo.getTo().getFullName());
                em.put("type", evo.getType().name());
                em.put("extra", evo.getExtraInfo());
                evos.add(em);
            }
            m.put("evolutions", evos);
            BaseStats total = sp.getBaseStats();
            m.put("type1", sp.getPrimaryType(false) == null ? "" : sp.getPrimaryType(false).name());
            m.put("type2", sp.getSecondaryType(false) == null ? "" : sp.getSecondaryType(false).name());
            m.put("bst", total == null ? 0 : total.getHp() + total.getAttack() + total.getDefense()
                    + total.getSpatk() + total.getSpdef() + total.getSpeed());
            // Added for YAO (11/10/2026): the per-species stat editor shows a Pokemon's real current base stats
            // before editing them.
            BaseStats bs = sp.getBaseStats();
            if (bs != null) {
                Map<String, Object> stats = new LinkedHashMap<>();
                stats.put("hp", bs.getHp());
                stats.put("attack", bs.getAttack());
                stats.put("defense", bs.getDefense());
                stats.put("spatk", bs.getSpatk());
                stats.put("spdef", bs.getSpdef());
                stats.put("speed", bs.getSpeed());
                m.put("bs", stats);
            }
            speciesList.add(m);
        }
        this.species = speciesList;

        List<Object> moveList = new ArrayList<>();
        List<Move> romMoves = rom.getMoves();
        for (int id = 0; id < romMoves.size(); id++) {
            Move move = romMoves.get(id);
            if (move != null && move.name != null && !move.name.isBlank()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", id);
                m.put("name", move.name);
                // Added (15/10/2026, v1.1.0): the current values, for the move modifier
                Map<String, Object> d = new LinkedHashMap<>();
                d.put("power", move.power);
                d.put("accuracy", (int) Math.round(move.hitratio));
                d.put("never", move.hitratio == rom.getPerfectAccuracy() && rom.getPerfectAccuracy() != 100 || move.hitratio == 0);
                d.put("pp", move.pp);
                d.put("type", move.type == null ? "" : move.type.name());
                d.put("category", move.category == null ? "" : move.category.name());
                d.put("priority", move.priority);
                d.put("status", move.statusType == null ? "NONE" : move.statusType.name());
                d.put("statusChance", (int) Math.round(move.statusPercentChance));
                d.put("flinchChance", (int) Math.round(move.flinchPercentChance));
                d.put("recoil", move.recoilPercent);
                d.put("absorb", move.absorbPercent);
                d.put("crit", move.criticalStage >= 6 ? "guaranteed" : move.criticalStage >= 1
                        || move.criticalChance == com.uprfvx.romio.gamedata.CriticalChance.INCREASED ? "increased" : "normal");
                d.put("minHits", move.minHits);
                d.put("maxHits", move.maxHits);
                d.put("userStats", move.statChangeAffectsUser());
                List<Object> stats = new ArrayList<>();
                for (Move.StatChange sc : move.statChanges) {
                    Map<String, Object> c = new LinkedHashMap<>();
                    c.put("stat", sc == null || sc.type == null ? "NONE" : sc.type.name());
                    c.put("stages", sc == null ? 0 : sc.stages);
                    c.put("chance", sc == null ? 0 : (int) Math.round(sc.percentChance));
                    stats.add(c);
                }
                d.put("stats", stats);
                m.put("d", d);
                moveList.add(m);
            }
        }
        this.moves = moveList;

        // Added (03/12/2026; English descriptions added 13/12/2026): localized + English ability descriptions.
        Map<Integer, String> enDescs = englishAbilityDescriptions();
        List<Object> abilityList = new ArrayList<>();
        if (rom.abilitiesPerSpecies() > 0) {
            List<Integer> pool = rom.getRandomizableAbilityIds();
            if (pool != null && !pool.isEmpty()) {
                for (int id : pool) {
                    String name = rom.abilityName(id);
                    if (name != null && !name.isBlank() && !name.equals("-")) {
                        String romDesc = cleanDescription(rom.abilityDescription(id));
                        Map<String, Object> a = new LinkedHashMap<>();
                        a.put("id", id);
                        a.put("name", name);
                        a.put("desc", romDesc);
                        a.put("descEn", enDescs.getOrDefault(id, romDesc));
                        abilityList.add(a);
                    }
                }
            } else {
                int maxAb = rom.highestAbilityIndex();
                for (int id = 1; id <= maxAb; id++) {
                    String name = rom.abilityName(id);
                    if (name != null && !name.isBlank() && !name.equals("-")) {
                        String romDesc = cleanDescription(rom.abilityDescription(id));
                        Map<String, Object> a = new LinkedHashMap<>();
                        a.put("id", id);
                        a.put("name", name);
                        a.put("desc", romDesc);
                        a.put("descEn", enDescs.getOrDefault(id, romDesc));
                        abilityList.add(a);
                    }
                }
            }
        }
        this.abilities = abilityList;

        List<Object> types = new ArrayList<>();
        for (EvolutionType type : EvolutionType.values()) {
            if (type == EvolutionType.NONE || type == EvolutionType.ITEM || !EvolutionSupport.supports(generation, type)) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("value", type.name());
            m.put("label", SettingsSchema.prettify(type.name()));
            m.put("level", type.usesLevelThreshold());
            m.put("item", type.usesItem());
            m.put("move", type.usesMove());
            m.put("species", type.usesSpecies());
            types.add(m);
        }
        this.evolutionTypes = types;

        List<Object> typeNames = new ArrayList<>();
        for (Type t : Type.getAllTypes(generation)) {
            typeNames.add(t.name());
        }
        game.put("types", typeNames);
        String iconDataUrl = this.path == null ? null : extractNdsIconDataUrl(new File(this.path));
        if (iconDataUrl != null) {
            game.put("iconDataUrl", iconDataUrl);
        }
        this.trainerProgress = buildTrainerProgress(rom);
        this.described = schema.describe(rom);
    }

    private static volatile Map<Integer, String> cachedEnAbilityDescs;

    private static Map<Integer, String> englishAbilityDescriptions() {
        if (cachedEnAbilityDescs != null) return cachedEnAbilityDescs;
        Map<Integer, String> map = new LinkedHashMap<>();
        try (var in = RomSession.class.getResourceAsStream("ability-desc-en.json")) {
            if (in != null) {
                String json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                Map<String, Object> raw = Json.parseObject(json);
                for (Map.Entry<String, Object> e : raw.entrySet()) {
                    try {
                        map.put(Integer.parseInt(e.getKey()), e.getValue() == null ? "" : String.valueOf(e.getValue()));
                    } catch (NumberFormatException ignored) {}
                }
            }
        } catch (Exception ignored) {}
        cachedEnAbilityDescs = map;
        return map;
    }

    private static boolean isUsableItemName(String name) {
        if (name == null) return false;
        String t = name.trim();
        if (t.isEmpty() || t.equals("-") || t.equals("--") || t.equals("-----") || t.equals("???")) return false;
        String low = t.toLowerCase(java.util.Locale.ROOT);
        return !low.startsWith("dummy") && !low.startsWith("unused");
    }

    /**
     * Added (13/12/2026): rolls a fast, read-only preview of 3 starter Pokemon matching the selected starter mode
     * from the cached species catalog without re-opening or modifying the ROM.
     */
    @SuppressWarnings("unchecked")
    synchronized List<Map<String, Object>> previewStarters(com.uprfvx.random.Settings settings, long seed) {
        if (!loaded || species.isEmpty()) return List.of();
        int count = 3;
        List<Map<String, Object>> pool = new ArrayList<>();
        com.uprfvx.random.Settings.StartersMod mod = settings.getStartersMod();
        boolean twoEvos = mod == com.uprfvx.random.Settings.StartersMod.RANDOM_WITH_TWO_EVOLUTIONS;
        boolean basicOnly = mod == com.uprfvx.random.Settings.StartersMod.RANDOM_BASIC;
        boolean noLeg = settings.isStartersNoLegendaries();
        for (Object o : species) {
            if (!(o instanceof Map<?, ?> raw)) continue;
            Map<String, Object> sp = (Map<String, Object>) raw;
            if (Boolean.TRUE.equals(sp.get("form"))) continue;
            if (noLeg && Boolean.TRUE.equals(sp.get("legendary"))) continue;
            int stages = sp.get("stages") instanceof Number n ? n.intValue() : 1;
            if (twoEvos && (!Boolean.TRUE.equals(sp.get("basic")) || stages < 3)) continue;
            if (basicOnly && !Boolean.TRUE.equals(sp.get("basic"))) continue;
            pool.add(sp);
        }
        if (pool.size() < count) {
            for (Object o : species) {
                if (o instanceof Map<?, ?> raw && !Boolean.TRUE.equals(raw.get("form"))) {
                    pool.add((Map<String, Object>) raw);
                }
            }
        }
        java.util.Random rng = new java.util.Random(seed ^ 0x5A7E4219B3C1L);
        java.util.Collections.shuffle(pool, rng);
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < Math.min(count, pool.size()); i++) {
            Map<String, Object> sp = pool.get(i);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", sp.get("n"));
            m.put("name", sp.get("name"));
            m.put("bst", sp.getOrDefault("bst", 0));
            List<String> types = new ArrayList<>();
            String t1 = String.valueOf(sp.getOrDefault("type1", ""));
            String t2 = String.valueOf(sp.getOrDefault("type2", ""));
            if (!t1.isEmpty()) types.add(t1);
            if (!t2.isEmpty() && !t2.equals(t1)) types.add(t2);
            m.put("types", types);
            out.add(m);
        }
        return out;
    }

    /** Added (13/12/2026): resolves a bundled or local real box-art image (/covers/<slug>.<ext>) if present. */
    private static String resolveCoverUrl(RomHandler rom, boolean boundless, boolean expanded) {
        String slug = coverSlug(rom, boundless, expanded);
        if (slug == null) return null;
        for (String ext : new String[]{".webp", ".png", ".jpg", ".jpeg"}) {
            String rel = "covers/" + slug + ext;
            if (WebServer.class.getResource(rel) != null
                    || new File(rel).isFile()
                    || new File("data/" + rel).isFile()) {
                return "/" + rel;
            }
        }
        return null;
    }

    private static String coverSlug(RomHandler rom, boolean boundless, boolean expanded) {
        if (boundless) return "boundless-black-2";
        if (expanded) return "ultrasol-nexus";
        String n = (rom.getROMName() == null ? "" : rom.getROMName()).toLowerCase(java.util.Locale.ROOT);
        if (n.contains("ultra sun") || n.contains("ultrasol")) return "ultrasun";
        if (n.contains("ultra moon") || n.contains("ultraluna")) return "ultramoon";
        if (n.contains("omega ruby") || n.contains("rubi omega") || n.contains("rubí omega")) return "omegaruby";
        if (n.contains("alpha sapphire") || n.contains("zafiro alfa")) return "alphasapphire";
        if (n.contains("black 2") || n.contains("negro 2") || n.contains("negra 2")) return "black2";
        if (n.contains("white 2") || n.contains("blanco 2") || n.contains("blanca 2")) return "white2";
        if (n.contains("heartgold") || n.contains("heart gold")) return "heartgold";
        if (n.contains("soulsilver") || n.contains("soul silver")) return "soulsilver";
        if (n.contains("firered") || n.contains("fire red") || n.contains("rojo fuego")) return "firered";
        if (n.contains("leafgreen") || n.contains("leaf green") || n.contains("verde hoja")) return "leafgreen";
        if (n.contains("sun") || n.contains("sol")) return "sun";
        if (n.contains("moon") || n.contains("luna")) return "moon";
        if (n.contains("pokemon x") || n.endsWith(" x")) return "x";
        if (n.contains("pokemon y") || n.endsWith(" y")) return "y";
        if (n.contains("black") || n.contains("negro") || n.contains("negra")) return "black";
        if (n.contains("white") || n.contains("blanco") || n.contains("blanca")) return "white";
        if (n.contains("platinum") || n.contains("platino")) return "platinum";
        if (n.contains("diamond") || n.contains("diamante")) return "diamond";
        if (n.contains("pearl") || n.contains("perla")) return "pearl";
        if (n.contains("emerald") || n.contains("esmeralda")) return "emerald";
        if (n.contains("ruby") || n.contains("rubi") || n.contains("rubí")) return "ruby";
        if (n.contains("sapphire") || n.contains("zafiro")) return "sapphire";
        if (n.contains("crystal") || n.contains("cristal")) return "crystal";
        if (n.contains("gold") || n.contains("oro")) return "gold";
        if (n.contains("silver") || n.contains("plata")) return "silver";
        if (n.contains("yellow") || n.contains("amarillo")) return "yellow";
        if (n.contains("blue") || n.contains("azul")) return "blue";
        if (n.contains("red") || n.contains("rojo")) return "red";
        return null;
    }

    private static String cleanDescription(String raw) {
        if (raw == null) return "";
        return raw.replace("\\xFFFE", " ").replace("\\n", " ").replace('\n', ' ').replace('\r', ' ').replaceAll("\\s+", " ").trim();
    }

    /** Added (03/12/2026): extracts the embedded 32x32 4bpp NDS banner icon as a data:image/png URL (zero network). */
    private static String extractNdsIconDataUrl(File file) {
        if (file == null || !file.isFile() || !file.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".nds")) {
            return null;
        }
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(file, "r")) {
            if (raf.length() < 0x200) return null;
            raf.seek(0x68);
            int b0 = raf.readUnsignedByte(), b1 = raf.readUnsignedByte(), b2 = raf.readUnsignedByte(), b3 = raf.readUnsignedByte();
            long bannerOff = (b0) | ((long) b1 << 8) | ((long) b2 << 16) | ((long) b3 << 24);
            if (bannerOff <= 0 || bannerOff + 0x240 > raf.length()) return null;
            byte[] tiles = new byte[0x200];
            byte[] palBytes = new byte[0x20];
            raf.seek(bannerOff + 0x20);
            raf.readFully(tiles);
            raf.readFully(palBytes);
            int[] palette = new int[16];
            for (int i = 0; i < 16; i++) {
                int c = (palBytes[i * 2] & 0xFF) | ((palBytes[i * 2 + 1] & 0xFF) << 8);
                int r = ((c) & 0x1F) * 255 / 31;
                int g = ((c >> 5) & 0x1F) * 255 / 31;
                int b = ((c >> 10) & 0x1F) * 255 / 31;
                palette[i] = i == 0 ? 0x00000000 : (0xFF000000 | (r << 16) | (g << 8) | b);
            }
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(32, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            for (int ty = 0; ty < 4; ty++) {
                for (int tx = 0; tx < 4; tx++) {
                    int tileIdx = ty * 4 + tx;
                    int base = tileIdx * 32;
                    for (int py = 0; py < 8; py++) {
                        for (int px = 0; px < 8; px += 2) {
                            int v = tiles[base + py * 4 + (px / 2)] & 0xFF;
                            img.setRGB(tx * 8 + px, ty * 8 + py, palette[v & 0x0F]);
                            img.setRGB(tx * 8 + px + 1, ty * 8 + py, palette[(v >> 4) & 0x0F]);
                        }
                    }
                }
            }
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(img, "PNG", baos);
            return "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Added (12/10/2026): gym leaders (by gym number), then league, then evil-team bosses, then other bosses (by trainer
     * index), each with the highest level of its Pokemon in the unmodified game. Never throws: a game whose trainer
     * data cannot be read just gives an empty list.
     */
    private static List<Object> buildTrainerProgress(RomHandler rom) {
        List<Object> out = new ArrayList<>();
        try {
            int gen = rom.generationOfPokemon();
            int romType = rom.getROMType();
            record Entry(int order, int index, String tier, String name, int level) {
            }
            List<Entry> entries = new ArrayList<>();
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (com.uprfvx.romio.gamedata.Trainer t : rom.getTrainers()) {
                if (t == null || t.getPokemon() == null || t.getPokemon().isEmpty()) {
                    continue;
                }
                com.uprfvx.random.yao.TrainerGroups.Group tier = com.uprfvx.random.yao.TrainerGroups.tierOf(t, gen, romType);
                if (tier == null) {
                    continue;
                }
                String tag = t.getTag() == null ? "" : t.getTag();
                String family = tag.replaceFirst("^((?:RIVAL|FRIEND)\\d+)-\\d+$", "$1");
                if (!seen.add(tier + "|" + family)) {
                    continue;
                }
                int order = 0;
                if (tier == com.uprfvx.random.yao.TrainerGroups.Group.GYM_LEADERS) {
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(?:GYM|GIO)(\\d*)").matcher(tag);
                    order = m.find() && !m.group(1).isEmpty() ? Integer.parseInt(m.group(1)) : 99;
                }
                String name = t.getFullDisplayName();
                if (name == null || name.isBlank() || "NAMELESS".equals(name)) {
                    name = tag;
                }
                String key = switch (tier) {
                    case GYM_LEADERS -> "gym";
                    case LEAGUE -> "league";
                    case EVIL_BOSSES -> "evil";
                    default -> "boss";
                };
                entries.add(new Entry(order, t.getIndex(), key, name, t.getHighestLevel()));
            }
            List<String> tierOrder = List.of("gym", "evil", "boss", "league");
            // Fixed (03/12/2026): sort by boss level ascending first so Gen 7 Island Kahunas (boss) appear in
            // true progression order before higher-level Elite Four battles instead of after them.
            entries.sort(java.util.Comparator.comparingInt(Entry::level)
                    .thenComparingInt(e -> tierOrder.indexOf(e.tier()))
                    .thenComparingInt(Entry::order).thenComparingInt(Entry::index));
            for (Entry e : entries) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("tier", e.tier());
                m.put("name", e.name());
                m.put("level", e.level());
                out.add(m);
            }
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
        return out;
    }
}
