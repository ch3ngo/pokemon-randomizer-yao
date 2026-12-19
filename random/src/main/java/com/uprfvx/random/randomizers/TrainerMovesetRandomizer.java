package com.uprfvx.random.randomizers;

import com.uprfvx.random.Settings;
import com.uprfvx.random.yao.TrainerGroups;
import com.uprfvx.random.yao.TrainerMoveProgression;
import com.uprfvx.romio.constants.AbilityIDs;
import com.uprfvx.romio.constants.GlobalConstants;
import com.uprfvx.romio.gamedata.*;
import com.uprfvx.romio.gamedata.basestats.Gen1BaseStats;
import com.uprfvx.romio.romhandlers.RomHandler;

import java.util.*;
import java.util.stream.Collectors;

public class TrainerMovesetRandomizer extends Randomizer {

    private Map<Integer, List<MoveLearnt>> allLevelUpMoves;
    private Map<Integer, List<Integer>> allEggMoves;
    private Map<Species, boolean[]> allTMCompat, allTutorCompat;
    private List<Integer> allTMMoves, allTutorMoves;
    
    private final boolean hasAbilities;

    public TrainerMovesetRandomizer(RomHandler romHandler, Settings settings, Random random) {
        super(romHandler, settings, random);
        this.hasAbilities = romHandler.abilitiesPerSpecies() != 0;
    }

    /**
     * Added for YAO (14/10/2026): the level-up and egg moves the trainer pool is built from, randomized separately
     * from the ones in the ROM (which are the player's Pokemon's).
     */
    public void setLearnsets(Map<Integer, List<MoveLearnt>> levelUpMoves, Map<Integer, List<Integer>> eggMoves) {
        allLevelUpMoves = levelUpMoves;
        allEggMoves = eggMoves != null ? eggMoves : new HashMap<>();
    }

