package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.Bans
import app.pokihelp.core.domain.brain.Job
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.TRICK_ROOM_TOO_FAST
import app.pokihelp.core.domain.brain.jobsOf
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.speedPlan
import app.pokihelp.core.domain.damage.WEATHER_NEGATE
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.itemName

/** A member's role choice on the team screen: [AUTO] picks one from its jobs and the team's speed mode. */
enum class RoleChoice(val label: String, val role: SpreadRole?) {
    AUTO("Auto", null), OFFENSE("Hyper offense", SpreadRole.OFFENSE), BALANCED("Balanced", SpreadRole.BALANCED),
    DEFENSIVE("Defensive", SpreadRole.DEFENSIVE), STALL("Stall", SpreadRole.STALL), SUPPORT("Support", SpreadRole.SUPPORT),
}

/** The role Auto picks and why, in a few words: "Support: sets Trick Room". */
data class AutoRole(val role: SpreadRole, val why: String)

/** Heal moves that make a bulky set a stall one. */
private val STALL_HEALS = setOf("recover", "roost", "slackoff", "softboiled", "moonlight", "morningsun", "synthesis", "strengthsap", "shoreup", "milkdrink", "wish")

/**
 * Auto's role for [m] on a team with speed plan [plan] (roles first, as Improve team reads them): a support job with fewer than two
 * attacks, or no attacker job, is Support; a heal move on a bulky non-attacker is Stall; the Mega and frail attackers are Hyper offense;
 * a bulky attacker is Balanced.
 */
fun autoRole(m: Member, plan: SpeedPlan): AutoRole {
    val jobs = jobsOf(m)
    val supportJobs = jobs - Job.ATTACKER
    val trWord = if (plan == SpeedPlan.TRICK_ROOM && m.planSpeed < TRICK_ROOM_TOO_FAST) ", minimum Speed for Trick Room" else ""
    return when {
        Job.TRICK_ROOM in jobs && Job.ATTACKER !in jobs -> AutoRole(SpreadRole.SUPPORT, "sets Trick Room")
        Job.TAILWIND in jobs && Job.ATTACKER !in jobs -> AutoRole(SpreadRole.SUPPORT, "sets Tailwind")
        Job.ATTACKER !in jobs -> AutoRole(SpreadRole.SUPPORT, supportJobs.joinToString(", ") { it.label }.ifEmpty { "few attacks" })
        m.moveIds.any { it in STALL_HEALS } && m.bulky && !m.isMega -> AutoRole(SpreadRole.STALL, "bulky, with a heal move")
        m.isMega -> AutoRole(SpreadRole.OFFENSE, "the Mega, attacker$trWord")
        m.bulky -> AutoRole(SpreadRole.BALANCED, "bulky attacker$trWord")
        else -> AutoRole(SpreadRole.OFFENSE, "attacker$trWord")
    }
}

/** How [m] reads Speed on a team with [plan]: slow members of a Trick Room team (and the setter) under Trick Room, Tailwind teams doubled. */
fun memberSpeed(m: Member, plan: SpeedPlan): MetaSpeed = when {
    plan == SpeedPlan.TRICK_ROOM && (m.planSpeed < TRICK_ROOM_TOO_FAST || Job.TRICK_ROOM in jobsOf(m)) -> MetaSpeed.TRICK_ROOM
    plan == SpeedPlan.TAILWIND && Job.TAILWIND !in jobsOf(m) -> MetaSpeed.TAILWIND
    else -> MetaSpeed.PLAIN
}

/** One member's proposal: its role (and Auto's reason), the plan, the current spread scored the same way, and what it gives up. */
data class MemberOptimize(
    val slot: Int, val name: String, val role: SpreadRole, val autoWhy: String?, val before: MetaPlan, val after: MetaPlan,
    val changes: List<Pair<String, Pair<String, String>>>, val loses: String?, val notes: List<String>,
    /** S5: the team score with only this change, against the team as it is (null without a scorer). */
    val teamScore: Pair<Double, Double>? = null,
    /** S5: why a change that lowers the team score is still offered (the role asked for it), or why it was dropped. */
    val scoreNote: String? = null,
) {
    val changed: Boolean get() = changes.isNotEmpty()
}

/** The team proposal: per chosen member, and the team with every proposal applied ([team] for a subset). */
data class TeamOptimize(val original: List<TeamSlot>, val members: List<MemberOptimize>, val top: Int) {
    /** [original] with the proposals of [chosen] slots applied: nature, Stat Points, item and (S4) the moves the role picked. */
    fun team(chosen: Set<Int>): List<TeamSlot> = original.mapIndexed { i, s ->
        val m = members.firstOrNull { it.slot == i && i in chosen && it.changed } ?: return@mapIndexed s
        applyPlan(s, m.after)
    }
}

