# PokiHelp: offline Pokémon pictures

## Why

Everything in PokiHelp already works offline except Pokémon pictures. Game data ships in the APK (`assets/champions.json`) and updates are saved on the phone. Calcs, teams, favourites and settings live in DataStore, and all pixel art, icons, fonts and sounds are drawn or synthesised in code. Pokémon pictures, however, load from Pokémon Showdown at run time (`core/domain/Sprites.kt`). Offline, a picture that is not in Coil's evictable cache shows only the grey silhouette.

The user chose: download **every** picture automatically, meaning the small pixel picture and the big picture, normal and shiny, for every species. Downloads run on Wi-Fi only, with no new library. Pictures are not bundled in the APK, so the app does not redistribute Pokémon art. Each phone fetches its own copy from Showdown, as it does today.

## Binding rules

- No new dependency (WorkManager was offered and declined).
- Visual change only for the picture slots: no screen changes layout or look. Pixel pictures keep whole-number scaling with `FilterQuality.None`.
- Downloads run only while the app is in the foreground, and automatically only on an unmetered (Wi-Fi-like) network. The "Download now" button may use any network.
- Be polite to Showdown: at most 2 requests at a time, a generic user agent, and no retry storms.
- Never share the user's details in requests.
- Accessibility rules stay: the new Settings row has a 48dp touch target, body text ≥ 14sp, and status shown as an icon plus a word.
- Professional and compact: the Settings row fits at 320dp/font 1.3 without mid-word breaks or truncation.

## 1. Picture store

- `SpriteStore` keeps files under the app's own `noBackupFilesDir/sprites/<set>/<spriteId>.png`. `<set>` is one of `gen5`, `gen5-shiny`, `home` and `home-shiny`, matching the Showdown folder names already used in `Sprites.kt`.
- `noBackupFilesDir` is never cleared by the system (unlike `cacheDir`), and Auto Backup skips it: about 58 MB of pictures in `filesDir` would push the app past the 25 MB backup quota and stop the user's teams and settings from being backed up.
- Writes go to `<name>.png.part` and are renamed only after the whole body has been received. A `.part` file is never treated as saved; leftovers are deleted on the next pass.
- A small `missing.txt` per set records ids that returned HTTP 404 (for example, new Champions forms with no gen5 art), so they are not requested again. Any other error (timeout, no network, 5xx) is not recorded and is retried on a later pass.

## 2. Loading pictures

- Every sprite URL built by `Sprites.home` and `Sprites.gen5` resolves to the local file first, through a Coil `Mapper` registered on the app's `ImageLoader`. If the file is saved, Coil loads it from disk. If not, it loads from the network exactly as today.
- `SpriteSlot`'s existing fallbacks stay: a failed gen5 picture falls back to the big HOME picture, and both fall back to the silhouette. In addition, when the big HOME picture is missing and its gen5 pixel picture is saved, the slot shows the saved gen5 picture at its whole-number scale instead of the silhouette.
- The `Sprites.isGen5Missing` in-memory set is seeded from the gen5 `missing.txt` files at startup.

## 3. Background download

- `SpriteDownloader` builds the wanted list from the current `GameData`: every species' `spriteId` × the four sets, without duplicates and minus ids already saved or recorded as missing.
- It runs from `MainActivity` while the activity is at least STARTED (`repeatOnLifecycle`). It stops when the app goes to the background and resumes on the next start. A lock in the downloader keeps runs from overlapping when the activity is recreated.
- Automatic runs need an unmetered network with internet (`NET_CAPABILITY_NOT_METERED` and `NET_CAPABILITY_INTERNET`; not VALIDATED, which emulators never report). If the network becomes metered or drops, it stops quietly. A change of the default network (for example, joining Wi-Fi) starts a new run, so a blocked or stopped run does not wait for the next app start.
- Downloads run 2 at a time over the app's existing `OkHttpClient`. Order: gen5 normal, gen5 shiny, home normal, home shiny, so the small pixel set is complete first.
- When a data update adds species, the next run downloads their pictures.
- A run started from "Download now" ignores the unmetered rule for that run only.
- Progress is a `StateFlow<SpriteProgress>(saved: Int, total: Int, bytes: Long, running: Boolean)`.

## 4. Settings

New row under the existing switches:

- Title "Offline pictures". Subtitle: "612 of 1580 saved · 31 MB", "Downloading · 612 of 1580", or "All saved · 58 MB" with a check icon. Pictures recorded as missing count as done.
- A "Download now" button, shown only when not all pictures are saved and no run is going.
- Each piece of status text is a word, never colour alone.

## 5. Testing

Unit tests (JVM, with fakes for the fetcher and network check):
- Wanted list: four sets per species, no duplicates, skips saved and missing ids.
- Store: lookup finds saved files only, a `.part` file is never "saved", and a 404 is recorded as missing while other errors are not.
- Mapper: a sprite URL maps to the local file only when it is saved, and other URLs are untouched.
- Downloader: respects the unmetered rule (automatic runs) and the override (Download now), keeps at most 2 in flight, stops on cancellation, and counts progress correctly.
- Settings view model: status strings for each state.

On the emulator (cma_16 only):
- Fresh install on Wi-Fi: the download finishes and Settings shows "All saved".
- Turn on airplane mode, force-stop and reopen: Home, Dex list (scroll it), Calc, Teams and Pokémon detail (normal and shiny, Mega) all show pictures.
- Background the app mid-download and reopen: it resumes without duplicates.
- Check at 411dp/font 1.0 and 320dp/font 1.3, light and dark. No FATAL or ANR.

## Out of scope

Animated pictures (unused), a button to delete saved pictures, downloads after the app is closed, and bundling pictures in the APK.
