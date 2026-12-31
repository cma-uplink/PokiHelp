# Ideas from the Wisp Coach study: design

Date: 2026-12-25. Owner picked every idea from the list (1–19) except more languages (20). Self-approved under the owner's
standing rule ("always take the recommendation and finish, including the release").

## Why

Wisp Coach (a web app built on a battle AI) is popular on YouTube. Its hooks are a "make your favourite work" story, one calc against the
whole meta, clear tiers, and shareable results. Its weak points are price, queues, desktop-only use, AI-script errors and doubt
about bot-vs-bot results. We answer with the same kinds of insight, free, instant and offline on the phone, built from real
players' data, with every number checkable in the calc. Research: `scratchpad/research/wisp-research.md`; code map:
`scratchpad/research/wisp-code-map.md`.

## Goals

Ship ideas 1–19 in three releases:

- **0.28.0, calc and building:** 1 damage ruler, 2 survive hint, 3 speed line, 4 Best 6 / Build around controls.
- **0.29.0, team analysis:** 5 Improve my team, 6 win plans, 7 bring 4 against a chosen team, 8 easy/hard tag, 12 tournament library, 17 team codes.
- **0.30.0, meta, sharing and learning:** 9 tier view, 10 rank arrows, 11 sources and counts, 13 rules guide, 14 board, 15 weekly meta card, 16 build-around card, 18 what's new, 19 feedback.

## Non-goals and anti-goals

- **No AI or simulation:** no battle AI, no simulated win rates, no "win %" wording anywhere. Our scores are "team score" or "grade".
- **No new library, account, server or paid gate.** No new network endpoints beyond the data sources we already use.
- **No copying:** never copy Wisp's design, names, text or chart look. Never name or quote pros or other sites' authors.
- **No other languages yet.**
- **No made-up numbers.** Every count says where it comes from. Live Battle Data has ranks only, so we never show a usage % or a
  battle count for live data.

## Constraints (project-wide, unchanged)

- **Text:** one line, shrink to a floor, then ellipsis. One font face per row. 48 dp touch targets. Fits 360 dp × 1.3. One gold action per screen state.
- **Layout bans:** never `Row(IntrinsicSize.Min)` around PixelButton or SpriteSlot; never fillMaxHeight in a heightIn(min)-only or scrolling parent.
- **App name:** use `${AppIdentity.APP_NAME}`, never a literal. Keep CRLF in the working tree.
- **Data:** live Champions data drives usage, Smogon is a whole-list fallback, and every surface names its source and date.
  Exact credit where live data shows: "Battle data provided by Pokémon Champions Battle Data".
- **Rules numbers come from `data.rules`** (66 SP, 32 per stat). Contact only via the GitHub issues URL, never an email.
- **Help:** behind one "?" per screen. Compact look: one-row chips with an arrow.

## Design per idea

1. **Damage ruler (Vs meta).** It sits on the Vs meta screen, above the row list. One horizontal line runs from 0% to 100%+, with a
   KO zone past 100%. Each threat is placed as a small sprite at its max % for the chosen side: "What you deal" (myHit) or
   "What you take" (theirHit), switched with a two-way SegmentedControl. Overlapping sprites stack upward. Tapping a sprite scrolls to
   its row. Below it, one line: "KO 3 · 2 hits 9 · 3+ hits 8". It is our own pixel drawing, built with Canvas or a layout of SpriteSlot
   discs, plus a spoken summary.
2. **Survive hint (slot sheet, Stat Points card).** For the most-used threat whose best hit beats this slot now, one line:
   "Survives <Threat>'s <Move> with N more SP" plus an "Apply" text action, which sets the `bulkToSurvive` result. Hidden when nothing
   beats the slot, or when it is impossible ("No spread survives <Move>" only if the threat is in the top 5). It is computed off the
   main thread.
3. **Speed line (slot sheet, Stat Points card).** "Faster than 34 of the top 50, up to <Name> · ties 2". It comes from
   `outspeedShare`; in Trick Room teams it reads "Slower than …" instead.