    public void randomizeTrainerMovesets() {
        boolean isCyclicEvolutions = settings.getEvolutionsMod() == Settings.EvolutionsMod.RANDOM_EVERY_LEVEL;
        boolean isOnlyMultiBattles = settings.getBattleStyle().isOnlyMultiBattles();
        boolean betterBossMovesets = settings.isBetterBossTrainerMovesets();
        boolean betterImportantMovesets = settings.isBetterImportantTrainerMovesets();
        boolean betterRegularMovesets = settings.isBetterRegularTrainerMovesets();

        boolean incremental = settings.getYaoSettings().isIncrementalMovesets();
        incrementalPool = incremental;
        List<Trainer> trainers = romHandler.getTrainers().stream()
                .filter(t -> (t.isBoss() && betterBossMovesets) ||
                        (t.isImportant() && betterImportantMovesets) ||
                        (t.isRegular() && betterRegularMovesets))
                .filter(t -> !t.shouldNotGetBuffs())
                .collect(Collectors.toList());

        for (Trainer t : trainers) {

            for (TrainerPokemon tp : t.getPokemon()) {
                tp.setResetMoves(false);

                List<Move> movesAtLevel = getMoveSelectionPoolAtLevel(tp, isCyclicEvolutions);

                movesAtLevel = trimMoveList(tp, movesAtLevel, isOnlyMultiBattles);

                if (movesAtLevel.isEmpty()) {
                    continue;
                }

                // Added for YAO (13/10/2026, web UI feedback item 48): the moves a trainer can get grow with the
                // level and the trainer's tier, see TrainerMoveProgression.
                TrainerGroups.Group tier = TrainerGroups.tierOf(t, romHandler.generationOfPokemon(),
                        romHandler.getROMType());
                if (incremental && settings.getYaoSettings().isMovesetCurveEnabledFor(t.isBoss(), t.isImportant(), t.isRegular())) {
                    var yao = settings.getYaoSettings();
                    int progLevel = com.uprfvx.random.yao.GlobalLevelModifier.unscale(tp.getLevel(), yao);
                    movesAtLevel = TrainerMoveProgression.narrow(movesAtLevel, progLevel, tp.getLevel(), tier,
                            getAtkSpatkRatio(tp, tp.getSpecies()),
                            yao.isMovesetsMatchStats(), yao.isMovesetsDropWeakLate(), yao.isMovesetsAllowStatus(), yao);
                    movesAtLevel = ensureMovesWithinCeiling(movesAtLevel, tp, tier, yao);
                }

                double trainerTypeModifier = 1;
                if (t.isImportant()) {
                    trainerTypeModifier = 1.5;
                } else if (t.isBoss()) {
                    trainerTypeModifier = 2;
                }
                double movePoolSizeModifier = movesAtLevel.size() / 10.0;
                double bonusModifier = trainerTypeModifier * movePoolSizeModifier;

                double atkSpatkRatioModifier = 0.75;
                double stabMoveBias = 0.25 * bonusModifier;
                double hardAbilityMoveBias = 1 * bonusModifier;
                double softAbilityMoveBias = 0.5 * bonusModifier;
                double statBias = 0.5 * bonusModifier;
                double softMoveBias = 0.25 * bonusModifier;
                double hardMoveBias = 1 * bonusModifier;
                double softMoveAntiBias = 0.5;

                // Add bias for STAB

                Species pk = tp.getSpecies();

                List<Move> stabMoves = new ArrayList<>(movesAtLevel)
                        .stream()
                        .filter(mv -> mv.type == pk.getPrimaryType(false) && mv.category != MoveCategory.STATUS)
                        .collect(Collectors.toList());
                Collections.shuffle(stabMoves, random);

                for (int i = 0; i < stabMoveBias * stabMoves.size(); i++) {
                    int j = i % stabMoves.size();
                    movesAtLevel.add(stabMoves.get(j));
                }

                if (pk.getSecondaryType(false) != null) {
                    stabMoves = new ArrayList<>(movesAtLevel)
                            .stream()
                            .filter(mv -> mv.type == pk.getSecondaryType(false) && mv.category != MoveCategory.STATUS)
                            .collect(Collectors.toList());
                    Collections.shuffle(stabMoves, random);

                    for (int i = 0; i < stabMoveBias * stabMoves.size(); i++) {
                        int j = i % stabMoves.size();
                        movesAtLevel.add(stabMoves.get(j));
                    }
                }

                if (hasAbilities) {
                    movesAtLevel = updateMovesConsideringAbilitySynergies(tp, pk, movesAtLevel, hardAbilityMoveBias, softAbilityMoveBias);
                }

                List<Move> distinctMoveList = movesAtLevel.stream().distinct().collect(Collectors.toList());
                int movesLeft = distinctMoveList.size();

                if (movesLeft <= 4) {

                    for (int i = 0; i < 4; i++) {
                        if (i < movesLeft) {
                            tp.getMoves()[i] = distinctMoveList.get(i).number;
                        } else {
                            tp.getMoves()[i] = 0;
                        }
                    }
                    continue;
                }

                movesAtLevel = updateMovesConsideringStatSynergies(pk, movesAtLevel, statBias);

                distinctMoveList = movesAtLevel.stream().distinct().collect(Collectors.toList());
                movesLeft = distinctMoveList.size();

                if (movesLeft <= 4) {

                    for (int i = 0; i < 4; i++) {
                        if (i < movesLeft) {
                            tp.getMoves()[i] = distinctMoveList.get(i).number;
                        } else {
                            tp.getMoves()[i] = 0;
                        }
                    }
                    continue;
                }

                // Add bias for atk/spatk ratio

                double atkSpatkRatio = getAtkSpatkRatio(tp, pk);

                List<Move> physicalMoves = new ArrayList<>(movesAtLevel)
                        .stream()
                        .filter(mv -> mv.category == MoveCategory.PHYSICAL).collect(Collectors.toList());
                List<Move> specialMoves = new ArrayList<>(movesAtLevel)
                        .stream()
                        .filter(mv -> mv.category == MoveCategory.SPECIAL).collect(Collectors.toList());

                if (atkSpatkRatio < 1 && !specialMoves.isEmpty()) {
                    atkSpatkRatio = 1 / atkSpatkRatio;
                    double acceptedRatio = atkSpatkRatioModifier * atkSpatkRatio;
                    int additionalMoves = (int) (physicalMoves.size() * acceptedRatio) - specialMoves.size();
                    for (int i = 0; i < additionalMoves; i++) {
                        Move mv = specialMoves.get(random.nextInt(specialMoves.size()));
                        movesAtLevel.add(mv);
                    }
                } else if (!physicalMoves.isEmpty()) {
                    double acceptedRatio = atkSpatkRatioModifier * atkSpatkRatio;
                    int additionalMoves = (int) (specialMoves.size() * acceptedRatio) - physicalMoves.size();
                    for (int i = 0; i < additionalMoves; i++) {
                        Move mv = physicalMoves.get(random.nextInt(physicalMoves.size()));
                        movesAtLevel.add(mv);
                    }
                }

                // Modified for YAO (14/10/2026): weight the pool by the power curve of the stage of the game. Done
                // after every synergy step so STAB, ability and stat biases are multiplied, not replaced.
                if (incremental) {
                    int progLevelW = com.uprfvx.random.yao.GlobalLevelModifier.unscale(tp.getLevel(), settings.getYaoSettings());
                    movesAtLevel = TrainerMoveProgression.applyWeights(movesAtLevel, progLevelW, tier);
                }

                // Pick moves

                List<Move> pickedMoves = new ArrayList<>();

                for (int i = 1; i <= 4; i++) {
                    Move move;
                    List<Move> pickFrom;

                    if (i == 1) {
                        pickFrom = movesAtLevel
                                .stream()
                                .filter(mv -> mv.isGoodDamaging(romHandler.getPerfectAccuracy()))
                                .collect(Collectors.toList());
                        if (pickFrom.isEmpty()) {
                            pickFrom = movesAtLevel;
                        }
                    } else {
                        pickFrom = movesAtLevel;
                    }

                    if (i == 4) {
                        List<Move> requiresOtherMove = movesAtLevel
                                .stream()
                                .filter(mv -> GlobalConstants.requiresOtherMove.contains(mv.number))
                                .distinct().collect(Collectors.toList());

                        for (Move dependentMove : requiresOtherMove) {
                            boolean hasRequiredMove = false;
                            for (Move requiredMove : MoveSynergy.requiresOtherMove(dependentMove, movesAtLevel)) {
                                if (pickedMoves.contains(requiredMove)) {
                                    hasRequiredMove = true;
                                    break;
                                }
                            }
                            if (!hasRequiredMove) {
                                movesAtLevel.removeAll(Collections.singletonList(dependentMove));
                            }
                        }
                    }

                    // Added for YAO (14/10/2026): never a set of status moves, so the Pokemon can always hit.
                    if (incremental) {
                        long statusPicked = pickedMoves.stream().filter(TrainerMoveProgression::isStatus).count();
                        long attacksPicked = pickedMoves.size() - statusPicked;
                        boolean needAttack = statusPicked >= TrainerMoveProgression.MAX_STATUS_MOVES
                                || (i >= 3 && attacksPicked < TrainerMoveProgression.MIN_ATTACKING_MOVES);
                        if (needAttack) {
                            List<Move> attacksOnly = pickFrom.stream()
                                    .filter(mv -> !TrainerMoveProgression.isStatus(mv))
                                    .collect(Collectors.toList());
                            if (!attacksOnly.isEmpty()) {
                                pickFrom = attacksOnly;
                            }
                        }
                    }

                    move = pickFrom.get(random.nextInt(pickFrom.size()));
                    pickedMoves.add(move);

                    if (i == 4) {
                        break;
                    }

                    movesAtLevel.removeAll(Collections.singletonList(move));

                    movesAtLevel.removeAll(MoveSynergy.getHardMoveAntiSynergy(move, movesAtLevel));

                    distinctMoveList = movesAtLevel.stream().distinct().collect(Collectors.toList());
                    movesLeft = distinctMoveList.size();

                    if (movesLeft <= (4 - i)) {
                        pickedMoves.addAll(distinctMoveList);
                        break;
                    }

                    List<Move> hardMoveSynergyList = MoveSynergy.getMoveSynergy(
                            move,
                            movesAtLevel,
                            romHandler.generationOfPokemon());
                    Collections.shuffle(hardMoveSynergyList, random);
                    for (int j = 0; j < hardMoveBias * hardMoveSynergyList.size(); j++) {
                        int k = j % hardMoveSynergyList.size();
                        movesAtLevel.add(hardMoveSynergyList.get(k));
                    }

                    List<Move> softMoveSynergyList = MoveSynergy.getSoftMoveSynergy(
                            move,
                            movesAtLevel,
                            romHandler.getTypeTable());
                    Collections.shuffle(softMoveSynergyList, random);
                    for (int j = 0; j < softMoveBias * softMoveSynergyList.size(); j++) {
                        int k = j % softMoveSynergyList.size();
                        movesAtLevel.add(softMoveSynergyList.get(k));
                    }

                    List<Move> softMoveAntiSynergyList = MoveSynergy.getSoftMoveAntiSynergy(move, movesAtLevel);
                    Collections.shuffle(softMoveAntiSynergyList, random);
                    for (int j = 0; j < softMoveAntiBias * softMoveAntiSynergyList.size(); j++) {
                        distinctMoveList = movesAtLevel.stream().distinct().collect(Collectors.toList());
                        if (distinctMoveList.size() <= (4 - i)) {
                            break;
                        }
                        int k = j % softMoveAntiSynergyList.size();
                        movesAtLevel.remove(softMoveAntiSynergyList.get(k));
                    }

                    distinctMoveList = movesAtLevel.stream().distinct().collect(Collectors.toList());
                    movesLeft = distinctMoveList.size();

                    if (movesLeft <= (4 - i)) {
                        pickedMoves.addAll(distinctMoveList);
                        break;
                    }
                }

                int movesPicked = pickedMoves.size();

                for (int i = 0; i < 4; i++) {
                    if (i < movesPicked) {
                        tp.getMoves()[i] = pickedMoves.get(i).number;
                    } else {
                        tp.getMoves()[i] = 0;
                    }
                }
            }
        }
        // Added for YAO (17/12/2026): when moveset power ceiling is active, cap any overpowered moves
        // inherited from randomized learnsets on trainers not already processed by Better Movesets
        // (including regular trainers when Better Regular Movesets is off, and early Rival 1 fights).
        if (incremental && romHandler.canGiveCustomMovesetsToRegularTrainers()
                && settings.getMovesetsMod() != Settings.MovesetsMod.UNCHANGED) {
            capOverpoweredUncustomizedTrainerMoves(betterBossMovesets, betterImportantMovesets, betterRegularMovesets);
        }
        changesMade = true;
    }

