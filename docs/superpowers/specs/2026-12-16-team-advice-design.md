# Team advice: suggestions that think like a team builder

Chosen by the owner on 2026-12-16 in five rounds of choices, after a study of top players' team-building videos and reports (named in each rule's source). The owner's list (memory `project-team-advice-redesign`) is binding. Planned as 0.15.0 to 0.17.0. It extends the team page spec (2026-12-15-team-page-design.md) and the Best 6 plans spec (2026-12-15-best-six-plans-design.md); where they differ, this one wins.

## 1. Problem and goal

The team page offers changes a strong player would never make. Its coverage check sees "nothing hits Steel super effectively" and offers a Fire move. If Charizard already knocks out every Steel type with Heat Wave, a second Fire move on Garchomp adds nothing, but the grade rises, so the app offers it. Today's advice counts boxes (a type hit, a role present). It does not know what the team already does, what each move is for, or how much of a job is enough.

**Goal:** every suggestion and check reads one shared picture of what the team already covers. A change counts only when it adds something new: a job the team lacks, a knock-out it could not get, or an answer to a top threat that has fewer than two. Each suggestion names what it fixes, the Pokémon it is for, and its cost in Champions currency, in plain words. The second Fire move scores zero and is never shown.

## 2. The core: one "team needs" model

`NeedsCheck` is worked out once per analysis (team, format, threat list, style) and read by every suggestion, every check, the picker's Fits my team order, Fix it and Best 6. Nothing works out jobs, answers or knock-outs a second way.

```kotlin
data class NeedsCheck(
    val style: StyleRead,                   // found style, second mode, the player's choice
    val jobs: Map<JobKind, JobCount>,       // have, need (from the style), who does it with what
    val protects: Int,                      // members with Protect or Detect
    val threats: List<ThreatNeed>,          // per top threat: hard and soft answers, safe switch-ins, state
    val ko: Map<MoveRef, Map<String, Int>>, // each member's move -> threat id -> hits to knock out (1 or 2)
    val bestKo: Map<String, Int?>,          // threat id -> the team's fewest hits; null: none within 2
    val speed: List<SpeedTier>,             // each member against the threats' real spreads
    val mix: AttackMix,                     // physical and special attackers, types stacked
    val items: List<ItemJob>,               // each held item's job
)
```

It lives in `core/domain/brain/needs/`. `AnalysisCache` keeps it; an edit redoes only the members that changed.

### 2.1 Jobs

"Credit" is what one Pokémon adds to the count. Shown words follow 3.9.

| Job (shown words) | What counts | Credit |
|---|---|---|
| Fake Out | Fake Out | 1 |
| Draws attacks | Follow Me, Rage Powder / Lightning Rod, Storm Drain | 1 / 0.5 |
| Speed control: Tailwind | Tailwind (Prankster noted) | 1 |
| Speed control: Trick Room | Trick Room, with 2 or more slow members (base Speed 60 or less, setter included) | 1, else 0.5 |
| Speed control: Paralysis | Thunder Wave, Nuzzle, Glare, Stun Spore, Zap Cannon | 0.5 |
| Speed control: Slows both foes | Icy Wind, Electroweb, Bulldoze | 1 |
| Speed control: Slows one foe | Rock Tomb, Low Sweep, Scary Face, Mud Shot, Pounce, Drum Beating, Syrup Bomb, String Shot, Cotton Spore | 0.5 |
| Speed control: Moves first | Any attack with priority above 0 except Fake Out; Grassy Glide only for a grounded user with a Grassy setter on the team; Gale Wings Flying moves | 0.5 |
| Speed control: Faster itself | Choice Scarf; Unburden with a consumable; Chlorophyll, Swift Swim, Sand Rush, Slush Rush, Surge Surfer with the matching setter on the team | 0; the weather abilities count 1 for a Weather style |
| Switch-out move | U-turn, Volt Switch, Flip Turn, Parting Shot, Chilly Reception, Shed Tail, Teleport | 1 |
| Intimidate | the ability; a Mega whose base form has it ("until it Mega Evolves") | 1; 0.5 |
| Hits both foes | a damaging spread move (Doubles only) | 1; 0.5 if it also hits a partner that is not immune |
| Sets weather | Drought, Drizzle, Sand Stream, Snow Warning, a Mega's too / Sunny Day, Rain Dance, Sandstorm, Snowscape, Chilly Reception | 1 / 0.5 |
| Sets terrain | the four Surges / the four terrain moves | 1 / 0.5 |
| Screens | Reflect, Light Screen; Aurora Veil only with snow from the team | 1 |
| Healing | Recover, Roost, Soft-Boiled, Slack Off, Milk Drink, Synthesis, Moonlight, Morning Sun, Strength Sap, Wish, Life Dew, Heal Pulse, Pollen Puff, Hospitality, a Grassy setter / Draining Kiss, Drain Punch, Giga Drain, Horn Leech, Leech Life, Matcha Gotcha | 1 / 0.5 |
| Buys a safe turn | Fake Out, Follow Me, Rage Powder, Spore, Sleep Powder, Yawn, Encore, Wide Guard, Quick Guard on a teammate of a turn spender | 1 |
| Stops a foe | Taunt, Encore, Will-O-Wisp, Snarl, Throat Chop, Imprison, Haze, Clear Smog, Disable, Spore, Sleep Powder, Yawn | 1 |