/** [s] with [p]'s nature, Stat Points, item and, when the plan picked moves, its moveset. */
fun applyPlan(s: TeamSlot, p: MetaPlan): TeamSlot {
    val moves = if (p.moveChanges.isNotEmpty() && p.moves.isNotEmpty()) List(4) { p.moves.getOrNull(it) } else s.moves
    return s.copy(nature = p.nature, sp = p.sp, item = p.item, moves = moves)
}

/** "Moves" change row: the old and new sets, the moves that stay left out. */
private fun movesRow(data: GameData, old: List<String>, new: List<String>): Pair<String, Pair<String, String>> {
    fun name(id: String) = data.movesById[id]?.name ?: id
    return "Moves" to (old.filter { it !in new }.joinToString(", ", transform = ::name) to new.filter { it !in old }.joinToString(", ", transform = ::name))
}

private fun spLine(sp: app.pokihelp.core.data.Stats): String =
    Stat.entries.filter { sp[it] > 0 }.joinToString(" · ") { "${it.short} ${sp[it]}" }.ifEmpty { "No Stat Points" }

/**
 * Optimize the [chosen] slots of [team] (slot to role choice) against [threats]. Members run in slot order; each new item counts for
 * Item Clause against the members after it and every member not chosen. Speed mode and a teammate's weather come from the team.
 * [progress] gets (members done, of).
 */
fun optimizeTeam(
    data: GameData, team: List<TeamSlot>, chosen: Map<Int, RoleChoice>, threats: List<ThreatSet>, doubles: Boolean = true,
    checkCancel: () -> Unit = {}, progress: (Int, Int, Float) -> Unit = { _, _, _ -> },
    /** S4: slots whose moveset is picked too ("Keep my moves" off for them). */
    chooseMoves: Set<Int> = emptySet(),
    /** What players run on a slot (live first), for the move chooser. */
    usageOf: (TeamSlot) -> SlotUsage? = { null },
    /** S5: the team score ([app.pokihelp.core.domain.brain.TeamScorer] through the brain); null skips the team check. */
    teamScore: ((List<TeamSlot>) -> Double)? = null,
    /** What the user asked not to be suggested. */
    bans: Bans = Bans.NONE,
): TeamOptimize {
    val scoreNow = teamScore?.invoke(team)
    val members = team.map { s -> s.speciesId?.let { memberFacts(data, s) } }
    val plan = speedPlan(members.filterNotNull())
    val held = team.mapIndexed { i, s -> i to s.item }.toMap().toMutableMap()
    val out = ArrayList<MemberOptimize>()
    val order = chosen.keys.sorted()
    order.forEachIndexed { k, i ->
        checkCancel()
        val m = members.getOrNull(i) ?: return@forEachIndexed
        val slot = team[i]
        val choice = chosen.getValue(i)
        val auto = if (choice == RoleChoice.AUTO) autoRole(m, plan) else null
        val role = choice.role ?: auto!!.role
        // A teammate's weather (Drought on Mega Charizard Y), unless Cloud Nine or Air Lock is on the team; Item Clause against the rest.
        val setup = metaSetupFor(data, team, i, plan, doubles, held, i in chooseMoves, usageOf(slot), bans) ?: return@forEachIndexed
        val r = optimizeVsMeta(data, setup, threats, setOf(role), checkCancel) { f -> progress(k, order.size, f) }
        if (r == null) return@forEachIndexed
        val after = r.plans[role] ?: return@forEachIndexed
        val changes = buildList {
            if (after.nature != slot.nature) add("Nature" to (slot.nature.displayName to after.nature.displayName))
            if (after.sp != slot.sp) add("Stat Points" to (spLine(slot.sp) to spLine(after.sp)))
            if (after.item != (if (m.form.isMega) m.form.megaItem else slot.item)) add("Item" to (itemName(data, slot.item) to itemName(data, after.item)))
            if (after.moveChanges.isNotEmpty()) add(movesRow(data, slot.moves.filterNotNull(), after.moves))
        }
        // S5: one judge. The change alone is scored on the whole team; Auto never offers one that lowers it, a role the user picked
        // may, and says so.
        val with = if (teamScore != null && scoreNow != null && changes.isNotEmpty()) teamScore(team.toMutableList().also { it[i] = applyPlan(slot, after) }) else null
        val lowers = with != null && scoreNow != null && with < scoreNow - 1e-6
        val word = { v: Double -> String.format(java.util.Locale.ROOT, "%.1f", v) }
        if (lowers && choice == RoleChoice.AUTO) {
            out += MemberOptimize(
                i, m.name, role, auto?.why, r.now, r.now, emptyList(), null, r.notes, scoreNow!! to with!!,
                "Kept as it is: the change would lower the team score ${word(scoreNow)} → ${word(with)}",
            )
            progress(k + 1, order.size, 0f)
            return@forEachIndexed
        }
        held[i] = after.item
        val note = if (lowers) "Lowers the team score ${word(scoreNow!!)} → ${word(with!!)}: the ${role.label} role asks for it" else null
        out += MemberOptimize(
            i, m.name, role, auto?.why, r.now, after, changes, listOfNotNull(losesLine(r.now, after, after.moveCost), after.moveCost).joinToString(" · ").ifEmpty { null },
            r.notes, if (with != null && scoreNow != null) scoreNow to with else null, note,
        )
        progress(k + 1, order.size, 0f)
    }
    return TeamOptimize(team, out, threats.size)
}

