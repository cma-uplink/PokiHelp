# Live ladder data and legal pages

**Date:** 2026-12-21
**Status:** approved 2026-12-21. The owner chose option A (live data), the wider disclaimer, a rights-holder contact line and simple Terms and Privacy pages, as its own small plan after the licensing work. Posture B is confirmed. "Pokémon" stays out of the app name, and "for Pokémon Champions (unofficial)" is used only as a description.

## Intent

The meta screens show the current regulation within a day, not a month later. The app also tells people plainly what it does with their data and on what terms they use it. This is the same freshness the leading fan tools have, with a cleaner legal posture.

## What exists today

- **Ladder usage:** `usage.json`, built monthly by `data-pipeline` from Smogon stats. It is bundled in assets and updated through `MetaRepository` from the app's own data host. It lags a month, so Home shows "Usage from Reg M-C. Pokémon new in Reg M-D have no numbers yet."
- **Tournaments:** `tournaments.json` from Limitless, through the same path.
- **No Terms or Privacy page.** Settings has a short fan-made notice.

## The source

- Pokémon Champions Battle Data (https://championsbattledata.com) is a fan project.
  - Ladder usage is rebuilt daily for Regulation M-D, Singles and Doubles.
  - Per Pokémon it has usage, moves, items, abilities, teammates, natures and stat spreads.
  - It serves a JSON API (`/api/rankings`, `/api/pokemon/:name`, `/api/battle/:format/:name`, `/api/metadata/:name`). Names are Showdown IDs.
- Its API rules (https://championsbattledata.com/api-rules/):
  - allow personal, community, nonprofit and commercial projects;
  - require attribution for public use;
  - allow caching;
  - forbid redistributing the data as a standalone product, a competing public API or dump, a permanent mirror, or passing it off as ours;
  - may limit excessive load.

## Decisions

1. **Fetch from the phone.** The app fetches from the API directly and caches on the device. The data is never republished through our own data host or GitHub, which is the "dump/mirror" line.
2. **Smogon stays the fallback.** The current `usage.json` path stays unchanged and is used whenever the live data is missing, stale (older than 7 days) or fails validation. Limitless stays for tournaments.
3. **Attribution, verbatim:** "Battle data provided by Pokémon Champions Battle Data", linked to https://championsbattledata.com/. It appears in the source line under live data (through `DataSourceLine`) and on the Credits screen.
4. **Polite load:**
   - At most one rankings fetch per format per day.
   - Per-Pokémon details are fetched only when needed (a Pokémon's page, threat lists, the calc meta set) and cached for 24h.
   - At most 4 requests at a time.
   - Back off exponentially after failures, with no retries inside the same hour.
   - No fetching in the background.
   - Requests carry OkHttp's default user agent and no personal data.
5. **One model:** the live data is mapped into the existing `UsageFormat` and `UsageMon` shape, so every screen keeps working unchanged. Fields the API lacks (for example the trend history or lead share) stay empty, and the screens already handle empty.
6. **Terms and Privacy pages:**
   - They are in-app screens under Settings → About.
   - The same text lives in the repo as `docs/legal/TERMS.md` and `docs/legal/PRIVACY.md`, so a public URL exists for GitHub and a future Play listing.
   - The contact for questions and takedown requests is the GitHub issues page (https://github.com/cma-uplink/PokiHelp/issues/new). No personal email is published.

## Privacy page must say (facts from the code)

- **No accounts, no analytics, no ads, no tracking.** Teams, notes, owned Pokémon, settings and battle logs stay on the device. Backups are files the user saves themselves.
- **Network requests**, each to a named host, sending no personal data. Each host sees the phone's IP address, as any web request does:
  - the app's data and update host on GitHub, for game data and update checks;
  - Pokémon Showdown, for sprites and for replays the user pastes;
  - Pokémon Champions Battle Data, for ladder usage;
  - Limitless, through our data files only, never from the phone;
  - pokepast.es, only when the user opens a link.
- **The QR scanner** runs through Google Play services' on-device code scanner and needs no camera permission.
- **Public tournament data:** it shows player display names as published by tournament organizers. Correction or removal requests go through the contact.
- **Children:** the app is not directed at children under 13 and collects nothing from anyone.
- **Changes** to the policy are dated, and the date shows on the screen.

## Terms page must say

- The app is free and unofficial, provided as is, with no warranty.
- It includes the non-affiliation disclaimer from the licensing spec. That disclaimer now also names Pokémon Showdown, Smogon, Limitless, Pokémon Champions Battle Data and tournament organizers.
- Data can be wrong or late. It is not a guarantee of in-game results.
- Third-party content (names, sprites, data) belongs to its owners. Rights holders can ask for removal through the contact, and the app responds promptly.
- Users must not use the app to break the game's or other services' rules.
- Governing terms are kept simple, with no jurisdiction claims the owner hasn't chosen.

## Goals, non-goals, anti-goals

- **Goal:** meta screens show "Reg M-D · updated <date>" from live data.
- **Goal:** both pages are readable in-app and on GitHub.
- **Non-goal:** accounts, sync and ads. Monetization comes last.
- **Non-goal:** legal review. These pages are plain-language drafts, and the owner should have them checked before a Play launch.
- **Anti-goal:** the app hammering their API. Load limits are enforced in code and tested.
- **Anti-goal:** any screen breaking when the API changes shape. Validation rejects the response and Smogon takes over.

## Left to the builder

- The exact API field mapping, after reading `/api_guide` and recording real responses as test fixtures.
- Where the cache lives, using the existing atomic-write pattern in `MetaRepository`.
- The layout of the legal screens, using existing components.
