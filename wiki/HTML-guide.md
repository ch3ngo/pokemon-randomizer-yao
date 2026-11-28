# HTML guide

An optional page that shows everything that was randomized: evolutions, base stats, types, abilities, moves, TMs, trainers, static encounters, wild encounters, trades, shops and more, plus a "where to find each Pokemon" index and the whole text log.

- One self-contained `.html` file that works offline. It uses the same look as the web interface (red accent, dark and light theme) and falls back to your system fonts when it cannot load the web fonts.
- English and Spanish, switched with the EN / ES buttons without reloading (tables, search and sorting follow the language). The page opens in the language of your game. Every game term is shown in the language you pick, whatever language the ROM is in: Pokemon, moves, abilities, items, evolution methods, types and the names of wild places. A Spanish ROM read in English mode shows English names and an English ROM read in Spanish mode shows Spanish names (see "Names" below). The lists of options, the notes and the log are written by the program in English. Trainer names and classes come from the game. Gen 6 and 7 use the cartridge's Spanish text bank when the guide is in Spanish; games without another language bank retain their own trainer names.
- Overview with tiles that count what changed in each area (base stats, types, abilities, evolutions, movesets, moves, wild areas, trainers, shops...), the options that differ from the defaults, and every warning.
- Spoiler-safe by default: content is blurred behind a "Spoilers hidden" card until you reveal it. This protects against glancing at the screen, it is not security. Pokemon stats, types, abilities, evolutions and moves have separate reveal controls. Trainer teams, moves and items stay concealed independently, including on the cap page. Printing keeps these field controls concealed when spoiler mode is active.
- Search, sortable and filterable tables, a "changed only" filter, changed cells tinted with the original value under them (struck through, also in the tooltip, or shown instead with "Show original values"), colored type pills.
- A "Randomization log" section with the text log in a searchable monospace viewer, a jump-to-section menu and a download button, so one file has everything.
- Works on a phone, can be used with the keyboard, and has a print stylesheet.
- A link like `guide.html#pk,show,es,light` opens a section, with spoilers shown, in Spanish, in the light theme.

It reveals the whole game, so the program asks before writing it. Do not use it if you are competing against someone.

## Names

Pokemon, moves, abilities, items and places have an English and a Spanish name in a table bundled with the program (`guide-names.json`), built from PokeAPI's open CSV data (species, moves and abilities by their national number, items by the game's own item number per generation, places by the program's location tags).

- If the ROM is in the language you are reading, the guide uses the game's own text. That text is what that game really calls the thing, including its abbreviations ("V. Cortante", "Picotazo Ven") and older names (a Spanish Gen 4 game says "Portazo" where today's Spanish name is "Atizar"). Text the game stores in capitals is shown with normal capitalization, and text with unreadable control codes falls back to the table.
- If the ROM is in the other language, the table name is used. So an English game read in Spanish shows today's official Spanish names, not the abbreviated names a Spanish copy of the game would show.
- If the table has no entry for something (a hacked ROM, an id outside Generations 1 to 7), the ROM's own text is used and the miss is counted. It is never blank.
- Generation 3 numbers its abilities differently (it has the unused Cacophony at 76 and Air Lock at 77); the guide accounts for that.
- Alternate formes ("Wormadam-Plant", "Mega Charizard X", "Alolan Raichu") keep the English suffix in English and use the Spanish form text in Spanish.
- Wild places are named by the program's location tag, not by the ROM's map text, so the same place has the same name in both languages. Official Spanish place names come from the Spanish games where they were available when the table was built (Gen 3 FireRed and LeafGreen, Gen 4, Gen 5) and from PokeAPI. Places with no official Spanish name in the table keep their English proper name with the generic words translated ("Vermilion City" becomes "Ciudad Vermilion").

## Trainer levels and manual tracking

Trainer summaries show the final randomized highest team level. Where map event data identifies a battle, the trainer list also shows its route or area and can be grouped or filtered by that location. Some story fights and rematches have no reliable map reference and are labelled unknown. The levelcap page uses verified first-run boss records and final teams; it describes reference levels, not an in-game EXP patch.

