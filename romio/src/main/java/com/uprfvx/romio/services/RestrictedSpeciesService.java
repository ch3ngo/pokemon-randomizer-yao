package com.uprfvx.romio.services;

import com.uprfvx.romio.constants.SpeciesIDs;
import com.uprfvx.romio.gamedata.GenRestrictions;
import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.gamedata.SpeciesSet;
import com.uprfvx.romio.romhandlers.RomHandler;

import java.util.Random;

/**
 * A service for restricted Pokemon. After setting restrictions with {@link #setRestrictions(GenRestrictions)},
 * you can access a number of <i>unmodifiable</i> {@link SpeciesSet}s, following those restrictions.<br>
 * When randomizing, you generally want to use these sets,
 * rather than anything provided directly by the {@link RomHandler}, like {@link RomHandler#getSpecies()} or
 * {@link RomHandler#getSpeciesSetInclFormes()}.
 * <br><br>
 * This class also provides {@link #randomSpecies(Random)}, to get a random Pokemon from all allowed ones.
 * To get a random Pokemon from the other sets, use {@link SpeciesSet#getRandomSpecies(Random)}.
 */
public class RestrictedSpeciesService {

    private final RomHandler romHandler;

    private boolean restrictionsSet;

    private SpeciesSet all;
    private SpeciesSet allInclAltFormes;
    private SpeciesSet nonLegendaries;
    private SpeciesSet nonLegendariesInclAltFormes;
    private SpeciesSet legendaries;
    private SpeciesSet legendariesInclAltFormes;
    private SpeciesSet ultraBeasts;
    private SpeciesSet ultraBeastsInclAltFormes;
    private SpeciesSet megaEvolutions;

    /**
     * Added for YAO (24/11/2026): optional content-generation filter (0 means off). It is never active unless a
     * caller sets it, so a normal run is unaffected. When set, every pool is narrowed to species whose content
     * generation matches, which on an expanded ROM can separate Gen 8 or Gen 9 content from the retail ones. The
     * engine generation is untouched.
     */
    private int contentGenerationFilter = 0;

    public RestrictedSpeciesService(RomHandler romHandler) {
        this.romHandler = romHandler;
    }

    /** Added for YAO (24/11/2026): narrow every pool to this content generation (1 to 9), or 0 to turn it off. */
    public void setContentGenerationFilter(int contentGeneration) {
        this.contentGenerationFilter = Math.max(0, contentGeneration);
    }

    /** Added for YAO (24/11/2026): the active content-generation filter, 0 when off. */
    public int getContentGenerationFilter() {
        return contentGenerationFilter;
    }

    public SpeciesSet getSpecies(boolean noLegendaries, boolean allowAltFormes, boolean allowCosmeticFormes) {
        SpeciesSet allowedSpecs = new SpeciesSet();
        allowedSpecs.addAll(noLegendaries ? getNonLegendaries(allowAltFormes) : getAll(allowAltFormes));
        if (allowAltFormes && !allowCosmeticFormes) {
            allowedSpecs.removeIf(Species::isEssentiallyCosmetic);
        }
        return SpeciesSet.unmodifiable(allowedSpecs);
    }

    /**
     * Returns a random non-alt forme {@link Species}.
     */
    public Species randomSpecies(Random random) {
        return getAll(false).getRandomSpecies(random);
    }

    /**
     * Returns an unmodifiable {@link SpeciesSet} containing all {@link Species} that follow the restrictions.
     */
    public SpeciesSet getAll(boolean includeAltFormes) {
        if (!restrictionsSet) {
            throw new IllegalStateException("Restrictions not set.");
        }
        return includeAltFormes ? allInclAltFormes : all;
    }

    /**
     * Returns an unmodifiable {@link SpeciesSet} containing all non-legendary
     * {@link Species} that follow the restrictions.
     */
    public SpeciesSet getNonLegendaries(boolean includeAltFormes) {
        if (!restrictionsSet) {
            throw new IllegalStateException("Restrictions not set.");
        }
        return includeAltFormes ? nonLegendariesInclAltFormes : nonLegendaries;
    }

    /**
     * Returns an unmodifiable {@link SpeciesSet} containing all legendary {@link Species}
     * that follow the restrictions.
     */
    public SpeciesSet getLegendaries(boolean includeAltFormes) {
        if (!restrictionsSet) {
            throw new IllegalStateException("Restrictions not set.");
        }
        return includeAltFormes ? legendariesInclAltFormes : legendaries;
    }

    /**
     * Returns an unmodifiable {@link SpeciesSet} containing all ultra beasts that follow the restrictions.
     * Does NOT contain the legendary ultra beasts.
     */
    public SpeciesSet getUltrabeasts(boolean includeAltFormes) {
        if (!restrictionsSet) {
            throw new IllegalStateException("Restrictions not set.");
        }
        return includeAltFormes ? ultraBeastsInclAltFormes : ultraBeasts;
    }

    /**
     * Returns an unmodifiable {@link SpeciesSet} containing all mega evolutions that follow the restrictions.
     */
    public SpeciesSet getMegaEvolutions() {
        if (!restrictionsSet) {
            throw new IllegalStateException("Restrictions not set.");
        }
        return megaEvolutions;
    }

