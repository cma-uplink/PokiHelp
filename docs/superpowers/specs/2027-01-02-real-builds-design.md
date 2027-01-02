# 0.79.0: built teams and picks, checked on real teams

**Why:** 0.78.0 checked only "Improve this team". The same check on "Build a team" and on the picks for an empty place (8 Pokémon, 16 tournament
teams) found that Charizard came without its Mega Stone, that the highest scoring pick came first 3 times of 16, that Archaludon led 7 times,
that Dondozo was never offered beside Tatsugiri, and that two Surprise teams were the same six as the first team.

**Approved by the owner** ("Do all", 2027-01-02), with Fun techs following as 0.80.0.

- `usualMega` decides by tournament sets where there are enough, else by usage. A begun set or another Mega on the team decides for itself.
  A Pokémon played both ways (Garchomp) keeps its plain form.
- From three members on, and with no problem to solve, points decide the order. Before that any strong Pokémon adds many points, so help comes first.
- The missing half of a Commander pair comes first; half a pair never takes the last place.
- A Surprise team has two Pokémon none of the other teams has, its weather, and no Pokémon without its usual Mega Stone.
- The first team goes through Improve before it is shown (about one more second on a computer).
- `RealBuildsTest` holds all of this in every run.

**Considered:** ordering every pick by points, also beside one Pokémon. Rejected: known partners (Swampert for Mega Pinsir) fell off the list.
