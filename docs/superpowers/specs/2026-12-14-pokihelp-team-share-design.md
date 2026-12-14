# PokiHelp release C: team share (image card and QR)

Two ways to hand a team to a friend, both offline and with no new library except the approved ML Kit code scanner.

## 1. Share as image

**Where.** Team editor, in the export row after "Copy as Showdown text" and "Share as text": a "Share as image" button. Disabled-by-message when the team has no Pokémon ("Add a Pokémon first").

**What happens.** The card renders off the main thread (Dispatchers.Default) into an `android.graphics.Bitmap`, 1080 px wide, height from the layout. A bottom sheet shows the preview with "Share" and "Close". The preview is scaled smoothly to fit the sheet (whole-number scaling can't fit every sheet width); the shared PNG itself stays pixel-exact. Share writes a new uniquely named `cacheDir/shared/team-card-*.png` (files older than an hour, or beyond the newest three, are deleted first) and opens the system share sheet through a `FileProvider` (`${applicationId}.share`, paths in the provider's `android.support.FILE_PROVIDER_PATHS` meta-data, `res/xml/share_paths.xml`, cache-path `shared/` only). Any failure (write, provider, no app, out of memory) shows "Couldn't share the picture. Try again." `androidx.core` is already on the classpath through activity-compose, so no new dependency.

**Card.** Cream page (#FBF6EA) with a 6 px ink border and stepped corners (whole-pixel rects, no rounding, no blur):
- Gold header band with the team name in Departure Mono (the app's pixel font), wrapped by words, at most two lines (the second ends in "…" when cut).
- One full-width panel per filled slot, stacked in slot order. Each panel: type-tinted sprite tile (gen5 96 px sprite drawn at 2x, nearest neighbour) on the left; name, item icon (`ItemIcons.forItem`, 32 grid at 2x) and item name (no icon when there is no item), ability and nature in the middle column; up to four moves in the right column. A panel is as tall as its tallest column.
- Text wraps by its measured width (`Paint.measureText`, so CJK, emoji and fallback glyphs fit); a word too wide breaks after a hyphen, else between grapheme clusters.
- Footer: "Made with PokiHelp".

**Sprites.** Loaded in parallel, at most 4 s each, through the app's Coil loader at original size, software bitmap: saved offline files come first (`SpriteFileMapper`), then Coil's disk cache, then the network. Gen5 missing -> HOME picture scaled to fit (smooth, it is not pixel art) -> silhouette (`SpriteSlotArt.silhouette` at 6x). A failed picture never fails the card.

**Testable on the JVM.** `cardLayout()` is pure Kotlin: given the team summary and a text-measure function it returns every rect and text line. Tests check wrapping, column placement, row heights, total height, whole-number sprite and icon scales and that empty slots are skipped. Vector art is rasterised by walking the `PixelArt.grid` rect runs (same as the test helper `ArtRaster`).

## 2. QR share

**Show QR.** Team editor button "Show QR" opens a sheet with the team's QR code drawn by our own encoder, at most `min(width, 60% of the sheet height, 420dp)` with the sheet scrolling so Close is always reachable: whole device pixels per module, white background, 4-module quiet zone, dark ink modules. Text under it: "Turn your screen brightness up if it won't scan." Content description: "QR code for <team name>".

**Encoder** (`core/qr/QrCode.kt`, our own code): byte mode, ECC level M, versions 1-40 (smallest that fits), Reed-Solomon over GF(256) with polynomial 0x11D, block interleaving per the ISO 18004 tables, all 8 masks scored with the four spec penalty rules, lowest wins; BCH format info (with the 0x5412 mask) and version info (v7+).

**Payload.** `PKH1:` + base64url (no padding) of raw-Deflate (`java.util.zip`, best compression) of UTF-8 text `=== [] <name> ===` + newline + `formatShowdownTeam(team)`. The `[]` makes the existing parser take the whole name even when it holds a `]`. Scanning accepts `PKH1:` codes and plain Showdown text. Inflating is capped at 64 KB (a hostile code can't blow up memory); a bad code reads as "not a team".

**Scan QR.** Teams screen button "Scan QR" next to "Paste team". It uses `GmsBarcodeScanning` (Play services code scanner, no camera permission, QR only; `com.google.mlkit.vision.DEPENDENCIES=barcode_ui` in the manifest). The scanned text goes into the app-wide `container.incoming` flow, the same one shared texts and pokepast.es links use, so `IncomingTeamHost` shows one preview for all of them (team name, Pokémon, notes, Import / Cancel, a failed save keeps the sheet open) and the result survives a rotation mid-scan. `classifyIncoming` unpacks a `PKH1:` code once, then treats it like any team text. Messages:
- Play services out of date or disabled: its own resolution dialog. Missing for good, or the scanner fails: "Scanning needs Google Play services, which isn't available here. Paste the team as text instead."
- Scanner module still downloading: "The scanner is still downloading. Try again in a minute." (and the download is requested).
- Not a team: the shared preview's one wording, "This isn't a team. Use a team's Showdown text, a PokiHelp QR code or a pokepast.es link."
- Cancel: nothing.

## Tests

- QR: format bits against the spec table (all 32), version info for v7 and v40, RS codewords for the known "HELLO WORLD" 1-M vector, data codeword capacity per version, finder/timing/dark-module structure, mask penalty choice, and full known symbols compared module by module with a reference encoder's output.
- Payload: round trip of a real six-Pokémon team, plain-text fallback, junk and oversized input rejected, size check (a full team fits version 20 or below).
- Card layout: as above.

## Out of scope

Shiny sprites on the card, light/dark card variants, saving the image to the gallery, sharing several teams in one code, alphanumeric/kanji modes.
