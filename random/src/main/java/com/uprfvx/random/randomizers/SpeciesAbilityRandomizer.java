package com.uprfvx.random.randomizers;

import com.uprfvx.random.Settings;
import com.uprfvx.romio.constants.AbilityIDs;
import com.uprfvx.romio.constants.Gen3Constants;
import com.uprfvx.romio.constants.GlobalConstants;
import com.uprfvx.romio.gamedata.cueh.BasicSpeciesAction;
import com.uprfvx.romio.gamedata.cueh.CopyUpEvolutionsHelper;
import com.uprfvx.romio.gamedata.cueh.EvolvedSpeciesAction;
import com.uprfvx.romio.romhandlers.RomHandler;

import java.util.List;
import java.util.Map;
import java.util.Random;

public class SpeciesAbilityRandomizer extends Randomizer {

    /** Added for YAO (24/11/2026): ids this ROM can store, or null for the retail 1..highest range. */
    private List<Integer> abilityPool;

    public SpeciesAbilityRandomizer(RomHandler romHandler, Settings settings, Random random) {
        super(romHandler, settings, random);
    }

    public void randomizeAbilities() {
        boolean evolutionSanity = settings.isAbilitiesFollowEvolutions();
        boolean allowWonderGuard = settings.isAllowWonderGuard();
        boolean banTrappingAbilities = settings.isBanTrappingAbilities();
        boolean banNegativeAbilities = settings.isBanNegativeAbilities();
        boolean banBadAbilities = settings.isBanBadAbilities();
        boolean megaEvolutionSanity = settings.isAbilitiesFollowMegaEvolutions();
        boolean weighDuplicatesTogether = settings.isWeighDuplicateAbilitiesTogether();
        boolean ensureTwoAbilities = settings.isEnsureTwoAbilities();
        boolean isMultiBattleOnly = settings.getBattleStyle().isOnlyMultiBattles();

        // Abilities don't exist in some games...
        if (romHandler.abilitiesPerSpecies() == 0) {
            return;
        }

        final boolean hasHiddenAbilities = (romHandler.abilitiesPerSpecies() == 3);

        final List<Integer> bannedAbilities = romHandler.getUselessAbilities();

        if (!allowWonderGuard) {
            bannedAbilities.add(AbilityIDs.wonderGuard);
        }

        if (banTrappingAbilities) {
            bannedAbilities.addAll(GlobalConstants.battleTrappingAbilities);
        }

        if (banNegativeAbilities) {
            bannedAbilities.addAll(GlobalConstants.negativeAbilities);
        }

        if (banBadAbilities) {
            bannedAbilities.addAll(GlobalConstants.badAbilities);
            if (!isMultiBattleOnly) {
                bannedAbilities.addAll(GlobalConstants.doubleBattleAbilities);
            }
        }

        if (weighDuplicatesTogether) {
            bannedAbilities.addAll(GlobalConstants.duplicateAbilities);
            if (romHandler.generationOfPokemon() == 3) {
                bannedAbilities.add(Gen3Constants.airLockIndex); // Special case for Air Lock in Gen 3
            }
        }

        final int maxAbility = romHandler.highestAbilityIndex();
        // Added for YAO (13/12/2026): ban blank/placeholder ability slots (e.g. "--", "-----", "???")
        // across all games and expanded ROM hacks so Pokemon never roll empty abilities.
        for (int id = 1; id <= maxAbility; id++) {
            String abName = romHandler.abilityName(id);
            if (abName == null || abName.isBlank() || abName.equals("-") || abName.equals("--")
                    || abName.equals("-----") || abName.equals("???")) {
                bannedAbilities.add(id);
            }
        }
        // Modified for YAO (24/11/2026): when the ROM publishes an audited pool, every id in it is storable and
        // routable, so it is authoritative. Otherwise the retail range 1..highestAbilityIndex() is used.
        this.abilityPool = romHandler.getRandomizableAbilityIds();

        // Added for YAO (03/12/2026): user-excluded abilities with safe fallback if exclusions empty the pool.
        java.util.Set<Integer> userExcluded = settings.getYaoSettings().getExcludedAbilities();
        if (!userExcluded.isEmpty()) {
            java.util.Set<Integer> testBanned = new java.util.HashSet<>(bannedAbilities);
            testBanned.addAll(userExcluded);
            int remaining = 0;
            if (this.abilityPool != null && !this.abilityPool.isEmpty()) {
                for (int id : this.abilityPool) {
                    if (!testBanned.contains(id)) {
                        remaining++;
                    }
                }
            } else {
                for (int id = 1; id <= maxAbility; id++) {
                    if (!testBanned.contains(id)) {
                        remaining++;
                    }
                }
            }
            if (remaining >= 3) {
                bannedAbilities.addAll(userExcluded);
            } else {
                settings.getYaoSettings().addWarning(
                        "Your excluded abilities list left fewer than 3 usable abilities; user ability exclusions were skipped.");
            }
        }

        // copy abilities straight up evolution lines
        // still keep WG as an exception, though
        BasicSpeciesAction basicAction = pk -> {
            // Modified for YAO (24/11/2026): the ROM says which species must keep their slots, so an expanded
            // hack's Wonder Guard placeholders are randomized while Shedinja's gimmick is preserved.
            if (!romHandler.preserveAbilitySlots(pk)) {
                // Pick first ability
                pk.setAbility1(pickRandomAbility(maxAbility, bannedAbilities, weighDuplicatesTogether));

                // Second ability?
                if (ensureTwoAbilities || random.nextDouble() < 0.5) {
                    // Yes, second ability
                    pk.setAbility2(pickRandomAbility(maxAbility, bannedAbilities, weighDuplicatesTogether,
                            pk.getAbility1()));
                } else {
                    // Nope
                    pk.setAbility2(0);
                }

                // Third ability?
                if (hasHiddenAbilities) {
                    pk.setAbility3(pickRandomAbility(maxAbility, bannedAbilities, weighDuplicatesTogether,
                            pk.getAbility1(), pk.getAbility2()));
                }
            }
        };
        EvolvedSpeciesAction evolvedAction = (evFrom, evTo, _) -> {
            if (!romHandler.preserveAbilitySlots(evTo)) {
                evTo.copyBaseFormeAbilities(evFrom);
            }
        };

        CopyUpEvolutionsHelper.Options cuehOptions = new CopyUpEvolutionsHelper.Options
                .Builder(basicAction, evolvedAction)
                // modified from FVX (14/10/2026): non-cosmetic alt formes (Megas when "follow Mega Evolutions"
                // is off, battle formes, etc.) used to keep their original abilities; they now get their own
                .altFormeAction((_, altForme) -> basicAction.applyTo(altForme))
                .cosmeticAction((baseForme, altForme) -> altForme.copyBaseFormeAbilities(baseForme))
                .evolutionSanity(evolutionSanity)
                .treatMegasAsEvos(megaEvolutionSanity)
                .build();
        copyUpEvolutionsHelper.apply(cuehOptions);

        // modified from FVX (19/10/2026): Mega Evolution has one ability regardless of the base form's slot.
        // Apply after evolution/cosmetic copying too, so follow-Mega and ensure-two cannot introduce extra abilities.
        for (var mega : romHandler.getMegaEvolutions()) {
            int ability = mega.getAbility1();
            mega.setAbility2(ability);
            mega.setAbility3(ability);
        }

        changesMade = true;
    }

