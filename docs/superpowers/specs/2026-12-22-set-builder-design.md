# Set builder overhaul: design

Date: 2026-12-22. Status: approved by the owner ("all, recommended for both questions, go").
Source: the owner's options file `C:\Claude Projects\Wardeko-set-builder-options.md` (31 numbered items) and two code reviews (findings copied below, so this file stands alone).

## Intent

The Team page set editor is meant to help people build and improve a team. Today its "Tips for this slot" card suggests moves that make no sense:
- it ignores the ability (Clawitzer with Mega Launcher is told to drop its pulse moves);
- it ignores the Pokémon's job (Farigiraf is told to drop Trick Room and run Jolly "outspeeds Rillaboom");
- it never looks at what players actually use.

On top of that:
- holding a Mega Stone doesn't switch the form;
- there is no shiny;
- the pickers are plain A–Z lists with a name search.

Success means:
- the tips read like advice from a good player: usage first, ability and role aware, with a short honest "why";
- the editor shows the real form;
- shiny is remembered everywhere;
- finding a move, ability, item or nature is quick.

## Goals

All 31 items of the options file, grouped:
- A quick fixes (1–5);
- B usage-driven tips (6–14);
- C format-aware threats (15–17);
- D Mega (18–21);
- E shiny (22–23);
- F pickers (24–31).

Plus tests for the owner's two examples.

## Non-goals

- No new data source and no new library.
- No win-rate data: no source has it.
- No change to the damage calculator's maths. Only reuse it.
- No nickname, gender or level editing. The review noticed them; they are out of scope.

## Anti-goals (a failure even if it works)

- A tip that contradicts the "Most used" chips on the same sheet without saying why.
- Live and Smogon numbers mixed inside one card or one list.
- A surface with usage numbers but no source and date.
- App reasoning presented as a fact from the source. Reasons are labelled as the app's reading, with a "Guess" tag where the app infers.
- Dropping information a screen shows today.
- "Use all" changing a move the user locked.

## Constraints (unchanged project rules)

- **Data source** ([data-source-policy]): live Champions Battle Data drives usage features; Smogon is only a fallback.
  - The credit stays verbatim: `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/`.
  - Limitless and "Sample" labels stay where true.
