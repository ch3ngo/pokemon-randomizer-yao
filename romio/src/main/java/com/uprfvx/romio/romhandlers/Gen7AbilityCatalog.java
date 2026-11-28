package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX".                                   --*/
/*--  Pokemon and any associated names and the like are                     --*/
/*--  trademark and (C) Nintendo 1996-2020.                                 --*/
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Added for YAO (24/11/2026): which ability ids of UltraSol Nexus v0.93F2 may be used, and how strong the
 * evidence for each one is.
 * <br><br>
 * The list separates three things that are easy to confuse:
 * <ul>
 * <li>an id having a <em>name</em> in the ROM's text bank,</li>
 * <li>an id having a <em>native path</em> (a battle event registration, or a direct/passive check),</li>
 * <li>an id's <em>runtime effect</em> actually being observed in a battle.</li>
 * </ul>
 * This milestone proves the first two for the ids below and proves the third for none of them, so
 * {@link Entry#runtimeEffectProven()} is false everywhere. A name on its own never promotes an id to a verified
 * effect.
 * <br><br>
 * The native registry was read from {@code Battle.cro} on 24/11/2026. Ids 1 to 233 keep the retail event path
 * (the hack did not re-register them) and were not re-audited by this milestone. Ids 234 to 319 are the hack's
 * own extended block: 58 register an event handler, one (Aura Guard, 319) is reached by a special-case predicate
 * instead of a dispatch row, 20 have no event registration but a connected direct or passive check, and one
 * (Armor Tail, 296) is named with no connected check found anywhere. Six ids are only placeholders (a dash or an
 * empty name) and are never offered.
 * <br><br>
 * This milestone changed the <em>labels</em> only: the eligible set is unchanged, and no id's runtime effect is
 * claimed. The recorded check sites are the offsets the 24/11/2026 native audit found in {@code Battle.cro}, kept
 * so the next audit starts from the same evidence instead of rediscovering it.
 */
final class Gen7AbilityCatalog {

    /** How an id is reached by the game, as far as the 24/11/2026 native audit established. */
    enum Evidence {
        /** Ids 1 to 233: the retail ability event path, unchanged by the hack. Not re-audited here. */
        RETAIL_NATIVE_PATH,
        /** The hack's own battle event registration with a dispatch handler. */
        NATIVE_EVENT_REGISTERED,
        /** Named and reached by a special-case predicate rather than a dispatch row (Aura Guard, 319). */
        NATIVE_PREDICATE_PATH,
        /** Named, no battle event registration; the effect is routed by a connected direct or passive check. */
        DIRECT_OR_PASSIVE_PATH,
        /** Named, but no connected effect path was found at all (Armor Tail, 296). Effect not substantiated. */
        NAMED_NO_CONNECTED_PATH,
        /** Only a dash or an empty name in the text bank. Never offered. */
        PLACEHOLDER,
        /** No name at all in the ROM's bank. Never offered. */
        UNNAMED
    }

    /**
     * One ability id with its name from the ROM and its evidence state from the native audit.
     * {@code evidenceSites} holds the {@code Battle.cro} offsets the audit connected to the id, or the reason
     * there is none; it is evidence, never a claim that the effect was observed in battle.
     */
    record Entry(int id, String name, Evidence evidence, String evidenceSites, boolean runtimeEffectProven) {
    }

    /** Registered with a dispatch handler (58 ids). */
    private static final Set<Integer> NATIVE_REGISTERED = Set.of(
            234, 235, 236, 237, 238, 240, 241, 244, 247, 248, 250, 253, 254, 255, 256, 257, 258, 259, 266, 267,
            268, 269, 270, 271, 272, 274, 275, 277, 278, 279, 280, 281, 282, 283, 284, 285, 286, 287, 288, 289,
            290, 291, 293, 294, 295, 298, 299, 300, 305, 306, 307, 308, 309, 310, 311, 313, 314, 315);
    /** Reached by a special-case predicate instead of a dispatch row (Aura Guard). */
    private static final int PREDICATE_PATH = 319;
    private static final String PREDICATE_PATH_SITES = "0x11a1f8/0x11a24c";
    /** Named, but the audit found no connected check anywhere (Armor Tail). */
    private static final int NAMED_NO_CONNECTED = 296;
    private static final String NAMED_NO_CONNECTED_SITES = "none found (24/11/2026 audit)";
    /**
     * Named ids with no battle event registration whose effect was connected to a direct or passive check, with
     * the {@code Battle.cro} sites from the 24/11/2026 audit. Ids 296 and 319 are deliberately not here.
     */
    private static final Map<Integer,String> DIRECT_OR_PASSIVE_SITES = Map.ofEntries(
            Map.entry(239, "0x1016a4"),                  // Propeller Tail, redirection immunity
            Map.entry(242, "0x1016a8"),                  // Stalwart
            Map.entry(243, "0xfd7c0"),                   // Steam Engine, speed on a fire or water hit
            Map.entry(245, "0x10091c/0x100d04"),         // Sand Spit, weather on hit
            Map.entry(246, "0xfd6c0"),                   // Ice Scales, halves special damage
            Map.entry(249, "0x100928/0x100a0c"),         // Power Spot, ally power boost
            Map.entry(251, "0x100938/0x100e00/0x110404"),// Screen Cleaner, clears screens on entry
            Map.entry(252, "0x8f500/0x10092c"),          // Steely Spirit, ally steel boost
            Map.entry(260, "0x101810"),                  // Unseen Fist, contact bypasses Protect
            Map.entry(261, "0x100e14"),                  // Curious Medicine, clears ally boosts on entry
            Map.entry(262, "0xfd400"),                   // Transistor, type booster group
            Map.entry(263, "0xfd400"),                   // Dragon's Maw, type booster group
            Map.entry(264, "0xcc72c"),                   // Chilling Neigh, attack on KO
            Map.entry(265, "0xfd6a0"),                   // Grim Neigh, special attack on KO
            Map.entry(273, "0xfd880"),                   // Well-Baked Body, fire immunity plus defense
            Map.entry(276, "0xfd400"),                   // Rocky Payload, type booster group
            Map.entry(292, "0xfd400/0xfd41c"),           // Sharpness, plus slicing-move table scan
            Map.entry(297, "0xfd740"),                   // Earth Eater, ground immunity heals
            Map.entry(312, "0xfd500/0xfd5a0"),           // Dragonize, Normal to Dragon plus 20 percent
            Map.entry(316, "0xfd400"));                  // Fire Mane, fire booster
    /** Highest id the native readers accept. */
    static final int NATIVE_MAX_ID = Gen7AbilityCodec.NATIVE_MAX_ID;

    private final List<Entry> entries;
    private final List<Integer> eligibleIds;

    private Gen7AbilityCatalog(List<Entry> entries, List<Integer> eligibleIds) {
        this.entries = Collections.unmodifiableList(entries);
        this.eligibleIds = Collections.unmodifiableList(eligibleIds);
    }

    /**
     * Builds the catalog for the verified Nexus profile. Names come from the ROM, classification comes from the
     * embedded native audit; an id the audit classified but the ROM does not name is dropped instead of being
     * offered.
     */
    static Gen7AbilityCatalog forNexus(List<String> abilityNames) {
        int maxId = Math.min(NATIVE_MAX_ID, abilityNames == null ? 0 : abilityNames.size() - 1);
        Map<Integer, Entry> byId = new LinkedHashMap<>();
        List<Integer> eligible = new ArrayList<>();
        for (int id = 1; id <= maxId; id++) {
            String name = abilityNames.get(id);
            Evidence evidence;
            String sites = "";
            String trimmed = name == null ? "" : name.trim();
            if (trimmed.isEmpty()) {
                evidence = Evidence.UNNAMED;
            } else if (isPlaceholderName(trimmed)) {
                evidence = Evidence.PLACEHOLDER;
            } else if (NATIVE_REGISTERED.contains(id)) {
                evidence = Evidence.NATIVE_EVENT_REGISTERED;
            } else if (id == PREDICATE_PATH) {
                evidence = Evidence.NATIVE_PREDICATE_PATH;
                sites = PREDICATE_PATH_SITES;
            } else if (id == NAMED_NO_CONNECTED) {
                evidence = Evidence.NAMED_NO_CONNECTED_PATH;
                sites = NAMED_NO_CONNECTED_SITES;
            } else if (DIRECT_OR_PASSIVE_SITES.containsKey(id)) {
                evidence = Evidence.DIRECT_OR_PASSIVE_PATH;
                sites = DIRECT_OR_PASSIVE_SITES.get(id);
            } else {
                evidence = Evidence.RETAIL_NATIVE_PATH;
            }
            // A dash is a placeholder whatever the embedded table says. This also catches a hack variant that
            // leaves a dash inside the retail range.
            byId.put(id, new Entry(id, name, evidence, sites, false));
            if (evidence != Evidence.PLACEHOLDER && evidence != Evidence.UNNAMED) {
                eligible.add(id);
            }
        }
        return new Gen7AbilityCatalog(new ArrayList<>(byId.values()), eligible);
    }

    /** True for a name that is only dashes, dots, underscores or a mix of them. */
    static boolean isPlaceholderName(String trimmed) {
        return trimmed.isEmpty() || trimmed.matches("[-\\u2013\\u2014_.]+");
    }

    /** Every id the profile may be assigned, in ascending order. Never contains a placeholder. */
    List<Integer> eligibleIds() {
        return eligibleIds;
    }

    /** The highest assignable id, or 0 when nothing is eligible. */
    int highestEligibleId() {
        return eligibleIds.isEmpty() ? 0 : eligibleIds.getLast();
    }

    /** The catalog entry of an id, or null when the id is outside the audited range. */
    Entry entry(int id) {
        for (Entry entry : entries) {
            if (entry.id() == id) {
                return entry;
            }
        }
        return null;
    }

    /** Every audited entry, in ascending id order. Read-only. */
    List<Entry> entries() {
        return entries;
    }

    int count(Evidence evidence) {
        int n = 0;
        for (Entry entry : entries) {
            if (entry.evidence() == evidence) {
                n++;
            }
        }
        return n;
    }

    /** One line for the run log and the console, without claiming any runtime proof. */
    String summary() {
        return eligibleIds.size() + " ability ids are eligible (highest " + highestEligibleId() + "): "
                + count(Evidence.RETAIL_NATIVE_PATH) + " on the retail native path, "
                + count(Evidence.NATIVE_EVENT_REGISTERED) + " native event registered, "
                + count(Evidence.DIRECT_OR_PASSIVE_PATH) + " direct or passive path with a recorded check site, "
                + count(Evidence.NATIVE_PREDICATE_PATH) + " native predicate path (Aura Guard 319, "
                + PREDICATE_PATH_SITES + "); "
                + count(Evidence.PLACEHOLDER) + " placeholder ids excluded. Caveat: Armor Tail (296) is named and "
                + "eligible but no connected effect path was found on 24/11/2026, so its effect is not "
                + "substantiated. No id's runtime effect is proven by this milestone; names and native paths are "
                + "not effect verification.";
    }
}