4. **Best 6 / Build around controls.** In the idle state, one row of compact chips opens a sheet:
   - **"Leave out"**: multi-pick species, goes to `exclude`.
   - **"Must have"**: up to 5, goes to `mustInclude`; not the anchor.
   - **A switch "Skip the 10 most used"**: adds the top-10 usage species, mapped to base forms, to `exclude`. The anchor and
     must-haves are never excluded.

   Each chip shows its count. The choices reset when you leave the screen.
5. **Improve my team (team page menu and Summary).** A new action "Improve team" runs a time-boxed hill-climb, 3 s, cancellable,
   off the main thread. It tries, per slot:
   - a partner swap (fillGaps on the emptied slot),
   - a move/ability/nature/SP rebuild (buildFor),
   - item reassignment.

   It keeps the changes that raise the team score, honours `keep` and locked slots, and never touches the anchor in a "Built around"
   team. The result sheet shows "Team score 69 → 76", then one row per change ("Slot 4: Regigigas → Incineroar", "Arcanine: Life Orb →
   Sitrus Berry") with a one-line reason, a checkbox per change, and one gold "Apply" (Undo works).
6. **Win plans (Summary).** A new section "HOW IT WINS" after "What your team brings". It detects, from members and moves:
   Trick Room, Tailwind, weather or terrain, setup sweeper (SETUP_MOVES), physical wall (bulk + Def), special wall (bulk + SpD), and
   spread pressure. Each plan is one line with names. If 2 or more plans: "Foes need different answers for each." If one: "One plan:
   a team that stops <it> stops you."
7. **Bring 4 against a chosen team.** From a tournament team (idea 12), or from a Meta team row: "Plan against this team" opens the
   existing planner with that team as the opponent (planner?team=&meta=). No new engine.
8. **Easy / hard to play.** A StatusBadge next to the grade: Easy, Medium or Hard. It counts Trick Room or Tailwind timing, weather
   timing, Perish Song, setup moves, Protect reliance, and focus-sash or other one-shot pieces. Tapping it shows the reasons.
9. **Tier view (Meta, Usage tab).** A SegmentedControl "List · Tiers". Tiers come from rank: S top 5, A 6–15, B 16–30, C 31–50,
   D the rest of the shown list. A heading says "Tiers by usage rank". Each tile shows the sprite, the name and the main item from
   the usage file's items when present. Shareable as an image ("Share tiers").
10. **Rank arrows.** On every Usage row: "▲3", "▼2" or "NEW", compared with the oldest snapshot ≥7 days old (`placesMoved`). Hidden
    until there is one. Smogon rows use prevRank.
11. **Sources and counts.** Smogon lists say "From N battles · <month>". Live lists say "Ranks from Pokémon Showdown ladder battles ·
    <date>" plus the credit. A short line in the Meta "?" says the numbers come from real players' battles, not bot games.
12. **Tournament library (Meta, Teams tab).** Upgrade the Teams tab:
    - one row per team: event, placing ("1st"), record (5–1), date, six sprites;
    - filters "With <Pokémon>" and "Without <Pokémon>" (OneRowChips);
    - per team: "Copy to my teams" and "Plan against this team".

    No player names; we don't have them.
13. **Rules guide.** A new screen from All tools: "Rules guide", searchable. Each rule is a short card in our own words with the
    numbers. Under it, "Used by" lists up to 6 meta Pokémon from our data that use the move or ability. Content lives in
    `assets/rules.json`. Sources:
    - SP rules come from `data.rules`.
    - For any number where Champions may differ from the main games (sleep, paralysis, freeze, weather turns), use only a
      sourced value and record the source in a `sources` field of rules.json. If there is no source, leave the rule out.
14. **Board (sandbox).** A new screen from All tools: "Board". It shows two of yours against two foes. Per Pokémon you set: species
    and set (from a team or the most-used set), HP %, stat stages and status. Field: weather, terrain, screens per side, Tailwind
    per side, Trick Room. Output:
    - turn order for all four, from speed plus priority brackets, with ties marked;
    - every damaging move of each Pokémon against each foe, as a % range and KO word.

    It reuses calc functions; there is no AI and no "best move".
15. **Weekly meta card.** In Meta Movers: "Share this week". It renders an image card in our own style with the top 5 risers, top 5
    fallers, up to 3 new entries, the date range and the source credit. It uses the share renderer pattern.
16. **Build-around card.** On a Best 6 result with an anchor: "Share" (secondary). It renders a card with the six sprites, "Built
    around <Name>", the anchor's three strengths, and each partner's top reason.
17. **Team codes.** These already exist (TeamCode, QR sheet, scan). Add a "Copy team code" action next to Share on the team menu if
    it's missing, and a Teams-list "Import" path that accepts a code. Only small gaps; no new library.
18. **What's new.** Bundle CHANGELOG.md into the APK as an asset through a Gradle copy task (no library). After an update, a dot sits
    on a new bell in the Home top bar until it is opened. The sheet shows this version's notes, plus older versions folded.
19. **Feedback.** A "Send feedback" row in Settings → About, and in the what's-new sheet. A sheet with three choices, Problem, Idea and
    Love it, opens the GitHub new-issue URL with a prefilled title prefix and the app version, as ReportProblem does today.

## Approaches considered

- **A, one big release:** fewest gate runs, but a huge diff and risky.
- **B, three releases by area (picked):** each wave runs 3–4 builders in parallel worktrees, then one gate and a release. Lower risk,
  and the owner sees progress.
- **C, ten tiny releases:** too much release overhead.

## Left to the builders

Exact layouts within the rules above, word choices not fixed here, and the internal structure of new pure functions. Every new pure
function gets JVM tests, and every new screen gets a source-scan layout test, as the codebase does.

## Owner follow-up (2026-12-25): smarter Build around / Best 6

The owner saw Best 6 pick Regigigas. Its Slow Start halves Attack and Speed for its first 5 turns on the field, so it's weak unless a
partner removes the ability (Skill Swap, Entrainment and the like). The owner also wants each of the six to offer other Pokémon that could
replace it, so users stay flexible.

### 12. Ability-aware picks (engine)

- A drawback table in a new `core/domain/brain/AbilityDrawbacks.kt`:
  - `slowstart`: Attack and Speed ×0.5 in duels and solo value;
  - `truant`: acts every other turn, power ×0.5 and a strong penalty;
  - `defeatist`: small penalty.
- Enablers on the same team lift the drawback: moves `skillswap`, `entrainment`, `worryseed`, `simplebeam`, `gastroacid`; for
  Slow Start also `roleplay` is not an enabler (it copies, it does not remove), so it is left out.
- `Member` gets `drawback`. TeamScorer applies the penalty when no teammate has an enabler.
- The enabler partner gets the reason "Removes <Name>'s Slow Start (Skill Swap)". The member without an enabler gets the reason
  "Slow Start: half Attack and Speed for 5 turns".
- Build-around profile:
  - WATCH OUT FOR gets "Slow Start: weak for its first 5 turns";
  - PARTNERS SHOULD BRING gets "Skill Swap or Entrainment";
  - anchor support counts enablers as a need met.
- A small usage-proven bonus in solo value. The top 50 usage rank adds up to +0.3, tapering to 0 at rank 50. It is labelled "Seen often in
  real battles" when it is the deciding reason.

### 13. "Other picks" per member (Best 6 result)

- Every member card except the anchor gets a one-row "Other picks" chevron. Expanding it shows up to 4 replacements for that slot.
  Each row has a sprite, the name, the team-score change ("+2", "−1", or "same") and one reason.
- Replacements are computed lazily with `brain.fillGaps` on the team with that slot emptied. They keep the Species Clause, max one
  Mega and the Item Clause, leave out the current six, and drop excluded ("Leave out") species.
- Tapping a row swaps it in: the result team updates, the grade and reasons recompute, and "Save team" saves the edited six.
- A swapped-in member card shows "Your swap" instead of reasons from the search. "Build again" resets all of this.