    /**
     * Added for YAO (17/12/2026): if a Pokemon's entire randomized learnset at low level exceeded the
     * power ceiling (so narrow() had to keep overpowered moves), replace them with legal moves within ceiling.
     */
    private static double effectiveCeilingFor(int progLevel, int actualLevel, TrainerGroups.Group tier,
                                              com.uprfvx.random.yao.YaoSettings yao) {
        if (yao.getMovesetCurveMode() == com.uprfvx.random.yao.YaoSettings.MovesetCurveMode.CUSTOM
                && yao.hasCustomMovesetCurve()) {
            double c = TrainerMoveProgression.interpolateCustomCurve(actualLevel, yao.getMovesetCustomCurve(), true);
            if (c >= 9999.0) {
                return 9999.0;
            }
            double bonus = tier == TrainerGroups.Group.LEAGUE ? 10
                    : tier == TrainerGroups.Group.EVIL_BOSSES || tier == TrainerGroups.Group.OTHER_BOSSES ? 6
                    : tier == TrainerGroups.Group.GYM_LEADERS ? 4 : 0;
            return Math.min(999.0, c + bonus);
        }
        return TrainerMoveProgression.powerCeiling(progLevel, tier,
                yao.getMovesetCurveMode(), yao.getMovesetEarlyCeiling(), yao.getMovesetLateCeiling());
    }

