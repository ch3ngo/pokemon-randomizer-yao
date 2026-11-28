# Move modifier

Choose a move in the Moves section and edit the fields the loaded game can store: power, accuracy, PP, type and supported effect data. Invalid values are repaired or skipped with a warning. The CLI equivalent is `--move-edit <move>:<field>=<value>,...`. Individual edits run after whole-move randomization.

## PP by group

Two independent optional controls set the base PP of recovery and strong boosting moves. A value of zero disables the corresponding option; enabled values range from 1 to 63. PP Ups still work normally. An individual move's explicit PP edit takes priority over either group control.

- Recovery includes direct, delayed and conditional self-recovery, including Rest. Draining attacks, team healing and sacrifice moves are excluded.
- Strong boosting includes status moves that raise the user by at least two stat stages in total, including mixed boosts, plus Belly Drum and Acupressure. Damaging moves with incidental boosts are excluded.

CLI: `--healing-pp <n>` and `--boosting-pp <n>`. These settings are stored in the YAO extension, in readable presets, and in settings strings. Final PP appears in the game's move screen and the guide. Older generations retain their native effect and PP rules.
