# Every problem comes with its fix (0.75.0)

Approved by the owner on 2027-01-01 ("DO ALL").

**Why:** Defense names a problem, finds the best change and applies it on the spot (0.74.0). Threats, Offense and Speed do not, two screens show different points for the same Pokémon, and weak swaps are offered.

**Goals**
- Threats, Offense and Speed use the same fixer as Defense: changes to a set first, then up to three swaps, each with what it gains and costs. One tap applies, Undo takes it back.
- On a full team, Choose Pokémon counts what is lost when the replaced Pokémon leaves.
- No swap that gains almost nothing (under 0.5 points) or brings as many shared weaknesses as it closes. The screen says "No swap is worth it" and why.
- Plain words for every line that explains the grade.
- The message after a fix says what it did to the grade.

**Not goals:** new pages or tools, a predicted win rate, changes to how teams are graded.

**Approaches**
1. One shared search over the engine's existing gaps (chosen): the same rules and the same rows on every tab.
2. Send every tab to the builder: already there, but the player leaves the tab and answers questions first.
3. A separate search per tab: would drift apart again.

**Rules:** the tab's own judge has to agree that the problem is solved before a fix is shown. The main Pokémon, the Mega, locked members and the only speed setter never leave. The only same-type attack of a type never goes. A team with a free place gets set changes, then the builder to add a Pokémon. Foes with a changed set, or from one chosen team, still open the builder.