    private List<Move> ensureMovesWithinCeiling(List<Move> pool, TrainerPokemon tp,
                                                TrainerGroups.Group tier,
                                                com.uprfvx.random.yao.YaoSettings yao) {
        int progLevel = com.uprfvx.random.yao.GlobalLevelModifier.unscale(tp.getLevel(), yao);
        double ceiling = effectiveCeilingFor(progLevel, tp.getLevel(), tier, yao);
        if (ceiling >= 9999.0) {
            return pool;
        }
        boolean hasOverpowered = false;
        int legalAttacks = 0;
        for (Move m : pool) {
            if (m.category != MoveCategory.STATUS && m.power > 1) {
                if (TrainerMoveProgression.effectivePower(m) > ceiling) {
                    hasOverpowered = true;
                } else {
                    legalAttacks++;
                }
            }
        }
        if (!hasOverpowered) {
            return pool;
        }
        List<Move> filtered = new ArrayList<>();
        for (Move m : pool) {
            if (m.category == MoveCategory.STATUS || m.power <= 1
                    || TrainerMoveProgression.effectivePower(m) <= ceiling) {
                filtered.add(m);
            }
        }
        if (legalAttacks < 2) {
            filtered.addAll(pickFallbackLegalMoves(tp.getSpecies(), ceiling, filtered, 4 - legalAttacks));
        }
        return filtered.isEmpty() ? pool : filtered;
    }

    /**
     * Added for YAO (17/12/2026): caps overpowered moves on any trainer not already processed by the
     * Better Movesets loop (regular trainers when Better Regular Movesets is off, plus shouldNotGetBuffs
     * trainers such as Rival 1 at Lv 5). Always checks the actual ROM learnsets that saveTrainers() and
     * the game engine will use, sets pokemonHaveCustomMoves(true) when capping, and materializes sibling
     * movesets on that trainer so no Pokemon is left with an empty move list.
     */
    private void capOverpoweredUncustomizedTrainerMoves(boolean betterBoss, boolean betterImportant, boolean betterRegular) {
        Map<Integer, List<MoveLearnt>> romLearnsets = romHandler.getMovesLearnt();
        List<Move> allMoves = romHandler.getMoves();
        var yao = settings.getYaoSettings();

        for (Trainer t : romHandler.getTrainers()) {
            boolean alreadyProcessed = !t.shouldNotGetBuffs()
                    && ((t.isBoss() && betterBoss)
                    || (t.isImportant() && betterImportant)
                    || (t.isRegular() && betterRegular));
            if (alreadyProcessed) {
                continue;
            }
            if (!yao.isMovesetCurveEnabledFor(t.isBoss(), t.isImportant(), t.isRegular())) {
                continue;
            }
            TrainerGroups.Group tier = TrainerGroups.tierOf(t, romHandler.generationOfPokemon(), romHandler.getROMType());
            boolean trainerModified = false;

            for (TrainerPokemon tp : t.getPokemon()) {
                int progLevel = com.uprfvx.random.yao.GlobalLevelModifier.unscale(tp.getLevel(), yao);
                double ceiling = effectiveCeilingFor(progLevel, tp.getLevel(), tier, yao);
                if (ceiling >= 9999.0) {
                    continue;
                }

                int[] currentIds = resolveCurrentMoves(tp, romLearnsets);
                boolean needsCap = false;
                for (int mid : currentIds) {
                    if (mid > 0 && mid < allMoves.size()) {
                        Move m = allMoves.get(mid);
                        if (m != null && m.category != MoveCategory.STATUS && m.power > 1
                                && TrainerMoveProgression.effectivePower(m) > ceiling) {
                            needsCap = true;
                            break;
                        }
                    }
                }
                if (!needsCap) {
                    continue;
                }

                List<Move> kept = new ArrayList<>();
                Set<Integer> usedIds = new HashSet<>();
                int toReplace = 0;
                for (int mid : currentIds) {
                    if (mid <= 0 || mid >= allMoves.size()) {
                        continue;
                    }
                    Move m = allMoves.get(mid);
                    if (m != null && (m.category == MoveCategory.STATUS || m.power <= 1
                            || TrainerMoveProgression.effectivePower(m) <= ceiling)) {
                        if (usedIds.add(m.number)) {
                            kept.add(m);
                        }
                    } else {
                        toReplace++;
                    }
                }

                // Prefer legal moves from the species' own ROM learnset at <= level.
                List<MoveLearnt> learnt = romLearnsets == null ? null : romLearnsets.get(tp.getSpecies().getNumber());
                List<Move> learnsetLegal = new ArrayList<>();
                if (learnt != null) {
                    for (MoveLearnt ml : learnt) {
                        if (ml.level <= tp.getLevel() && ml.move > 0 && ml.move < allMoves.size()
                                && !usedIds.contains(ml.move)) {
                            Move m = allMoves.get(ml.move);
                            if (m != null && (m.category == MoveCategory.STATUS || m.power <= 1
                                    || TrainerMoveProgression.effectivePower(m) <= ceiling)) {
                                learnsetLegal.add(m);
                            }
                        }
                    }
                }
                Collections.shuffle(learnsetLegal, random);
                for (Move m : learnsetLegal) {
                    if (toReplace <= 0 || kept.size() >= 4) {
                        break;
                    }
                    if (usedIds.add(m.number)) {
                        kept.add(m);
                        toReplace--;
                    }
                }

                if (toReplace > 0 && kept.size() < 4) {
                    List<Move> fallback = pickFallbackLegalMoves(tp.getSpecies(), ceiling, kept, toReplace);
                    for (Move m : fallback) {
                        if (kept.size() >= 4) {
                            break;
                        }
                        if (usedIds.add(m.number)) {
                            kept.add(m);
                        }
                    }
                }

                tp.setResetMoves(false);
                for (int i = 0; i < 4; i++) {
                    tp.getMoves()[i] = i < kept.size() ? kept.get(i).number : 0;
                }
                trainerModified = true;
            }

            if (trainerModified) {
                // Materialize moves for any sibling Pokemon still marked resetMoves so logs and ROM stay in sync.
                for (TrainerPokemon tp : t.getPokemon()) {
                    if (tp.isResetMoves()) {
                        int[] resolved = resolveCurrentMoves(tp, romLearnsets);
                        tp.setResetMoves(false);
                        for (int i = 0; i < 4; i++) {
                            tp.getMoves()[i] = resolved[i];
                        }
                    }
                }
            }
        }
    }

