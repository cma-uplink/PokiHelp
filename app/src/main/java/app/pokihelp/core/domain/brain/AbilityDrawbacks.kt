package app.pokihelp.core.domain.brain

/**
 * An ability that holds its own Pokémon back (spec 2026-12-25 §12). [powerCut]: the share of its Power credit it loses while the
 * drawback holds. [halfAtkSpe]: duels run with Attack and Speed halved (Slow Start). [duelPower]: its hits count this much in duels
 * (Truant acts every other turn). [liftable]: a partner's [ENABLER_MOVES] is worth bringing for it (a need and a Best 6 pool
 * variant). [reason]: the member's line while no partner lifts it; [limit]: the Build-around profile line, when it has one.
 */
enum class Drawback(
    val ability: String,
    val label: String,
    val reason: String,
    val limit: String?,
    val powerCut: Double,
    val halfAtkSpe: Boolean,
    val duelPower: Double,
    val liftable: Boolean,
) {
    SLOW_START("slowstart", "Slow Start", "Slow Start: half Attack and Speed for 5 turns", "Slow Start: weak for its first 5 turns", 0.5, true, 1.0, true),
    TRUANT("truant", "Truant", "Truant: moves only every other turn", "Truant: moves only every other turn", 0.75, false, 0.5, true),
    DEFEATIST("defeatist", "Defeatist", "Defeatist: half Attack and Sp. Atk below half HP", null, 0.1, false, 1.0, false);

    /** Its duels differ from the lifted ones. */
    val inDuels: Boolean get() = halfAtkSpe || duelPower < 1.0
}

private val DRAWBACKS = Drawback.entries.associateBy { it.ability }

/** The drawback of [ability], or null. */
fun drawbackOf(ability: String?): Drawback? = ability?.let(DRAWBACKS::get)

/**
 * Partner moves that remove or replace an ally's ability in Doubles. Role Play is not one: it copies the target's ability onto the
 * user and leaves the target's own in place.
 */
val ENABLER_MOVES = listOf("skillswap", "entrainment", "worryseed", "simplebeam", "gastroacid")

/**
 * Whether [m]'s drawback is lifted on [team]: Doubles only (a partner's move can't reach it in Singles), and some other member
 * carries an enabler. Allocation-free: the search calls it for every team it scores.
 */
fun drawbackLifted(m: Member, team: List<Member>, doubles: Boolean): Boolean {
    if (m.drawback == null || !doubles) return false
    for (o in team) if (o !== m && o.enabler != null) return true
    return false
}

/** [m]'s drawback while nothing on [team] lifts it, else null. */
fun activeDrawback(m: Member, team: List<Member>, doubles: Boolean): Drawback? =
    m.drawback?.takeIf { !drawbackLifted(m, team, doubles) }

/**
 * "Removes Regigigas's Slow Start (Skill Swap)" for each teammate drawback [partner] lifts, when it is the first enabler on [team]
 * (one partner gets the credit). GOOD, with points the size of the Power the drawback would cost.
 */
fun enablerReasons(partner: Member, team: List<Member>, doubles: Boolean): List<Reason> {
    val move = partner.enabler ?: return emptyList()
    if (!doubles || team.firstOrNull { it.enabler != null } !== partner) return emptyList()
    return team.filter { it !== partner && it.drawback?.liftable == true }.map { m ->
        Reason("enabler:${m.id}:${partner.id}", "Removes ${m.name}'s ${m.drawback!!.label} (${move.name})", 2.0, Tone.GOOD)
    }
}

/** Usage ranks that earn [usageBonus]: rank 1 earns [USAGE_BONUS_MAX], tapering to 0 at this rank. */
const val USAGE_BONUS_RANKS = 50
const val USAGE_BONUS_MAX = 0.3

/** The usage-proven bonus in solo value: [USAGE_BONUS_MAX] at rank 1, straight down to 0 at [USAGE_BONUS_RANKS]; 0 past it or unranked. */
fun usageBonus(rank: Int?): Double {
    if (rank == null || rank < 1 || rank >= USAGE_BONUS_RANKS) return 0.0
    return USAGE_BONUS_MAX * (USAGE_BONUS_RANKS - rank) / (USAGE_BONUS_RANKS - 1)
}

/** The reason a pick shows when [usageBonus] is what put it in. */
const val USAGE_BONUS_REASON = "Seen often in real battles"
