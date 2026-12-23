# Recon: data gaps and set-builder bugs (Wardeko)

Repo read: `C:/Claude Projects/rd-int`, branch `redesign`, HEAD `4501531f`. Read only: no edits, no subagents.
Date of checks: 2026-12-23. Proposed tests are not run (no code edits allowed); the one Gradle run was the existing PickerSortsTest (it passed; it wrote only build outputs). Downloads saved as untrusted data under
`C:/Users/Administrator/AppData/Local/Temp/claude/s/964607959542/scratchpad/next-round/dl-*` (none executed).

## Verdicts

| # | Item | Verdict |
|---|---|---|
| A1a | Clawitzer + Origin Pulse | Not real in Champions. Leave out. |
| A1b | Mega Clawitzer | Not real (no Mega in Champions, not in Reg M-D). Leave out. |
| A2 | Throat Spray | Not in Champions. Leave out. |
| A3 | Garchomp + High Horsepower | Not real in Champions. Leave out. |
| B1 | Kingambit -> Defiant | Bug for Singles (heuristic beats usage); in Doubles Defiant is correct (data: 95-99.7%). |
| B2 | Farigiraf -> Calm | Bug: top *exact spread* (Smogon fallback, 5%) wins over most used *nature* (Bold). Live says Bold 28.9%. |
| B3 | Empty set "borrows" Trick Room | Bug: usage moves fill an empty set's roles inside the move scorer, so Trick Room scores itself. |
| B4 | "Fits my team" not sorted by shown points | Order key differs from the shown number by 3 adjustments (usage bonus, variety cost, forms last). |

---

## Part A: how the data is built

- Pipeline: `data-pipeline/src/build.ts` -> `ensureShowdown(sha)` (`data-pipeline/src/showdown.ts`) shallow-clones
  smogon/pokemon-showdown at the pinned commit in `data-pipeline/showdown-version.txt`
  (`80f356529dae27e9a79b59eb1c63dcbf3a3ed46b`), then `extract()` (`data-pipeline/src/extract.ts`) reads `dex.mod("champions")`.
  Output goes to `data/champions.json` and `app/src/main/assets/champions.json` (both written by `build.ts`).
- Filters in `extract.ts`:
  - moves: `!m.isNonstandard && !m.isZ && !m.isMax` (extract.ts:30-31). A move the Champions mod marks `isNonstandard: "Past"` is dropped.
  - learnsets: `mod.species.getMovePool(s.id)` filtered to legal moves (extract.ts:42-44).
  - species: `!s.isNonstandard && s.tier !== "Illegal"` = legal; `isNonstandard === "Future"` = upcoming; plus `data-pipeline/upcoming-extra.json` (currently `[]`) (extract.ts:64-71).
  - items: `!i.isNonstandard || neededItems.has(i.id)` (extract.ts:82-84).