    private int pickRandomAbilityVariation(int selectedAbility, int... alreadySetAbilities) {
        int newAbility = selectedAbility;

        while (true) {
            Map<Integer, List<Integer>> abilityVariations = romHandler.getAbilityVariations();
            for (int baseAbility: abilityVariations.keySet()) {
                if (selectedAbility == baseAbility) {
                    List<Integer> variationsForThisAbility = abilityVariations.get(selectedAbility);
                    newAbility = variationsForThisAbility.get(random.nextInt(variationsForThisAbility.size()));
                    break;
                }
            }

            boolean repeat = false;
            for (int alreadySetAbility : alreadySetAbilities) {
                if (alreadySetAbility == newAbility) {
                    repeat = true;
                    break;
                }
            }

            if (!repeat) {
                break;
            }
        }

        return newAbility;
    }

    private int pickRandomAbility(int maxAbility, List<Integer> bannedAbilities, boolean useVariations,
                                  int... alreadySetAbilities) {
        int newAbility;

        while (true) {
            // Modified for YAO (24/11/2026): use the pool the ROM can actually store when it provides one.
            if (abilityPool != null && !abilityPool.isEmpty()) {
                newAbility = abilityPool.get(random.nextInt(abilityPool.size()));
            } else {
                newAbility = random.nextInt(maxAbility) + 1;
            }

            if (bannedAbilities.contains(newAbility)) {
                continue;
            }

            boolean repeat = false;
            for (int alreadySetAbility : alreadySetAbilities) {
                if (alreadySetAbility == newAbility) {
                    repeat = true;
                    break;
                }
            }

            if (!repeat) {
                if (useVariations) {
                    newAbility = pickRandomAbilityVariation(newAbility, alreadySetAbilities);
                }
                break;
            }
        }

        return newAbility;
    }
}
