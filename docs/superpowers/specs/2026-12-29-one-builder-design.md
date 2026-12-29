# One team builder: design

Date: 2026-12-29. Status: the owner chose approach B and approved the outline in chat on 2026-12-29, with the changes under "Choices, never one answer". Built after the new design (0.52.0), as its own releases.

## Why

The app has about nine tools that build or change a team: Best 6, Build around, Step by step, Improve team, Check gaps, Suggest a Pokémon, Fit team, Fit whole team and Optimize vs meta. They overlap, search in different ways and can give different answers. The owner finds this confusing and wants few features that each do everything well.

The goal: anyone can take a favourite Pokémon and get a team that beats most of the meta, understand why it works, and have fun choosing. The app guides; the player decides.

## Goals

- One button and one builder for making, improving and tuning a team.
- One shared plan, one meta list and one score behind every suggestion.
- The player can lock anything and the app does the rest.
- Every suggestion has a best pick, several real alternatives and the player's own choice, each explained in plain words with its cost.
- All styles: Trick Room, Tailwind, both in one team, hyper offense, balance, weather, Perish Song.

## Not goals

- Beating the whole meta. The target is most of it.
- A predicted win percentage. The app says "beats 16 of the top 20".
- Changes to the Dex, Calc, Meta, Battle tracker, match log or saved teams, except for the buttons that lead to the old tools.

## What would make it a failure

- The player feels there is only one right Pokémon.
- The same team comes back every time.
- A suggestion ignores what a player knows: a blocked Fake Out, a slow Pokémon in Tailwind, a removed speed setter.
- Two places in the app disagree about the same team.

## Approaches

| | What it means | Trade-off |
|---|---|---|
| A. One menu | Today's buttons in one pop-up | Quick, but still nine tools with different answers |
| **B. One builder (chosen)** | One button, one shared plan; the tested calculations become parts of it | The biggest change to the screens |
| C. Start over | New calculations from zero | Loses the calibration against real tournament teams |

The owner chose B.

## The button and the pop-up

One button. It reads **Build a team** where there is no team or an empty one, and **Improve this team** where there is one. Both open the same pop-up.

```
What do you want to do?

> Make it better overall     Raise the grade
> Beat the meta              Pick top 10 to 50, or certain Pokémon
> Build around a Pokémon     Start from your favourite
> Fix a weakness             "I keep losing to Trick Room"
> Only tune the sets         Same six; new points, items, moves

How much may I change?   Sets only | 1-2 Pokémon | Anything
Style   Any | Trick Room | Tailwind | Both | Hyper offense |
        Balance | Weather | Perish Song
Keep    [Mega Pinsir, locked] [+]
```

- On an empty team "Make it better overall" reads **Build me a strong team** and needs no favourite: it is what Best 6 does today, with the player's own Pokémon first when they marked any. Fix and Tune are dimmed there.
- Styles that a release cannot build yet are not shown.
- A choice that cannot work now is dimmed and says why (tuning needs at least one Pokémon with moves).
- Other pages open the same builder with the question filled in: "Fix" at a foe opens "Fix a weakness" with that foe; "Build a team around it" on a Pokémon's page opens "Build around a Pokémon".
- "How much may I change?" is a hard limit. "Sets only" never swaps a Pokémon.
- The style is a wish, not a permission. When it needs a protected Pokémon to go, or more changes than allowed, the builder says so before it searches and offers the two ways out: allow it, or keep the style the team has.
- The number of top Pokémon is the app-wide setting, so the grade is the same everywhere. For Pokémon picked by hand there is no second grade: the page shows the team's normal grade and "beats 3 of your 4".
- The main Pokémon is a mark on the team that the player can set and change. Without one it is the Mega. It no longer depends on the team's name.

## Locks

- The player can lock a Pokémon, a move, the item, the ability, the nature and the Stat Points, on any member.
- A locked thing never changes, in any choice, on any path. This is tested for every kind of lock and every path.
- When a lock costs the team something, the builder says so once, in one line, and respects it.
- Locks are saved with the team. Moves can already be locked today; those locks carry over.
- A lock on a move, item, ability, nature or points also keeps the Pokémon itself on the team, as a locked move does today. A lock on the Pokémon keeps the Pokémon and its Mega Stone; the rest of its set may still be tuned. "Lock the whole set" locks everything.
- Two locks that cannot both hold (an item locked on two members, a move the Pokémon cannot learn) are named at once, before any search.

