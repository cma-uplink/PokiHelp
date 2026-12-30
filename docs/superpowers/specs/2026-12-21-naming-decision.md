# Naming decision

**Date:** 2026-12-21
**Decided by:** the owner, from the round-2 name and mascot concepts.

```
APP_NAME=OneO
MASCOT_NAME=Fourteen
MASCOT_CONCEPT=jushi
ICON_CONCEPT=lantern-glow
```

- **App name:** Wardeko (ワーデコ, war-DEH-ko). It comes from "ward" (to keep watch over) plus -ko, and means "the little sentinel": a lantern-carrying lookout who guards your team.
- **Mascot:** the hooded lantern scout, drawn as `@mascot wick` in `docs/brand/src/mascots.txt`, with four poses: idle, happy, error and thinking/scouting.
  - Its lantern colour carries state: gold is ready, cream-white is a good result or scanning, pink is a problem.
  - It is called Wardeko in the app. "Wick" is only the internal art id: as a user-facing name it echoes Litwick and John Wick.
- **Icon:** Lantern glow, drawn as `@icon lantern-glow` in `docs/brand/src/icons.txt`. It is a chunky lantern with a flame on teal glow rings, and has bg, fg and mono layers.
- **Nickname rules:**
  - "Ward" is fine.
  - Never use "Deko", which sounds like Deku from My Hero Academia.
- **Description line** for the store and the README: "for Pokémon Champions (unofficial)". The app name itself never contains Pokémon, Poké or Poke.
- **Design guard:** the lantern stays a hand lantern, never a candle, wick or chandelier shape (the Litwick line), never an anglerfish lure, and never a glowing tail.
- **Clearance status:** a web sweep only (GREEN; .com, .app and GitHub were free on 2026-12-21). It is not a registry search. A trademark search by a professional is required before a Play launch.
- **Backup name:** Todabi.
- **Also rename:** `docs/legal/` and `app/src/main/assets/legal/` say "Bitto" and must change too.

## Mascot update (2026-12-26)

The owner replaced the lantern scout with **Jushi**: a hooded shield guardian in white, grey, gold and army green, with a shield on its back and a gold "14" on the chest. The app name stays Wardeko and the Lantern glow icon is unchanged. Jushi is a 32 x 32 pixel grid (`app/src/main/java/app/pokihelp/core/designsystem/art/JushiSprite.kt`) drawn at whole scales only. The gold 14 carries the mood: bright when glad, dim when asleep or offline, red on an error. The lantern notes above apply to the icon only.

## New name, icon and mascot (2026-12-30)

- **App name:** the owner chose **OneO** (say "one-oh"). It stands for the 1 and the 0 in the mascot's eyes; 10 is also binary for 2, as in Doubles. It replaces Wardeko in everything a user sees.
- **Mascot:** **Fourteen**, a knight with a 1 and a 0 for eyes and a 14 on the shield (`tools/mascot/knight.py`). It replaces Jushi.
- **Icon:** a pixel shield with the 14 and two crossed swords over rows of 1s and 0s (`CrestIcon.kt`). It replaces the Data orb.
- **Unchanged on purpose:** the package id `app.pokihelp`, the repository name, the backup format, the widget links (`wardeko://`), the audio repository and the internal class names. Changing them would break updates, backups or placed widgets.
- **Clearance status:** one web search on 2026-12-30 found no app, game or company with the exact name. It is not a registry search. A professional trademark search is still required before a Play launch.
