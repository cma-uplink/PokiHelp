package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.SPREAD_TARGETS

/*
 * What Build around says about its Pokémon before a build: the set it plays, what partners should bring and why, and the most used foes that
 * beat it. Every line is a duel, a damage calc or a Speed comparison against the scored Top N; nothing here ranks or scores a team.
 */

/** One thing a partner should bring ("Speed control") and [why], one short line. */
data class PartnerNeed(val name: String, val why: String)

/** A foe that wins the duel, with its best attack into the anchor: null when it wins without a KO in reach. */
data class AnchorThreat(val foe: Member, val best: WeakHit?)

data class AnchorBrief(val slot: TeamSlot, val needs: List<PartnerNeed>, val beatenBy: List<AnchorThreat>)

/** Foes under "Threatened by". */
const val BRIEF_THREATS = 3

/** The set [id] plays as [role]: the role's own set, else the user's best saved build, else the proposed one; a Mega with its stone. */
fun anchorBuild(b: DefaultTeamBrain, id: String, role: AnchorRole): TeamSlot? {
    anchorRoleSet(b, id, role)?.let { return it }
    val t = anchorTarget(b.data, id) ?: return null
    val species = b.data.speciesById[t.speciesId]?.takeIf { s -> b.roster.any { it.id == s.id } } ?: return null
    val saved = b.ownedPool.filter { it.candidate.speciesId == species.id && it.candidate.source == BuildSource.OWNED_BUILD }
        .mapNotNull { e -> b.member(e.candidate.slot)?.let { e.candidate.slot to b.soloValue(it) } }.maxByOrNull { it.second }?.first
    return (saved ?: b.proposed(species, t.megaStone)).let { s -> if (t.megaStone != null) s.copy(item = t.megaStone) else s }
}

/** [m]'s duels against the Top N as its [plan] has them: with Speed reversed under Trick Room. */
internal fun planCells(m: Member, plan: SpeedPlan): DoubleArray = if (plan == SpeedPlan.TRICK_ROOM) m.cellsTr else m.cells

/** CPU work: call it off the main thread. Null when the data no longer has [id]. */
fun anchorBrief(b: DefaultTeamBrain, id: String, role: AnchorRole = AnchorRole.AUTO): AnchorBrief? {
    val slot = anchorBuild(b, id, role) ?: return null
    val m = b.member(slot) ?: return null
    val g = GuidedBuild(b)
    val spots = g.weakSpots(m)
    return AnchorBrief(slot, partnerNeeds(b, m, spots), beatenBy(g, m))
}

/** The most used foes that win the duel under [plan], the anchor's own by default. */
internal fun beatenBy(g: GuidedBuild, m: Member, plan: SpeedPlan = guidedPlan(m), limit: Int = BRIEF_THREATS): List<AnchorThreat> {
    val cells = planCells(m, plan)
    return g.b.threats.indices.filter { it < cells.size && loses(cells[it]) }.sortedByDescending { g.b.weights[it] }.take(limit).map { k ->
        val foe = g.b.threats[k]
        AnchorThreat(foe, g.threats.firstOrNull { it.member.slot == foe.slot }?.let { g.bestInto(it, m) })
    }
}

/** What the anchor lacks ([anchorNeeds]) and the types it can't take, each with what makes it worth a place. */
internal fun partnerNeeds(b: DefaultTeamBrain, m: Member, spots: List<WeakSpot>): List<PartnerNeed> {
    val n = b.threats.size
    val list = anchorNeeds(m, b.doubles).mapNotNull { need ->
        when (need) {
            AnchorNeed.ENABLER -> m.drawback?.let { PartnerNeed("Skill Swap", "Takes its ${it.label} away") }
            AnchorNeed.SPEED -> {
                val before = b.threats.count { it.speed > m.speed }
                if (before > 0) PartnerNeed("Speed control", "It moves after $before of the top $n") else null
            }
            // Only a single-target move can be drawn away.
            AnchorNeed.REDIRECTION -> spots.firstOrNull { s -> s.hits.any { it.threatens && !it.spread } }?.let { PartnerNeed("Redirection", "Draws ${it.type} moves away") }
            AnchorNeed.FAKE_OUT -> PartnerNeed("Fake Out", if (Role.TRICK_ROOM in m.roles) "A safe turn to set Trick Room" else "A safe turn for its first hit")
            AnchorNeed.INTIMIDATE -> spots.flatMap { it.hits }.filter { it.threatens && it.attack.category == "Physical" }.distinctBy { it.threat }.size
                .takeIf { it > 0 }?.let { PartnerNeed("Intimidate", "Softens the physical hits of $it of the top $n") }
        }
    }
    val cover = spots.filter { s -> s.hits.any { it.threatens } }.take(2).map { it.type }
    return list + if (cover.isEmpty()) emptyList() else listOf(PartnerNeed("Cover", "Takes ${cover.joinToString(" and ")} hits for it"))
}

/** [th]'s heaviest live attack into [m], neutral ones too; null when nothing it carries hurts [m]. */
internal fun GuidedBuild.bestInto(th: SwitchThreat, m: Member): WeakHit? = attacksInto(th, m).minWithOrNull(compareBy({ it.hits ?: Int.MAX_VALUE }, { -it.percent }))