## Choices, never one answer

This is the owner's main point. For every place in the team the builder shows three things:

1. **Best pick.** One Pokémon, marked as the best, with the full reason why.
2. **Also good.** Several different alternatives, not two or three. Each says what it does as well, what it does less well than the best pick, and when it is the better choice.
3. **Choose my own.** The player can pick any Pokémon. The builder says honestly how it fits and never blocks it.

A partner does not have to resist the attack. These all count as good partners, and each alternative shows which one it is:

| Kind | Meaning |
|---|---|
| Takes it safely | Immune, or takes little |
| Takes it and hits back | Neutral damage, survives, and knocks out the attacker or nearly |
| Threatens the attacker | Would not like the hit, but beats the Pokémon that bring it |
| Pulls or blocks it | Redirection, Wide Guard, screens, Intimidate, a changed weather or terrain |
| Fills a gap | Hits what the main Pokémon cannot, or beats foes it loses to |

```
Who helps Mega Pinsir against Rock?

BEST PICK
Swampert            Takes it safely
 ✓ Half from Rock and Fire, nothing from Electric
 ✓ Hits Rock Pokémon back with Water
 ✓ Wide Guard blocks Rock Slide for both of you
 ✓ Weak only to Grass, which Pinsir takes well: switch back and forth
 ! Slow: first in Trick Room; in Tailwind faster than foes without one
 [Add]

ALSO GOOD
[name]   Takes it and hits back     [Add]
[name]   Threatens the attacker     [Add]
[name]   Fills a gap                [Add]
Show more

Choose my own Pokémon  >
```

- The alternatives are of different kinds where the numbers allow it, not five Pokémon that do the same thing.
- "Show more" goes on as long as useful picks exist. When only two or three make sense, the list is short and says so.
- A tap on an alternative opens its full reasons and "Compared with the best pick": better at, worse at.
- **Not for me** removes a pick and asks why: don't like it, don't own it, wrong style. The answer counts for this team, and the next pick takes its place.

**Choose my own.** After a choice, one honest summary: *Great fit*, *Works, with a catch* or *Risky*, then both sides:

```
Charizard            Risky here
 ▲ Takes 4× from Rock, like Pinsir: one Rock Slide can hit both
 ▲ Shares Pinsir's Electric weakness
 ✓ Resists Fire
 ✓ Fire hits the Steel Pokémon that resist Pinsir
 [Add anyway]   [See better fits]
```

Added anyway, it counts as the player's choice: the builder locks it and builds the rest so that its weak spots are covered.

## Building around a Pokémon

The player goes step by step, can skip, go back, or tap **Finish it for me** at any point. Example: Mega Pinsir (Bug and Flying, base 105 Speed, Aerilate). The numbers are those after Mega Evolving; before it, Pinsir is pure Bug, slower, and its Normal moves stay Normal. The page says which form it means.

1. **Its set and its job.** The player locks what must stay (Thrash, Quick Attack); the builder fills the rest. It shows what the Pokémon knocks out in one or two hits, and what walls it.
2. **Its speed plan.** Tailwind, Trick Room, both, or neither, each with what it wins and loses against the real speeds of the meta. Trick Room can also be the answer to a foe that is faster, for example under its own Tailwind. When the foe is already slower, the plan says not to set it.
3. **What stops it.** Its weak types (Rock 4×; Fire, Electric, Ice and Flying 2×), only as far as top Pokémon really carry such moves, with the damage.
4. **Who helps against that.** The three-part choice above.
5. **Support.** Speed setter, Fake Out, redirection, Wide Guard, screens, Intimidate: what keeps the main Pokémon alive and the plan working.
6. **Fill the gaps.** Attack types and foes that are still open.
7. **Finish the sets.** Moves, items, abilities, natures and points for all six, chosen together. Every point has a purpose the page can name: "survives this", "outspeeds that".

After every choice the plan is worked out again, so the next step already knows the new weak spots, speeds and jobs.

## Improving a team

- **Make it better overall:** the changes that raise the score most, within the chosen limit.
- **Beat the meta:** the same, weighted on the chosen top 10 to 50, or on the Pokémon the player picks.
- **Fix a weakness:** a foe, a type, a style (Trick Room, rain) or a lost match. The same three-part choice: best fix, also good, my own.
- **Only tune the sets:** the same six.

## Not the same team every time

