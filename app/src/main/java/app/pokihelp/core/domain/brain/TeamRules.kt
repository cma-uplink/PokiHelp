package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.Terrain

/*
 * What a player expects of any proposed team, whatever its score: one rule set for Best 6's pool search ([BestSix]), [TeamSearch] and
 * the choice between them ([bestOfBoth]). The score rewards each tool on its own, so without these rules a team with two Fake Out users
 * and two Tailwind setters won by 0.4 points (0.48.0 on the live ladder of 27 Dec 2026).
 */

/** A job a team wants at most [limit] members for: one slot does it, a second is a wasted slot. [extra]: one too many, in plain words. */
private class CrowdedJob(val limit: Int, val extra: String, val does: (Member) -> Boolean)

private const val MAX_SUPPORT = 2

/** [limitedJobs]' Tailwind bit: [BestSix] lets a second setter in at a cost ([ruleCost]), for a small collection with little else. */
internal const val TAILWIND_JOB = 1 shl 5

/** [limitedJobs]' Fake Out bit: a Perish Song team wants two. */
internal const val FAKE_OUT_JOB = 1

private val CROWDED_JOBS = listOf(
    CrowdedJob(1, "Second Fake Out user") { Role.FAKE_OUT in it.roles },
    CrowdedJob(1, "Second redirector") { Role.REDIRECTION in it.roles },
    CrowdedJob(2, "Third Intimidate user") { Role.INTIMIDATE in it.roles },
    CrowdedJob(1, "Second screens setter") { m -> m.moveIds.any { it in SCREEN_MOVES } },
    CrowdedJob(MAX_SUPPORT, "Third support Pokémon") { it.support },
    CrowdedJob(1, "Second Tailwind setter") { Role.TAILWIND in it.roles },
    CrowdedJob(1, "Second weather setter") { FIELD_SETTER_ABILITIES[it.ability]?.weather == true },
)

/**
 * What putting [inc] in the place of [out] beside [others] takes from the core of a team, or null: its only Mega, or, for the same
 * Pokémon with another set, the last attack of the type it hits hardest with ("Wood Hammer goes, no other Grass attack stays"). One
 * rule for Improve, Fit team and a matchup's fix ([jobBreak]) and for Check gaps ([GapSearch]).
 */
internal fun coreLoss(out: Member, inc: Member, others: List<Member>): String? {
    if (out.isMega && !inc.isMega && others.none { it.isMega }) return "${out.name} is your only Mega"
    if (inc.id != out.id) return null
    fun type(m: Member, v: Move) = AbilityEffects.typeAfterAbility(m.ability, v)
    val main = out.coverage.filter { type(out, it) in out.types }
        .maxByOrNull { it.power * hitChance(it, out.ability) * (if (it.category == "Physical") out.hitStats.atk else out.hitStats.spa) } ?: return null
    val kept = type(out, main)
    return if (inc.coverage.any { type(inc, it) == kept }) null else "${main.name} goes, no other $kept attack stays"
}

/** A move this share of players run on a Pokémon is what it is brought for: Grassy Glide on Rillaboom (98%). */
internal const val STAPLE_SHARE = 0.75

/**
 * The move in place [p] of [s] ([m]) is one no suggestion takes away (owner 2027-01-01, Grassy Glide on Rillaboom): most players run it
 * ([STAPLE_SHARE] of its sets on the ladder, in the monthly file or on tournament teams), or it is the only attack of its own type that moves first, Grassy Glide where [team] sets Grassy Terrain.
 */
internal fun stapleMove(b: DefaultTeamBrain, team: List<Member>, s: TeamSlot, m: Member, p: Int): Boolean {
    val id = s.moves.getOrNull(p) ?: return false
    if ((b.choice.moveShare(s, id) ?: 0.0) >= STAPLE_SHARE) return true
    val terrain = if ((team + m).any { FieldKind.GRASSY in it.sets }) Terrain.GRASSY else Terrain.NONE
    return m.firstStrikes(terrain).singleOrNull()?.id == id
}

/** The first bit after the ones [crowdedJobs] uses, for callers that add rules of their own. */
internal val TEAM_RULE_BITS: Int = 1 shl CROWDED_JOBS.size

/** The limited jobs [m] does, one bit each. */
internal fun limitedJobs(m: Member): Int = CROWDED_JOBS.foldIndexed(0) { i, v, j -> if (j.does(m)) v or (1 shl i) else v }

/**
 * The jobs too many members do, as bits; 0 for a team that keeps the rules. [jobs]: each member's [limitedJobs]. [fixed]: the ones of
 * the members the user chose (anchor, must-haves): they may do a job as often as they like, but no pick joins them in it.
 */
internal fun crowdedJobs(jobs: List<Int>, fixed: List<Int> = emptyList()): Int = CROWDED_JOBS.foldIndexed(0) { i, v, j ->
    val n = jobs.count { it shr i and 1 == 1 }
    if (n > j.limit && n > fixed.count { it shr i and 1 == 1 }) v or (1 shl i) else v
}

/** The first crowded job [m] would join [others] in, in plain words ("Second Fake Out user"); null when it joins none. */
internal fun crowdedJobLine(others: List<Member>, m: Member): String? {
    val own = limitedJobs(m)
    val bits = crowdedJobs(others.map(::limitedJobs) + own) and own
    return CROWDED_JOBS.filterIndexed { i, _ -> bits shr i and 1 == 1 }.firstOrNull()?.extra
}

/**
 * Score points a team must win by to be shown without a Mega, or with a second Tailwind setter, over one that keeps the rule: every
 * team holds one Mega, and Tailwind is one member's job. 3 points is more than what separates the search's own three best teams on the
 * live ladder (1.8), so only a team that is better by more than a choice between good teams passes. Never part of a shown score.
 */
internal const val RULE_MARGIN = 3.0

/** What a search takes off a team of [ms]: [RULE_MARGIN] when it is full with no Mega, and again for more Tailwind setters than one or the [fixed] ones. */
internal fun ruleCost(ms: List<Member>, fixed: List<Member> = emptyList()): Double {
    val noMega = ms.size >= TEAM_SIZE && ms.none { it.isMega }
    val setters = ms.count { Role.TAILWIND in it.roles }
    val extra = setters > 1 && setters > fixed.count { Role.TAILWIND in it.roles }
    return (if (noMega) RULE_MARGIN else 0.0) + if (extra) RULE_MARGIN else 0.0
}
