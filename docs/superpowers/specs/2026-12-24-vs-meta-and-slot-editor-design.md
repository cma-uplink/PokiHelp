# 0.21.0: Vs the meta made clear, team slot editor cleaned up (design)

Owner, 2026-12-24: "the vs the meta screen is still a bit confusing ... make it clearer and easy to follow"; picked options A–G ("do all").
Same day, on the team slot editor (screenshot of Mega Meganium): tapping the Pokémon picture at the top left does not open its
Pokémon page; "can't these screens look cleaner and more professional and easy to follow but still keep the compact neat look?"
No new features: both screens show what they show today, better.

## Constraints (binding, as for 0.20)
- No new libraries. Pixel design system: PokiMotion tokens, `rememberReducedMotion()`, `rememberFeedback()`, `pokiType`, LabelGroup.
- Text rule: one line, shrink to floor, then ellipsis; one face per row; 48 dp targets; fits 360 dp × 1.3; one gold action per screen state.
- No Row(IntrinsicSize.Min) around PixelButton/SpriteSlot; no fillMaxHeight in heightIn(min)-only or scrolling parents.
- `${AppIdentity.APP_NAME}` not a literal; CRLF working tree. Credits/source lines unchanged in wording and presence.
- Lint 0 errors, warnings not past 17. Every new rule with logic gets a JVM test.

## Part 1: Vs the meta (feature/prep/MassCalcScreen.kt, domain in core/domain/pro/prep)

Today: one direction at a time ("My hits" / "Their hits"), jargon badges ("87.5% OHKO", "2HKO"), "Faster 153-172" reads as a
range, "No damaging move" on a Ghost means Giga Impact can't hit it, no overall answer, settings under the results, a five-line note.

A. Verdict. Pure `matchupVerdict(row: MassRow): Verdict` (WIN / EVEN / LOSE). Hits to KO each way = `cell.ko?.hits`, null cell or
   null ko = never. Fewer hits wins; equal finite hits: FIRST wins, LAST loses, TIE even; both never = EVEN. A summary card on top:
   "Pidgeot vs the top 10" and three counts (Wins, Even, Losses) in the speed scale's tones (green / neutral / red, never gold).
   Tapping a count filters the list to that verdict; tapping it again shows all (filter is part of D's controls).
B. Both sides in every row; the My hits / Their hits switch goes. Row: sprite, name, "#2 · 34.9%" (rank only when live), verdict tag
   on the right; then "You" line (your best enabled move, range, KO words) and "Them" line (their best move, range, KO words);
   then the speed line. Tap still opens the calc (your attack; the calc's swap shows theirs).
C. Plain words, pure functions with tests:
   - KO words: guaranteed → "KO in 1 hit" / "KO in 2 hits"; with chance → "88% to KO in 1 hit"; no KO within the counted hits →
     "No KO in 4 hits" (whatever the calc counts). Percent rounded like percentText.
   - Speed: "You move first · 153 vs 113", "They move first · 172 vs 153", "Speed tie · 153".
   - No hit, you: "Your moves can't hit it" (one enabled move: "Giga Impact can't hit it"). Them: "No attack that hurts you".
   - Range says whose HP once, in the row's spoken text and the guide ("% of their HP" / "% of your HP").
D. Order: "By usage / By trouble" segmented control above the list (trouble = LOSE, EVEN, WIN; usage order within each).
E. Settings first. Under the summary: card "Test against": Top 10/20/30, then the two switches with one-line help:
   "Their top 3 spreads": "Average their 3 most used spreads instead of only the top one."
   "Count Intimidate": "Intimidate lowers the Attack of whoever faces it." The move chips get the label "Moves to test" and the
   caption "Tap a move to leave it out."
F. "How to read this": a small dismissable card above the list, shown until closed once (saved in preferences), with one sample
   row's lines explained in words. Its X is a PixelIconButton; it never comes back once closed.
G. The long note becomes one line ("Each threat uses its most common set.") with a "More" toggle that shows the full text.
Source lines (threat source, credit, set source) stay, in the same places relative to the list.

## Part 2: team slot editor (feature/teams/page/PokemonSheet.kt, SheetHeader.kt, TeamPage.kt nav)

1. Bug: tapping the header sprite (full and compact header) opens that Pokémon's page: new `TeamPageNav.onOpenPokemon(speciesId)`,
   wired in PokiHelpAppUi to `open(entry, Routes.pokemon(id))` (form id when a form is shown). The sprite gets Role.Button and the
   spoken label "Open <name>'s page". A foe's set (own = false) gets it too.
2. Calmer top: the card holding Change / Open calc / Autofill / the credit goes. Change and Open calc sit as one compact row of
   secondary buttons; the Autofill button shows only when there is something to fill (the "nothing left to fill" line goes); the
   live-data credit + format/date line moves to one footer at the bottom of the sheet's scroll.
3. "Most used" chips: options at 0% are not shown (keep at least the current pick); the "Most used" caption sits in the caption
   style, tight above its chips.
4. Ability: a Mega form's ability is a plain line ("After Mega Evolving: Mega Sol") instead of a lone chip; the base abilities keep
   their rows. The Recommended mark is a small check tag that does not compete with the selection fill.
5. Consistent section labels (Ability, Item, Nature, Moves, Stat Points) in one eyebrow style, even spacing (Rhythm), fewer nested
   borders where a card sits inside a card. Compact: nothing grows taller than today.

## Approaches
- Rework in place (chosen): same screens and data, new presentation; smallest risk to the calc numbers.
- Split Vs the meta into tabs (Summary / Details): rejected, adds a step the owner wants gone.
- Replace the slot editor with a new full screen: rejected, the sheet flow is what players know.

## Left to the builders
Exact layout within the system components, tag shapes, test shapes, the guide's exact sample. Release as 0.21.0 with a changelog.