A **turn spender** needs a free turn: Trick Room, Tailwind without Prankster, a move in `SETUP_MOVES`, Shell Smash. Without one, Buys a safe turn is not needed. Speed control counts **modes** with credit 1 or more (two half-credit sources of one mode make 1). Protect is counted per member. The id lists move into `BrainTables.kt`, one table per job, checked by `BrainTablesTest`. `TeamJobs.kt` shows `NeedsCheck.jobs` instead of working jobs out itself.

### 2.2 Answers to top threats

Judged by the page's honest duel judge (`duelJudge`, switched to t2b's turn-by-turn judge, section 8), one on one, with only the weather and terrain the two Pokémon bring (the 2026-12-16 ruling; a teammate's field stays an extra line on the row).

- **Hard answer:** the full-HP duel is a win, and judged again with our Pokémon starting at the HP left after one hit of the threat's chosen move, still a win. Shown: "Beats it and can switch in."
- **Soft answer:** the full-HP duel is a win, the switch-in duel is not. Shown: "Beats it if already out."
- A speed tie that decides the duel is neither.
- **Plan up:** for a Trick Room or Tailwind style, a member that wins only under the team's own Trick Room or Tailwind is a soft answer, never hard, and its row says "with your Trick Room up".
- **Covered:** two answers, at least one hard. **Thin:** answers, not covered. **Open:** none.
- **Left on purpose:** the player can mark a thin or open threat "Leave it"; it moves to a "Left on purpose" list with its counts, and suggestions for it go to the end.
- **Safe switch-in:** takes at most half its HP (highest roll, no critical hit) from each of the threat's four moves, its own Intimidate counted. No win needed.

The judge gains a start-HP input; the calc already reads `Side.hpPercent`.

### 2.3 Knock-outs, speed, attack mix, items

- **KO targets per move:** for each damaging move and top threat, the fewest hits for a likely knock-out (the calc's "likely" rule, spread reduction applied, the field the two bring), kept when 1 or 2.
- **Speed from real spreads:** each threat's ladder spreads and shares give a Speed spread (nature, Stat Points, Choice Scarf share from its items). Each member gets the share of each threat's sets it outspeeds, ties and loses to; reversed under Trick Room, doubled with Tailwind. With the tournament source (section 7), Speed still uses the ladder's spreads for that species; with none, the tournament set, marked "guess" when its Stat Points were guessed.
- **Attack mix:** physical and special attackers (`Member.physical`), members per type and per attacking type.
- **Item jobs:**

| Item | Job | May repeat |
|---|---|---|
| Choice Scarf | Faster itself | no |
| Focus Sash | Lives one hit | no |
| Sitrus Berry, Leftovers | Lasting bulk | yes |
| Resist berries | Lives one named hit | if each names a different hit |
| Life Orb, Choice Band, Choice Specs, Expert Belt, type boosters | More damage | if each names a different knock-out |
| Assault Vest | Special bulk | yes |
| Light Clay; weather rocks; Terrain Extender | Screens, weather or terrain last 8 turns | no |
| Terrain seeds; Mental Herb; White Herb; Weakness Policy; Rocky Helmet | their one effect | no |

Narrow items never repeat a job the team already does, by item or by structure: no Covert Cloak against Fake Out when two Ghost types already ignore it (Cischke). Sitrus and Leftovers may share: Cischke chose Sitrus because it "is applicable to every matchup".

### 2.4 Team style

First match is the style; any later rule that also matches is the **second mode**. "Attacks" never counts Fake Out.

1. **Perish trap:** Perish Song and a trapper (Shadow Tag, Arena Trap, Mean Look, Block).
2. **Trick Room:** a setter and 2 or more slow members with 3 attacks or a set-up move.
3. **Weather (Sun, Rain, Sand, Snow):** a setting ability, and weather use (`Member.uses`) of 1.0 or more by members other than the setter.
4. **Tailwind:** a Tailwind setter.
5. **Bulky set-up:** a set-up move, plus screens, redirection or a second set-up member.
6. **Hyper offense:** 4 or more members with 3 attacks, no screens, no healing move (abilities don't count).
7. **Balance:** everything else.

Summary shows "Style: Trick Room (found)" with our icon. A tap lists the styles; the choice shows "(your choice)" with "Use found style" to go back, kept per team id in Preferences (saved teams, backups and shares keep their format).

**Needs per style** (Speed control counts modes):

| Need | Hyper offense | Tailwind | Trick Room | Weather | Balance | Bulky set-up | Perish trap |
|---|---|---|---|---|---|---|---|
| Fake Out | 1 | 1 | 2 | 1 | 1 | 1 | 1 |
| Draws attacks | 0 | 0 | 1, or a 2nd Fake Out | 0 | 0 | 1 | 0 |
| Speed control modes | 1 | 2, one Tailwind | 2, one Trick Room | 1 | 1 | 0 | 1 |
| Switch-out moves | 0 | 1 | 1 | 1 | 2 | 1 | 1 |
| Intimidate | 0 | 1 | 1 | 1 | 1 | 1 | 1 |
| Hits both foes | 2 | 2 | 1 | 2 | 1 | 1 | 0 |
| Sets weather | 0 | 0 | 0 | 1 | 0 | 0 | 0 |
| Screens | 0 | 0 | 0 | 0 | 0 | 1 | 0 |
| Healing | 0 | 0 | 0 | 0 | 1 | 1 | 0 |
| Buys a safe turn | 1 with a spender | 1 | 2 | 1 with a spender | 1 with a spender | 1 | 1 with a spender |
| Stops a foe | 0 | 0 | 0 | 0 | 1 | 0 | 1 |
| Protect | 4 | 4 | 3 | 4 | 4 | 4 | 4 |

Every setter and set-up member also needs Protect or a Focus Sash. A need of 0 means never suggested; having it is fine. With a second mode, Speed control and Buys a safe turn take the higher need.

**Weights** multiply a suggestion's value by the kind of problem it fixes:

| Problem kind | HO | Tailwind | TR | Weather | Balance | Set-up | Perish |
|---|---|---|---|---|---|---|---|
| New knock-out on a top threat | 1.5 | 1.5 | 1.5 | 1.5 | 1 | 1 | 0.5 |
| Answer to a thin or open threat | 1 | 1 | 1 | 1 | 1 | 1 | 1 |
| Safe switch-in | 0.5 | 0.5 | 0.5 | 0.5 | 1.5 | 1 | 1 |
| Speed tier | 1.5 | 1.5, with Tailwind | 1, slower is better | 1 | 1 | 0.5 | 0.5 |
| Bulk target | 0.5 | 0.5 | 1 | 0.5 | 1 | 1.5 | 1 |
| Missing job | 1 | 1 | 1 | 1 | 1 | 1 | 1 |

All numbers sit in `Weights.kt`.

## 3. The suggestion rules

One ranked list replaces the checklist's fixes (`Checklist.kt`), its coverage and spread move offers, and the grade-gain order of `GapFiller` and `fitNumbers`. Each rule has a test (section 10).

**3.1 One job, one move.** A move counts only if, added to the team, it (a) raises a job below the style's need, (b) lowers `bestKo` on a top threat (none to 2 hits, or 2 to 1), or (c) makes its holder a new hard or soft answer to a thin or open threat. Otherwise its value is zero and it is not shown. A Fire move on Garchomp when Heat Wave and Flare Blitz already reach the same hits on every top threat scores zero. The same test marks a **dead move** on a set: no needed job, no knock-out the team lacks, and not the move its holder wins any answer duel with. Sources: Wolfey, "I don't want two moves doing the same job"; Cischke dropped Moonblast from Lunala because Flutter Mane had it; Arsal ran no Grass move on Venusaur; bsmifffy dropped Fake Out from Sneasler.

**3.2 Every move names its target.** On the Pokémon sheet each damaging move says what it is for: "Earth Power: knocks out Heatran in 2 hits, the only one on your team", or "Hits both foes". A dead move says "Nothing your team doesn't already do". Source: Kelch, a move's reason "must name a target".

**3.3 Fix the set first, then a teammate, then a new Pokémon.** When the problem is one member (a dead move, wasted Stat Points, "does little"), changes to its moves, ability, nature, Stat Points and item come before replacing it, then an owned Pokémon, then one not owned. Source: ck49 fixed Golisopod's set with Drill Run instead of dropping it.

**3.4 Teammate first for a shared weakness.** A shared weakness is a type 3 or more members are weak to, or 2 are weak to and none resists or is immune. Its fix is a teammate that resists or is immune **and** knocks out the type's top users (top threats carrying it) in 2 hits or less. Set changes for it (resist berry, Protect, coverage) come after every teammate fix, as "Patch" rows. Sources: Cybertron, Rillaboom "patches up your matchup against Water types"; Wolfey answered Heatran's Ground weakness with Ninetales.

**3.5 One slot, two jobs.** A suggestion that fixes two or more open problems sits in a higher group than one that fixes one; a teammate is valued by all it fixes. Sources: bsmifffy's Scarf Garchomp answered Charizard and Raichu; Arsal's Venusaur; TheBattleRoom, each slot must patch a weakness and add a threat.

**3.6 Two answers is enough.** A covered threat gets no more suggestions; a third answer adds nothing. Thin and open threats no suggestion fixes are listed under "Gaps you're leaving". Sources: bsmifffy step 5; Arsal, "you can't cover everything".

**3.7 Cheapest fix first.** Champions costs (Wolfey's guide):

| Change | Cost |
|---|---|
| Stat Points | 5 VP per point added to a stat; points taken away cost nothing |
| An owned Pokémon whose saved build has the needed move or ability | free |
| A new move | 250 VP |
| Ability or nature | 500 VP |
| An owned item or Mega Stone | free |
| An item or Mega Stone not owned | its price from the cost table |
| A Pokémon not owned | last; 2,500 VP when it is in today's offers (6.5) |

Prices come from a bundled data file, `assets/meta/costs.json`, sent by the data pipeline like the others. An item with no known price ranks after 500 VP changes, before Pokémon not owned, and says "price not known". An owned species with no saved build is treated as knowing none of its moves. **Owned items and Mega Stones** are a new "Items" tab in My Pokémon (search, a tick per item, Mega Stones grouped), kept by an `OwnedItemsStore` on DataStore like `CollectionStore`, and included in backups.

**Order:** group (two or more problems, one problem, patches), then VP cost, then kind (set change, owned teammate, not owned), then value. For a one-member problem 3.3's order wins over cost; for a shared weakness 3.4's does. A teammate placed into a full team costs no VP, but its value is what it fixes minus what the replaced Pokémon brought (jobs below need, answers, knock-outs), and that loss is shown as a cost.

**3.8 Stat Points only up to a threshold.** A Stat Point suggestion reaches a named threshold with the fewest points, through `optimizeSpread` (`core/domain/pro/prep/SpreadOptimizer.kt`): a knock-out in fewer hits on a top threat, a named top-threat hit survived at 15 of 16 rolls or more, or a Speed tier. **Wasted points:** points that, taken down to the stat's next jump point, change no knock-out, no listed survival and no Speed order against any top threat's sets: "4 Speed points pass no one new". Source: Arsal raised Floette's Special Attack only to knock out Kingambit after Calm Mind; extra Charizard Special Attack "doesn't move the needle".

**3.9 Every suggestion shows fix, cost and target, in plain words.** A row: the change ("Garchomp: Rock Slide in place of Dragon Claw"), the fix with its target ("A second answer to Mega Charizard Y: knocks it out in 2 hits"), the cost ("250 VP; loses Dragon Claw, which had no target"). The list is complete: Summary shows the first five and "All suggestions (N)". Plain words in every mode, Pro too:

| Never shown | Shown instead |
|---|---|
| OHKO, 2HKO | knocks out in one hit, in 2 hits |
| check, counter, hard or soft answer | beats it and can switch in; beats it if already out |
| STAB | its own type |
| pivot; spread move; redirection | switch-out move; hits both foes; draws attacks |
| win condition; dead slot | your closer; does little |
| speed creep; speed tie | one point faster; same Speed, a coin flip |
| EVs | Stat Points |

## 4. Checks on the team page

Each check is one row: our pixel icon, a state word (Fine, Watch, Problem), at most two lines, a tap for detail, and a Fix button that opens the list filtered to it. Each entry gives the trigger and the wording style. Checks marked (0.16) ship in 0.16.0.

1. **Speed tiers and ties.** Per member against each threat's real spreads: "Garchomp, 154: faster than 14 of 20 top Pokémon. Same Speed as 60% of Mega Floette: a coin flip." Two of yours at one Speed: "Flutter Mane and Koraidon are both 205: you can't tell which moves first." Gap numbers: the fewest Stat Points that pass 10% or more extra of a threat's sets: "One point more (155) passes the Mega Floette at 154. 5 VP." Slowest first under Trick Room. Sources: Cischke's creep targets; ck49's 94 Speed "nobody runs"; Nails' nature shares.
2. **Bulk targets.** Up to three hits per member: the threat's chosen move in its answer duels and the strongest hit of each threat it switches in on safely. "Survives Kingambit's Sucker Punch, 16 of 16." A miss within 12 Stat Points: "12 Stat Points in HP survive Heat Wave in Sun, 60 VP."
3. **Attack mix and stacking.** Problem at 5 attackers of one kind, Watch at 4: "5 of 6 attack physically: one Intimidate or Will-O-Wisp cuts most of your damage." Three of one type: "3 Water types." Source: TheBattleRoom.
4. **Pivots and type loop.** "2 switch-out moves; Balance wants 2." For each Fire, Water and Grass top threat, a member that resists it and hits it super effectively, else: "Nothing takes Rillaboom's Grass hits and hits back." Source: the balance guide's loop.
5. **Safe switch-ins per threat.** On each Threats row: "Safe to switch in: Incineroar, Gholdengo" or "Nothing switches in safely". Source: the balance guide's "no safe switch" window.
6. **Plan checklist.** For Trick Room, Tailwind and weather styles: modes ("2 modes: Trick Room, Moves first"); setter protected (Protect or Focus Sash, and a teammate with Fake Out or that draws attacks: "Farigiraf is protected: Protect, and Fake Out from Incineroar and Rillaboom"); what stops the plan among the top threats' sets (Taunt, Imprison, their Trick Room or Tailwind, Psychic Terrain, Encore, Haze, Roar, Whirlwind, Fake Out on the setter, a rival weather setter), each with who carries it and who beats them: "Taunt: Whimsicott (31%). Kingambit beats Whimsicott." Source: Cybertron's Trick Room denial list.
7. **Plan B** (0.16). For the same styles, open threats with the plan off and on: "Without Trick Room, 9 of 20 top Pokémon have no answer; with it, 3." Problem at 6 or more off. Suggests a Pokémon that works alone or a second mode. Sources: bsmifffy step 6; Cischke, a Pokémon "entirely reliant on the presence of another" is a weakness.
8. **Outlast timed effects** (0.16). Balance and Bulky set-up: turns the team can wait out Tailwind (4) and Trick Room (5) with Protect, Fake Out and switch-out moves: "You can wait out 3 of Trick Room's 4 turns that matter." Source: the balance guide, stall "with intention".
9. **Enabler and lone attacker** (0.16). "Nothing keeps Floette safe while it uses Calm Mind." Only one member with knock-outs on 5 or more top threats: "Camerupt does most of your damage." Answers that all need one teammate's plan: "Venusaur only wins its duels in Sun." Source: TheBattleRoom, "not too focused".
10. **Blocks a teammate** (0.16). Two Mega Stones whose holders both need to Mega Evolve; two setters of different weather or terrain; Psychic Terrain beside priority; a move that hits its partner (as `TeamJobs.quaking` does). "Golisopod and Charizard both need to Mega Evolve: never bring them together." Source: Cischke's Indeedee blocking Lunala's Trick Room.
11. **Mirror match** (0.16). When the team's Mega or style matches a top threat's: the Speed and move that win the mirror. "Your Mega Floette sits at 154 like most: a coin flip in the mirror." Source: Nails, "whoever's Floette is faster".
12. **Before you cut a slot** (0.16). Before a filled slot is replaced: "Gholdengo is your only hard answer to Kingambit and one of two to Sneasler. It brings Nasty Plot." Source: Nails on Kingambit.
13. **Your closer and does little** (0.16). The closer: the attacker with most hard answers among members with a set-up move or that gain from the team's field, or the player's tag. Does little: no job below need, no answer to a top threat with fewer than 3 answers, not the closer: "Regieleki answers 1 of 20 top Pokémon and brings nothing your team lacks." Source: Wolfey's "dead slot".
14. **Combined knock-outs** (0.16). For thin and open threats: two members whose attacks knock it out together in one turn (mean damage summed) when neither does alone. "Sneasler's and Garchomp's Rock Slides knock out Mega Charizard Y together." Source: bsmifffy.
15. **Two Megas, two modes** (0.16). Fine when one is fast and one slow, or one works without Mega Evolving; then `TeamScorer.megaPart`'s wasted-Mega penalty is not applied. "Mega Camerupt (slow) and Mega Raichu Y (fast): two modes. You bring one." Sources: Cybertron; Wozniak, "one fast and one slow".
16. **Team modes** (0.16). Each mode's four, by jobs and answers, never leads, with the threats it covers: "Trick Room mode: Farigiraf, Camerupt, Sylveon, Incineroar. Covers 16 of 20." Source: Arsal's two modes.

## 5. Building

### 5.1 Build around one Pokémon (0.16)
A seven-step flow, one screen each, from Teams or a member's "Build around this". It writes a normal team.
1. **Your star and why:** what it beats among the top threats.
2. **Its real weakness first:** what beats it, top threats only, worst first, and the one thing it can do nothing to: "Kingambit resists both its attacks and moves first with Sucker Punch." Source: Wolfey built around Heatran's low damage, not the flashy trick.
3. **Smallest core:** teammates ranked by how many of step 2's threats they beat together; each names the weaknesses it adds. Source: bsmifffy, "I'd be out of slots".
4. **Zoom out:** the core against every top threat; the next pick answers what breaks it.
5. **What to leave:** "Leave it" on thin and open threats.
6. **Last slots:** a patch for the weakest matchup or a plan B, ranked by section 3.
7. **Test:** opens the team page; match log results (6.1) show here.

**Keep-your-star guard:** nothing in this flow removes the star; a change that removes its two closest partners says "This makes a different team" first. Source: bsmifffy's warning about logic tunnels. **Start from a meta gap:** step 1 may start from a style the top threats answer poorly instead: "Only 4 of 20 top Pokémon can stop Trick Room." Source: Wozniak.

### 5.2 The smarter Best 6 (0.16)
t2b's Best 6 plans (plan picker, three teams two Pokémon apart, rules, strong pairs, What should I get next) stay, scored by `NeedsCheck`: the plan's job blueprint becomes the style's needs table, plan fit is its members' suggestion value, threat credit stops at two answers, and every set follows 3.1 and 3.2. "Around a Pokémon" opens 5.1. No lead advice.

## 6. Results and extras (0.17)

1. **Win rate per Pokémon and per team version** from the match log (`MatchRecord.teamHash`, `myBrought`) joined to team history: per version, games and win rate; per Pokémon, games brought and win rate when brought. Under 10 games: "Few games". Source: Kelch's 85% with Golisopod.
2. **Matchup table against a chosen team:** yours by theirs, each cell "beats, switches in", "beats if out" or "loses"; below, their speed control and their Pokémon that rest on one answer of yours. No leads.
3. **Weather fight check:** against each top threat's weather or terrain setter, which stays when both come in together (the slower setter's, a Mega's after Mega Evolution, as `turnOne`) and what each does to your members: "Pelipper is in 18% of teams. Your Torkoal is slower, so your Sun stays when both come in together."
4. **Fast and slow copies:** My Pokémon keeps several builds per species; each shows its Speed and "fast copy" or "slow copy" when two differ by 20 Speed or more. Suggestions pick the copy that fits the style. Source: Wolfey.
5. **Recruit helper:** the player picks today's ten offers from a list; each is ranked by section 3 for the chosen team: "Sneasler: beats Kingambit, which you have no answer to. 2,500 VP to keep, or a 7-day trial."
6. **Tracker turn counters:** Light Clay makes screens 8 turns, a weather rock weather 8, Terrain Extender terrain 8. Your items are known; a foe's only once revealed (`Reveal.item`), else the timer shows "?".

## 7. Threat list settings

One setting shared by Threats, Speed, Damage, the needs check, suggestions and Best 6: **Top 10, 20 or 30** (default 20), **source Smogon ladder or tournament teams** (default ladder). Ladder: `UsageFormat` ranks and most used sets, as today. Tournaments: species ranked by how many current-regulation teams in `TeamListFile` carry them; sets from tournament top 8 (`TourTeam.slots`) when present, else the ladder's. The header names the source and its dates. It replaces `TOP_THREATS` (20, page) and `SCORED_THREATS` (12, brain) with one value in Preferences.

## 8. Releases

**0.15.0, suggestions that make sense:** section 2; section 3 except item suggestions; checks 4.1 to 4.6; style; threat settings; owned items and Mega Stones (for costs).
- From **t2b**, only the judge: `TurnDuelJudge.kt`, the `Duel.kt` fixes and the `duelJudge` switch, with its failing tests 1 to 7 settled as its report proposes (accept the Eruption and Fake Out flips, move the one-use filter into `Duel.Fighter`, copy the bout's turns into shown hits). The start-HP input is added there.
- From **t2a**: `FixItSheet.kt` and the `Problem` buttons as the filtered list, `settledAnalysis` and `solves` to prove a fix before it is shown, `BeforeAfter.kt` as is. `fixOptions`' candidate picking is replaced by section 3.
- Replaces: `Checklist.kt`'s fixes and coverage and spread offers; the `Jobs` class in `TeamJobs.kt`; `ThreatsPart`'s answer counts; `fitNumbers`' grade-gain order (its usage nudge stays, at most half). The grade stays; its Fake Out, Intimidate, redirection, speed and spread parts read job counts and style needs, so it never disagrees with the list.
- Reuses: `GapFiller.rank` for teammate candidates, `BuildAdvisor.learnable` and `replaceIndices` for moves, `optimizeSpread`, `speedOrder`, `turnOne`, `memberFacts`, the calc.

**0.16.0, building:** section 5; checks 4.7 to 4.16; item suggestions by need (2.3's table drives `ItemAdvisor`, no repeated jobs, owned items free). t2b's Best 6 UI (`BestSixPlans`, `BestSixExtras`, `BestSixMore`, `PlanIcons`) and engine (`PlanJudge`, `PlanWriter`, `PlanReady`) merge here, rescored by `NeedsCheck`; its failing tests 8 and 9 are settled here.

**0.17.0, results and extras:** section 6, reusing `MatchLog`, `TeamHistory`, `turnOne`, the collection's builds and the tracker's `FieldKey`.

## 9. Out of scope

Leads, what to click, turn-by-turn advice and game plans. Bring-four help is only the team modes of 4.16. No Tera. Usage only chooses the threat list and the picker's small nudge, never advice.

## 10. Quality bar

**Every rule has a test** on a real team worked by hand to a strong player's standard, on frozen copies of the data and usage files in test resources. If the frozen data disagrees with a verdict, the verdict is checked again by hand and the test says why; it is never changed only to match the code. Where a source gave no item or fourth move, the fixture picks one and no verdict depends on it.

1. **bsmifffy's Gholdengo team:** Gholdengo (Life Orb; Make It Rain, Shadow Ball, Nasty Plot, Protect), Sneasler (Grassy Seed, Unburden; Close Combat, Dire Claw, Rock Slide, Protect), Rillaboom (Miracle Seed, Grassy Surge; Fake Out, Grassy Glide, Wood Hammer, U-turn), Incineroar (Rocky Helmet, Intimidate; Fake Out, Flare Blitz, Parting Shot, Knock Off), Garchomp (Choice Scarf; Earthquake, Stomping Tantrum, Rock Slide, Dragon Claw), Charizard (Charizardite Y; Heat Wave, Solar Beam, Air Slash, Protect). Expected: Hyper offense; Fake Out 2, so Fake Out scores zero on every member; Mega Charizard Y covered with a hard answer; combined knock-out by Sneasler's and Garchomp's Rock Slides on Mega Charizard Y; Earthquake named as hitting Gholdengo, Sneasler, Rillaboom and Incineroar and weakened in Grassy Terrain; Ghost among gaps left, not a forced fix.
2. **Wolfey's Heatran team:** Heatran (Heatranite; Protect, Heat Wave, Earth Power, Magma Storm), Alolan Ninetales (Light Clay, Snow Warning; Blizzard, Aurora Veil, Protect, Encore), Regieleki (Life Orb; Wild Charge, Volt Switch, Thunderbolt, Protect), Rillaboom (Assault Vest, Grassy Surge; Fake Out, Wood Hammer, Grassy Glide, U-turn), Basculegion (Choice Scarf; Wave Crash, Flip Turn, Last Respects, Aqua Jet), Garchomp (its Z Mega Stone; Draco Meteor, Earth Power, Power Gem, Protect). Expected: Balance; 3 switch-out moves, none suggested; Aurora Veil counts as screens and Light Clay's job is "screens last 8 turns"; Encore counts for Stops a foe; Moves first (Grassy Glide, Aqua Jet) meets the speed need, so no Tailwind or Icy Wind is listed as missing; two Megas read as two modes, no wasted-Mega penalty; if any member "does little", it is Regieleki.
3. **Arsal's Floette and sun team:** Incineroar (Sitrus Berry, Intimidate; Flare Blitz, Fake Out, Parting Shot, Throat Chop), Sinistcha (Kasib Berry, Hospitality; Matcha Gotcha, Rage Powder, Trick Room, Protect), Floette (Floettite; Moonblast, Dazzling Gleam, Calm Mind, Protect), Garchomp (Choice Scarf; Rock Slide, Earthquake, Dragon Claw, Stomping Tantrum), Charizard (Charizardite Y; Heat Wave, Solar Beam, Weather Ball, Protect), Venusaur (Focus Sash, Chlorophyll; Sludge Bomb, Earth Power, Sleep Powder, Protect). Expected: Sun with second mode Bulky set-up; Chlorophyll with Drought meets the speed need; no Grass move among Venusaur's suggestions; Earth Power names its targets; two Megas read as two modes; the mirror check notes Floette's Speed against the top Mega Floette sets.
4. **Cybertron's Camerupt Trick Room team:** Camerupt (Camerupite; Heat Wave, Earth Power, Ancient Power, Protect), Incineroar (Sitrus Berry, Intimidate; Fake Out, Parting Shot, Darkest Lariat, Flare Blitz), Rillaboom (Life Orb, Grassy Surge; Fake Out, Wood Hammer, Grassy Glide, U-turn), Farigiraf (Trick Room, Helping Hand, Psychic, Protect), Sylveon (Pixilate; Calm Mind, Hyper Voice, Moonblast, Protect), Raichu (Raichunite Y; Zap Cannon, Focus Blast, Thunderbolt, Protect). Expected: Trick Room; Fake Out 2 meets the need; Farigiraf protected; Trick Room stoppers among the top threats listed, each with who beats its carrier; modes Trick Room, Paralysis, Moves first; Camerupt's Water weakness met by Rillaboom, so no resist berry ranks above it; two Megas read slow and fast.
5. **Two Fire moves:** Charizard (Charizardite Y; Heat Wave, Solar Beam, Air Slash, Protect), Incineroar (Sitrus Berry, Intimidate; Fake Out, Flare Blitz, Parting Shot, Knock Off), Garchomp (Choice Scarf; Earthquake, Rock Slide, Dragon Claw, one empty move), Whimsicott (Focus Sash, Prankster; Tailwind, Moonblast, Encore, Protect), Basculegion (Life Orb; Wave Crash, Aqua Jet, Last Respects, Protect), Kingambit (Black Glasses, Defiant; Kowtow Cleave, Sucker Punch, Iron Head, Protect). Expected: Tailwind; every Fire move any of the six learns scores zero and none is listed; Garchomp's empty move is only offered a move that names a target or a job.

Also: one unit test per rule in section 3, including that no word from 3.9's "Never shown" column appears in any shown string; a suggestion is shown only after `settledAnalysis` agrees it solves what it claims; the needs check takes under 300 ms for a full team against 20 threats on a mid-range phone, the full list under 3 seconds with "Checking changes…" meanwhile.

**Layout:** compact at 320dp with font scale 1.3: whole words, no mid-word breaks, no pills, one right-aligned value column, chrome clamped near 1.15x while body text scales, 12dp between blocks, a small sprite on every Pokémon row. **Accessibility:** 48dp targets, icon plus word for every state, text 14sp or more, a contentDescription on every icon and row, reduced motion respected. **Art:** our own code-drawn HD voxel pixel icons for styles, jobs, checks and field chips; no generators. **Images:** Pokémon images from Showdown only.
