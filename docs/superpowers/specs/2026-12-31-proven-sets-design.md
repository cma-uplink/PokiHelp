# Sets that win are not complained about (0.69.0)

**Why.** The owner's Choice Scarf Staraptor (Jolly, 32 HP / 2 Atk / 32 Spe, Final Gambit) was told that 15 Speed points serve nothing. Final Gambit deals the user's HP and only trades when it moves first, and a third of Choice Scarf Staraptor run exactly this spread. Over 142 top-8 tournament teams the Set check raised 74 "rare move" warnings, some with fixes that ruin the set, and called Trick on a Choice item a clash.

**Goal.** Advice a good player agrees with, on the screens that exist. No new screens.

**Approaches.** (a) An exception for Final Gambit: cheap, and the next odd set is wrong again. (b) Judge a set by the players who run that set, and stay silent when the app has nothing better. Chosen. (c) Drop the Set check: it still catches real mistakes, such as Protect on a Choice item.

**Design**
1. Set check. Final Gambit's Speed, a fast attacker's full Speed, a tie with a top foe and a Speed players run with that nature are never waste. Trick and Switcheroo fit a Choice item. A rare move's fix has the same category, never uses the stat the nature lowers, and keeps the only attack of one of its own types. A rare-move or Speed warning is shown only when its fix raises the team's score.
2. Judge the set, not the species. Two tournament teams with the same Pokémon, item and move make it a played set. The form's own Smogon row is read as well, because the live ladder never says which nature and points go together.
3. Final Gambit is a KO goal in Tune this set and asks for HP. It is not offered against a Focus Sash or Sturdy. The one-tap styles keep its full HP and its Speed.
4. The Speed line in the slot editor counts the user's own Top N, as the Set check does.
5. `ProvenSetsTest` runs the Set check over every team in the frozen tournament file. More than one warning per five winning teams fails the build, and with it the release.