/**
 * The one way a team member becomes an Optimize vs meta setup (S5: Calc Optimize, team Optimize, Make spread and Fit read the same):
 * its battle form's calc side, its moves, its speed mode on [team]'s plan, a teammate's weather, Item Clause against [held] and
 * whether its job needs Speed. [chooseMoves]: S4. [bans]: moves and items never brought in. Null for an empty slot.
 */
fun metaSetupFor(
    data: GameData, team: List<TeamSlot>, i: Int, plan: SpeedPlan? = null, doubles: Boolean = true,
    held: Map<Int, String?> = team.mapIndexed { j, s -> j to s.item }.toMap(), chooseMoves: Boolean = false, usage: SlotUsage? = null,
    bans: Bans = Bans.NONE,
): MetaSetup? {
    val slot = team.getOrNull(i)?.takeIf { it.speciesId != null } ?: return null
    val members = team.map { s -> s.speciesId?.let { memberFacts(data, s) } }
    val m = members[i] ?: return null
    val p = plan ?: speedPlan(members.filterNotNull())
    val firstAttack = m.damaging.firstOrNull()?.id
    val me = m.side(data, firstAttack).copy(ability = if (m.form.isMega) null else slot.ability, setMoves = slot.moves.filterNotNull())
    val mates = members.filterIndexed { j, x -> j != i && x != null }.filterNotNull()
    val weather = if (members.any { it?.ability in WEATHER_NEGATE }) null else mates.firstNotNullOfOrNull { WEATHER_SETTERS[it.ability] }
    val speed = memberSpeed(m, p)
    val speedNeeded = m.moveIds.any { it == "tailwind" || it == "icywind" || it == "electroweb" || it == "thunderwave" } && speed != MetaSpeed.TRICK_ROOM
    val banned = held.filterKeys { it != i }.values.filterNotNull().toSet() + (bans.items - setOfNotNull(slot.item)) // a blocked item the user gave it stays
    return MetaSetup(me, slot.moves.filterNotNull(), speed, doubles, weather, banned, speedNeeded, chooseMoves, usage, p, bannedMoves = bans.moves)
}

/** "Loses: OHKO on Sneasler · now OHKO'd by Rillaboom" from the foes the old spread did better against; null when it loses none. */
fun losesLine(before: MetaPlan, after: MetaPlan, covered: String? = null): String? {
    val lost = ArrayList<String>()
    val was = before.rows.associateBy { it.speciesId + it.name }
    for (r in after.rows) {
        val b = was[r.speciesId + r.name] ?: continue
        if (b.myTier in 1..2 && (r.myTier == 0 || r.myTier > b.myTier)) lost += (if (b.myTier == 1) "OHKO" else "2HKO") + " on ${r.name}"
        if (b.theirTier >= 2 && r.theirTier == 1) lost += "now OHKO'd by ${r.name}"
    }
    // A loss the move cost already names with its move ("OHKO on Kingambit (Aura Sphere)") is said once, there.
    if (covered != null) lost.removeAll { "$it (" in covered }
    if (lost.isEmpty()) return null
    val shown = lost.take(3)
    return "Loses: " + shown.joinToString(" · ") + if (lost.size > shown.size) " · ${lost.size - shown.size} more" else ""
}

/** "Beats 5 → 9 of the top 20 · Not OHKO'd by 12 → 15". */
fun beforeAfterLine(m: MemberOptimize, top: Int): String =
    "Beats ${m.before.beaten} → ${m.after.beaten} of the top $top · Not OHKO'd by ${m.before.notOhkod} → ${m.after.notOhkod}"

/** The weather a team member sets, for tests and lines. */
internal fun teamWeather(members: List<Member>): Weather? = members.firstNotNullOfOrNull { WEATHER_SETTERS[it.ability] }