An optional tracker remembers the boss checkpoints you mark as completed in this browser, separately for each generated guide. Its order comes from an explicit profile for each supported game family. Freely selectable Elite Four members share one stage, alternative teams show a level range, and optional fights and rematches do not advance it. Marking the first Champion shows level 100 as unlocked. It does not read your save or enforce a level limit.

Records that contain only the ROM's empty-text tokens, such as `[~ 144] [~ 51]`, are hidden by default. The unnamed-records toggle shows them with a numbered "no name in game data" label. The tokens are not a trainer's name.

## Evolution links and type chart

A Pokemon's details link both to its pre-evolutions and to every evolution in the final randomized graph. Original relationships are available through the original-values control.

The type chart uses the loaded ROM's effectiveness table and available types, including historical generation rules and randomized effectiveness. Defensive mode combines one or two defending types. Offensive mode shows the best coverage of the selected attacking types. It does not combine two attacking types into a special dual-type move, and does not account for abilities, items or individual move exceptions. The full matrix is also available offline.

## Wild Pokemon

One entry per place and one row per Pokemon, however many slots, maps, methods or times of day it appears in.

- A place groups every encounter table of that place: the floors of a cave and the maps of a route are merged. The place name and its position come from the program's location tag.
- Each row has the combined level range and a chip for every way of meeting the Pokemon: the method (grass, surf, each rod, rock smash, headbutt, hordes, swarms, Poke Radar, DexNav, rippling water, SOS calls...), the time of day (Gen 2 and HGSS morning, day, night; Gen 7 day and night) or the season (Gen 5 spring to winter), and the chance. Tables that give the same chance in every season or time of day are written once ("all seasons", "any time of day").
- The chance is the sum of the slot chances of the Pokemon in that table, and it is only written where the slot chances are well established: the 12 slot grass table of Gen 3 to 6, the 5 slot surf table of Gen 3 to 6, the Gen 3 rock smash table, the Gen 1 and Gen 2 land and water tables, and the three Gen 3 rods (old 70/30, good 60/20/20, super 40/40/15/4/1). Everywhere else (Gen 4 and 5 rods and special tables, Gen 7, hordes, swarms) the chip says how many of the table's slots the Pokemon fills ("2 of 5 slots"). When a place merges several maps with the same method, the chance is a range over the maps where the Pokemon appears.
- Gen 4 games with time based encounters append four slots to each grass table that replace some slots depending on the time of day. The program does not know which time each belongs to, so they are shown as "time-of-day slots".
- Gen 5 tables are tagged with their season only when time based encounters were on for the run. With them off, all four seasons are the same.
- Before and after: a Pokemon that was not in that place and method originally is marked "New", a changed level range shows the original under it, and the Pokemon that were there originally and are gone are listed under the card ("Originally here"). "Show original values" shows the original place instead.
- The "Where to find" index is built from the same grouped data and lists the places in game order, followed by static or gift Pokemon and trades.
- The log lists wild encounters the same way (one block per place in the same order, one line per Pokemon per method) instead of one block per encounter table.

## Game order

Nothing in a ROM says when the player meets something, so each section estimates it from the best signal that exists. The order number (`#n`) is shown on every card or row. Wild places use game order by default; trainers group by verified location where available. The estimates are useful for walking through a game, but are not a guarantee.

| Section | Order | Limits |
|---|---|---|
| Wild places | The program's own story order list of locations for that game (`locationTagsTraverseOrder`, hand made walkthrough order for most games and the in-game Pokedex habitat list for Black 2 and White 2). Gen 1 to 7 all have one. | A place the list does not know goes after the known ones in the order the game stores them (the unnamed Platinum maps). Places visited twice in the story (a city before and after a plot event) appear once, at the first position. Post-game places are marked "Post-game" and are in the list where the walkthrough puts them. |
| Trainers | By default, map event references group trainers under their actual area; within a group the original trainer index remains an approximate order. A name and game-order sort are also available. | Gen 7 direct trainer entities and supported literal AMX story calls supply locations too. Dynamic trainer selection and other unresolved story/rematch systems still appear under unknown. Script mappings identify the source map; they do not prove story order or exclude every subsequent map transition. The separate boss tracker uses explicit verified checkpoint records. |
| Static and gift Pokemon | The level in the unmodified game, ties in the order the game stores them. | Levels follow the story closely but not exactly, eggs and post-game legendaries fall where their level puts them. |
| Trades | The order the game stores them. | No level or place is known, so this is not story order. |
| Shops | Shops that grow with your badges first (by badge count), then shops named after a town in that town's position of the wild story order list (a name starting with the town, for example "Slateport Vitamins"), then the rest in the order the game stores them. | Shops whose name has no town the list knows (a department store, "Accumula Secondary") go last. Field items are not listed because the game stores no place for them. |

