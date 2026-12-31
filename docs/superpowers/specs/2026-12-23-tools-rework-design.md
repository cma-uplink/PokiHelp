# Tools rework: Vs the meta, Replay review, Find by matchup (0.19)

Approved by the owner on 2026-12-23 ("go with your picks"). This is a short design: what the owner saw, why it fails, and what to build.

## Why

The owner tried three tools on 0.16 and couldn't use them:
- **Vs the meta** was stuck on Garchomp with only Earthquake.
- **Replay review** read a 2015 Gen 6 battle as text. The owner expected video, and wondered whether a Showdown tool belongs in a Champions app.
- **Find by matchup** opened empty with no guidance, and the owner's Pokémon didn't show.

Success means each tool explains itself in one line, is never empty or stuck, and works from the person's own Pokémon.

## What exists today (recon, nr-int @ 39dc1c99)

**Vs the meta** (feature/prep/MassCalcScreen.kt):
- Opened from the Calc's Pro tools, it takes the last calc (`prepSetFromCalc`, PrepUi.kt:41-51).
- `sideToSlot` keeps only that calc's one move (PrepLogic.kt:96-103).
- `SetHeader(..., onChange = null)` hides the Change button (MassCalcScreen.kt:121; the button exists at PrepUi.kt:73).
- From a team slot it uses that member's damaging moves (`slotMoves`, PrepLogic.kt:47).

**Replay review** (feature/replay, core/domain/replay):
- It fetches `https://replay.pokemonshowdown.com/<id>.json`. The host is locked, redirects are off, and there is a 2 MB cap.
- It parses the log into Key moments, Turns, Their sets and Speed.
- `notChampions = !formatId.startsWith("gen9champions")` drives only a warning badge.
- There is no browser link and no animation.

**Find by matchup** (feature/teams/weakness/MatchFinderScreen.kt, MatchFinderLogic.kt):
- It shows the sentence "Show Pokémon that [resist] [types]", then "Pick one or more types to see matches" with no body.
- "Owned" means the My Pokémon collection only (`container.collection.state.ids`), not team members.

## Approaches considered

| Tool | Picked | Not picked |
|---|---|---|
| Vs the meta | Fix in place | Fold into the Calc as a tab: harder to find |
| Replay review | Keep, Champions-only, with a Watch replay link | Remove: loses set and speed reading. Own animated player: far too big |
| Find by matchup | Start from a troublesome Pokémon | Merge into Counters: bigger change |

## Design

### 1. Vs the meta
- **Explainer** under the title: "How your Pokémon does against today's top 20."
- **Change:** the header's Change button is always shown. It opens the existing Pokémon picker, with two sources:
  - "From your teams", listing every saved team member;
  - any Pokémon via search.
- **Starting set:**
  - A team member brings its own set.
  - Any other Pokémon starts from the most-used live set (Champions Battle Data), with Smogon as the whole-set fallback. The source and date are shown, as elsewhere.
  - From the Calc, the starting Pokémon is the calc's attacker, with the full live set rather than only the calc's one move.
- **Moves:** the set's damaging moves show as one row of toggle chips, all on by default, in one font face.
  - For "My hits", each threat row shows the best enabled move: the highest max damage percentage.
  - The row also names that move.
  - At least one move must stay on.
  - Status moves are not listed.
- Everything else stays: My/Their hits, Top 10/20/30, the spreads toggle, Intimidate, and opening a row in the calc.
- The note "Open from a team slot to use all four moves." is removed.

### 2. Replay review
- **Champions-only:** if the replay's format id doesn't start with `gen9champions`, show a clear card instead of the review: "This replay isn't a Pokémon Champions battle. Replay review reads Champions battles from Pokémon Showdown." Offer Watch replay (below), and don't parse or save.
- **Watch replay:** a button on every loaded replay opens `https://replay.pokemonshowdown.com/<id>` with ACTION_VIEW (browser or Showdown app). The id is the already-validated one, so this is only a link. No WebView and no library.
- **Explainer** in the input card: "Paste a Pokémon Showdown replay link from a Champions battle. Wardeko lists the key moments, their likely sets and speed. Watch replay opens the animated battle."
- The help sheet (the ? button) is updated to match.

### 3. Find by matchup
- **Start:** the screen opens with the question "Which Pokémon gives you trouble?" and a Pokémon picker field.
- **Suggestions:** below the picker is one row of tap-in chips for today's top 6 threats from the live ranking, with the source and date in the existing credit line. With no live data, it uses the Smogon top 6, named as such. The screen is never empty.
- **Picking a Pokémon** sets the mode to "resist" and fills in the attack types:
  - its own types (STAB);
  - the types of its most-used damaging moves in live data, up to 4 moves.
  The filled types show as removable chips, with a line naming the source: "From <Pokémon>'s types and most-used moves (Battle data …)".
- **Results** follow the existing logic and grouping, with an "Owned" section on top headed "From your teams". It includes saved team members as well as the My Pokémon collection, deduplicated. "Owned first" stays a toggle, on by default.
- **Advanced:** "Pick types instead" expands the existing sentence ("Show Pokémon that [resist/are weak to/…] [types]") for manual type picking. Opening from the Dex "By matchup" action keeps today's behaviour: types are prefilled and the advanced view is open.
- The empty state, when no Pokémon or types are picked, gets a body: "Pick a Pokémon above, or tap one of today's top threats."

## Constraints (unchanged project rules)
- Live Champions data drives usage. Smogon is only a whole-list fallback. Every surface names its source and date, with the exact credit "Battle data provided by Pokémon Champions Battle Data".
- Text: one line, shrink to a floor (FitText / OneLineText), then ellipsis. Never wrap mid-word. Sentences may wrap at word breaks.
- One font face per chip row, segment or tab row; Inter wins. 48 dp targets. Fits at 360 dp × 1.3. One gold action per screen state.
- No new libraries. Downloaded data is untrusted.

## Left to the builder
The exact picker component (reuse the existing ones), chip styling, and how the move-best selection is threaded through PrepLogic. Every pure piece gets a JVM unit test:
- best enabled move;
- format gate;
- attack types from a Pokémon;
- owned = teams ∪ collection.
