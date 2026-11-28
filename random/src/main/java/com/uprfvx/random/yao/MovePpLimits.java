package com.uprfvx.random.yao;

import com.uprfvx.romio.constants.MoveIDs;
import com.uprfvx.romio.gamedata.Move;
import com.uprfvx.romio.gamedata.MoveCategory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Optional base PP values for recovery and strong setup moves, 19/10/2026. */
public final class MovePpLimits {
    private MovePpLimits() { }

    // Move has no common recovery-effect field in Gen 1-7. Canonical IDs are shared across all handlers.
    // Delayed/conditional self recovery is included. Draining attacks, team healing and sacrifices are separate.
    private static final Set<Integer> RECOVERY = Set.of(MoveIDs.recover, MoveIDs.softBoiled, MoveIDs.rest,
            MoveIDs.milkDrink, MoveIDs.morningSun, MoveIDs.synthesis, MoveIDs.moonlight, MoveIDs.swallow,
            MoveIDs.wish, MoveIDs.slackOff, MoveIDs.roost, MoveIDs.healOrder, MoveIDs.shoreUp);

    public static boolean isStrongBoost(Move move) {
        if (move.category != MoveCategory.STATUS) return false;
        if (move.number == MoveIDs.bellyDrum || move.number == MoveIDs.acupressure) return true;
        if (!move.statChangeAffectsUser()) return false;
        int stages = 0;
        for (var change : move.statChanges) {
            if (change != null && change.stages > 0) stages += change.stages;
        }
        return stages >= 2;
    }

    public static List<String> apply(List<Move> moves, YaoSettings settings) {
        List<String> notes = new ArrayList<>();
        Set<Integer> explicitPp = settings.getMoveEdits().stream().filter(e -> e.values().containsKey("pp"))
                .map(YaoSettings.MoveEdit::moveNumber).collect(java.util.stream.Collectors.toSet());
        for (Move move : moves) {
            if (move == null || explicitPp.contains(move.number)) continue;
            int pp = RECOVERY.contains(move.number) ? settings.getHealingMovePp()
                    : isStrongBoost(move) ? settings.getBoostingMovePp() : 0;
            if (pp > 0 && move.pp != pp) {
                notes.add("Move group PP: " + move.name + " " + move.pp + " to " + pp + ".");
                move.pp = pp;
            }
        }
        return notes;
    }
}
