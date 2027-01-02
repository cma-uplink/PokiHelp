# 0.80.0: Fun techs

**Why:** the owner asked whether the app knows plans such as Simple Beam Dondozo, Skill Swap with Huge Power or Speed Swap for a fast Eruption, and
wanted them listed "with the mons that can pull it off, how, and what it achieves", for people who want fun teams. Approved 2027-01-02 ("Do all").

- `funTechs(brain)` holds 26 techs. Each names candidates in order of how well known they are; the first that wins enough is shown, else the best one.
- Every number comes from the calculator against the Top N: duels won, knockouts in one hit or turn, or foes put to sleep before they move.
  A tech counts when it adds 15% of the Top N and wins 40% of it (25% for knockouts). The rest stay listed under "Just for fun".
- The same plan engine feeds the grade (`handUpFrom`): Speed Swap, After You, Skill Swap, Simple Beam with Commander, Rage Fist, Decorate, Dragon Cheer.
  As before, a duel only won with a plan is half an answer.
- "Build this team" hands the begun team, its key parts locked, to the builder that runs in the background. Kangaskhan keeps its two moves.
- One way in, on an empty team: "Proven cores and fun techs", with a switch between the two. Without tournament results only the techs show.

**Considered:** a page of its own in the menu (one more button, against the owner's rule of few features), and a hand-written list with fixed numbers
(wrong as soon as the meta moves).
**Limits:** a Speed Swap is read as Speed stages that never pass the giver's Speed. Improve may still offer Kangaskhan a third move.
