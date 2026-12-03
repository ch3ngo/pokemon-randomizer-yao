package com.uprfvx.random.randomizers;

import com.uprfvx.random.Settings;
import com.uprfvx.random.customnames.CustomNamesSet;
import com.uprfvx.romio.gamedata.*;
import com.uprfvx.romio.romhandlers.RomHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

// Modified from FVX, 28/11/2026: optional legendary/mythical and Ultra Beast exclusion for in-game trades (Phase 18).
public class TradeRandomizer extends Randomizer {

    public TradeRandomizer(RomHandler romHandler, Settings settings, Random random) {
        super(romHandler, settings, random);
    }

    public void randomizeIngameTrades() {
        boolean randomizeRequest = settings.getInGameTradesMod() == Settings.InGameTradesMod.RANDOMIZE_GIVEN_AND_REQUESTED;
        boolean randomNickname = settings.isRandomizeInGameTradesNicknames();
        boolean randomOT = settings.isRandomizeInGameTradesOTs();
        boolean randomStats = settings.isRandomizeInGameTradesIVs();
        boolean randomItem = settings.isRandomizeInGameTradesItems();
        CustomNamesSet customNames = getCustomNames();

        // Process trainer names
        List<String> trainerNames = new ArrayList<>();
        // Check for the file
        if (randomOT) {
            int maxOT = romHandler.maxTradeOTNameLength();
            for (String trainername : customNames.trainerNames()) {
                int len = romHandler.internalStringLength(trainername);
                if (len <= maxOT && !trainerNames.contains(trainername) && encodable(trainername)) {
                    trainerNames.add(trainername);
                }
            }
        }

        // Process nicknames
        List<String> nicknames = new ArrayList<>();
        // Check for the file
        if (randomNickname) {
            int maxNN = romHandler.maxTradeNicknameLength();
            for (String nickname : customNames.pokemonNicknames()) {
                int len = romHandler.internalStringLength(nickname);
                if (len <= maxNN && !nicknames.contains(nickname) && encodable(nickname)) {
                    nicknames.add(nickname);
                }
            }
        }

        // get old trades
        List<InGameTrade> trades = romHandler.getInGameTrades();
        List<Species> usedRequests = new ArrayList<>();
        List<Species> usedGivens = new ArrayList<>();
        List<String> usedOTs = new ArrayList<>();
        List<String> usedNicknames = new ArrayList<>();
        List<Item> possibleItems = new ArrayList<>(romHandler.getAllowedItems());

        com.uprfvx.random.yao.YaoSettings yao = settings.getYaoSettings();
        boolean noLegendaries = yao.isTradeNoLegendaries();
        boolean noUltraBeasts = yao.isTradeNoUltraBeasts();
        SpeciesSet basePool = rSpecService.getAll(false);
        SpeciesSet tradePool = new SpeciesSet(basePool);
        if (noLegendaries) {
            tradePool.removeIf(Species::isLegendary);
        }
        if (noUltraBeasts) {
            tradePool.removeAll(rSpecService.getUltrabeasts(false));
        }
        if (tradePool.isEmpty() && !basePool.isEmpty()) {
            yao.addRunNote("In-game trades: excluding "
                    + (noLegendaries && noUltraBeasts ? "legendaries and Ultra Beasts"
                    : noLegendaries ? "legendaries" : "Ultra Beasts")
                    + " left no eligible species; fell back to the unfiltered pool.");
            tradePool = new SpeciesSet(basePool);
        } else if (noLegendaries || noUltraBeasts) {
            yao.addRunNote(noLegendaries && noUltraBeasts
                    ? "In-game trades: excluded legendaries, mythicals and Ultra Beasts from the replacement pool."
                    : noLegendaries
                    ? "In-game trades: excluded legendaries and mythicals from the replacement pool."
                    : "In-game trades: excluded Ultra Beasts from the replacement pool.");
        }

        int nickCount = nicknames.size();
        int trnameCount = trainerNames.size();

        for (InGameTrade trade : trades) {
            // pick new given pokemon
            Species oldgiven = trade.getGivenSpecies();
            if (usedGivens.size() >= tradePool.size()) {
                usedGivens.clear();
            }
            Species given = tradePool.getRandomSpecies(random);
            while (usedGivens.contains(given)) {
                given = tradePool.getRandomSpecies(random);
            }
            usedGivens.add(given);
            trade.getGivenSpeciesHolder().setSpecies(given);
            randomizeGivenCosmeticForme(trade);

            // requested pokemon?
            if (oldgiven == trade.getRequestedSpecies()) {
                // preserve trades for the same pokemon
                trade.setRequestedSpecies(given);
            } else if (randomizeRequest) {
                if (trade.getRequestedSpecies() != null) {
                    if (tradePool.size() <= 1) {
                        trade.setRequestedSpecies(given);
                    } else {
                        if (usedRequests.size() >= tradePool.size() - (usedRequests.contains(given) ? 0 : 1)) {
                            usedRequests.clear();
                        }
                        Species request = tradePool.getRandomSpecies(random);
                        while (usedRequests.contains(request) || request == given) {
                            request = tradePool.getRandomSpecies(random);
                        }
                        usedRequests.add(request);
                        trade.setRequestedSpecies(request);
                    }
                }
            }

            // nickname?
            if (randomNickname && nickCount > usedNicknames.size()) {
                String nickname = nicknames.get(random.nextInt(nickCount));
                while (usedNicknames.contains(nickname)) {
                    nickname = nicknames.get(random.nextInt(nickCount));
                }
                usedNicknames.add(nickname);
                trade.setNickname(nickname);
            } else if (trade.getNickname().equalsIgnoreCase(oldgiven.getName())) {
                // change the name for sanity
                trade.setNickname(trade.getGivenSpecies().getName());
            }

            if (randomOT && trnameCount > usedOTs.size()) {
                String ot = trainerNames.get(random.nextInt(trnameCount));
                while (usedOTs.contains(ot)) {
                    ot = trainerNames.get(random.nextInt(trnameCount));
                }
                usedOTs.add(ot);
                trade.setOtName(ot);
                trade.setOtId(random.nextInt(65536));
            }

            if (randomStats) {
                int maxIV = romHandler.hasDVs() ? 16 : 32;
                for (int i = 0; i < trade.getIVs().length; i++) {
                    trade.getIVs()[i] = random.nextInt(maxIV);
                }
            }

            if (randomItem) {
                trade.setHeldItem(possibleItems.get(random.nextInt(possibleItems.size())));
            }
        }

        // things that the game doesn't support should just be ignored
        romHandler.setInGameTrades(trades);
        changesMade = true;
    }

    /**
     * Modified from FVX (15/10/2026): non-English games drop names their text format cannot encode.
     * English keeps every name, as it always did.
     */
    private boolean encodable(String name) {
        return CustomNamesSet.ENGLISH.equals(romHandler.getTextLanguage()) || romHandler.canEncodeText(name);
    }

    /**
     * If possible, sets the "given" Species of the given InGameTrade to a random cosmetic forme.<br>
     * Does nothing if InGameTrade doesn't allow alt formes, or if the Species doesn't have any cosmetic alt formes.
     */
    private void randomizeGivenCosmeticForme(InGameTrade trade) {
        SpeciesHolder sh = trade.getGivenSpeciesHolder();
        if (sh.isAltFormeAllowed() && sh.getSpecies().isBaseForme()) {
            Species base = sh.getSpecies().getBaseForme();
            sh.setFormeNumber(base.getRandomCosmeticFormeNumber(random));
        }
    }

}