- **Owner Q1 = (a): per-card source.** Each Pokémon's tips card uses live Battle Data for that species when it has any, else the Smogon row for that species. One card stays one source, named with its date ("Battle Data · Doubles · updated 22 Dec 2026" / "Smogon · Reg M-C · Nov 2026"). `mostUsedFor` already works this way per slot. Team-wide lists (threats, top 12) keep the whole-list rule.
- **Owner decision (builder check): the Team page downloads live sets when a Pokémon's sheet opens.**
  - Opening a member's sheet calls `MetaRepository.loadLiveSetsOf(doubles, [battle form id, base id])` for that one species, the same way Counter and Replay do.
  - At most once per species per day (the repository's own cache and back-off). Only while the sheet is open.
  - Offline or failed: the card falls back per Q1, silently.
  - This intentionally changes the "Team page stays passive" rule. `LiveEverywhereTest.passiveSurfacesDoNotFetch` is updated on purpose, in the one task that adds the fetch: the sheet becomes a named on-open fetcher, and the rest of the Team page stays passive. Name it in that commit body.
  - `mostUsedFor` becomes truly per species: live when that species has live sets, whatever the rest of the top 12 holds.
  - A species absent from the live ranking has no live sets to fetch. It uses Smogon, else the card says "No usage data for this Pokémon yet" and the tips use the fixed scorer.
- **Tournament sets** (Limitless) are always their own list, labelled with event count and dates.
- **Legal:** the fan-app disclaimer stays word for word. Sprites come from the existing source only; no redrawn sprites.
- **Branch:** work happens on branch `redesign` (this track's branches come off it). No push, merge to main, tag, release or version change.
  - Owner Q2 = (a): everything ships with the single redesign release.
  - No 0.15.1.
- **Files:** CRLF in the working tree, LF in the index. Keep endings, and never write `\r\r\n`.
- **Text:** the pixel font is for short labels only (≤ 2 words, ≤ 14 characters). Touch targets ≥ 48 dp. Heights are minimums. Everything works at 360 dp, 1.3× text, light/dark, RTL and Pro mode.
- **Performance:** the brain runs on the team page. New scoring must not make tips noticeably slower. Any change to threat duels (item 16) is measured first.

## How it works today (review findings)

**Pipeline.**
- `BuildAdvisor.propose` (`core/domain/brain/BuildAdvisor.kt:78-93`) builds a whole new set from scratch.
- `replaceIndices` / `valueOnSlot` (`:358-380`) then swaps out whichever current moves score lowest by the same score.
- `BrainContext` (`BrainApi.kt:20`) carries no usage.
- The same builder feeds:
  - Pokémon suggestions (`GapFiller.kt:46`);
  - the Checklist's "Teach X" (`Checklist.bestMove`);
  - `WeaknessAdvisor`.

**Damaging move score** (`damageUtility`, `:139-174`):
- the formula is power × STAB × accuracy × (attack stat ÷ better attack stat);
- ×1.15 for any spread move in Doubles (`SPREAD_TARGETS` includes `allAdjacent`, which hits the partner);
- +18 for team type gaps, +12 for threats hit;
- −35 for a second move of the same type.

**Abilities in the score.**
- Only Adaptability counts (`:143`).
- Mega Launcher etc. get a flat ability bonus (`BrainTables.kt:106`, `BuildAdvisor.kt:266`).
- Armor Tail scores 1.

**Status moves** (`statusValue`, `:177-233`): fixed constants. Trick Room scores 10 in Doubles and 25 in Singles; any unlisted move (Imprison…) scores 5.

**Trick Room mode** (`:83`, `:88`): on when any teammate has base Speed ≤ 60, with no setter required. The slot's own Trick Room never counts.

**Roles.** "Support" means base Atk and SpA both < 90 (`:119`).

**Special moves.**
- Foul Play is scored on the user's own Attack (`:144`). The calc knows it uses the target's (`damage/SpecialMoves.kt:10`).
- `Move.recoil` (`GameData.kt:106`) is unused.

**Nature and SP** (`chooseNature :274-312`, `chooseSp :315-355`): with Trick Room mode on, an attacker always gets HP 32 / attack 32 / 2 in a defence, and the 2 get a bulk reason.

**Labels.**
- "(Sample)" is hard-coded (`BuildAdvisor.kt:166`, `:308`; `ItemAdvisor.kt:59`, `:70`).
- Singles threats come from Doubles VGC teams (`MetaTeamsSource.kt:24-36`).
- Duels ignore abilities (`MemberFacts.kt:126-129`) and Trick Room (`Duel.kt:50`).

**Mega.**
- Megas are `Species` rows in `assets/champions.json` with their own types, stats, ability, `spriteId` and `megaItem`.
- `battleSpecies()` (`feature/teams/TeamLogic.kt:46`) maps species + stone to the Mega; the brain and calc use it.
- The editor builds everything from the base species (`TeamEditorViewModel.kt:81-96`), so `PokemonSheet.kt:142,170,216` and `TeamCards.kt:177,207` stay base.
- "Open calc" uses `slotToCalcSide` (`ui/PokiHelpAppUi.kt:559`), which drops the stone and moves 2–4. `calcSideFromSlot` (`CalcSets.kt:37`) does it right.
- Every stone is offered to every Pokémon (`TeamEditorViewModel.kt:78`).

**Shiny.**
- `SpriteSlot(shiny=)` and the offline sprite store already support shiny sprites from the same source.
- Only the Dex uses it, and that state isn't saved (`DetailViewModel.kt:100`).
- `TeamSlot` (`TeamsStore.kt:25`) has no shiny field.
- The share card hard-codes false (`ShareCardRenderer.kt:121`).
- `ShowdownText.kt` ignores "Shiny: Yes".

**Pickers.**
- All four use `PickSheet` (`TeamSheets.kt:95`): a list with a name search.
- Moves: `learnableMoves` A–Z with power, accuracy and PP.
- Abilities: chips with usage % but no description (`PokemonSheet.kt:167-175`). The calc's `AbilitySheet` has descriptions.
- Items: no usage %, and "Popular" is a fixed list.
- Natures: grouped with ▲/▼, but with no per-species ranking.
- Duplicate moves are allowed (`TeamLogic.kt:33-34`).
- Changing species keeps an unusable stone with no warning (`TeamEditorViewModel.kt:385-389`).

**Data already in the app.**
- `champions.json` (schema 2):
  - species: stats, types, abilities, Mega and stone, learnsets;
  - 525 moves with type, category, power, accuracy, priority, `target`, `flags` (contact, sound, pulse, punch, bite, slicing…) and recoil;
  - 318 abilities with `desc` text only;
  - 182 items.
- Live Battle Data per species (on demand): abilities, items, moves, natures and SP spreads with %. It has no teammates and no nature+SP pairing.
- Smogon `usage.json` (Reg M-C 2026-11): paired spreads and teammates. Clawitzer and other low-ranked species are missing.
- Limitless `tournaments.json`: 18 events, top 8, full sets, Doubles only.
- `team-lists.json`: 2423 species sixes.
- `effects.json`: 29 battle effects.
- The damage engine handles abilities, items, field, spread and special moves.
- Missing: a machine-readable ability-effect table (knowledge is spread over `damage/Damage.kt:216-240`, `TeamCoverage.abilityTypeModifier` and `BrainTables`), and move "kind" tags.

## Approaches considered

1. **Patch the scorer only** (items 1–5): fast, but the tips still ignore usage and still rebuild sets. This alone would not meet the intent.
2. **Usage-first advisor on a fixed scorer** (chosen): fix the scorer, then put usage and role on top, with edit-not-rebuild suggestions. It reuses the calc's ability knowledge through one shared table, so tips, pickers and badges agree.
3. **Replace the scorer with full damage simulation**, scoring every move by `calcMoveDamage` against threats: most accurate, but costly on the team page, and it needs the performance work first. Item 6 of the review keeps this as an option inside approach 2: use the calc where it is cheap, and a table where it isn't.

The owner chose all items, which is approach 2.

**Build order (owner Q2 = a):**
- A–E are built now as their own track ("set builder") on top of `redesign`.
- F (pickers, items 24–31) is folded into redesign phase 3 (Team page), so the sheet is redesigned once. The phase 3 plan is revised to include F.
- Mega and shiny touch the editor files phase 3 rebuilds, so D and E merge into `redesign` before phase 3 starts.

## The design, by item

### Shared pieces
- **`AbilityEffects` table** (new, `core/domain`): a machine-readable table for the abilities that matter to move choice and matchups, derived from the calc's existing rules so the calc and the brain agree (the calc should read it too, if that is a straight swap). It holds:
  - move boosts by flag or type: pulse, punch, bite, slicing, sound, contact, recoil, secondary-effect, ≤ 60 power;
  - -ate type changes;
  - stat doublers;
  - immunities and absorbs;
  - partner effects: Telepathy, Armor Tail, Friend Guard.
- **`MoveKinds`** (new): tags for protect, speed control (Trick Room, Tailwind, Icy Wind…), redirect, Fake Out, Helping Hand, stat drop, status, field/terrain setter, pivot and priority. They come from data where flags allow, and from a short list otherwise. They replace the scattered lists in `BrainTables`.
- **`SlotUsage`** (new): the usage view for one species in one format, picked per Q1. It holds moves, abilities, items, natures and spreads with %, plus the source and date. It is built from the code behind `mostUsedFor`, so the chips and the tips use one function.
- **Shared interface signatures.** All plans use exactly these. Owners: plan 1 creates `AbilityEffects` and `MoveKinds`; plan 2 creates `SlotUsage` and `SlotRole`.
  - `object AbilityEffects { fun powerMultiplier(abilityId: String?, move: Move, user: Species): Double; fun boostLabel(abilityId: String?, move: Move): String? /* "Mega Launcher ×1.5" or null */; fun typeAfterAbility(abilityId: String?, move: Move): String; fun partnerImmuneTo(abilityId: String?, moveType: String): Boolean }` in `core/domain/brain/AbilityEffects.kt`.
  - `enum class MoveKind { PROTECT, SPEED_CONTROL, TRICK_ROOM, TAILWIND, REDIRECT, FAKE_OUT, HELPING_HAND, STAT_DROP, STATUS, TERRAIN, WEATHER, PIVOT, PRIORITY, SETUP, RECOVERY, IMPRISON }` and `object MoveKinds { fun of(move: Move): Set<MoveKind>; fun isRoleMove(move: Move, doubles: Boolean): Boolean }` in `core/domain/brain/MoveKinds.kt`.
  - `data class SlotUsage(val moves: List<Pair<Move, Double>>, val abilities: List<Pair<Ability, Double>>, val items: List<Pair<Item, Double>>, val natures: List<Pair<Nature, Double>>, val spreads: List<Pair<Nature, Stats>>, val live: Boolean, val source: String /* full label with date */, val pairingGuessed: Boolean)` in `core/domain/brain/SlotUsage.kt`. It is passed to the brain through `BrainContext` as `usageFor: (speciesId: String) -> SlotUsage?`, with null meaning no usage.
  - `enum class SlotRole { TRICK_ROOM_SETTER, TAILWIND_SETTER, FAKE_OUT, REDIRECT, SUPPORT, SETUP, PHYSICAL, SPECIAL, MIXED }`, with `fun roleOf(slot moves, species, usage: SlotUsage?, doubles: Boolean): Set<SlotRole>`, in `core/domain/brain/SlotRole.kt`.
- **`SlotRole`** (new): the job read from the set and usage. Values: Trick Room setter, Tailwind setter, Fake Out, redirect, Helping Hand support, setup, physical attacker, special attacker, mixed.

### A. Quick fixes
1. **Ability-aware power.**
   - Power × the `AbilityEffects` multiplier applies in `damageUtility`, `valueOnSlot`, `Checklist.bestMove` and `WeaknessAdvisor`.
   - After moves are picked, the ability is re-scored by how many picks it boosts.
2. **Spread targets.**
   - The ×1.15 bonus applies only to `allAdjacentFoes`.
   - `allAdjacent` moves take a penalty unless the partner is immune (Ground vs Flying or Levitate; Water vs Water Absorb or Storm Drain; Telepathy). The reason says which.
3. **Special moves.**
   - Foul Play is scored against a typical threat Attack, and doesn't count as "physical" for nature.
   - Recoil has a cost.
   - Expanding Force and Rising Voltage gain value when a teammate sets the matching terrain.
4. **Role moves are kept.**
   - When the user runs Trick Room, Tailwind, Fake Out, Follow Me, Rage Powder, Protect (Doubles), Helping Hand or Imprison, the tips never propose replacing it unless a named reason applies.
   - Each move place gets a **Keep** lock, saved with the slot. "Use all" and every tip respect locks.
5. **Honest labels.**
   - Threat names show the real source: "Limitless top 8, 2–21 Dec", "Battle Data top 12", or "Sample" only when it truly is the bundled sample.
   - The card footer names every source and date.
   - App-made reasons carry a "Guess" tag.
   - Leftover SP reads "N left over".

### B. Usage-driven tips
6. **Popular set block.** At the top of the tips card (from `SlotUsage`):
   - top moves, ability, item, nature and spread, with %;
   - "Your set vs popular": what you run that is rare (< 5%), and the popular moves (≥ 30%) you lack.
   - The live nature+SP pairing is labelled a guess.
7. **"Why players use it"** per top move: 1–2 reasons generated from data.
   - Possible reasons: STAB on the better attack stat; "Mega Launcher: ×1.5"; spread move that hits only foes; speed control; Protect / Fake Out / redirect / Helping Hand job; priority; "hits N of the top 12 threats".
   - Labelled as the app's reading.
8. **Tournament view.** A separate block: "Top 8 at N Limitless events (dates): Trick Room 17/17, Helping Hand 9/17…". Doubles only. It is hidden when the species has no tournament sets.
9. **Usage in the score.** A move's score adds a weight from its usage share. Unlisted status moves take their value from usage instead of 5. With no usage, the scorer falls back to the fixed scorer.
10. **Role detection** (`SlotRole`).
    - The slot's own Trick Room counts.
    - "No Speed SP" and −Speed natures only with a real setter on the team.
    - Never "outspeeds X" on a Trick Room member.
    - The "Atk and SpA < 90" support test goes.
11. **Edit, don't rebuild.**
    - The tips start from the current set and suggest at most 2 move swaps.
    - A swap must raise the slot score by a clear threshold, and its gain is shown ("+18: Mega Launcher boost").
    - "Rebuild from scratch" is a separate button with today's full-rebuild behaviour (fixed scorer). An empty or near-empty set (≤ 1 move) gets a full proposal.
12. **Nature and SP by role.**
    - Usage spreads come first.
    - Supports and setters get bulk: HP plus the defence that matches the top threats, and 0 attack SP.
    - Attackers get Speed only to reach a named Pokémon from the current-format top threats.
13. **Items from usage first:** usage items with %, with the Item Clause check, then rule-based fallbacks labelled as the app's pick.
14. **Top 3 per move place.** Each move place can expand to its top 3 options, with score parts (STAB, ability boost, usage %, coverage). "Use all" applies only what is shown and respects locks.

### C. Threats and format
15. **Format-aware threats.**
    - Singles builds threats from Singles usage top sets (`threatSets`), never from VGC teams.
    - Doubles uses the live ladder top 12 when available, else the tournament teams.
    - The threat list keeps the whole-list source rule and is labelled.
16. **Abilities in duels.** Abilities are passed into `Member.attacker` and `Member.defender`. Before it merges, measure brain time on a full team, before and after. If it is more than 20% slower, cache or limit it.
17. **Trick Room in duels and speed text.** When the team sets Trick Room, Trick Room members compare speed reversed.

### D. Mega
18. **The stone switches the form.**
    - The editor's slot view gets the battle form from `battleSpecies`.
    - The Mega's sprite, types, ability (shown locked, item 21), stat grid and the team cards all follow the held stone.
    - Removing the stone switches back. Saved data stays the base species plus item, as today.
19. **"Open calc"** uses `calcSideFromSlot`, keeping the Mega and all 4 moves (and shiny, once E lands).
20. **Stone sanity.**
    - The item list offers only this species' own stone(s), plus non-stone items.
    - After "Change", a stone the new species can't use stays, with a warning note on the item field and in validation.
    - A team with 2 or more Megas is legal: only one can Mega Evolve per battle, and 92 of 137 bundled top-8 teams hold 2+ stones. It gets an info line, "Only one can Mega Evolve per battle", never a validation problem, a Left-to-do item or a grade cost. (Builder check; my call.)
21. **Locked Mega ability.** The ability row shows "Unseen Fist (Mega)" as a locked chip while the stone is held. The base ability choice is kept for when the stone is removed.

### E. Shiny
22. **Team shiny.**
    - `TeamSlot` gets `shiny: Boolean = false` as its last field (backward compatible). Owned builds, history, backup and diff carry it.
    - A shiny toggle in the editor header.
    - Team cards, the share card and the calc hand-off draw the shiny sprite.
    - Showdown text exports and imports "Shiny: Yes".
23. **Shiny everywhere, for the user's own Pokémon only.** (Builder check; my calls.)
    - Team screens: each slot's `TeamSlot.shiny` drives every sprite of that slot (editor, team cards, team page tabs, share card, calc hand-off, prep/battle screens that draw the user's own team).
    - My Pokémon: `OwnedEntry` gets one `shiny: Boolean = false` field, toggled on the entry and shown in the owned list. Saving a team slot to My Pokémon carries its shiny; each build stays a `TeamSlot` with its own flag.
    - Dex: a saved set of shiny species (a preference like favourites, `Preferences.kt:53`) used by the Dex list and Dex page; the existing Dex shiny toggle now saves.
    - Never shiny because of these flags: opponents, usage/meta lists, threats, tracker and ranked opponents, the calc foe, drills. Those show what other players bring.
    - Backup carries `TeamSlot.shiny`, `OwnedEntry.shiny` and the Dex shiny set.

### F. Pickers (built in redesign phase 3)
- 24: move sort and filters.
- 25: row marks (STAB, ability boost, weaker-stat dim, on this Pokémon / on a teammate, usage %).
- 26: description search and expandable rows.
- 27: coverage strip.
- 28: ability cards with usage, a one-line effect and a synergy line.
- 29: item picker: top for this Pokémon, categories, team-held and Item Clause marks, description search.
- 30: nature picker: recommended order with usage and real stat change.
- 31: duplicate moves blocked, a pinned header with sprite and Mega/shiny toggles, and a "no usage data" note.

All F items use the shared pieces above (`AbilityEffects`, `MoveKinds`, `SlotUsage`), so pickers and tips agree.

### Tests that must exist
- Clawitzer with Mega Launcher keeps Dragon Pulse, Dark Pulse, Water Pulse and Aura Sphere; no tip replaces them.
- Farigiraf with Trick Room keeps Trick Room and Imprison. It gets no "outspeeds" claim and no Jolly/+Speed nature; its nature is bulky or −Speed.
- No "Trick Room: no Speed SP" without a setter on the team.
- In Doubles, Earthquake loses to Rock Slide without an immune partner.
- Foul Play doesn't make a special attacker "physical".
- Singles threats never come from VGC teams.
- A tips card never mixes sources. It names one source and its date.
- A locked move is never changed by "Use all".
- Mega: Golurk + Golurkite shows Golurk-Mega's sprite, types, ability and stats. "Open calc" carries the Mega and all 4 moves.
- Shiny survives save, backup and Showdown round-trip.
- Old saved teams without `shiny` or locks still load.
- The existing guards stay green and unchanged (`TeamPageLogicTest`, `LiveThreatsTest`, `LiveEverywhereTest`, `NoticesTest`, etc.), except `LiveEverywhereTest.passiveSurfacesDoNotFetch`, changed on purpose in plan 2 for the on-open fetch.

## Plans and order
- **Plan 1, scoring and threats** (A 1–5, C 15–17, plus `AbilityEffects` and `MoveKinds`): `core/domain/brain/*`, `MemberFacts`, `Duel`, `MetaTeamsSource`, and the tips text where labels change.
- **Plan 2, usage-driven tips** (B 6–14, plus `SlotUsage`, `SlotRole`, the on-open fetch and per-species `mostUsedFor`). It consumes plan 1's interfaces and starts after plan 1's `AbilityEffects`/`MoveKinds` task is merged.
- **Plan 3, Mega and shiny** (D 18–21, E 22–23): editor view model, sheet header, team cards, calc hand-off, `TeamSlot`, owned, Dex prefs, backup, Showdown text, sprite call sites.
- **`TeamSlot` owner is plan 3.** It adds `shiny: Boolean = false` and `keep: Set<Int> = emptySet()` (kept move places, 0-3) as the last fields, with persistence, backup and history.
  - Plan 1's brain API takes `keep: Set<Int>` as a parameter, never reading `TeamSlot` fields that don't exist yet.
  - Plan 2 wires the Keep toggles and passes `slot.keep`.
- Plans 1 and 3 run in parallel from the start. At most 3 builders at once.

## Left to the builder
- Exact score weights and thresholds: the usage weight, the swap threshold, and the spread penalty size. Pick values that make the tests above pass and that keep today's good picks. Document the values in code comments.
- Exact copy of the reasons, within the rules above. Plain words, short.
- Whether the calc reads `AbilityEffects` directly, or the table is checked against the calc by a test. Either is fine, as long as they cannot drift apart.
- How many plans and tasks; parallel worktrees as usual (max 3 builders at once).

## Stop rule
When A–E are merged into `redesign`:
- stop;
- report to the owner, with pictures of the Clawitzer and Farigiraf tips, Golurk-Mega and a shiny team;
- leave a test APK.

Then continue with redesign group 2 (phases 2, 3 with F, 4).