    private int[] resolveCurrentMoves(TrainerPokemon tp, Map<Integer, List<MoveLearnt>> learnsets) {
        int[] existing = tp.getMoves();
        if (!tp.isResetMoves() && existing != null) {
            for (int m : existing) {
                if (m > 0) {
                    return existing.clone();
                }
            }
        }
        int[] result = new int[4];
        List<MoveLearnt> learnt = learnsets == null ? null : learnsets.get(tp.getSpecies().getNumber());
        if (learnt == null) {
            return result;
        }
        List<Integer> recent = new ArrayList<>();
        for (MoveLearnt ml : learnt) {
            if (ml.level <= tp.getLevel() && ml.move > 0 && !recent.contains(ml.move)) {
                recent.add(ml.move);
            }
        }
        int start = Math.max(0, recent.size() - 4);
        for (int i = start; i < recent.size(); i++) {
            result[i - start] = recent.get(i);
        }
        return result;
    }

    private List<Move> pickFallbackLegalMoves(Species pk, double ceiling, List<Move> existing, int needed) {
        List<Move> allMoves = romHandler.getMoves();
        Set<Integer> existingIds = new HashSet<>();
        for (Move m : existing) {
            existingIds.add(m.number);
        }
        List<Move> stab = new ArrayList<>();
        List<Move> neutral = new ArrayList<>();
        double floor = Math.max(20, ceiling * 0.45);
        for (Move m : allMoves) {
            if (m == null || m.number <= 0 || existingIds.contains(m.number)) {
                continue;
            }
            if ((m.number < GlobalConstants.bannedRandomMoves.length && GlobalConstants.bannedRandomMoves[m.number])
                    || (m.number < GlobalConstants.bannedForDamagingMove.length && GlobalConstants.bannedForDamagingMove[m.number])) {
                continue;
            }
            if (m.category == MoveCategory.STATUS || m.power <= 1) {
                continue;
            }
            double eff = TrainerMoveProgression.effectivePower(m);
            if (eff <= ceiling && eff >= floor) {
                if (m.type == pk.getPrimaryType(false) || m.type == pk.getSecondaryType(false)) {
                    stab.add(m);
                } else {
                    neutral.add(m);
                }
            }
        }
        Collections.shuffle(stab, random);
        Collections.shuffle(neutral, random);
        List<Move> picked = new ArrayList<>();
        for (Move m : stab) {
            if (picked.size() >= needed) break;
            picked.add(m);
        }
        for (Move m : neutral) {
            if (picked.size() >= needed) break;
            picked.add(m);
        }
        return picked;
    }

    private List<Move> updateMovesConsideringAbilitySynergies(TrainerPokemon tp, Species pk, List<Move> movesAtLevel, double hardAbilityMoveBias, double softAbilityMoveBias) {
        // Hard ability/move synergy

        List<Move> abilityMoveSynergyList = MoveSynergy.getHardAbilityMoveSynergy(
                romHandler.getAbilityForTrainerPokemon(tp),
                pk.getPrimaryType(false),
                pk.getSecondaryType(false),
                movesAtLevel,
                romHandler.generationOfPokemon(),
                romHandler.getPerfectAccuracy());
        Collections.shuffle(abilityMoveSynergyList, random);
        for (int i = 0; i < hardAbilityMoveBias * abilityMoveSynergyList.size(); i++) {
            int j = i % abilityMoveSynergyList.size();
            movesAtLevel.add(abilityMoveSynergyList.get(j));
        }

        // Soft ability/move synergy

        List<Move> softAbilityMoveSynergyList = MoveSynergy.getSoftAbilityMoveSynergy(
                romHandler.getAbilityForTrainerPokemon(tp),
                movesAtLevel,
                pk.getPrimaryType(false),
                pk.getSecondaryType(false));

        Collections.shuffle(softAbilityMoveSynergyList, random);
        for (int i = 0; i < softAbilityMoveBias * softAbilityMoveSynergyList.size(); i++) {
            int j = i % softAbilityMoveSynergyList.size();
            movesAtLevel.add(softAbilityMoveSynergyList.get(j));
        }

        // Soft ability/move anti-synergy

        List<Move> softAbilityMoveAntiSynergyList = MoveSynergy.getSoftAbilityMoveAntiSynergy(
                romHandler.getAbilityForTrainerPokemon(tp), movesAtLevel);
        List<Move> withoutSoftAntiSynergy = new ArrayList<>(movesAtLevel);
        for (Move mv : softAbilityMoveAntiSynergyList) {
            withoutSoftAntiSynergy.remove(mv);
        }
        if (!withoutSoftAntiSynergy.isEmpty()) {
            movesAtLevel = withoutSoftAntiSynergy;
        }
        return movesAtLevel;
    }

