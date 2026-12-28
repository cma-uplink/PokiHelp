package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot

/**
 * How a foe answers this team at preview. [brought] of the [seen] top teams that have it bring it; [usual]: its share against the
 * other top teams; [beaten]: a member of the team beats it with its real set. [top]: it is one of the brain's own top foes, so
 * [fixFor] can look for a fix.
 */
data class Invite(val foe: Member, val brought: Int, val seen: Int, val usual: Double, val beaten: Boolean, val top: Boolean) {
    val share: Double get() = brought.toDouble() / seen
}

/** What a team makes the foe bring ([drawsIn]) and leave out ([keepsHome]), the biggest change first, read from [teams] top teams. */
data class Invites(val drawsIn: List<Invite>, val keepsHome: List<Invite>, val teams: Int)

/** Only a foe on this many of the top teams: with fewer, one team would decide its share. */
internal const val INVITE_MIN_TEAMS = 5

/** How far its share has to move, up or down. */
internal const val INVITE_SHIFT = 0.15

/** Foes named per side, at most. */
internal const val MAX_INVITES = 3

/** Members with a move that a team needs before it invites anything. */
private const val INVITE_MIN_MEMBERS = 4

/**
 * What [slots] invite. The foe picks its four at preview, where it sees six Pokémon and not their sets: so each top team plays the
 * bring-4 rule ([Fours]) against the usual sets of the six. Null in Singles, with no tournament teams, and for fewer than four members
 * with moves.
 */
fun invites(brain: DefaultTeamBrain, slots: List<TeamSlot>, checkCancel: () -> Unit = {}): Invites? {
    if (!brain.doubles || slots.count { it.speciesId != null && it.moves.any { m -> m != null } } < INVITE_MIN_MEMBERS) return null
    val board = brain.inviteBoard
    if (board.size < INVITE_MIN_TEAMS) return null
    val shares = board.shares(slots, checkCancel)
    val all = shares.mapNotNull { (form, s) ->
        val usual = board.usual(form, checkCancel) ?: return@mapNotNull null
        if (s.seen < INVITE_MIN_TEAMS || kotlin.math.abs(s.share - usual) < INVITE_SHIFT - 1e-9) return@mapNotNull null
        val k = brain.threats.indexOfFirst { it.form.id == form }
        val foe = brain.threats.getOrNull(k) ?: board.foe(form)
        Invite(foe, s.brought, s.seen, usual, board.beaten(slots, foe, k), k >= 0)
    }
    val (up, down) = all.partition { it.share > it.usual }
    val biggest = compareByDescending<Invite> { kotlin.math.abs(it.share - it.usual) }.thenBy { it.foe.name }
    return Invites(up.sortedWith(biggest).take(MAX_INVITES), down.sortedWith(biggest).take(MAX_INVITES), board.size)
}

/** The top tournament teams as the ones who answer a team at preview ([BrainContext.library]). One per brain: the usual shares are worked out once. */
internal class InviteBoard(private val brain: DefaultTeamBrain) {
    class Share(val brought: Int, val seen: Int) { val share: Double get() = brought.toDouble() / seen }
    private class FoeTeam(val slots: List<TeamSlot>, val members: List<Member>) {
        val fours = Fours(members)
        val trickRoom = members.any { Role.TRICK_ROOM in it.roles }
    }

    /** How many top teams there are to read. */
    val size: Int get() = foeTeams.size
    private val foeTeams: List<FoeTeam> by lazy {
        brain.context.library.map { t -> FoeTeam(t.slots, t.slots.mapNotNull { memberFacts(brain.data, it) }) }.filter { it.members.size >= META_TEAM_MIN }
    }
    private var usual: Map<String, Double>? = null // guarded by this

    /** The set players most often run for the battle form [form], as its top team holds it. */
    fun foe(form: String): Member = foeTeams.flatMap { it.members }.filter { it.form.id == form }.groupBy { it.slot }.values.maxBy { it.size }.first()

    /** [slots] as a foe reads them at preview: each species with its most used set. */
    private fun preview(slots: List<TeamSlot>): List<Member> {
        var team = List(slots.size) { TeamSlot() }
        for ((i, s) in slots.withIndex()) {
            val set = s.speciesId?.let { usualSlot(brain.unblocked, it, team, i) } ?: continue
            team = team.toMutableList().also { it[i] = set }
        }
        return team.mapNotNull { memberFacts(brain.data, it) }
    }

    /** The members of each team in [from] that it brings against [slots]. */
    private fun fours(slots: List<TeamSlot>, from: List<FoeTeam>, checkCancel: () -> Unit): List<List<Member>> {
        val six = preview(slots)
        if (six.isEmpty()) return from.map { emptyList() }
        val proof = MetaProof(brain.data, true, brain.duels, six)
        val ref = MetaTeamRef("", six.indices.toList().toIntArray())
        return from.map { t ->
            checkCancel()
            val pick = t.fours.best(t.members.map { proof.cellsOn(it, t.members, t.trickRoom) }, ref)
            t.members.filterIndexed { i, _ -> pick.brings(i) }
        }
    }

    /** Battle form to how many of the teams that have it bring it against [slots]. */
    fun shares(slots: List<TeamSlot>, checkCancel: () -> Unit): Map<String, Share> {
        val brought = fours(slots, foeTeams, checkCancel).flatten().groupingBy { it.form.id }.eachCount()
        val seen = foeTeams.flatMap { t -> t.members.map { it.form.id }.distinct() }.groupingBy { it }.eachCount()
        return seen.mapValues { (form, n) -> Share(brought[form] ?: 0, n) }
    }

    /** The share of its games against the other top teams that [form] is brought to; null when no top team has it. */
    @Synchronized
    fun usual(form: String, checkCancel: () -> Unit): Double? {
        val all = usual ?: run {
            val games = HashMap<String, Int>()
            val brought = HashMap<String, Int>()
            for (other in foeTeams) {
                val rest = foeTeams.filter { it !== other }
                rest.zip(fours(other.slots, rest, checkCancel)).forEach { (t, four) ->
                    t.members.forEach { games.merge(it.form.id, 1, Int::plus) }
                    four.forEach { brought.merge(it.form.id, 1, Int::plus) }
                }
            }
            games.mapValues { (id, n) -> (brought[id] ?: 0).toDouble() / n }.also { usual = it }
        }
        return all[form]
    }

    /** Whether a member of [slots] beats [foe] with its own set, in the mode the Threats tab reads. [k]: its place in the threats, or -1. */
    fun beaten(slots: List<TeamSlot>, foe: Member, k: Int): Boolean {
        val ms = brain.membersOf(slots)
        val trickRoom = ms.any { Role.TRICK_ROOM in it.roles }
        val one = if (k >= 0) null else MetaProof(brain.data, true, brain.duels, listOf(foe))
        return ms.any { m -> beats(one?.cellsOn(m, ms, trickRoom)?.get(0) ?: m.cellsOn(ms, trickRoom, true)[k]) }
    }
}
