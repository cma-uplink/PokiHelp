# Battle tracker: screen redesign plan

UI only. The session, replay, engine use and storage stay as they are.

1. `TrackerLayout.kt`: sizes plus pure fit rules (log bar tiles, matchup cell, tile name). Tests measure the real fonts.
2. Battle: one 48dp row (turn, field, help), a grid of four tiles (theirs on top), a 2 x 2 matchup grid, then turn ideas and End game.
   Tapping a tile opens that Pokémon's sheet (HP, status, stages, Mega, item, every guess); tapping a matchup opens its numbers.
3. Log bar: one row of equal tiles. What does not fit goes behind "More"; Next and Undo always stay.
4. Preview: one row per opponent (item icon, top guess, "Lead" box), Suggested as sprites, a Bring / Lead table, Start battle in a fixed bar.
5. Source: one short button per screen that opens the details.
6. Words: no guess contradicts its percent.