    private List<Move> updateMovesConsideringStatSynergies(Species pk, List<Move> movesAtLevel, double statBias) {
        // Stat/move synergy

        List<Move> statSynergyList = MoveSynergy.getStatMoveSynergy(pk.getBaseStats(), movesAtLevel);
        Collections.shuffle(statSynergyList, random);
        for (int i = 0; i < statBias * statSynergyList.size(); i++) {
            int j = i % statSynergyList.size();
            movesAtLevel.add(statSynergyList.get(j));
        }

        // Stat/move anti-synergy

        List<Move> statAntiSynergyList = MoveSynergy.getStatMoveAntiSynergy(pk.getBaseStats(), movesAtLevel);
        List<Move> withoutStatAntiSynergy = new ArrayList<>(movesAtLevel);
        for (Move mv : statAntiSynergyList) {
            withoutStatAntiSynergy.remove(mv);
        }
        if (!withoutStatAntiSynergy.isEmpty()) {
            movesAtLevel = withoutStatAntiSynergy;
        }
        return movesAtLevel;
    }

    private double getAtkSpatkRatio(TrainerPokemon tp, Species pk) {
        int spatk = pk.getBaseStats() instanceof Gen1BaseStats gen1BaseStats ?
                gen1BaseStats.getSpecial() : pk.getBaseStats().getSpatk();
        double atkSpatkRatio = (double) pk.getBaseStats().getAttack() / (double) spatk;
        if (hasAbilities) {
            switch (romHandler.getAbilityForTrainerPokemon(tp)) {
                case AbilityIDs.hugePower:
                case AbilityIDs.purePower:
                    atkSpatkRatio *= 2;
                    break;
                case AbilityIDs.hustle:
                case AbilityIDs.gorillaTactics:
                    atkSpatkRatio *= 1.5;
                    break;
                case AbilityIDs.moxie:
                    atkSpatkRatio *= 1.1;
                    break;
                case AbilityIDs.soulHeart:
                    atkSpatkRatio *= 0.9;
                    break;
            }
        }
        return atkSpatkRatio;
    }

    private List<Move> trimMoveList(TrainerPokemon tp, List<Move> movesAtLevel, boolean isMultiBattlesOnly) {
        int movesLeft = movesAtLevel.size();

        if (movesLeft <= 4) {
            for (int i = 0; i < 4; i++) {
                if (i < movesLeft) {
                    tp.getMoves()[i] = movesAtLevel.get(i).number;
                } else {
                    tp.getMoves()[i] = 0;
                }
            }
            return new ArrayList<>();
        }

        movesAtLevel = movesAtLevel
                .stream()
                .filter(mv -> !GlobalConstants.uselessMoves.contains(mv.number) &&
                        (isMultiBattlesOnly || !GlobalConstants.doubleBattleMoves.contains(mv.number)))
                .collect(Collectors.toList());

        movesLeft = movesAtLevel.size();

        if (movesLeft <= 4) {
            for (int i = 0; i < 4; i++) {
                if (i < movesLeft) {
                    tp.getMoves()[i] = movesAtLevel.get(i).number;
                } else {
                    tp.getMoves()[i] = 0;
                }
            }
            return new ArrayList<>();
        }

        List<Move> obsoletedMoves = getObsoleteMoves(movesAtLevel);

        // Remove obsoleted moves

        movesAtLevel.removeAll(obsoletedMoves);

        movesLeft = movesAtLevel.size();

        if (movesLeft <= 4) {
            for (int i = 0; i < 4; i++) {
                if (i < movesLeft) {
                    tp.getMoves()[i] = movesAtLevel.get(i).number;
                } else {
                    tp.getMoves()[i] = 0;
                }
            }
            return new ArrayList<>();
        }

        List<Move> requiresOtherMove = movesAtLevel
                .stream()
                .filter(mv -> GlobalConstants.requiresOtherMove.contains(mv.number)).collect(Collectors.toList());

        for (Move dependentMove : requiresOtherMove) {
            if (MoveSynergy.requiresOtherMove(dependentMove, movesAtLevel).isEmpty()) {
                movesAtLevel.remove(dependentMove);
            }
        }

        movesLeft = movesAtLevel.size();

        if (movesLeft <= 4) {
            for (int i = 0; i < 4; i++) {
                if (i < movesLeft) {
                    tp.getMoves()[i] = movesAtLevel.get(i).number;
                } else {
                    tp.getMoves()[i] = 0;
                }
            }
            return new ArrayList<>();
        }

        // Remove hard ability anti-synergy moves

        if (hasAbilities) {
            List<Move> withoutHardAntiSynergy = new ArrayList<>(movesAtLevel);
            withoutHardAntiSynergy.removeAll(MoveSynergy.getHardAbilityMoveAntiSynergy(
                    romHandler.getAbilityForTrainerPokemon(tp),
                    movesAtLevel));

            if (!withoutHardAntiSynergy.isEmpty()) {
                movesAtLevel = withoutHardAntiSynergy;
            }
        }

        movesLeft = movesAtLevel.size();

        if (movesLeft <= 4) {
            for (int i = 0; i < 4; i++) {
                if (i < movesLeft) {
                    tp.getMoves()[i] = movesAtLevel.get(i).number;
                } else {
                    tp.getMoves()[i] = 0;
                }
            }
            return new ArrayList<>();
        }
        return movesAtLevel;
    }

