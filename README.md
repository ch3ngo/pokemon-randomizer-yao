<p align="center">
  <img src="docs/images/logo.svg" alt="Pokemon Randomizer YAO logo" width="140">
</p>

<h1 align="center">Pokemon Randomizer YAO</h1>

<p align="center"><em>Yet Another One. A Pokemon ROM randomizer for Gen 1 to Gen 7 with a modern web interface, built on Universal Pokemon Randomizer FVX.</em></p>

> **A friendly note.** This is a personal side project and a work in progress. Everything below has been run against the games listed in the tested table, but none of it has been played through from start to finish, so expect rough edges. If you find a bug or have an idea, please [open an issue](https://github.com/ch3ngo/pokemon-randomizer-yao/issues). No report is too small.

## Download and run

You need your own ROM of the game (this project does not include or distribute any). Nothing else to install: the download bundles its own Java.

1. Download the archive for your system from the [Releases page](https://github.com/ch3ngo/pokemon-randomizer-yao/releases) and extract it.
2. Start it:

| Platform | How to start it |
|---|---|
| Windows | Run `web-launcher.bat` |
| Linux (x86 and ARM) | `chmod +x web-launcher.sh`, then `./web-launcher.sh` |
| macOS (Intel and Apple Silicon) | Run `web-launcher.command` (first time: right click, Open, because the app is not notarized) |

3. Your browser opens the interface. Keep the launcher window open, choose your ROM, pick your options and save the randomized game. Your original ROM is never changed.

If something fails to start, the file `console_output.log` next to the launcher explains why: please include it in a bug report.

**3DS games** must be decrypted. The randomizer can save the result as a Luma3DS patch folder (small, needs the same game version installed) or as a single `.cxi` file (1.7 to 3.5 GB).

## Build it yourself

You need a full JDK 25 (with `javac`) and Git. Gradle is included.

```bash
git clone https://github.com/ch3ngo/pokemon-randomizer-yao.git
cd pokemon-randomizer-yao
./gradlew build            # compile everything and run the tests that need no ROMs
./launch-web.sh            # build and open the web interface (launch-web.bat on Windows)
```

The jar is `random/build/libs/PokemonRandomizerYAO.jar`. `./gradlew :random:createReleaseZips` builds the archives for all five platforms (needs internet). More commands, the command line mode and the project layout are in [wiki/Building-from-source.md](wiki/Building-from-source.md).

Packaging checks that the JAR's launcher loads before creating an archive. The GUI module compiles from source each time to prevent duplicate generated methods when its form instrumentation runs again.

## What it is

Pokemon Randomizer YAO randomizes the data of the mainline Pokemon games: wild Pokemon, starters, trainers, static and gift encounters, trades, moves, movesets, evolutions, abilities, base stats, types, items, shops, TMs and more. It keeps every option of FVX and adds more control, a browser interface that runs only on your computer, and a spoiler-safe HTML guide of the randomized game in English and Spanish.

Supported: Generation 1 to 7, including the 3DS games up to Ultra Sun and Ultra Moon. No Switch games. English and Spanish ROMs are the focus.

| | |
|---|---|
| ![Choosing a game](docs/images/ui-game.png) | ![Overall level modifier and General settings](docs/images/ui-randomizer.png) |
| Pick your game by dragging it in, with cover art, compatibility check, and built-in ROM patcher. | Overall level modifier (Target League / Flat / Percentage), live hard level caps, and trainer team spread. |
| ![WikiDex Guide and Pokedex](docs/images/guide-pokedex.png) | ![Nuzlocke Tracker and Level Caps](docs/images/guide-tracker.png) |
| 3-file offline WikiDex Guide &amp; Pokedex (EN/ES): base stats, full evolution chains, Mega/Alt forms, All Moves Dex, and unified search. | Story-ordered Trainer &amp; Level Cap Tracker with spoiler-safe team reveals and Nuzlocke route checklist. |

## Added by this project

Everything FVX does is included (randomization of all of the above, HM usability tweaks, custom player graphics for Gen 1 to 3, a command line mode, bundled Java). On top of it:

| Feature | What it does |
|---|---|
| Real shiny chance | 0.1 to 100 percent for wild, static, gift, egg and trainer Pokemon, set inside the game's own shiny check (needs a code patch, so you confirm it first). Not available on FireRed. |
| Egg box | Up to 90 randomized eggs from an in-game character, filtered by legendary, evolution line length and more. Emerald only for now. |
| Shops | Add your own items with a price to every regular Poke Mart. Shuffle or randomize the special shops (balls and mail, department store floors, herbs, vitamins and so on). The regular Poke Marts are never randomized, and you can protect chosen items everywhere. |
| Pokemon modifier | Automatic stat boosts and per-Pokemon base stat/type edits. Mega forms can be edited independently of their base forms where the game has them. |
| Move modifier | Edit individual moves, or set separate base PP values for recovery and strong boosting moves. Individual PP edits take priority. |
| Stone-evolution learnsets | Optional new random moves at the pre-evolution's missing learning levels, preserving the evolved Pokemon's own moves and excluding pre-evolution moves from the draw. Applies to player and separate trainer learnsets, with a capacity fallback for limited ROM banks. |
| Stone evolutions by level | One switch: single-branch and multi-branch stone evolutions (where free slots exist) also gain distinct, non-colliding level-up routes while keeping the stone. Full-slot species like Eevee can be inspected and edited or trimmed directly in the Evolutions editor. Gen 3 to 7. |
| Real locations in the guide | Static, gift and trade Pokemon show where they are in the HTML guide and log (partial coverage for Black 2, Gen 6 and Gen 7). |
| Flexible in-game trades | An independent option lets you offer any species to NPC traders while keeping their original or randomized reward. Available for validated Gen 1 to 7 layouts. Gen 7 preserves egg rejection and cancellation while removing species, gender, nature, origin and move requirements. Old dialogue may still mention the former request. Gen 1 lacks cartridge verification. |
| Static, gift and trade pool filters | Optional per-group toggles to exclude legendaries, mythicals and (in Gen 7) Ultra Beasts from randomized static encounters, gifts and in-game trades, with automatic fallback if a pool becomes empty. |
| Custom evolutions | Change, add or remove evolutions and lower evolution levels; invalid edits are refused. Gen 1 and 2: level only. |
| Earlier level evolutions | Lower late evolution thresholds. Make Evolutions Easier also replaces weather, location, time and other special requirements with a level or distinct stones where the game supports them. The separate trainer evolution option controls whether trainer teams evolve to match their levels. |
| Secondary-shop & TM-shop stock sizes | Set separate item counts for secondary item sellers (department stores, market stalls, secondary clerks) and dedicated TM shops, while regular Poke Marts keep their full stock. Manually added shop items never count against the limit, and non-TM secondary shops never receive TMs. Verified 3DS layouts repack existing storage: up to 5 items per secondary shop in XY/ORAS, 6 in SM and 7 in USUM; unsupported layouts keep their original sizes with a warning. |
| Global level modifier &amp; team spread | Scale levels via **Target League Level** (`Gentle Start`, `Balanced`, or `Steep Early` curve up to Lv 100), **Flat +Levels**, or **Percentage %**, with an optional toggle to keep wild/static levels vanilla. Shows live previews of both unskippable in-game hard level caps and all story bosses. Automatically scales Incremental Difficulty BST bands, Trainer Move Progression ceilings, and Early-Game Team Caps back to the unscaled story progression level so raising endgame to Lv 100 never breaks early-game difficulty. Includes an independent **Tighten trainer team level spread** control (`0..4` max levels below ace) and a Boundless Black 2-only **Remove native in-game hard level caps (unlock Lv 100)** toggle. |
| TM scope | Independently randomize TM items in shops, on the ground, both or neither. |
| Spoiler-free Ability Capsule prompt | Optional text change that hides the target ability name in the Ability Capsule confirmation prompt (English and Spanish) in Gen 6, Gen 7, and supported ROM hacks that include the Ability Capsule, with automatic fallback if the prompt layout does not match. |
| Early player Mega access & unlock point | Independent optional patch on Gen 6, Gen 7, and Boundless Black 2: unlock Mega Evolution from the start, after any Gym (Gym 1 to Gym 8 on Boundless Black 2), or disable player Mega Evolution completely. Independent of enemy Mega settings. |
| Mega finale & enemy Mega disable | Give the last Pokemon of chosen trainers a matching Mega Stone (start, custom level, or sorted boss levels), or disable Mega Evolutions for all enemy trainers completely. Games with Mega Evolutions only. |
| Make difficulty incremental | Scale randomized Pokemon strength smoothly by encounter/trainer level so early routes never roll Legendaries, Mythicals, or high-BST single-stage monsters. Choose Gentle, Balanced, Challenging, or Custom (editable level bands, Min/Max BST, and Legendary policy), accumulatively across Wild, Regular trainers, Bosses, and Static/gifts. |
| Accumulative No Premature Evolutions | Enabled by default across Wild Pokemon, Regular trainers, and Boss/important trainers (plus optional Static/gift Pokemon), with independent toggles for each scope. |
| Battle style chances | A chosen share of a trainer group fights as double, triple or rotation battles, where the game allows it. |
| NPC gift items &amp; Berries split | Choose which scripted NPC item gifts are randomized when field items are randomized (`Only TMs` default, `All`, `Only items`, or `Off`), while always protecting Key Items, HMs, tutorial Poke Balls, and Boundless Black 2's room Wii / QoL items. Separate Berries from Mail/junk with a dedicated toggle when `Ban Bad Items` is active. |
| Gauntlet-safe extra Pokemon | User-configurable limit for extra trainer Pokemon in back-to-back no-heal chains (Kimono Girls, Elite Four + Champion, and Boundless Black 2's Kalos Trio, Shadow Triad, and Johto Indigo Plateau League) and multi-battle pairs (`Cap at 3` by default, or `Skip`, `Last member only`, or `Off`). |
| Trainer battle items | The Potions and Full Restores trainers use are limited by tier and stage of the game (ordinary trainers none, gym leaders only the potion that fits, Full Restore only for the Elite Four and bosses at high levels). Gen 3 to 7. |
| Incremental movesets | "Better movesets" follows a power curve by level and trainer tier: moves come from what the Pokemon can learn and favour a power that fits the stage: around 50 to 60 at the first gyms, Elite Four trainers mostly 65 to 95 power moves with a rare 120 or 150. Physical and special attackers get fitting moves, status moves are allowed everywhere but rare, and a set always has at least two attacking moves. Trainers only, never wild, static, gift or trade Pokemon. If the Pokemon movesets are randomized too, trainers get their own, separately randomized learnsets, different from the ones your Pokemon get. |
| Locke and Soft-locke (**experimental**) | Revive items removed, Pokemon Centers that stop reviving (HeartGold, SoulSilver, Black 2 and White 2), and Gen 5 scripted NPC gift Revive replacement (random non-TM item when Random Field Items is on, or user-chosen healing/utility items when field items are unchanged). |
| Strict in-game EXP level caps (**beta**) | Optional code patch blocking battle EXP, Rare Candy and Daycare from passing the next Gym Leader / League boss level cap (unlocks level 100 after first Champion win). Supported on Gen 1 (Red/Blue EN), Gen 2 (Crystal EN), Gen 3 (Emerald, FireRed EN/ES, LeafGreen, Ruby, Sapphire), and Gen 4 (SoulSilver EN/ES, Platinum EN/ES); Gen 5+ in progress. |
| Forgettable HMs in X, Y, Omega Ruby and Alpha Sapphire | FVX's "Forgettable HMs" tweak (forget an HM move through the normal "which move should be forgotten?" prompt, no Move Deleter needed) now also works in Gen 6, when learning a move outside and inside battle. The game code is located by exact bytes and left untouched if it does not match. Gen 7 has no HMs, so there is nothing to change there. |
| Softlock check | Warns if no Pokemon you can get can learn a field move the game needs early on. |
| Modified ROM warning | Tells you if a ROM is not an unmodified retail dump (Gen 1 to 5). |
| 3-file offline WikiDex Guide, Pokedex &amp; Tracker | Generates three linked, self-contained HTML pages (`guide.html`, `pokedex.html`, `tracker.html`) in English and Spanish with No-Spoiler, Soft-Spoiler (auto-detects unchanged data), and Full modes: Overview with synced Up Next from the Tracker, story-ordered Routes, Static/Gifts/Trades, full **TM &amp; All Moves Dex** (with Pokemon learnset filter and spoiler-safe TM shop/field locations), Item Dex with real ROM descriptions, interactive Type Effectiveness Calculator, full Pokedex (merged multi-stage Evolution Chains, centered Mega &amp; Alt Forms, Normal/Shiny sprites), story-ordered Trainer &amp; Level Cap Tracker, Nuzlocke route checklist with JSON/CSV export, and unified cross-page omni-search. |
| Complete JSON and YAML presets | Export and import complete nested `.yao.json` or `.yao.yaml` preset files (`formatVersion: 2`) organized by section and subsection, capturing every native and YAO option with per-field fallback and warnings on tampered files (legacy `formatVersion: 1` and `.rnqs` still import cleanly). |
| Built-in ROM patcher | Apply `.xdelta` / `.vcdiff`, `.bps` and `.ips` patches directly inside Game Selection (pure Java, with optional system `xdelta3` fallback for secondary-compressed patches) and load the patched ROM right away without touching your original file. |
| Difficulty tab & presets | Dedicated Difficulty category with one-click presets (`Easy`, `Regular`, `Hard`, `Challenge`, `Completely Random`), **Make difficulty incremental** (`Gentle`, `Balanced`, `Challenging`, `Custom`), granular trainer moveset toggles (stage curve, physical/special/mixed matching, late-game weak move drop, status move toggle), sorted Mega Finale boss levels, standalone Early Player Mega unlock selector, and enemy Mega disable. |
| Ability & move pool exclusions | Ban specific abilities (searchable by localized ROM name, English/Spanish description, and category filters) and ban specific moves globally or per scope (TMs, Move Tutors, or random level-up learnsets) from a single unified move picker, with safe pool-size fallbacks. |
| Per-section RNG seeding & run sidecars | Independent per-section RNG seeds enabled by default, plus an automatic `<game>.yao.json` sidecar written beside every randomized ROM (storing seed, base ROM fingerprint and full settings) so you can tweak settings mid-run from your base ROM while keeping untouched sections identical. |
| Starter Preview, Reroll & Spoiler Peek | Preview and reroll randomized starters before running (without mutating your starter settings), plus a collapsible post-run Spoiler Peek to show/hide starters (types, abilities, BST), reroll starters only while keeping the rest of the seed identical, and inspect which species rolled standout abilities. |
| Web interface | Runs in your browser, only on your own computer, with a game cover art card (local box art plus extracted NDS banner icons), live boss level caps preview in Overall Level Modifier, and a pre-randomization ROM health and compatibility inspector. |

Limits worth knowing: a ROM editor cannot write to your save, so eggs come from an in-game character; Gen 2 trainer Pokemon use fixed values per trainer class, so a shiny chance is not exact for them. Full documentation for every option is published at [pokerandom-yao.chengo.dev](https://pokerandom-yao.chengo.dev) (with local markdown pages in [wiki/Home.md](wiki/Home.md)).

The guide's levelcap display and tracker do not enforce in-game EXP caps. The general trainer list remains approximate where the game provides no reliable story location; the boss tracker uses explicit first-run checkpoint records.

## Tested so far

"Tested" means the randomizer ran against that ROM with a broad set of options, the output was written and read back, and the guide and log were checked against the randomized data. It does not mean the game was played through in an emulator or on a console (Omega Ruby's output has never been booted).

- **Tested (retail):** Crystal (English), Emerald (English), FireRed, Diamond, Platinum, SoulSilver, Black, Black 2 (all English and Spanish), X, Omega Ruby, Sun, Ultra Sun (English).
- **Tested (expanded ROM hacks):** Pokemon Boundless Black 2 v1.0.8 & v1.1.0 (Spanish), UltraSol Nexus v0.93F2 (Spanish).
- **Not tested, no ROM available yet:** Red, Blue, Yellow, Gold, Silver, Ruby, Sapphire, LeafGreen, Pearl, HeartGold, White, White 2, Y, Alpha Sapphire, Moon, Ultra Moon. They are implemented at the code level. If you try one, please report what you find.
- The Black and Black 2 ROMs used are "Fix" dumps, so the integrity check will warn.
- Japanese, French, German and Italian ROMs are not a current focus.

## Expanded Gen 5 ROM hacks (Pokemon Boundless Black 2)

> **Beta / structurally verified.** Support for Pokemon Boundless Black 2 v1.0.8 and v1.1.0 (`IMWE`) has been verified structurally and by reading back randomized ROM data.

Boundless Black 2 keeps standard Gen 5 Black 2 NARC formats while expanding them to all 1,025 base species (Gen 1 to 9, skipping retail Pokestar/Egg slots `650..709`), 347 alternate forms including 89 Megas, 18 types (including Fairy at index `17`), 919 moves (excluding unused `-----` placeholders), 414 abilities (16-bit split codec), and 92 Gen 1 to 9 Legendaries/Mythicals plus 10 Ultra Beasts. Randomizing stats, types, abilities, evolutions (including Gen 6 to 9 methods such as Eevee to Sylveon), level-up movesets, TMs (with dedicated TM shop separation and Key Item / placeholder / Z-Crystal filtering), wild encounters (all 628 areas), trainers (all 1,138 trainers), starters, static/gift Pokemon, shops, Locke NPC Revive replacements, enemy Mega disabling, and milestone-based Early Player Mega unlock (from the start, after Gym 1 to 8, or disabled) is supported.

## Expanded Gen 7 ROM hacks (UltraSol Nexus, beta)

> **Beta / not fully tested.** Support for UltraSol Nexus v0.93F2 is experimental. Outputs have been checked structurally and by reading back the randomized ROM data, not by playing through the game in an emulator or on a console.

Some Gen 7 hacks keep the Ultra Sun and Ultra Moon file formats while adding species, forms and moves. UltraSol Nexus v0.93F2 shares Ultra Sun's title ID, so the randomizer recognizes it by hashing immutable native code windows in `.code` and `Battle.cro` rather than by title ID. On the v0.93F2 image it handles 1,025 base species, 304 alternate forms and 920 moves.

What is supported on this expanded layout:

- **Full record counts & safe writes:** reads every species, form, move and learnset record the archive contains, keeps personal/evolution/move/text records untouched unless modified, excludes known freeze-prone species (Turtonator, Greedent, Toedscruel) from new placements, and preserves the 32 empty placeholder move records byte for byte.
- **Two-byte abilities:** reads and writes the hack's full two-byte ability slots (ids 0 to 319) using a 313-id catalog (excluding the six dash placeholders) and keeps the concatenated personal record in sync.
- **Moves & descriptions:** balances appended multihit moves from their record hit nibbles (plus Population Bomb), refreshes move descriptions in English and Spanish while preserving custom flavour text where it fits, and restricts manual edits on custom-effect moves to safe fields (power, accuracy, PP, type, category, priority).
- **Forms & evolutions:** excludes 79 battle-only transformation forms from random destinations, tracks Gen 8/9 content generation separately from Gen 7 engine rules, and updates evolution rows in place so custom triggers and keep-forme (`-1`) markers survive.
- **Automatic `.romfs` sidecar:** when a 3DS output's RomFS exceeds 2 GiB (which some emulators' built-in readers cannot address directly), the randomizer also writes a same-named `.romfs` sidecar next to the `.cxi` and prints its size and SHA-256.

Known limits (beta):

- **No shiny chance patch:** the ROM's code segment has no free executable padding for the shiny patch, so the patch is skipped with a log message.
- **Unverified runtime behavior:** booting, battles, evolution/shop screens, in-game save/reload, and runtime behavior of extended abilities and custom move effects have not been tested in gameplay. Armor Tail (id 296) has no confirmed native battle check in `Battle.cro` and is flagged as a caveat in the log.
- **Retail Ultra Sun/Moon unchanged:** standard retail Gen 7 ROMs continue to use the normal unexpanded layout and one-byte ability path.

## Planned for v1.5.0 and beyond

- **Universal strict in-game EXP level caps:** extend EXP, Rare Candy, and Daycare caps to Gen 5, Gen 6, Gen 7, and expanded ROM hacks.
- **Complete EV removal mode:** zero EVs for player and enemy Pokemon, with EV gain from battles and vitamins disabled.
- **Locke & Dual Locke upgrades:** Pokemon Center and scripted NPC Revive enforcement across all generations, PC Box revival protection research, and Dual Locke rule presets (banned moves/abilities).
- **QoL ROM patches (Drayano-gauntlet style):** portable healing (Pokevial / healing NPCs) and portable PC Box access.
- **Deeper Movesets, items & variety customization** and **Gen 6/7 milestone-based Early Player Mega unlock**.
- **Egg boxes** for more generations, **player sprite replacement** with a sprite library, and **online Pokemon sprites** in the web UI (v2.0).

## Documentation

The full bilingual (English and Spanish) wiki is published at [pokerandom-yao.chengo.dev](https://pokerandom-yao.chengo.dev), covering every native and YAO option with exact defaults. The `wiki/` folder also contains local markdown reference pages ([start here](wiki/Home.md)).

## Credits

All credit for the randomizer itself belongs to the authors of the projects this descends from:

- **[Dabomstew](https://github.com/Dabomstew/universal-pokemon-randomizer)**: the original Universal Pokemon Randomizer.
- **Ajarmar** and the **UPR-ZX** team: [Universal Pokemon Randomizer ZX](https://github.com/Ajarmar/universal-pokemon-randomizer-zx).
- **FVX** ([foxoftheasterisk](https://github.com/foxoftheasterisk), [voliol](https://github.com/voliol)) and the [upr-fvx](https://github.com/upr-fvx/universal-pokemon-randomizer-fvx) contributors: Universal Pokemon Randomizer FVX.
- **yao** (ch3ngo): the additions listed above.

Changes are marked in the code and the commit history, starting 10/10/2026. The original FVX readme is kept as `UPSTREAM_README.md`. Pokemon and all related names, sprites and game data belong to Nintendo, Game Freak and Creatures; this project is not affiliated with them.

## License

GPL-3.0-or-later, inherited from upstream. See `LICENSE.txt`. The source file headers of the original authors are kept intact.

## Feedback, bugs and ideas

Please use the [Issues page](https://github.com/ch3ngo/pokemon-randomizer-yao/issues) for bugs, confusing text, ideas, or games you tested that are not listed above. For a bug, it helps to include the game and its language, the settings (the web interface can export a `.yao.json` or `.yao.yaml` preset, and also writes a `<game>.yao.json` sidecar next to the output ROM), and the log. This is a spare-time project, so replies may take a while, but everything gets read.
