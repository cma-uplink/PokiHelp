package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.feature.teams.megaTeamForm

/** Score points one unit of [anchorSupport] is worth in the Best 6 search (spec 2026-12-25, a call). The shown grade never includes it. */
const val ANCHOR_WEIGHT = 10.0

/** Shares of [anchorSupport]: partners cover its weak types, bring what it needs, and the team's speed plan suits it. */
const val ANCHOR_COVER_SHARE = 0.40
const val ANCHOR_ROLES_SHARE = 0.35
const val ANCHOR_PLAN_SHARE = 0.25

/** An anchor at or above this base Speed is fast: Trick Room works against it. */
const val ANCHOR_FAST = TRICK_ROOM_TOO_FAST

/** The most anchor reasons a partner shows. */
const val ANCHOR_REASONS = 2

/** The Pokémon a team is built around: its team species and the Mega Stone it must hold (a Mega form was chosen), or null. */
data class AnchorTarget(val speciesId: String, val megaStone: String?)

/** [id] as an anchor: a Mega form maps to its team species and its own stone, a battle form to its base; null when the species is not in the data. */
fun anchorTarget(data: GameData, id: String): AnchorTarget? {
    val species = data.speciesById[id] ?: return null
    if (species.isMega && species.megaItem != null) return AnchorTarget(megaTeamForm(data, species), species.megaItem)
    return AnchorTarget(species.outOfBattleId, null)
}

/**
 * What an anchor wants partners to bring. [SPEED] is the speed control that suits its own Speed (see [fitsSpeed]). [ENABLER]: a
 * move that removes its ability drawback (Slow Start, Truant; [ENABLER_MOVES]), Doubles only.
 */
enum class AnchorNeed { ENABLER, SPEED, FAKE_OUT, INTIMIDATE, REDIRECTION }

/** The types the anchor takes double or more from (ability counted), 4× first, then type order. */
fun anchorWeakTypes(anchor: Member): List<String> =
    ALL_TYPES.indices.filter { anchor.takes[it] >= 2.0 }.sortedByDescending { anchor.takes[it] }.map { ALL_TYPES[it] }

private val Member.fast: Boolean get() = form.baseStats.spe >= ANCHOR_FAST

/** Whether [source] is speed control that suits [anchor]: Trick Room for a slow one, anything but Trick Room for a fast one, any for the rest. */
internal fun fitsSpeed(anchor: Member, source: SpeedSource): Boolean = when {
    anchor.slow -> source.trickRoom
    anchor.fast -> !source.trickRoom
    else -> true
}

private fun brings(m: Member, need: AnchorNeed, anchor: Member): Boolean = when (need) {
    AnchorNeed.SPEED -> m.speedSources.any { fitsSpeed(anchor, it) }
    AnchorNeed.FAKE_OUT -> Role.FAKE_OUT in m.roles
    AnchorNeed.INTIMIDATE -> Role.INTIMIDATE in m.roles
    AnchorNeed.REDIRECTION -> Role.REDIRECTION in m.roles
    AnchorNeed.ENABLER -> m !== anchor && m.enabler != null
}

/**
 * What [anchor] needs from partners, in priority order: a partner that removes its ability drawback (a liftable one, Doubles),
 * speed control that suits it, then Fake Out, Intimidate and redirection. A need it brings itself is not listed. Singles keeps
 * speed control and Intimidate only (Fake Out, redirection and ability swaps are Doubles jobs).
 */
fun anchorNeeds(anchor: Member, doubles: Boolean = true): List<AnchorNeed> =
    AnchorNeed.entries.filter { doubles || it == AnchorNeed.SPEED || it == AnchorNeed.INTIMIDATE }
        .filter { if (it == AnchorNeed.ENABLER) anchor.drawback?.liftable == true else !brings(anchor, it, anchor) }

/** Cover share: per anchor weak type, 1 when some partner takes ≤ 0.5× from it; averaged. 1 when it has no weak type. */
fun anchorCover(anchor: Member, partners: List<Member>): Double {
    val weak = ALL_TYPES.indices.filter { anchor.takes[it] >= 2.0 }
    if (weak.isEmpty()) return 1.0
    return weak.count { t -> partners.any { it.takes[t] <= 0.5 } }.toDouble() / weak.size
}

/** Roles share: the part of [anchorNeeds] some partner brings; 1 when it needs nothing. */
fun anchorRolesMet(anchor: Member, partners: List<Member>, doubles: Boolean = true): Double {
    val needs = anchorNeeds(anchor, doubles)
    if (needs.isEmpty()) return 1.0
    return needs.count { n -> partners.any { brings(it, n, anchor) } }.toDouble() / needs.size
}