- "Not for me" and "Show more" lead to different Pokémon, not the same idea again.
- At the end: up to three teams that play differently, when three good ones exist. If not, the page says so.
- Nothing is random: variety comes from the player's choices. The time limits stay, so a very slow phone may stop earlier; the page then says so and offers "Keep looking".

## Before anything changes

- Old and new side by side: grade, what the team now beats, **what it gives up**, and why.
- Every change can be ticked on or off, and the score shown is the real score of exactly the ticked changes.
- One Undo takes back everything that was applied, and only that.

## Rules every suggestion follows

- Real sets from live data, damage from the app's own calculation, both sides' Speed.
- Abilities, items, weather, terrain, priority and what blocks it, Tailwind and Trick Room on both sides, moves that hit both sides and the own partner.
- Which four come to the battle, who leads, and how the team wins.
- The main Pokémon and the only speed setter are never removed without asking.
- Sets make sense: physical attackers get Attack, natures fit the plan, items fit the moves.
- A cost is always stated.
- "Don't suggest" lists hold. A Pokémon the player picks by hand is always allowed.

## Styles that need new work

- **Tailwind and Trick Room in one team.** Picks know this style. The grade counts every speed source of such a team but does not judge each mode with the four Pokémon that would use it, and the game plan calls the team "Tailwind". Both need to change.
- **Perish Song.** No style, role or team score for it exists. It needs trapping, stalling and turn counting: who sings, who keeps the foe in, how the team survives three turns. Rules, a role and a team style first; the battle simulation does not play it out. Only offered with Pokémon that can really do it: few learn the move, and Mega Gengar is the only one with Shadow Tag.

## What happens to the old tools

| Today | Becomes |
|---|---|
| Best 6, Build around, Step by step | Build a team |
| Improve team, Check gaps, Suggest a Pokémon, Fit whole team | Improve this team |
| Fit team, Optimize vs meta, Make spread, Autofill | Only tune the sets |
| Fix, Find fixes | The same builder with the problem filled in |

No old button stays beside the new one. What they could do that the outline above does not name (own Pokémon only, leave out, skip the most used, proven cores, set check, "Why not this one?") moves into the builder: as limits in the pop-up, or as reasons in the choices. Old drafts of Step by step open in the new builder.

## Singles

The new builder works for Doubles and Singles. In Singles there is no partner, so redirection, Wide Guard and the like are not offered, and the battle uses three Pokémon.

## Examples to judge it by

Checked by reading the result as a player would, not only by the score:

- Mega Pinsir with Thrash and Quick Attack locked. Swampert is among the first picks against Rock, and alternatives of other kinds are shown.
- Mega Camerupt: Water 4× and Ground are its weak spots; Pelipper, Dragonite, a Grass type or Hisuian Decidueye come up as partners that switch back and forth with it.
- Mega Meganium, Clawitzer, Grimmsnarl, Farigiraf, Heatran and Swampert: the only Trick Room setter and the screens stay.
- A Pokémon that fits badly, chosen by hand, gets an honest "Risky" with both sides and is still added.

## Constraints

- No new library. The time limits of the calculations and the calibration margin of 10 against tournament teams stay.
- The app's look, 48 dp tap areas, large text, 320 dp phones, tablets, landscape, dark mode, Reduce motion.
- Work runs off the main thread, shows progress and can be cancelled.
- Plain words. No game shorthand without an explanation.

## Order of work

Each part is its own release and leaves the app complete.

1. **The shared plan and Improve:** the plan, all locks, the main Pokémon mark, the three-part choice (best pick, also good, my own, Not for me), and "Improve this team" with better overall, beat the meta, fix a weakness and only tune the sets. Improve team, Check gaps, Suggest a Pokémon, Fit whole team, Optimize vs meta, Fix and Find fixes go.
2. **Build a team:** build me a strong team, and build around a Pokémon step by step. Best 6, Build around and Step by step go; until then they stay as they are on the Teams page, and nowhere else. The slot editor's own tools move to "Only tune the sets" for one Pokémon.
3. **More styles:** both speed modes in one team, then Perish Song.

"Only tune the sets" works for the whole team or for one Pokémon. In the slot editor it opens for that Pokémon, with the two things players do by hand kept inside: fill the empty parts with the most used set at once, and choose exact goals (survive this, outspeed that).

## Left to the builder

- Which calculation of today serves which part, and how the shared plan is stored.
- The exact order rules for "Also good", and the limits between great fit, catch and risky, as long as the example teams of the owner come out sensible to a player.
- Screen layouts, within the app's design.
