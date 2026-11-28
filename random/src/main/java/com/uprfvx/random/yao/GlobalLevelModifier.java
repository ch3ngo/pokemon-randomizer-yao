package com.uprfvx.random.yao;

/*----------------------------------------------------------------------------*/
/*--  GlobalLevelModifier.java - one percentage for every Pokemon level.    --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.gamedata.Encounter;
import com.uprfvx.romio.gamedata.EncounterArea;
import com.uprfvx.romio.gamedata.StaticEncounter;
import com.uprfvx.romio.gamedata.Trainer;
import com.uprfvx.romio.gamedata.TrainerPokemon;
import com.uprfvx.romio.gamedata.TotemPokemon;
import com.uprfvx.romio.romhandlers.RomHandler;

import java.util.List;

/**
 * The global level modifier (v1.1.0, 15/10/2026): one percentage, for example +20%, applied to the level of every
 * trainer Pokemon, wild encounter, static encounter, gift and Totem Pokemon in one go, instead of going through the
 * separate "increase level" options of each group. It takes priority over the individual group options.
 *
 * <p>Levels are rounded and kept between 1 and 100. As in the trainer option of the original randomizer, the very
 * first rival or friend battle is never raised by a positive modifier, so the first fight stays beatable with the
 * starter. Eggs keep their level. Each step is independent and never throws: whatever the game does not have is
 * skipped.
 */
public final class GlobalLevelModifier {

    private GlobalLevelModifier() {
    }

    /** Resolve old presets before randomizers, check-value calculation and logging read their mode flags. */
    public static void resolveIndividualModifiers(com.uprfvx.random.Settings settings) {
        if (settings.getYaoSettings().getLevelModifierPercent() == 0) return;
        boolean overridden = settings.isTrainersLevelModified() || settings.isWildLevelsModified()
                || settings.isStaticLevelModified() || settings.isTotemLevelsModified();
        settings.setTrainersLevelModified(false);
        settings.setWildLevelsModified(false);
        settings.setStaticLevelModified(false);
        settings.setTotemLevelsModified(false);
        if (overridden) settings.getYaoSettings().addRunNote(
                "Global level modifier: individual group modifiers were disabled; the global percentage applies once.");
    }

    /** Added 24/10/2026: old presets may enable both controls; the global percentage always wins. */
    public static int individualPercent(com.uprfvx.random.Settings settings, boolean enabled, int percent) {
        return enabled && settings.getYaoSettings().getLevelModifierPercent() == 0 ? percent : 0;
    }

    public static int modify(int level, int percent) {
        long modified = Math.round(level * (1 + percent / 100.0));
        return (int) Math.max(1, Math.min(100, modified));
    }

    /** BW2 tournament records have no level field; their native level must also remain accurate in the guide. */
    public static boolean hasStoredTrainerLevels(RomHandler rom, Trainer trainer) {
        // Gen5RomHandler sets this flag only on its 17 fixed-level Driftveil tournament records.
        return rom.generationOfPokemon() != 5 || !trainer.isRequiresUniqueHeldItems();
    }

    /** Trainer Pokemon. Run before trainer movesets are chosen, so the moves match the final levels. */
    public static String applyToTrainers(RomHandler rom, int percent) {
        List<Trainer> trainers = rom.getTrainers();
        if (trainers == null) {
            return "Level modifier: this game's trainers cannot be edited; trainer levels were left as they are.";
        }
        int changed = 0, fixedTeams = 0;
        for (Trainer t : trainers) {
            if (!hasStoredTrainerLevels(rom, t)) { fixedTeams++; continue; }
            if (t.isFirstRivalOrFriend() && percent > 0) {
                continue;
            }
            for (TrainerPokemon tp : t.getPokemon()) {
                int level = modify(tp.getLevel(), percent);
                if (level != tp.getLevel()) {
                    tp.setLevel(level);
                    changed++;
                }
            }
        }
        return "Level modifier " + signed(percent) + ": " + changed + " trainer Pokemon changed level."
                + (fixedTeams == 0 ? "" : " " + fixedTeams + " fixed-level tournament teams kept their native levels.");
    }

    public static String applyToWild(RomHandler rom, boolean useTimeOfDay, int percent) {
        List<EncounterArea> areas = rom.getEncounters(useTimeOfDay);
        if (areas == null) {
            return "Level modifier: this game's wild encounters cannot be edited; they were left as they are.";
        }
        int changed = 0;
        for (EncounterArea area : areas) {
            for (Encounter enc : area) {
                int level = modify(enc.getLevel(), percent);
                int max = modify(enc.getMaxLevel(), percent);
                if (level != enc.getLevel() || max != enc.getMaxLevel()) {
                    changed++;
                }
                enc.setLevel(level);
                enc.setMaxLevel(max);
            }
        }
        rom.setEncounters(useTimeOfDay, areas);
        return "Level modifier " + signed(percent) + ": " + changed + " wild encounter slot(s) changed level.";
    }

    /** Static encounters, gifts and Totem Pokemon (eggs keep their level). */
    public static String applyToStatics(RomHandler rom, int percent) {
        int changed = 0;
        if (rom.canChangeStaticPokemon()) {
            List<StaticEncounter> statics = rom.getStaticPokemon();
            for (StaticEncounter se : statics) {
                changed += modifyStatic(se, percent);
                for (StaticEncounter linked : se.getLinkedEncounters()) {
                    changed += modifyStatic(linked, percent);
                }
            }
            rom.setStaticPokemon(statics);
        }
        if (rom.hasTotemPokemon()) {
            List<TotemPokemon> totems = rom.getTotemPokemon();
            for (TotemPokemon totem : totems) {
                totem.setLevel(modify(totem.getLevel(), percent));
                changed++;
                for (StaticEncounter ally : totem.getAllies().values()) {
                    ally.setLevel(modify(ally.getLevel(), percent));
                }
            }
            rom.setTotemPokemon(totems);
        }
        return "Level modifier " + signed(percent) + ": " + changed + " static, gift or Totem Pokemon changed level.";
    }

    private static int modifyStatic(StaticEncounter se, int percent) {
        if (se.isEgg()) {
            return 0;
        }
        int level = modify(se.getLevel(), percent);
        int max = modify(se.getMaxLevel(), percent);
        boolean changed = level != se.getLevel() || max != se.getMaxLevel();
        se.setLevel(level);
        se.setMaxLevel(max);
        return changed ? 1 : 0;
    }

    private static String signed(int percent) {
        return (percent >= 0 ? "+" : "") + percent + "%";
    }
}
