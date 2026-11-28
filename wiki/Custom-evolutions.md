# Custom evolutions

- **Change or add an evolution:** choose the Pokemon it evolves from, the one it becomes, and how (level, stone, trade, friendship, a move, time of day and the other methods the game supports), with its detail (level, item, move or species).
- **Remove an evolution.**
- **Fully evolved by level:** every level evolution above a level you choose (15 to 100) is brought down to it, and middle stages to 75% of it. It works on its own, without ticking Make Evolutions Easier, and replaces that option's own level when both are on. Command line: `--fully-evolved-by-level <n>`. Make Evolutions Easier separately replaces weather, time, location, party, move, affection and other special requirements with a level or a distinct stone where possible. Its old level slider is hidden in the web interface; the fully evolved setting controls the level ceiling.
- **Lower evolution levels:** every level evolution at or above a level you choose is lowered by a percentage. The evolutions you set yourself are never lowered.

## Safety checks

The program refuses an edit, and says why in the log, when:

- another evolution of the same Pokemon already uses the same trigger (two stones the same, two level evolutions, and so on; day and night versions, and male and female versions, do not overlap);
- it would create a loop (a Pokemon that evolves back into its own ancestor);
- the Pokemon already evolves from something else (remove that evolution first);
- the game cannot store that many evolutions for one Pokemon (5, 7, 7, 8 and 8 in Generation 3, 4, 5, 6 and 7) or that method;
- the item or move does not exist in the game.

Generation 1 and 2 can only change the level of an existing level evolution.

### Stone-evolution level-up moves

The **New random moves at pre-evolution levels** option preserves the stone evolution's existing moves and fills missing post-start learning levels using new random moves. For example, if its pre-evolution learns three moves at levels 34, 40 and 47, the evolution gets new moves at those levels, excluding its own and its pre-evolutions' existing moves from the draw. Starting/evolution moves stay unchanged. Separate trainer learnsets receive independent draws using the same legal move pool. Metronome-only mode takes priority. Writes that exceed ROM storage are rolled back and retried with fewer species; exhausted move pools warn and skip affected slots. CLI: `--stone-evolution-learnsets`.

Checked by saved-ROM readback on the available Gen 2-7 cartridges, including physical 3DS patch archives. Gen 1 has no cartridge proof yet.