/**
 * Plan share: a slow anchor (base Speed ≤ [SLOW_BASE_SPEED]) 1 under Trick Room, 0.5 with any speed control, else 0; a fast one
 * (≥ [ANCHOR_FAST]) 1 unless the plan is Trick Room; the rest 1 with any speed control, else 0.
 */
fun anchorPlanFit(anchor: Member, partners: List<Member>, plan: SpeedPlan): Double {
    val control = anchor.speedSources.isNotEmpty() || partners.any { it.speedSources.isNotEmpty() }
    return when {
        anchor.slow -> if (plan == SpeedPlan.TRICK_ROOM) 1.0 else if (control) 0.5 else 0.0
        anchor.fast -> if (plan == SpeedPlan.TRICK_ROOM) 0.0 else 1.0
        else -> if (control) 1.0 else 0.0
    }
}

/**
 * How well [partners] support [anchor], 0..1 (spec 2026-12-25 "Engine"): 0.40 cover + 0.35 roles + 0.25 plan. [plan] is the whole
 * team's [speedPlan]. [chart] is the type chart the members' facts were built with; their multipliers are read from the facts.
 */
@Suppress("UNUSED_PARAMETER")
fun anchorSupport(anchor: Member, partners: List<Member>, plan: SpeedPlan, chart: TypeChart, doubles: Boolean = true): Double =
    ANCHOR_COVER_SHARE * anchorCover(anchor, partners) +
        ANCHOR_ROLES_SHARE * anchorRolesMet(anchor, partners, doubles) +
        ANCHOR_PLAN_SHARE * anchorPlanFit(anchor, partners, plan)

/**
 * Why [partner] was picked with [anchor], at most [ANCHOR_REASONS], all GOOD: "Covers its Ice weakness" (4× first), "Sets Trick
 * Room for it" (slow anchor), "Sets Tailwind for it" (other anchors, Tailwind plan), "Brings Fake Out" and the like for a need;
 * "Removes Regigigas's Slow Start (Skill Swap)" first when it lifts the anchor's drawback.
 */
fun anchorReasons(anchor: Member, partner: Member, plan: SpeedPlan, doubles: Boolean = true): List<Reason> = buildList {
    val enabler = partner.enabler
    if (enabler != null && AnchorNeed.ENABLER in anchorNeeds(anchor, doubles)) {
        add(Reason("anchor:enabler", "Removes ${anchor.name}'s ${anchor.drawback!!.label} (${enabler.name})", 3.5, Tone.GOOD))
    }
    ALL_TYPES.indices.filter { anchor.takes[it] >= 2.0 && partner.takes[it] <= 0.5 }.forEach { t ->
        add(Reason("anchor:cover:${ALL_TYPES[t]}", "Covers its ${ALL_TYPES[t]} weakness", if (anchor.takes[t] >= 4.0) 3.0 else 2.0, Tone.GOOD))
    }
    if (anchor.slow && Role.TRICK_ROOM in partner.roles && AnchorNeed.SPEED in anchorNeeds(anchor, doubles)) {
        add(Reason("anchor:trickroom", "Sets Trick Room for it", 2.5, Tone.GOOD))
    }
    if (!anchor.slow && plan == SpeedPlan.TAILWIND && Role.TAILWIND in partner.roles && Role.TAILWIND !in anchor.roles) {
        add(Reason("anchor:tailwind", "Sets Tailwind for it", 2.5, Tone.GOOD))
    }
    val needs = anchorNeeds(anchor, doubles)
    if (AnchorNeed.FAKE_OUT in needs && Role.FAKE_OUT in partner.roles) add(Reason("anchor:fakeout", "Brings Fake Out", 1.5, Tone.GOOD))
    if (AnchorNeed.INTIMIDATE in needs && Role.INTIMIDATE in partner.roles) add(Reason("anchor:intimidate", "Brings Intimidate", 1.5, Tone.GOOD))
    if (AnchorNeed.REDIRECTION in needs && Role.REDIRECTION in partner.roles) {
        val move = partner.moves.firstOrNull { it.id in REDIRECT_MOVES }?.name ?: "Follow Me"
        add(Reason("anchor:redirect", "Brings $move", 1.5, Tone.GOOD))
    }
}.sortedByDescending { it.points }.take(ANCHOR_REASONS)
