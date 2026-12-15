# Release K "Explorer" (design)

Date: 2026-12-15. The owner looked at another Champions site, asked what is useful there, and picked all 16 options below.
Ships after 0.13.0 as its own release. The ideas are generic (usage lists, filters, a glossary); layout, text, icons and
art are our own. Nothing is copied from the other site: no text, images, layout or data.

Binding rules: `release-c-rules.md` and `pro-brief.md` (house pixel design system, light weights, no rounded corners, no
new libraries, 48dp targets, 14sp body text, an icon and a word for every status, 320dp at font 1.3 to 411dp, Showdown as
the only image source, sample data labelled).

## 1. The 16 features

**Dex and search**
1. Usage-ranked lists: Items, Abilities and Moves can sort by "Most used", each row showing its usage %, with a source line.
2. Deep move filters: kind (punching, sound, slicing, wind, powder, ball and bomb, pulse, biting, healing, dance), category,
   target (one target, both foes, all adjacent, self, ally or field), priority, power, accuracy; search also matches the
   move's description.
3. Richer search rows: type mark plus key facts ("Physical · 100 BP · Hits both foes"); items show their icon.
4. Browse by type: 18 type tiles with the number of Champions Pokémon; a tile lists them, most used first, then by BST.

**Learn**
5. Battle effects guide: status, weather, terrain and field effects, explained in our own words with the numbers Champions
   uses, plus every move, ability and item that causes or blocks each one. Linked from the calc's status and field areas
   and from global search.
6. Regulation history: each regulation with dates, what it added and removed, and which of the user's teams are legal in it.
7. Own HD type icons: 18 original pixel symbols used in type chips, pickers, the type chart, search and the calc.
8. Colour-coded stat bars: five bands with a word ("Low", "Below average", "Average", "High", "Very high"), so colour is
   never the only signal.

**Meta**
9. Data source switch: "Ladder" (Showdown), "Tournaments" (Limitless top placings) or "Side by side", with the sample size.
10. Tier list: S, A, B, C from ladder usage and tournament presence; tapping a Pokémon shows why it is there.
11. Team cores: the most common pairs and trios on top tournament teams, with counts; "Start a team" from a core.
12. Team search: tournament teams containing the chosen Pokémon, items or moves; copy to My teams.

**Pokémon page and speed**
13. Speed rank badge on the Pokémon page ("Speed 90 · #354"); opens Stat tiers at that row.
14. Tournament results on the Pokémon page: recent top placings with the team, event and date.
15. Builds with and without the Mega Stone on the Usage tab.
16. Minimum Speed column in Stat tiers (0 SP, Speed-lowering nature) with "slowest first" for Trick Room.

## 2. Tracks

| Track | Branch | Owns | Starts |
|---|---|---|---|
| K0 data | `k0-data` | `data-pipeline/*`, `data/*.json`, bundled copies in `app/src/main/assets/`, additive fields in the app's data models, and their tests | now |
| K-icons | `k-icons` | `core/designsystem/art/TypeIcons.kt`; then `TypeChip.kt`, `TypePickerSheet.kt`, type chart axes | now |
| K1 dex | `k1-dex` | features 1-4: `feature/dex/*` except the detail page, `feature/search/*` | after K0 and 0.13.0 |
| K2 learn | `k2-learn` | features 5-6: new `feature/effects/*`, `feature/regulation/*` | after K0 |
| K3 meta | `k3-meta` | features 9-12: `feature/meta/*`, `core/data/meta/*` | after K0 and 0.13.0 |
| K4 page | `k4-page` | features 8, 13-16: the Pokémon detail files, `StatBar.kt`, `feature/speed/*` | after K0 and 0.13.0 |

Each track also adds its own routes (additive lines in `PokiHelpAppUi.kt`), tests, a CHANGELOG line and a report.

## 3. Data (K0)
All new fields are optional with defaults. Schema numbers do not change, so released app versions still read the files.
- **Move kinds** in `champions.json`: add `wind`, `powder`, `dance` and `heal` to the flags already extracted.
- **Overall usage** in `usage.json`, per format: `itemUsage`, `abilityUsage`, `moveUsage` as `[{id, pct}]`. `pct` is the
  share of Pokémon on teams that run it, weighted by each Pokémon's usage and computed from the full chaos file, not from
  the per-Pokémon top lists.
- **Mega split** (feature 15): the chaos stats list Megas as their own entries, so K4 can combine the Mega and base entries.
  K0 checks this holds for every Mega in the data and reports any exception.
- **Regulation history** in a new `data/regulations.json`: `[{id, name, start, end, added, removed}]` (species and item ids).
  Derive additions and removals from Showdown's own format data and its git history at each change. Leave a field out, with
  a note in the report, when Showdown does not give a reliable answer. Never fill gaps from memory or from another fan site.
- **Effects** in a new `data/effects.json`: `[{id, kind, name, summary, details, causes, blocks}]`. Numbers come from
  Showdown's Champions mod, because Champions changes some of them (paralysis and freeze, for example). Text is ours.
  `causes` and `blocks` are generated from move, ability and item data where possible; any hand-made list has a test that
  every id exists.

## 4. Derived in the app, no new data
- Tournament usage, cores and team search come from `tournaments.json` (top-8 teams). Show the number of teams beside every
  percentage, and "Small sample" under 50 teams.
- Tier list score: the mean of the Pokémon's percentile in ladder usage and in tournament presence; ladder only when there
  is no tournament data. S is the top 5% of used Pokémon, A the next 10%, B the next 20%, C the rest above 1% usage. The
  screen explains this in two lines and calls it a usage tier list, not a strength ranking.

## 5. Order
0.13.0 first. K0 and K-icons run now because they touch files nobody else is editing. K1 to K4 then run in parallel from a
main that contains both. A quality and device pass follows, then the release.

## 6. Rulings
- Ruling: overall usage is computed in the pipeline — the app only has top-8 lists, which undercount niche items — cost if
  wrong: a slightly bigger file.
- Ruling: regulation history comes only from Showdown's data — it is the one source already in use that records legality over
  time — cost if wrong: some regulations show dates without full lists.
- Ruling: the tier list is named as usage-based — the data measures popularity, not strength — cost if wrong: less hype.
- Ruling: ranked stats, rental codes and the Battle Pass are left out — no source we may use, or a server would be needed —
  cost if wrong: a later release.
