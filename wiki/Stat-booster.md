# Pokemon modifier and automatic stat boosts

The Pokemon modifier in the web interface edits one Pokemon's base stats and types. Quick mode scales its stats by a percentage, including reductions. Fine-tune mode sets individual stats within the loaded game's limits. Empty type fields keep the current type; "No second type" removes the secondary type. Types absent from the game are skipped with a warning.

Where the game has Mega Evolutions, their forms appear separately in the picker. Editing a base form does not automatically edit its Mega forms. Alternate forms retain separate internal IDs in saved presets.

Automatic stat boosts are separate: fully evolved Pokemon below a chosen base stat total can be raised to that floor, or boosted proportionally. Automatic boosts do not lower stats. Manual edits run after automatic boosts and take priority.

CLI: `--stat-edit` and `--type-edit`. The log and guide show the final data.