    private List<Move> getObsoleteMoves(List<Move> movesAtLevel) {
        List<Move> obsoletedMoves = new ArrayList<>();
        for (Move mv : movesAtLevel) {
            if (GlobalConstants.cannotObsoleteMoves.contains(mv.number)) {
                continue;
            }
            if (mv.power > 0) {
                List<Move> obsoleteThis = movesAtLevel
                        .stream()
                        .filter(mv2 -> !GlobalConstants.cannotBeObsoletedMoves.contains(mv2.number) &&
                                mv.type == mv2.type &&
                                ((((mv.statChangeMoveType == mv2.statChangeMoveType &&
                                        mv.statChanges[0].equals(mv2.statChanges[0])) ||
                                        (mv2.statChangeMoveType == StatChangeMoveType.NONE_OR_UNKNOWN &&
                                                mv.hasBeneficialStatChange())) &&
                                        mv.absorbPercent >= mv2.absorbPercent &&
                                        !mv.isChargeMove &&
                                        !mv.isRechargeMove) ||
                                        mv2.power * mv2.hitCount <= 30) &&
                                mv.hitratio >= mv2.hitratio &&
                                mv.category == mv2.category &&
                                mv.priority >= mv2.priority &&
                                mv2.power > 0 &&
                                mv.power * mv.hitCount > mv2.power * mv2.hitCount).collect(Collectors.toList());
//                for (Move obsoleted: obsoleteThis) {
//                    System.out.println(obsoleted.name + " obsoleted by " + mv.name);
//                }
                obsoletedMoves.addAll(obsoleteThis);
            } else if (mv.statChangeMoveType == StatChangeMoveType.NO_DAMAGE_USER ||
                    mv.statChangeMoveType == StatChangeMoveType.NO_DAMAGE_TARGET) {
                List<Move> obsoleteThis = new ArrayList<>();
                List<Move.StatChange> statChanges1 = new ArrayList<>();
                for (Move.StatChange sc : mv.statChanges) {
                    if (sc.type != StatChangeType.NONE) {
                        statChanges1.add(sc);
                    }
                }
                for (Move mv2 : movesAtLevel
                        .stream()
                        .filter(otherMv -> !otherMv.equals(mv) &&
                                otherMv.power <= 0 &&
                                otherMv.statChangeMoveType == mv.statChangeMoveType &&
                                (otherMv.statusType == mv.statusType ||
                                        otherMv.statusType == StatusType.NONE)).collect(Collectors.toList())) {
                    List<Move.StatChange> statChanges2 = new ArrayList<>();
                    for (Move.StatChange sc : mv2.statChanges) {
                        if (sc.type != StatChangeType.NONE) {
                            statChanges2.add(sc);
                        }
                    }
                    if (statChanges2.size() > statChanges1.size()) {
                        continue;
                    }
                    List<Move.StatChange> statChanges1Filtered = statChanges1
                            .stream()
                            .filter(sc -> !statChanges2.contains(sc)).collect(Collectors.toList());
                    statChanges2.removeAll(statChanges1);
                    if (!statChanges1Filtered.isEmpty() && statChanges2.isEmpty()) {
                        if (!GlobalConstants.cannotBeObsoletedMoves.contains(mv2.number)) {
                            obsoleteThis.add(mv2);
                        }
                        continue;
                    }
                    if (statChanges1Filtered.isEmpty() && statChanges2.isEmpty()) {
                        continue;
                    }
                    boolean maybeBetter = false;
                    for (Move.StatChange sc1 : statChanges1Filtered) {
                        boolean canStillBeBetter = false;
                        for (Move.StatChange sc2 : statChanges2) {
                            if (sc1.type == sc2.type) {
                                canStillBeBetter = true;
                                if ((mv.statChangeMoveType == StatChangeMoveType.NO_DAMAGE_USER && sc1.stages > sc2.stages) ||
                                        (mv.statChangeMoveType == StatChangeMoveType.NO_DAMAGE_TARGET && sc1.stages < sc2.stages)) {
                                    maybeBetter = true;
                                } else {
                                    canStillBeBetter = false;
                                }
                            }
                        }
                        if (!canStillBeBetter) {
                            maybeBetter = false;
                            break;
                        }
                    }
                    if (maybeBetter) {
                        if (!GlobalConstants.cannotBeObsoletedMoves.contains(mv2.number)) {
                            obsoleteThis.add(mv2);
                        }
                    }
                }
//                for (Move obsoleted : obsoleteThis) {
//                    System.out.println(obsoleted.name + " obsoleted by " + mv.name);
//                }
                obsoletedMoves.addAll(obsoleteThis);
            }
        }

        return obsoletedMoves.stream().distinct().collect(Collectors.toList());
    }

    private boolean incrementalPool;

