# Plan-first grading (0.66.0)

Approved by the owner on 2026-12-30 ("yes build it as 0.66.0 and continue until its released").

## Why

A Mega Pinsir Trick Room team that beats Champion-tier players scored 58 C, below the popular sets of the same six (69). The score
compared single Pokémon one on one and looked for a checklist of popular moves. It never asked what the team does once its plan is up.

## What changes

1. **Slow is read from the build.** A Pokémon counts as slow for Trick Room by its base Speed as before, or when it is built for it: a
   Speed-lowering nature with no Speed points, or a real Speed no higher than a plain base-60 Pokémon has (Iron Ball counted).
2. **Hand-ups count** (`HandUp.kt`). A teammate that raises a Pokémon: a super-effective hit on its Weakness Policy, a Dark hit or Beat
   Up on Justified, a stat drop aimed at Contrary, Defiant or Competitive; a Contrary user's own Leaf Storm or Superpower. The duels are
   fought again with the raise. A duel only won that way is **half an answer**: the plan can be stopped.
3. **A trade is half an answer.** Final Gambit from a faster Pokémon with enough HP takes a foe with it.
4. **Set-up is answered by the plan too.** Setting your own Trick Room ends theirs and turns a Tailwind round; Final Gambit removes the setter.
   Feint, Unnerve, Knock Off and Speed drops that open the way for a team with a real plan count as half a tool.
5. **The 2v2 battles play it.** Charm and other drops may be aimed at the user's own partner when it gains, and so may an attack that sets off
   its Weakness Policy or Justified.
6. **The search tries it.** Both halves of a combo go in together, and slow hard hitters and Iron Ball sets go in whatever their usage.
7. **Surprise team.** Beside the safe team the builder shows the best team with an unusual plan: the turns, what it costs, what stops it.
   Only when it is close to the safe one in score; none is better than a bad one.

## Rules kept

Never a win percentage. Roles first, the setter and the Mega are never swapped out. Every claim comes from the calc. No limit is a clock that changes
the shown score.

## Checks

- The video team's real sets score above the popular sets of the same six.
- Taking away half of a combo lowers the score.
- The gap between top tournament teams and random teams stays (`ScoreCalibrationTest`), and random teams do not rise on average.
- The two Trick Room teams of the owner's second video do not fall.
- Best 6 stays inside its time budget.

## Approaches weighed

- *Raise a few weights for combo moves.* Cheap, but it bends the score to one team and pays for moves that do nothing.
- *Play whole 4v4 games.* The closest to real play, far too slow on a phone.
- **Chosen: fight the existing duels and 2v2s in the state the plan creates.** Same calc, same caches, small cost, and it explains itself.