- Snapshot in the app: `dataVersion 202612210`, `generatedAt 2026-12-21T13:55:05Z`, `showdownCommit 80f35652…`, `regulation "Reg M-D"`; 390 legal species, 525 moves, 182 items.
- Staleness check: Showdown master on 2026-12-23 is `482fd0b15b7cbb740e3f9dc35c26d29bf9b613a9`. Its `data/mods/champions/{items,moves,formats-data,learnsets}.ts` are byte-identical in size to the pinned commit and give the same answers below. The only Champions change since then, `6ac48d8b3c` ("Champions: Allow NatDex learnsets with custom move legality", #12561), touches only `data/mods/champions/rulesets.ts` and a test for the `gen9championsnationaldex` format. That is not the official game's legality. Regenerating would not add any of the four items.
  - https://api.github.com/repos/smogon/pokemon-showdown/commits?per_page=5&path=data/mods/champions
  - https://api.github.com/repos/smogon/pokemon-showdown/commits/6ac48d8b3c

What the app has now (from `app/src/main/assets/champions.json`):
- `clawitzer`: legal, no Mega form, 52 moves, no `originpulse`. `originpulse` is not in the moves list at all.
- `garchomp`, `garchompmega`, `garchompmegaz`: 59 moves each, no `highhorsepower` (the move itself is in the moves list).
- No item with id `throatspray`.

### A1a. Clawitzer and Origin Pulse: not real

- Showdown Champions mod, `moves.ts:727`: `originpulse: { inherit: true, isNonstandard: "Past" }`. Origin Pulse is not in the game at all.
  https://raw.githubusercontent.com/smogon/pokemon-showdown/80f356529dae27e9a79b59eb1c63dcbf3a3ed46b/data/mods/champions/moves.ts
  (same on master: https://raw.githubusercontent.com/smogon/pokemon-showdown/482fd0b15b7cbb740e3f9dc35c26d29bf9b613a9/data/mods/champions/moves.ts)
- Showdown Champions `learnsets.ts`: the `clawitzer` entry has no `originpulse`.
  https://raw.githubusercontent.com/smogon/pokemon-showdown/80f356529dae27e9a79b59eb1c63dcbf3a3ed46b/data/mods/champions/learnsets.ts
- Bulbapedia "Clawitzer (Pokémon)/Champions learnset" lists 52 moves. They are exactly the app's 52, and Origin Pulse is not one of them.
  https://bulbapedia.bulbagarden.net/w/api.php?action=parse&page=Clawitzer_(Pok%C3%A9mon)/Champions_learnset&prop=wikitext&format=json
- Serebii Champions Pokédex, Clawitzer: no Origin Pulse in its move links.
  https://www.serebii.net/pokedex-champions/clawitzer/
- Bulbapedia Origin Pulse page: its learnset lists only Kyogre, and there is no Champions section.
  https://bulbapedia.bulbagarden.net/w/api.php?action=parse&page=Origin_Pulse_(move)&prop=wikitext&format=json&redirects=1
- Fix: leave it out. Reason (one line): Origin Pulse is Kyogre's signature move and is marked "Past" (not in the game) in Champions; Clawitzer's Champions learnset doesn't have it.
  (A likely mix-up: Clawitzer's ability Mega Launcher boosts pulse moves. Its real pulse moves are Water Pulse, Dark Pulse, Dragon Pulse, Aura Sphere, Heal Pulse and Terrain Pulse, and the app has all of them.)

### A1b. Mega Clawitzer: not real

- Showdown master has no `clawitzermega` and no `clawitzerite` in `data/pokedex.ts`, `data/items.ts` or the Champions mod. The Champions `formats-data.ts` has only `clawitzer` (line 4571). Upcoming Megas in that file are `darkraimega`, `zygardemega`, `magearnamega`, `magearnaoriginalmega`, `zeraoramega` (`isNonstandard: "Future"`).
  https://raw.githubusercontent.com/smogon/pokemon-showdown/482fd0b15b7cbb740e3f9dc35c26d29bf9b613a9/data/pokedex.ts
  https://raw.githubusercontent.com/smogon/pokemon-showdown/482fd0b15b7cbb740e3f9dc35c26d29bf9b613a9/data/mods/champions/formats-data.ts
- Serebii Champions "Mega Abilities" list (every Mega in the game): Clawitzer is not on it. The list includes Mega Barbaracle, Mega Dragalge, Mega Garchomp Z, Mega Golisopod, Mega Crabominable and others, but no Clawitzer.
  https://www.serebii.net/pokemonchampions/megaabilities.shtml
- Serebii Champions item list (190 items, all Mega Stones included): no "Clawitzerite".
  https://www.serebii.net/pokemonchampions/items.shtml
- Serebii Champions Pokédex, Clawitzer: no Mega form.
  https://www.serebii.net/pokedex-champions/clawitzer/
- Bulbapedia "Mega Evolution" page: the word "Clawitzer" does not appear.
  https://bulbapedia.bulbagarden.net/w/api.php?action=parse&page=Mega_Evolution&prop=wikitext&format=json
- Reg M-D: the app's `app/src/main/assets/meta/regulations.json` (source Showdown formats) lists `clawitzer` only, in every set M-A..M-D.
- Fix: leave it out. Reason: no Mega Clawitzer exists in Champions (no stone, no form, so not in Reg M-D either).

### A2. Throat Spray: not in Champions

- Showdown Champions mod, `items.ts:942`: `throatspray: { inherit: true, isNonstandard: "Past" }`. The pipeline's item filter (extract.ts:82-84) drops it on purpose.
  https://raw.githubusercontent.com/smogon/pokemon-showdown/80f356529dae27e9a79b59eb1c63dcbf3a3ed46b/data/mods/champions/items.ts
- Serebii Champions item list: 190 item links, and none is Throat Spray (the text "throat" does not appear on the page).
  https://www.serebii.net/pokemonchampions/items.shtml
- Bulbapedia Throat Spray page: it has a Pokopia section ("one of the lost relics") but none for Champions.
  https://bulbapedia.bulbagarden.net/w/api.php?action=parse&page=Throat_Spray&prop=wikitext&format=json
- Fix: leave it out. Reason: Throat Spray is not obtainable in Champions (Showdown marks it "Past", and Serebii's Champions item list omits it).

### A3. Garchomp and High Horsepower: not real

- Showdown Champions `learnsets.ts`: the `garchomp` entry has no `highhorsepower`.
  https://raw.githubusercontent.com/smogon/pokemon-showdown/80f356529dae27e9a79b59eb1c63dcbf3a3ed46b/data/mods/champions/learnsets.ts
- Bulbapedia "Garchomp (Pokémon)/Champions learnset": 59 moves, exactly the app's 59, with no High Horsepower.
  https://bulbapedia.bulbagarden.net/w/api.php?action=parse&page=Garchomp_(Pok%C3%A9mon)/Champions_learnset&prop=wikitext&format=json
- Bulbapedia High Horsepower page, section "In Champions": 40 entries (Machamp, Pinsir, Tauros forms, Snorlax, Steelix, Heracross, Tyranitar, Swampert, Aggron, Camerupt, Torterra, Hippowdon, Rhyperior, Gliscor, Mamoswine, … Farigiraf, Baxcalibur). Garchomp is not in it.
  https://bulbapedia.bulbagarden.net/w/api.php?action=parse&page=High_Horsepower_(move)&prop=wikitext&format=json&redirects=1
- Serebii Champions Pokédex, Garchomp: no High Horsepower link (it lists Mega Garchomp and Mega Garchomp Z).
  https://www.serebii.net/pokedex-champions/garchomp/
- Fix: leave it out. Reason: High Horsepower is not in Garchomp's Champions movepool. It may show on Showdown's Champions National Dex format, which adds older-game moves, but that isn't the official game.

Data side, no change needed. Optional hardening: none of the four needs a pipeline change. If the owner wants proof in-app, a "Not in Champions" note could be shown for an imported set that carries one of these. `cleanBuild` already drops unknown or unlearnable moves (MemberFacts.kt:158-170).

---

## Part B: set builder

Code map: `app/src/main/java/app/pokihelp/core/domain/brain/BuildAdvisor.kt` (`propose`, `completeBuild`, `chooseAbility`,
`chooseNature`, `usageSpread`, `placeOptions`), `.../brain/SlotRole.kt` (`roleOf`), `.../brain/PopularSet.kt`,
`.../feature/teams/brainui/EditorBrainLogic.kt` (`slotTips`), `.../feature/teams/brainui/SlotTipsCard.kt` ("Rebuild from
scratch", options rows), `.../feature/teams/page/PickerSorts.kt` (`PickSort.FITS` "Fits my team", `fitNumbers`).
Usage source per slot: `feature/teams/SlotUsageSource.kt:29-55`. Live Battle Data wins when that species' live row has sets; otherwise it falls back to the bundled Smogon file `app/src/main/assets/meta/usage.json` (Reg M-C, 2026-11, cutoff 1630).

### B1. Kingambit's suggested ability is Defiant

What the data says:
- Live Battle Data, fetched 2026-12-23, current season:
  - Doubles: Defiant 94.7%, Supreme Overlord 5.2%, Pressure 0.1%. https://championsbattledata.com/api/battle/Doubles/kingambit
  - Singles: Supreme Overlord 76.5%, Defiant 23.2%, Pressure 0.4%. https://championsbattledata.com/api/battle/Singles/kingambit
- Smogon Nov 2026 (the bundled fallback, same numbers as `usage.json`):
  - VGC Reg M-C 1630: Defiant 99.710%, Supreme Overlord 0.287%. https://www.smogon.com/stats/2026-11/moveset/gen9championsvgc2026regmc-1630.txt
  - BSS Reg M-C 1630: Supreme Overlord 81.438%, Defiant 18.561%. https://www.smogon.com/stats/2026-11/moveset/gen9championsbssregmc-1630.txt
- So the owner is right for Singles. In Doubles, Defiant is what players run, and the app is right there.

Root cause (a heuristic, not usage):
- `BuildAdvisor.kt:407`: `val best = scored.minWithOrNull(compareBy({ -it.second.first }, { -share(it.first) }, …))`. The 5.6 value table decides, and the usage share is only the **second** key, so it breaks ties only.
- `BuildAdvisor.kt:430`: `"defiant", "competitive" -> 4.0 to "$name: punishes Intimidate"` (4.0 in both formats).
- Supreme Overlord has no row in the table. It falls to the `else` branch at `BuildAdvisor.kt:436-439`, where `AbilityEffects.powerMultiplier("supremeoverlord", …)` is 1.0 (it is not in `boosts`, AbilityEffects.kt:24-45). So it scores `1.0 to name`.
- Result: Defiant 4.0 beats Supreme Overlord 1.0 every time, in Singles too, even at 76-81% Supreme Overlord usage. The same pattern hits any Pokémon whose most used ability has no table row while a rival does (Defiant, Competitive, Levitate, Regenerator, Multiscale, Inner Focus, and so on).
- Where it shows: `completeBuild` (BuildAdvisor.kt:119) -> `finishBuild` -> `BuildAdvice.ability` -> `slotTips` (EditorBrainLogic.kt:222) shows "Ability: Defiant" when the slot has Supreme Overlord. "Switched to Defiant" fits that.

Proposed fix (BuildAdvisor.kt:398-412):
- Let usage carry weight, not just break ties. Score = table value + `USAGE_ABILITY_WEIGHT * share`, with `USAGE_ABILITY_WEIGHT = 10.0`, then the slot's own ability, then slot order:
  ```kotlin
  const val USAGE_ABILITY_WEIGHT = 10.0
  val best = scored.minWithOrNull(compareBy(
      { -(it.second.first + USAGE_ABILITY_WEIGHT * share(it.first)) },
      { if (it.first == slot.ability) 0 else 1 }, { options.indexOf(it.first) }))!!
  ```
  - Singles: Defiant 4 + 1.86 = 5.86; Supreme Overlord 1 + 8.14 = 9.14. Supreme Overlord wins.
  - Doubles: Defiant 4 + 9.47 = 13.47; Supreme Overlord 1 + 0.52 = 1.52. Defiant wins.
  - Team-specific table wins still hold where they matter: a weather setter with users scores 9, Intimidate 10 in Doubles.
- Reason text: when usage decided it (the share term is bigger than the table gap), say "$name: on NN% of sets". The existing branch at :410 already does this for a bare-name table row.
- Optional: add `"supremeoverlord" -> (if (doubles) 2.0 else 4.0) to "Supreme Overlord: hits harder for each fainted ally"` to the table, so that without usage Singles isn't forced to Defiant.

Unit test (put it in `app/src/test/java/app/pokihelp/core/domain/brain/UsageReasoningTest.kt` or a new `AbilityUsageTest.kt`):
```kotlin
@Test fun aDominantUsageAbilityBeatsTheTable() {
    val k = data.speciesById.getValue("kingambit"); val ab = data.abilitiesById
    fun row(so: Double, df: Double) = SlotUsage(emptyList(), listOf(ab.getValue("supremeoverlord") to so, ab.getValue("defiant") to df),
        emptyList(), emptyList(), emptyList(), live = true, source = "Test", pairingGuessed = false)
    val slot = mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "swordsdance", ability = "defiant")
    fun pick(doubles: Boolean, usage: SlotUsage?): String? {
        val adv = BuildAdvisor(data, doubles, brain(doubles).threats, usageFor = { usage })
        return adv.chooseAbility(k, k, slot.moves.filterNotNull().toSet(), adv.needs(emptyList()), slot).first
    }
    assertEquals("supremeoverlord", pick(doubles = false, row(0.765, 0.232))) // Battle Data Singles, 23 Dec 2026
    assertEquals("defiant", pick(doubles = true, row(0.052, 0.947)))          // Battle Data Doubles
    assertEquals("supremeoverlord", usageBrain(doubles = false).buildFor(six(slot), 0).ability) // bundled Smogon BSS 81%
}
```

### B2. Farigiraf's suggested nature is Calm

What the data says:
- Live Battle Data Doubles, fetched 2026-12-23: natures Bold 28.9%, Calm 21.3%, Relaxed 16.6%, Sassy 12.9%, Quiet 9.2%, Modest 8.6%. Top SP rows: 29/0/14/0/23/0 5.9%, 32/0/20/0/14/0 5.6%. Bold has led every day from 17 to 23 Dec 2026 (27.3% to 28.9%), with Calm second (22.7% to 21.3%).
  https://championsbattledata.com/api/battle/Doubles/farigiraf and https://championsbattledata.com/api/battle/Doubles/farigiraf?days=7
- Smogon VGC Reg M-C Nov 2026 1630 spreads: Calm:31/0/15/0/20/0 5.052%, Modest:2/0/0/32/0/32 3.681%, Bold:32/0/20/0/14/0 2.821%, Bold:27/0/20/0/19/0 2.730%, Bold:31/0/21/0/14/0 2.674%, Relaxed:32/0/20/0/14/0 2.210%, Other 80.8%.
  https://www.smogon.com/stats/2026-11/moveset/gen9championsvgc2026regmc-1630.txt
  Summed by nature over the 8 spreads in the bundled `usage.json`, Bold is 11.3% and Calm 5.05%.
- Nothing live is cached in the repo for Farigiraf. `app/src/test/resources/battledata/` has only Garchomp and the rankings, and the README says the API rules forbid mirrors. The numbers above come from a one-off read, not saved in the repo.

Root cause:
- `BuildAdvisor.kt:455` (`chooseNature`): "the first usage spread that fits" comes first. `usageSpread` (`BuildAdvisor.kt:605-617`) walks `usage.spreads` in list order (`indexOfFirst`, :612) and takes the first exact nature+SP spread that passes the role filters.
  - On the Smogon fallback, spread #1 is Calm:31/0/15/0/20/0 at 5%. It passes the filters for a Trick Room setter with Psychic (no +Spe, Spe SP 0, does not lower SpA, bulky). So the app gives Calm, even though Bold is the most common nature by more than double.
  - The existing test pins this on purpose: `RoleBuildTest.usageSpreadComesFirst` asserts `Nature.CALM` and `Stats(31, 0, 15, 0, 20, 0)`.
- So "Calm" means the slot was on the **Smogon fallback**: no live sets for Farigiraf yet, or live stale. On live data, `liveSetMon`/`pairedSpread` (`core/data/meta/LiveUsage.kt:78-92`) pairs the top nature with the top SP, which gives Bold:29/0/14/0/23/0, and the app would suggest Bold.
- It also contradicts the app itself. `PopularSet.nature` (`PopularSet.kt:54`) uses `usage.natures.firstOrNull()`, which for Smogon is the summed-by-nature list (`feature/teams/page/MostUsed.kt:34-35`). So the same card says "Nature: Bold 11%" in the popular facts while the tip says "Use Calm".

Proposed fix (`BuildAdvisor.kt:605-617`): choose the **nature** by `usage.natures` (summed share for Smogon, the ladder's own share for live), then that nature's best spread for SP:
```kotlin
val natureRank = usage.natures.withIndex().associate { (i, n) -> n.first to i }
val order = usage.spreads.indices.sortedWith(compareBy({ natureRank[usage.spreads[it].first] ?: Int.MAX_VALUE }, { it }))
val i = order.firstOrNull { fits(usage.spreads[it]) } ?: -1
```
Here `fits` is today's lambda at :612-615. Update `natureOfSpreadReason`/`spreadReason` (:620-631) to read "Most used nature: Bold, 11% of sets" and "Bold's most used spread: 3% of sets". Update `RoleBuildTest.usageSpreadComesFirst` to the new expectation.

Unit test (in `RoleBuildTest.kt`):
```kotlin
@Test fun usageNatureIsTheMostUsedNatureNotTheTopSpread() {
    val slot = mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", ability = "armortail")
    val a = usageBrain().buildFor(six(slot), 0)
    assertEquals(Nature.BOLD, a.nature)                 // Bold 11.3% summed vs Calm 5.05% (Smogon Reg M-C Nov 2026)
    assertEquals(Stats(32, 0, 20, 0, 14, 0), a.sp)      // Bold's top listed spread
    // Tips and the popular facts on the same card agree.
    assertEquals(a.nature, BrainFixtures.usageBrain().builds.usageOf(slot)!!.natures.first().first)
}
```
Also a live-shaped row: natures [Bold 0.289, Calm 0.213] with a paired spread `Bold:29/0/14/0/23/0` should give `Nature.BOLD`.

### B3. A set with no moves "borrows" Trick Room

Root cause: usage moves fill the roles of an empty set inside the **move scorer**, so Trick Room counts as already on the set when Trick Room itself is scored.
- `SlotRole.kt:17-24` (`roleOf`): with fewer than 4 moves, it adds usage moves on at least `ROLE_USAGE_SHARE` (0.5) of sets ("a short set borrows common usage moves up to 4").
- `BuildAdvisor.kt:137`: `realRoles(moves, form, usage) = roleOf(moves, form, usage.takeIf { moves.isEmpty() }, doubles)`. With **no** moves, the usage moves become the roles, so Trick Room on 50% or more of sets gives `TRICK_ROOM_SETTER`.
- `BuildAdvisor.kt:587-588` (`slotTrTeam`): `trTeam(form, needs) || TRICK_ROOM_SETTER in realRoles(slot.moves…, form, usage)`. It is used by `placeScorer` (:687), which feeds `placeOptions` (:700) and `swapGain`, and by `valueOnSlot` (:580). `fillMoves` (:160) has the same expression.
- `adviseBuild` passes the **original empty slot** to `placeOptions(s, needs)` (`BuildAdvisor.kt:778`). For an empty set, every option row is scored with `trTeam = true`:
  - Trick Room: `statusValue` -> `trTeam && !needs.trSetter -> v(66.0, "Sets Trick Room for your slow team")` (:351), plus usage points. That holds even for a fast Pokémon on a team with no slow members.
  - Tailwind: `trTeam -> v(0.0, "Clashes with Trick Room")` (:344), and usage can't lift a 0 (:203).
- The main proposal (`propose`, :101-111) uses `trTeam(form, needs)` **without** borrowing, so its picks and the options rows on the same card disagree. The options rows are what show Trick Room "for your slow team" on a Pokémon that has no moves yet.
- Related, lower impact:
  - `pickMoves` :177 calls `roleOf(picks…, form, usage, doubles)` with usage always passed, so with 0 picks the usage roles decide support/mustAttack.
  - `PokemonSheet.kt:322` (nature picker) passes usage to `roleOf` for any short set, so 1-3 moves also borrow Trick Room and +Speed natures get dropped.

Proposed fix:
- `BuildAdvisor.kt:587-588` and `:160`: read the slot's Trick Room from its **real** moves only: `SlotRole.TRICK_ROOM_SETTER in roleOf(realMoves, form, null, doubles)`. Keep usage borrowing only in `completeBuild` (:122), where it fills an empty set's role for nature/SP, as the comment at :134-136 intends.
- Optional: `pickMoves` :177 pass `usage.takeIf { picks.isEmpty() && start.isEmpty() }` or `null`. `PokemonSheet.kt:322` pass `usage.takeIf { battleMoves.isEmpty() }`.

Unit test (in `RoleBuildTest.kt` or `TrickRoomReasonTest.kt`; Whimsicott learns both Trick Room and Tailwind, base Spe 116):
```kotlin
@Test fun anEmptySetBorrowsNoTrickRoom() {
    val m = data.movesById
    val row = SlotUsage(listOf(m.getValue("trickroom") to 0.6), emptyList(), emptyList(), emptyList(), emptyList(),
        live = false, source = "Test", pairingGuessed = false)
    val adv = BuildAdvisor(data, true, brain().threats, usageFor = { row })
    val empty = mon("whimsicott", ability = "prankster") // no moves, no teammates: nobody is slow, nobody sets Trick Room
    val needs = adv.needs(emptyList())
    val score = adv.placeScorer(empty, 0, needs)!!
    val tailwind = score(m.getValue("tailwind"), true); val tr = score(m.getValue("trickroom"), true)
    assertTrue(tailwind.value > 0.0); assertTrue(tailwind.reasons.none { "Clashes with Trick Room" in it.text })
    assertTrue(tr.reasons.none { "slow team" in it.text })
    val texts = adv.placeOptions(empty, needs).flatMap { p -> p.options.flatMap { it.reasons } }.map { it.text }
    assertTrue(texts.toString(), texts.none { "slow team" in it || "Clashes with Trick Room" in it })
}
```

### B4. "Fits my team" order doesn't follow its points

Code: `app/src/main/java/app/pokihelp/feature/teams/page/PickerSorts.kt`, `fitNumbers` (:71-103).
- Shown number: `PickNumber(gainText(r.gain), …)` (:102), the `gain` only. The column head says "Points it adds" (`PickerFilters.kt:35`).
- Order: three things move rows away from that number.
  1. `:97-99`: `proven = minOf(gain / 2, 8 * sqrt(usage))`, then sort by `rank = gain + proven`. A played Pokémon can gain up to 50% on top of its shown points, so "+8" ranks over "+11".
  2. `:100-101`: `rows.partition { seen.add(it.species.num) }` puts **all** second forms after **every** first form. A form at "+20" lands below a first form at "−3". This one is not mentioned in the user-facing explanation (`PokemonPicker.kt:376`).
  3. `:113-126` (`varied`): after 2 rows with the same main need, each further row costs `8 × (n − 1)`. The cost grows without limit: the 6th row for "weak:Ground" pays 32. A "+30" can drop under a "+5". The info text says these "come a little earlier", which undersells it.
- These are intentional per the KDoc (:64-68) and pinned by `PickerSortsTest.aRealTeamsTopTenReadsRight` (B: "the proven answer beats rare ones that fill the need a little better"; C: at most 3 rows per need in the top ten) and by `fitsTeamRanksEveryoneItCanTakeWithAReason` ("first forms first"). So it is a design that reads as a bug: the list never says the order is not by points.
- The cause, in one line: the sort key (`rank`, minus the variety cost, then forms last) is not the number shown (`gain`).

Proposed fix (recommended): keep the order monotonic in the shown points, and use usage, variety and forms only to break near-ties.
- Sort by the shown value first: `compareBy({ -displayed(it.gain) }, { -(it.rank - cost(it)) }, { formOrder }, { it.species.id })`. `displayed` = `gain` rounded the way `pointsText` rounds (EditorBrainLogic.kt:51-52), so equal labels stay together.
- Drop the global `partition` at :100-101. Apply "first form first" only as a tie-break.
- Fold variety into the tie-break only. Optionally, a small band (rows within 1 point) lets `varied` reorder.
- Update `FitsInfo` (`PokemonPicker.kt:376`): "Sorted by points. On a tie, well-played Pokémon and other ways to fill a need come first."
- Update the B/C assertions in `aRealTeamsTopTenReadsRight` and the first-forms assertion in `fitsTeamRanksEveryoneItCanTakeWithAReason`.
- Alternative, if the owner wants usage to keep moving rows: show the sort value as the number, for example "+12 (incl. +4 well played)". Then order and number match.

Unit test (in `PickerSortsTest.kt`):
```kotlin
@Test fun fitsOrderFollowsThePointsItShows() {
    val file = parseTournamentFile(File("src/test/resources/meta/real_tournaments_2026-12-21.json").readText())
    val brain = BrainFactory.create(BrainContext(data, true, emptyList(), brainMetaTeams(file, null).first.filter { usableMetaTeam(it, data) }))
    val shares = usageShares(parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText()).doubles)
    fun points(v: String) = v.replace('−', '-').removePrefix("+").toDouble()
    for (team in file.tournaments.flatMap { it.teams }.filter { it.slots.size == 6 }.take(5)) for (at in 0..5) {
        val shown = fitNumbers(brain, team.slots, at, usage = shares) {}.values.map { points(it.value) }
        assertEquals("team ${team.slots.map { it.speciesId }} slot $at", shown.sortedDescending(), shown)
    }
}
```
Seen in a real run. I ran the existing `./gradlew --offline :app:testDebugUnitTest --tests "…PickerSortsTest.aRealTeamsTopTenReadsRight"`, which passed and changed no code. Its printed top tens from `app/build/test-results/testDebugUnitTest/TEST-app.pokihelp.feature.teams.page.PickerSortsTest.xml` show the shown points out of order:
- Team A: corviknight +10.6, politoed +5.3, sylveon +4.7, grimmsnarl +2.8, floetteeternal +2.8, **milotic +8.9** (6th), maushold +2.3, primarina +2.2, porygonz +2.3. Milotic is held back by the variety cost: it is the 2nd speed-control row after Corviknight.
- Team B: **incineroar +11.6** (1st), pelipper +10.7, **scrafty +12.1** (3rd), corviknight +11, mawile +8.1, luxray +8.5, … politoed +3.9, empoleon +5.2. Incineroar is ahead because of the usage bonus.
- Team C: sinistcha +12.3, farigiraf +11.3, **gourgeistsuper +13.7** (3rd), dragapult +4.8, … rotomwash +1.9, kommoo +1.6, goodra +2.2. Gourgeist-Super comes first of its dex number in this order, so the forms rule doesn't apply to it. Here the cause is the variety cost: it is the 3rd Trick Room row.

The proposed test's assertion would fail today on team A (the Milotic row). Teams A, B and C are the ones `aRealTeamsTopTenReadsRight` selects; my test loops over the first 5 teams instead, so add A, B and C to the loop to be certain it fails.