## Gifts, static Pokemon and trades: location

If the any-offered-Pokemon trade option was applied, the guide shows the requested Pokemon as "any" while keeping the actual reward. The in-game NPC's original dialogue may still name the old request.

No handler of the supported games exposes where a static Pokemon, a gift or an in-game trade is (the data carries only the species, the level and the egg flag, and for a trade the requested species, the given species, the nickname and the original trainer name). The guide and the text log therefore take the place from a table kept by this program, `locations.txt` next to the guide page, with one section per game family (Crystal, FireRed and LeafGreen, Emerald, Diamond and Pearl, Platinum, HeartGold and SoulSilver, Black and White, Black 2 and White 2, X and Y, Omega Ruby and Alpha Sapphire, Sun and Moon, Ultra Sun and Ultra Moon).

- The table is matched against the ORIGINAL game by species and level, never by position, so the Spanish games (whose lists are shorter or ordered differently) match as well as the English ones. The place always describes the original event, whatever Pokemon is there now.
- Place names come from the guide's own place table (so a place is named the same way here as in the wild tables, in English and Spanish) plus a few extra names kept in the file. Where the Spanish name is not known for sure the English name is kept, rather than inventing one.
- An entry the table does not have shows a grey general description ("A gift or fixed encounter (place not listed)", "An egg given by someone", "An in-game trade") and is written to the data with `known: false`. The data is `loc: {en, es, known}`.
- Sources: Serebii's per game pages and the pret decompilation projects. Games without a section (Red, Blue, Yellow, Gold, Silver, Ruby, Sapphire) have no table yet and show the general description.
- To add or fix a place, edit `locations.txt` (`S` lines for static, gift and egg Pokemon, `T` lines for trades, `P` lines for extra place names). `GuideLocationsTest` checks the file reads cleanly and `GuideLocationsRomRandomizerTest` prints the coverage of every game in `roms/`.

## Layout notes

Spacing was reviewed in a headless browser at desktop width (1400) and phone width (390), dark and light, in both languages. On a phone the wild and trainer tables turn into one block per row so nothing needs a sideways scroll.

Trainer location checks on 23/10/2026 found 220 mapped trainer records in Sun and 302 in Ultra Sun. Both resolve Hala's grand trial to Iki Town / Pueblo Lilii by following the local script's global call. These counts describe partial location coverage, not all battles. Scripts with dynamic trainer arguments remain unresolved and appear as unknown. Boss progression does not depend on these locations: its explicit game-family profiles were checked against the available Gen 1 to 7 fixtures.

Levelcap references distinguish verified first-run checkpoints from other bosses, appearances and rematches. The first Champion fight is identified by its verified trainer record, rather than a shared `CHAMPION` tag: ORAS uses record 557, while Steven's story appearance and rematch have separate records. Each reference also shows the original team maximum to help distinguish encounters. Alola trial checkpoints show the dominant Pokemon, possible allies, levels, held items and aura. Other bosses include rivals and evil-team leaders. Unknown map locations remain explicitly unknown.


Revealed sections have a **Hide this section again** button. Revealed fields have a small close button labelled for the field they hide; grouped fields such as a trainer team or Pokemon stats hide together. Hiding a section clears its field reveals, and re-enabling spoiler protection conceals everything again. Field/section hide controls are omitted from print, and concealed data stays concealed when printing.
