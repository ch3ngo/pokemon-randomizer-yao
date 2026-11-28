# Pokemon Randomizer YAO v1.1.0 (28/11/2026)

This release focuses on guide accuracy, language preservation, settings handling, evolution behavior, Mega abilities, new editing controls, and beta support for expanded Gen 7 ROM hacks (UltraSol Nexus v0.93F2).

## How to use

Download `pkmn-rnd-yao_v1_1_0-<platform>.zip`, extract it, and start `web-launcher.bat` on Windows, `web-launcher.sh` on Linux or `web-launcher.command` on macOS. Keep the launcher open while using the browser interface.

## Bug fixes

- Trainer summaries in the guide show final randomized levels instead of vanilla levels.
- Trainer lists group and filter by verified map locations where the game exposes them; unmapped story or rematch fights are identified as unknown.
- Empty trainer text tokens no longer appear as trainer names in the guide.
- Gen 6 and 7 trainer/class saves preserve other language banks instead of copying English over them. Spanish name randomization uses Spanish lists.
- Mega forms can be selected independently in the Pokemon stat/type editor.
- Randomized Mega forms use one ability across their stored ability slots, including when abilities follow Mega Evolutions or two abilities are requested for ordinary Pokemon.
- Trainer evolution-stage enforcement checks final teams, handles exact evolution thresholds, and stops cyclic evolution graphs safely.
- Evolution summaries omit overridden native ceilings and distinguish evolution-method changes from trainer team evolution.
- Automatic item pools exclude mail even when bad items are allowed; field/shop shuffles replace mail too.
- Numeric Spanish translation templates match dynamic values correctly.
- Spanish translations now cover native option names, choices and tooltips, Misc Tweaks, dialogs and run results.
- Failed settings imports retain the dialog and error; preset round trips preserve the internal no-ceiling evolution value.
- Make Evolutions Easier removes special weather, time, location, party, move and affection requirements. Omega Ruby no longer restores Feebas's old beauty requirement during save.

## New and changed features

- Readable `.yao.json` presets alongside legacy `.rnqs` files and compact strings. Web and CLI imports support both file formats.
- Separate base PP controls for recovery and strong boosting moves; individual move PP edits take priority.
- Guide evolution links work in both directions.
- Guide Pokemon stats, types, abilities, evolutions and moves, and trainer teams, moves and held items have separate spoiler reveals.
- Offline type chart, defensive calculator and offensive coverage view use the loaded game's actual type table.
- Optional manual guide progress tracking remembers completed boss checkpoints for that generated guide.
- An independent in-game trade option accepts any offered Pokemon while preserving the chosen reward, on game layouts whose trade validation can be safely identified.

## Limits and pending validation

- The guide's cap page and manual tracker do not enforce in-game EXP limits. Trainer list order remains approximate.
- Trainer locations remain partial for dynamic script-only story fights. The reported repeat battle was deferred by the user pending a reproducible trainer.
- Strict in-game EXP level caps were moved to a later version so v1.1.0 does not expose incomplete per-game native patches.
- Original NPC trade dialogue can still name the former requested Pokemon. Gen 1 ROM verification is unavailable.

### UltraSol Nexus v0.93F2 support (beta)

Experimental support for the expanded Gen 7 ROM hack UltraSol Nexus v0.93F2, recognized by immutable native code hashes rather than title ID. Supports full expanded species/form/move/learnset counts, two-byte ability slots (313-id catalog), nibble-based multihit balancing, description refresh, transform-only form filtering, in-place evolution writes, and automatic `.romfs` sidecar generation for >2 GiB outputs. The shiny chance patch is unavailable (no free executable padding), and runtime gameplay, battles, and save/reload have not yet been verified.

### Stone-evolution learnsets

An independent optional setting fills stone evolutions' missing learning levels with new random moves rather than copying their pre-evolution moves. Existing moves and starting/evolution moves are preserved. Separate trainer learnsets get independent draws. Legal move bans are respected; exhausted pools warn and skip slots. Limited ROM banks use transactional rollback and reduced expansion on capacity failures. Available through web settings, readable JSON presets and `--stone-evolution-learnsets`.

### Independent early player Mega access

Optional early player Mega access is available for verified Gen 6/7 battle modules through the web controls, presets and `--early-player-mega` with `--accept-code-patches`. Matching held Mega Stones remain necessary. The patch preserves normal story flags and gift scripts. Static saved-patch checks cover Omega Ruby, X, Sun and Ultra Sun; emulator or console battle execution has not been checked.

### Gen 7 any-Pokemon trades and trainer locations

The independent any-offered-Pokemon trade option now supports verified Gen 7 trade scripts and native selectors. Reward records are preserved, eggs remain rejected and cancellation still exits. Original NPC request dialogue can remain unchanged. Trainer locations also use Gen 7's dedicated trainer entities and supported literal story-script call chains. Dynamic trainer selection and complete verified story ordering remain unresolved.

NPC Mega start has a Normal point (Lv X) option, following the user's clarified level-threshold design. References are XY 32, ORAS 30, SM 61 and USUM 60, updated by one effective level percentage, with the global modifier taking priority. The automatic choice persists independently of its displayed level and early player Mega access. Existing Mega teams remain intact. The normal-point display and threshold use the same effective percentage as trainer levels.

### Level modifiers and guide boss references

- Fixed cumulative level scaling: a nonzero global percentage replaces individual trainer, wild, static and Totem modifiers, including when both are present in old presets. Web controls show the effective percentage and example immediately and disable individual battle-level options while the global option is active.
- Guide levelcap references now separate verified first-run boss records from other appearances and rematches, identify the first Champion fight by its checkpoint record and show original team maxima. This prevents ORAS Steven's story appearance from being presented as the first Champion fight.
- Alola trial checkpoints show the final dominant Pokemon and possible allies with their levels, held items and aura.

- BW2 fixed-level tournament teams now keep their native level in the live data and guide, matching saved tournament records, which do not store individual levels. Global and individual level-modifier logs report this exception.

- Level-only wild changes preserve native time-of-day and seasonal species tables, preventing Gen 5 encounter-layout failures when old individual flags conflict with the global modifier.


### Remaining interface feedback

- Spanish copy uses randomizador/randomizar, shiny and levelcap. Game-ready messages, feature descriptions, option descriptions, tooltips and variable messages are translated. ROM-provided names are excluded from UI translation; code-patch notices open in the selected language.
- Ban controls explicitly state their exclusion action. New and existing cards use the same spacing.
- Section and field spoiler reveals can be hidden again, including grouped teams/stats. Re-enabling protection resets reveals; print keeps concealed data hidden.
- Secondary shops can be resized on verified 3DS layouts using existing stock storage and native count/pointer tables. Limits are 5 items per secondary shop for XY/ORAS, 6 for SM and 7 for USUM. Normal marts and TM shop counts stay intact; oversized requests and unverified layouts warn and fall back safely.
