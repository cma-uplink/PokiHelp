# 0.81.0: Plans that stay with the team

**Why:** a fun tech or Surprise team showed its turns only while it was being built. Once saved, the Game plan and the Battle plan led other Pokémon.
Slow phones also got weaker teams than fast ones, because a clock cut the search. Approved by the owner 2027-01-02.

- `teamPlan(brain, slots)` reads the plan off the team itself, so nothing new is saved: first a partner's raise (`handUp`), else an exact fun tech.
- A plan is only named when the team was clearly built for it (`meant`), raises what its taker beats by 15% of the Top N, and costs at most 35% HP.
- The Game plan shows Lead, Turn 1, Turn 2 in place of the win line; opened, also what stops it and the usual lead.
- The Battle plan leads the plan pair, unless a faster Taunt, no gain, or beating under half of their team stops it. Then it says so and leads as usual.
- Clocks are now safety stops. The number of scored teams limits the search (1,800 and 1,500), so a phone five times slower finds nearly the same teams.
- All 26 techs were built and read. Fixed: a hit that costs over 35% HP counts for nothing, Discharge beats Thunderbolt as the helper's move when they
  raise the same, the tech with the most Pokémon names the plan, no Trick Room on a fast tech, no Protect on a Choice item.

**Considered:** saving the plan with the team (goes stale when the team is edited, and imported teams would have none).
**Limits:** plans of a single Pokémon (Specs Regieleki, No Guard, Destiny Bond) are not named. They need no partner.
