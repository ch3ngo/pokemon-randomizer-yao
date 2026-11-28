# Shops

## Extra items

Add up to 64 items to every regular Poke Mart, each with a price (for example Rare Candy for 10, Ability Capsule for 5000). They are added after any shop randomization, so they are never shuffled away. Items the game does not have are skipped, and prices are adjusted to what each game can store:

- Generation 1: up to 999999.
- Generation 2 to 4: 1 to 65535.
- Generation 5 to 7: multiples of 10 (a requested 1 becomes 10).

Regular Poke Marts with fixed stock sizes (Generation 6 and 7) put the new items in place of the least important ones, never everyday supplies. Everything that was adjusted or skipped is listed in the log under "Custom shop items".

The original "Add cheap Rare Candies" option still exists and ignores this list.

## What shop randomization changes

Shuffle and Random never touch the regular Poke Marts (the progression shops every town has, and the TM shops) in any generation, so Poke Balls, potions, repels and the rest always stay where they are (rule set on 12/10/2026). Only the special shops are changed: the secondary shops with balls and mail, department store floors, herb, incense, vitamin and X item shops, and similar. Every game has some (Emerald and Omega Ruby have vitamin, herb and X item shops, FireRed has the Celadon Department Store floors, Platinum and SoulSilver have the department stores and the secondary shops). The "guarantee evolution items / X items" options place those items in those special shops, as many as fit.

## Protected items

You can also pick items that keep their original slots when the special shops are randomized or shuffled. Any item can be added.

## Mail exclusion

Automatic random item pools exclude mail in every supported generation, regardless of the "ban bad items" setting. Shuffling field items or special shops replaces mail with an eligible non-TM item. Berries remain eligible. This does not remove mail from untouched game data or override an explicitly selected custom/protected item.


## Number of items in secondary shops

The stock-size option applies to the special shops randomized by Random: market stalls such as Slateport's incense and vitamin sellers, secondary Pokemon Center sellers and department-store floors. It preserves normal Poke Mart stock sizes and TM shop sizes. The TM item setting remains independent.

Verified Gen 6 and 7 layouts now repack the existing item storage and update the game's count/pointer tables. XY and ORAS support up to 5 items per secondary shop, SM 6 and USUM 7 when all secondary shops use the same count. The interface shows the layout's actual limit; larger imported/CLI requests are reduced with a log note. These limits preserve the original total storage budget and leave native shop instructions unchanged. Unknown layouts keep original sizes instead of guessing table offsets.

Protected items have priority over a requested smaller count. A shop retains enough slots for its protected items; if the combined stock cannot fit, the randomizer falls back to its original sizes and warns. Fixed-size regular marts still replace less important items when custom items are added, so everyday supplies stay protected.
