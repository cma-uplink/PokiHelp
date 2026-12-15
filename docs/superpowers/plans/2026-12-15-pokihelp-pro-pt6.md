# PT6: Showdown replay parser and review screen (plan)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-pro-tools-design.md` 2.3, 5.6, 5.9, 6.9, 8.7, 10, 11.

## Files (PT6 owns `core/domain/replay/*` except `ReplayLink.kt`, and `feature/replay/*`)
- `core/domain/replay/ReplayParser.kt`: spec 6.9 types, `parseReplay(json, data, mySide)`, `parseReplayLog(log, meta, data)`,
  `parsePackedTeam`. Validates everything (the JSON comes from the network): id must pass `replayIdOf`, names cleaned and
  capped, only ids found in the game data are kept, line and size caps. Turn text, key moments (KO, crit, miss, big hits,
  Mega, field, Protect blocks, turning point, result) and speed facts (same priority for every possible ability, no Trick
  Room, nothing that changed Speed earlier that turn).
- `core/domain/replay/ReplayInsights.kt`: "Likely rest" beliefs (`BattleEngine.inference` + seen facts; `Order` facts only
  with a linked team) and `replayMatchRecord` (source REPLAY).
- `feature/replay/ReplayFetch.kt`: `fetchReplay(http, id)`: GET `replayJsonUrl(id)`, no redirects, 2 MB cap, 20 s call
  timeout, cancellable.
- `feature/replay/ReplayViewModel.kt`, `feature/replay/ReplayScreen.kt`: input card, Loading / Problem / Result, "You were"
  chips, "Link my team", tabs, "Save to match log" (`RANKED_READY`) through `MatchLogStore`.

## Tests
- Hand-written fixture `app/src/test/resources/replay/synthetic_doubles.json` (made-up battle, names "Alice" / "Bob").
- Parser: teams, brought, leads, turns, KOs, Mega, items, abilities, win, spread text, packed teams, moments with the turning
  point, speed facts without priority or Trick Room, not-Champions, hostile input, 300-turn timing (thread CPU time).
- Insights: beliefs keep seen facts; match record fields. Fetch: URL, caps and status mapping against a local server.

## Order
Parser + tests, insights + tests, fetch, VM, screen, flag flip last.
