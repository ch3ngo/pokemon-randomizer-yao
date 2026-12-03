package com.uprfvx.random.yao;

/*----------------------------------------------------------------------------*/
/*--  SpoilerSummary.java - compact post-run spoiler snapshot (starters and --*/
/*--  standout abilities) written beside the randomized ROM for the web UI. --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.gamedata.Species;
import com.uprfvx.romio.romhandlers.RomHandler;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Added (03/12/2026): extracts a small, localized spoiler snapshot (randomized starters with their types/abilities/BST,
 * plus species that rolled high-impact abilities like Huge Power / Pure Power / Wonder Guard / Speed Boost) directly
 * from the already-open {@link RomHandler} at the end of randomization so the web UI can show an opt-in Spoiler Peek
 * without re-opening a multi-gigabyte ROM.
 */
public final class SpoilerSummary {

    /** Canonical ability IDs (Gen 3 to 7) considered standout/high-impact for the Spoiler Peek panel. */
    private static final List<Integer> STANDOUT_ABILITY_IDS = List.of(
            37,  // Huge Power (Potencia)
            74,  // Pure Power (Energia Pura)
            25,  // Wonder Guard (Superguarda)
            23,  // Shadow Tag (Sombra Trampa)
            141, // Moody (Veleta)
            3,   // Speed Boost (Impulso)
            168, // Protean (Mutatipo)
            185, // Parental Bond (Amor Filial)
            169, // Fur Coat (Pelaje Recio)
            86,  // Simple (Simple)
            126, // Contrary (Respondón)
            158, // Prankster (Bromista)
            98,  // Magic Guard (Muro Magico)
            156, // Magic Bounce (Espejo Magico)
            136, // Multiscale (Compensacion)
            2,   // Drizzle (Llovizna)
            70,  // Drought (Sequia)
            144, // Regenerator (Regeneracion)
            22,  // Intimidate (Intimidacion)
            91,  // Adaptability (Adaptable)
            125, // Sheer Force (Potencia Bruta)
            101, // Technician (Experto)
            181, // Tough Claws (Garra Dura)
            224  // Beast Boost (Ultraimpulso)
    );

    private SpoilerSummary() {
    }

    /** Writes {@code <outputPath>.yao.spoilers.json} if possible; never fails the randomization run. */
    public static void writeSidecar(RomHandler rom, String outputPath) {
        if (rom == null || outputPath == null || outputPath.isBlank()) {
            return;
        }
        try {
            String json = toJson(rom);
            Files.writeString(Path.of(outputPath + ".yao.spoilers.json"), json, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            // Spoiler snapshot is strictly best-effort and must never fail a randomization run.
        }
    }

    public static String toJson(RomHandler rom) {
        int abilitiesPerSpecies = rom.abilitiesPerSpecies();
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"starters\": [");
        List<Species> starters = rom.getStarters();
        if (starters != null) {
            boolean first = true;
            for (Species sp : starters) {
                if (sp == null) {
                    continue;
                }
                if (!first) sb.append(',');
                first = false;
                sb.append("\n    {");
                sb.append("\"id\": ").append(sp.getNumber());
                sb.append(", \"name\": ").append(q(sp.getFullName()));
                sb.append(", \"bst\": ").append(sp.getBST(false));
                sb.append(", \"types\": [");
                if (sp.getPrimaryType(false) != null) {
                    sb.append(q(sp.getPrimaryType(false).name()));
                    if (sp.getSecondaryType(false) != null && sp.getSecondaryType(false) != sp.getPrimaryType(false)) {
                        sb.append(", ").append(q(sp.getSecondaryType(false).name()));
                    }
                }
                sb.append("], \"abilities\": [");
                if (abilitiesPerSpecies > 0) {
                    List<String> abs = collectAbilityNames(rom, sp, abilitiesPerSpecies);
                    for (int i = 0; i < abs.size(); i++) {
                        if (i > 0) sb.append(", ");
                        sb.append(q(abs.get(i)));
                    }
                }
                sb.append("]}");
            }
        }
        sb.append("\n  ],\n  \"standoutAbilities\": [");
        if (abilitiesPerSpecies > 0) {
            Set<Integer> standoutSet = Set.copyOf(STANDOUT_ABILITY_IDS);
            Map<Integer, List<String>> byAbility = new LinkedHashMap<>();
            for (int abId : STANDOUT_ABILITY_IDS) {
                byAbility.put(abId, new ArrayList<>());
            }
            for (Species sp : rom.getSpeciesSet()) {
                if (sp == null || sp.isEssentiallyCosmetic()) {
                    continue;
                }
                int[] slots = abilitiesPerSpecies >= 3
                        ? new int[]{sp.getAbility1(), sp.getAbility2(), sp.getAbility3()}
                        : new int[]{sp.getAbility1(), sp.getAbility2()};
                java.util.Set<Integer> seenForMon = new java.util.HashSet<>();
                for (int ab : slots) {
                    if (ab > 0 && standoutSet.contains(ab) && seenForMon.add(ab)) {
                        List<String> mons = byAbility.get(ab);
                        if (mons != null && mons.size() < 24) {
                            mons.add(sp.getFullName());
                        }
                    }
                }
            }
            boolean firstAb = true;
            for (Map.Entry<Integer, List<String>> e : byAbility.entrySet()) {
                if (e.getValue().isEmpty()) {
                    continue;
                }
                String abName = rom.abilityName(e.getKey());
                if (abName == null || abName.isBlank() || abName.equals("-")) {
                    continue;
                }
                if (!firstAb) sb.append(',');
                firstAb = false;
                sb.append("\n    {\"id\": ").append(e.getKey())
                        .append(", \"name\": ").append(q(abName))
                        .append(", \"species\": [");
                List<String> mons = e.getValue();
                for (int i = 0; i < mons.size(); i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(q(mons.get(i)));
                }
                sb.append("]}");
            }
        }
        sb.append("\n  ]\n}\n");
        return sb.toString();
    }

    private static List<String> collectAbilityNames(RomHandler rom, Species sp, int perSpecies) {
        List<String> out = new ArrayList<>();
        int[] ids = perSpecies >= 3
                ? new int[]{sp.getAbility1(), sp.getAbility2(), sp.getAbility3()}
                : new int[]{sp.getAbility1(), sp.getAbility2()};
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int id : ids) {
            if (id > 0 && seen.add(id)) {
                String n = rom.abilityName(id);
                if (n != null && !n.isBlank() && !n.equals("-")) {
                    out.add(n);
                }
            }
        }
        return out;
    }

    private static String q(String s) {
        if (s == null) return "\"\"";
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> {
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
                }
            }
        }
        return b.append('"').toString();
    }
}
