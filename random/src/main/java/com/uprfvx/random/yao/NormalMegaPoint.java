package com.uprfvx.random.yao;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 23/10/2026. */

import com.uprfvx.random.Settings;
import com.uprfvx.romio.constants.N3DSConstants;

/** Automatic level threshold for adding NPC Mega finales, independent of player access. */
public final class NormalMegaPoint {
    private NormalMegaPoint() { }

    // Player unlock references: XY Lucario/Korrina 32, ORAS gift Latias/Latios 30,
    // SM Dexio (trainer 412) 61, USUM Dexio (trainer 412) 60.
    public static int baseLevel(int generation, int romType) {
        if (generation == 6) {
            if (romType == N3DSConstants.Type_XY) return 32;
            if (romType == N3DSConstants.Type_ORAS) return 30;
        }
        if (generation == 7) {
            if (romType == N3DSConstants.Type_SM) return 61;
            if (romType == N3DSConstants.Type_USUM) return 60;
        }
        return 0;
    }

    /** Same single effective percentage and rounding/clamping as trainer levels. */
    public static int level(int generation, int romType, Settings settings) {
        int base = baseLevel(generation,romType);
        if (base == 0) return 0;
        int global = settings.getYaoSettings().getLevelModifierPercent();
        int percent = global != 0 ? global : GlobalLevelModifier.individualPercent(settings,
                settings.isTrainersLevelModified(), settings.getTrainersLevelModifier());
        return GlobalLevelModifier.modify(base,percent);
    }
}