    public SpeciesSet getAbilityDependentFormes() {
        SpeciesSet abilityDependentFormes = new SpeciesSet();
        for (Species sp : allInclAltFormes) {
            if (!sp.isBaseForme()) {
                if (sp.getBaseNumber() == SpeciesIDs.castform) {
                    // All alternate Castform formes
                    abilityDependentFormes.add(sp);
                } else if (sp.getBaseNumber() == SpeciesIDs.darmanitan && sp.getFormeNumber() == 1) {
                    // Darmanitan-Z
                    abilityDependentFormes.add(sp);
                } else if (sp.getBaseNumber() == SpeciesIDs.aegislash) {
                    // Aegislash-B
                    abilityDependentFormes.add(sp);
                } else if (sp.getBaseNumber() == SpeciesIDs.wishiwashi) {
                    // Wishiwashi-S
                    abilityDependentFormes.add(sp);
                }
            }
        }
        return abilityDependentFormes;
    }

    public SpeciesSet getBannedFormesForPlayerPokemon() {
        SpeciesSet bannedFormes = new SpeciesSet();
        for (Species pk : allInclAltFormes) {
            if (!pk.isBaseForme()) {
                if (pk.getBaseNumber() == SpeciesIDs.giratina) {
                    // Giratina-O is banned because it reverts back to Altered Forme if
                    // equipped with any item that isn't the Griseous Orb.
                    bannedFormes.add(pk);
                } else if (pk.getBaseNumber() == SpeciesIDs.shaymin) {
                    // Shaymin-S is banned because it reverts back to its original forme
                    // under a variety of circumstances, and can only be changed back
                    // with the Gracidea.
                    bannedFormes.add(pk);
                }
            }
        }
        return bannedFormes;
    }

    public void setRestrictions(GenRestrictions restrictions) {

        // Modified for YAO (24/11/2026): species the game is known to freeze with are removed from every pool
        // before they are derived, so no random selection can produce them in an expanded ROM.
        SpeciesSet allAllowed = restrictions != null
                ? allInclAltFormesFromRestrictions(restrictions)
                : new SpeciesSet(romHandler.getSpeciesSetInclFormes());
        java.util.Set<Integer> excluded = romHandler.getSpeciesExcludedFromRandomization();
        if (excluded != null && !excluded.isEmpty()) {
            allAllowed.removeIf(pk -> excluded.contains(pk.getNumber()) || excluded.contains(pk.getBaseNumber()));
        }
        // Added for YAO (24/11/2026): optional content-generation narrowing, off by default.
        if (contentGenerationFilter > 0) {
            allAllowed.removeIf(pk -> pk.getBaseForme().getContentGeneration() != contentGenerationFilter);
        }
        allInclAltFormes = SpeciesSet.unmodifiable(allAllowed);

        nonLegendariesInclAltFormes = SpeciesSet.unmodifiable(allInclAltFormes.filter(pk -> !pk.isLegendary()));
        legendariesInclAltFormes = SpeciesSet.unmodifiable(allInclAltFormes.filter(Species::isLegendary));
        ultraBeastsInclAltFormes = SpeciesSet.unmodifiable(allInclAltFormes.filter(Species::isUltraBeast));
        SpeciesSet altFormes = romHandler.getAltFormes();
        all = SpeciesSet.unmodifiable(allInclAltFormes.filter(pk -> !altFormes.contains(pk)));
        nonLegendaries = SpeciesSet.unmodifiable(nonLegendariesInclAltFormes.filter(pk -> !altFormes.contains(pk)));
        legendaries = SpeciesSet.unmodifiable(legendariesInclAltFormes.filter(pk -> !altFormes.contains(pk)));
        ultraBeasts = SpeciesSet.unmodifiable(ultraBeastsInclAltFormes.filter(pk -> !altFormes.contains(pk)));
        megaEvolutions = SpeciesSet.unmodifiable(allInclAltFormes.filter(Species::isMegaEvolution));

        restrictionsSet = true;

        //While this doesn't seem like the ideal place to put this,
        //it's the least bad one I can think of at this time.
        //TODO: place this somewhere more sensible.
        for(Species spec : allInclAltFormes) {
            spec.saveOriginalData();
        }
    }

    private SpeciesSet allInclAltFormesFromRestrictions(GenRestrictions restrictions) {
        SpeciesSet allInclAltFormes = new SpeciesSet();
        SpeciesSet allNonRestricted = romHandler.getSpeciesSetInclFormes();

        for (int gen = 1; gen <= GenRestrictions.MAX_GENERATION; gen++) {
            if (restrictions.isGenAllowed(gen)) {
                addFromGen(allInclAltFormes, allNonRestricted, gen);
            }
        }

        // If the user specified it, add all the evolutionary relatives for everything in the mainPokemonList
        if (restrictions.isAllowEvolutionaryRelatives()) {
            allInclAltFormes.addFullFamilies(false);
        }

        return allInclAltFormes;
    }

    private static void addFromGen(SpeciesSet allInclAltFormes, SpeciesSet allNonRestricted, int gen) {
        allInclAltFormes.addAll(allNonRestricted.filter(sp -> sp.getBaseForme().getGeneration() == gen));
    }
}
