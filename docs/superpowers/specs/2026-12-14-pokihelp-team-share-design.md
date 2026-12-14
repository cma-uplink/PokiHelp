# PokiHelp release C: team share (image card and QR)

Two ways to hand a team to a friend, both offline and with no new library except the approved ML Kit code scanner.

## 1. Share as image

**Where.** Team editor, under "Copy as Showdown text": a "Share as image" button. Disabled-by-message when the team has no Pokémon ("Add a Pokémon first").

**What happens.** The card renders off the main thread (Dispatchers.Default) into an `android.graphics.Bitmap`, 1080 px wide, height from the layout. A bottom sheet shows the preview (scaled to fit the sheet) with "Share" and "Close". Share writes `cacheDir/shared/team-card.png` and opens the system share sheet through a `FileProvider` (`${applicationId}.share`, `res/xml/share_paths.xml`, cache-path `shared/` only). `androidx.core` is already on the classpath through activity-compose, so no new dependency.

**Card.** Cream page (#FBF6EA) with a 6 px ink border and stepped corners (whole-pixel rects, no rounding, no blur):
- Gold header band with the team name in Departure Mono (the app's pixel font), wrapped by words.
- Up to six panels in two columns, filled slots only, in slot order. Each panel: type-tinted sprite tile (gen5 96 px sprite drawn at 2x, nearest neighbour), name, item icon (`ItemIcons.forItem`, 32 grid at 2x) and item name, ability, nature, then up to four moves. Lines wrap by words; a row of panels is as tall as its taller panel.
- Footer: "Made with PokiHelp".

**Sprites.** Loaded through the app's Coil loader at original size, software bitmap: saved offline files come first (`SpriteFileMapper`), then Coil's disk cache, then the network. Gen5 missing -> HOME picture scaled to fit (smooth, it is not pixel art) -> silhouette (`SpriteSlotArt.silhouette` at 6x). A failed picture never fails the card.

**Testable on the JVM.** `cardLayout()` is pure Kotlin: given the team summary and the font's advance width it returns every rect and text line. Tests check wrapping, column placement, row heights, total height, whole-number sprite and icon scales and that empty slots are skipped. Vector art is rasterised by walking the `PixelArt.grid` rect runs (same as the test helper `ArtRaster`).

## 2. QR share

**Show QR.** Team editor button "Show QR" opens a sheet with the team's QR code drawn by our own encoder: whole device pixels per module, white background, 4-module quiet zone, dark ink modules. Text under it: "Turn your screen brightness up if it won't scan." Content description: "QR code for <team name>".

**Encoder** (`core/qr/QrCode.kt`, our own code): byte mode, ECC level M, versions 1-40 (smallest that fits), Reed-Solomon over GF(256) with polynomial 0x11D, block interleaving per the ISO 18004 tables, all 8 masks scored with the four spec penalty rules, lowest wins; BCH format info (with the 0x5412 mask) and version info (v7+).

**Payload.** `PKH1:` + base64url (no padding) of raw-Deflate (`java.util.zip`, best compression) of UTF-8 text `=== [] <name> ===` + newline + `formatShowdownTeam(team)`. The `[]` makes the existing parser take the whole name even when it holds a `]`. Scanning accepts `PKH1:` codes and plain Showdown text. Inflating is capped at 64 KB (a hostile code can't blow up memory); a bad code reads as "not a team".

**Scan QR.** Teams screen button "Scan QR" next to "Paste team". It uses `GmsBarcodeScanning` (Play services code scanner, no camera permission, QR only). The text is decoded, parsed with `parseShowdownTeam`, and an import preview sheet shows the team name, the Pokémon (sprite + name) and the import notes, with "Import" and "Cancel". Import saves it as a new team and opens it. Messages:
- Scanner missing or failing (no Play services, module not downloadable): "Scanning needs Google Play services, which isn't available here. Paste the team as text instead."
- Not a team: "That QR code isn't a team."
- Cancel: nothing.

## Tests

- QR: format bits against the spec table (all 32), version info for v7 and v40, RS codewords for the known "HELLO WORLD" 1-M vector, data codeword capacity per version, finder/timing/dark-module structure, mask penalty choice, and full known symbols compared module by module with a reference encoder's output.
- Payload: round trip of a real six-Pokémon team, plain-text fallback, junk and oversized input rejected, size check (a full team fits version 20 or below).
- Card layout: as above.

## Out of scope

Shiny sprites on the card, light/dark card variants, saving the image to the gallery, sharing several teams in one code, alphanumeric/kanji modes.