    /**
     * Highest power a TM or tutor move may have to enter the pool. Upstream used level * 3, which keeps every move
     * of 60 or more power out of the pool until level 20 and so makes the early game weak. Modified for YAO
     * (14/10/2026): with incremental movesets the gate follows the power curve instead, and the weights keep the
     * strong ones rare.
     */
    private double tmPowerGate(int level) {
        double upstream = level * 3;
        return incrementalPool ? Math.max(upstream, TrainerMoveProgression.centerPower(level, null) * 1.4) : upstream;
    }

    private List<Move> getMoveSelectionPoolAtLevel(TrainerPokemon tp, boolean cyclicEvolutions) {

        List<Move> moves = romHandler.getMoves();
        double eggMoveProbability = 0.1;
        double preEvoMoveProbability = 0.5;
        double tmMoveProbability = 0.6;
        double tutorMoveProbability = 0.6;

        if (allLevelUpMoves == null) {
            allLevelUpMoves = romHandler.getMovesLearnt();
        }

        if (allEggMoves == null) {
            allEggMoves = romHandler.getEggMoves();
        }

        if (allTMCompat == null) {
            allTMCompat = romHandler.getTMHMCompatibility();
        }

        if (allTMMoves == null) {
            // Modified from FVX 11/10/2026: getTMMoves() can return null for a ROM whose TM data
            // could not be located; treat that as no TM moves instead of crashing.
            List<Integer> tmMoves = romHandler.getTMMoves();
            allTMMoves = tmMoves != null ? tmMoves : List.of();
        }

        if (allTutorCompat == null && romHandler.hasMoveTutors()) {
            allTutorCompat = romHandler.getMoveTutorCompatibility();
        }

        if (allTutorMoves == null) {
            allTutorMoves = romHandler.getMoveTutorMoves();
        }

        // Level-up Moves
        List<Move> moveSelectionPoolAtLevel = allLevelUpMoves.get(tp.getSpecies().getNumber())
                .stream()
                .filter(ml -> (ml.level <= tp.getLevel() && ml.level != 0) || (ml.level == 0 && tp.getLevel() >= 30))
                .map(ml -> moves.get(ml.move))
                .distinct()
                .collect(Collectors.toList());

        // Pre-Evo Moves
        if (!cyclicEvolutions) {
            Species preEvo;
            if (romHandler.altFormesCanHaveDifferentEvolutions()) {
                preEvo = tp.getSpecies();
            } else {
                preEvo = tp.getSpecies().getBaseForme();
            }
            while (!preEvo.getEvolutionsTo().isEmpty()) {
                preEvo = preEvo.getEvolutionsTo().get(0).getFrom();
                moveSelectionPoolAtLevel.addAll(allLevelUpMoves.get(preEvo.getNumber())
                        .stream()
                        .filter(ml -> ml.level <= tp.getLevel())
                        .filter(_ -> this.random.nextDouble() < preEvoMoveProbability)
                        .map(ml -> moves.get(ml.move))
                        .distinct().toList());
            }
        }

        // TM Moves
        boolean[] tmCompat = allTMCompat.get(tp.getSpecies());
        for (int tmMove: allTMMoves) {
            if (tmCompat[allTMMoves.indexOf(tmMove) + 1]) {
                Move thisMove = moves.get(tmMove);
                if (thisMove.power > 1 && tmPowerGate(tp.getLevel()) > thisMove.power * thisMove.hitCount &&
                        this.random.nextDouble() < tmMoveProbability) {
                    moveSelectionPoolAtLevel.add(thisMove);
                } else if ((thisMove.power <= 1 && this.random.nextInt(100) < tp.getLevel()) ||
                        this.random.nextInt(200) < tp.getLevel()) {
                    moveSelectionPoolAtLevel.add(thisMove);
                }
            }
        }

        // Move Tutor Moves
        if (romHandler.hasMoveTutors()) {
            boolean[] tutorCompat = allTutorCompat.get(tp.getSpecies());
            for (int tutorMove: allTutorMoves) {
                if (tutorCompat[allTutorMoves.indexOf(tutorMove) + 1]) {
                    Move thisMove = moves.get(tutorMove);
                    if (thisMove.power > 1 && tmPowerGate(tp.getLevel()) > thisMove.power * thisMove.hitCount &&
                            this.random.nextDouble() < tutorMoveProbability) {
                        moveSelectionPoolAtLevel.add(thisMove);
                    } else if ((thisMove.power <= 1 && this.random.nextInt(100) < tp.getLevel()) ||
                            this.random.nextInt(200) < tp.getLevel()) {
                        moveSelectionPoolAtLevel.add(thisMove);
                    }
                }
            }
        }

        // Egg Moves
        if (!cyclicEvolutions) {
            Species firstEvo;
            if (romHandler.altFormesCanHaveDifferentEvolutions()) {
                firstEvo = tp.getSpecies();
            } else {
                firstEvo = tp.getSpecies().getBaseForme();
            }
            while (!firstEvo.getEvolutionsTo().isEmpty()) {
                firstEvo = firstEvo.getEvolutionsTo().get(0).getFrom();
            }
            if (allEggMoves.get(firstEvo.getNumber()) != null) {
                moveSelectionPoolAtLevel.addAll(allEggMoves.get(firstEvo.getNumber())
                        .stream()
                        .filter(egm -> this.random.nextDouble() < eggMoveProbability)
                        .map(moves::get).collect(Collectors.toList()));
            }
        }

        return moveSelectionPoolAtLevel.stream().distinct().collect(Collectors.toList());
    }
}
