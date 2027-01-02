package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.feature.teams.battleSpecies

/** A loss says enough about the other team from this many known Pokémon. */
const val LOSS_MIN_FOES = 4

/** What the full team score may fall by: one battle is one battle. */
const val LOSS_SLACK = 1.0

/** Foes a fix is looked for, the worst first. */
private const val LOSS_FOES_TRIED = 3

/**
 * What a lost battle says about the team as it is now. [worst]: the foe the user's Pokémon do worst against, which beats [losing] of the
 * [of] read; null when the team has an answer to each. [fix]: one change that beats it (or the next worst), null when none helps.
 * [timedOut]: no fix because the time ran out.
 */
data class LossReport(val worst: Member?, val losing: Int, val of: Int, val fix: MatchupFix?, val timedOut: Boolean = false)

/** The species seen on the other side of [match], the ones that came first; unknown ids are left out. */
fun knownFoes(data: GameData, match: MatchRecord): List<String> =
    (match.oppBrought + match.oppLeads + match.oppPreview + match.reveals.map { it.speciesId }).distinct().filter { it in data.speciesById }.take(TEAM_SIZE)

/** A lost Doubles battle with enough known foes. */
fun canFixLoss(data: GameData, match: MatchRecord): Boolean =
    match.result == MatchResult.LOSS && match.format == BattleFormat.DOUBLES && knownFoes(data, match).size >= LOSS_MIN_FOES

/** One change to [slots] against the foes of [match], the rest of the team kept; null when nothing helps. */
fun afterLoss(brain: DefaultTeamBrain, slots: List<TeamSlot>, match: MatchRecord, checkCancel: () -> Unit = {}): MatchupFix? =
    LossSearch(brain, slots, match).run(checkCancel)?.fix

/**
 * [afterLoss] with its caches kept for another run. The foes play what was seen of them and, for the rest, their most used set. A change
 * is a move, an item, an ability, a nature, a Stat Point spread or one Pokémon, by the rules of [FixSearch]; the [anchor] (the user's, else the
 * attacker that beats the most top foes), the Mega and the speed setters are never swapped out, and the full team score, read against
 * the usual top foes, falls by [LOSS_SLACK] at most.
 */
class LossSearch(private val brain: DefaultTeamBrain, slots: List<TeamSlot>, private val match: MatchRecord, private val anchor: String? = null) {
    private val data = brain.data
    private val team = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
    private val foes: List<TeamSlot> by lazy { knownFoes(data, match).mapNotNull(::foeSet) }

    /** The brain that knows only this battle's foes. It never shows a score. */
    private val board: DefaultTeamBrain by lazy {
        val threats = brain.threatSource.copy(slots = foes, isSample = false, fromTeams = true)
        DefaultTeamBrain(brain.context.copy(threats = threats, topN = foes.size, learned = emptyMap(), learnedFoes = emptyList()), brain.duels, brain.pairCache)
    }
    private val stay: Set<Int> by lazy {
        val members = team.map(brain::member)
        val kept = team.indices.filter { i ->
            battleSpecies(data, team[i])?.isMega == true || members[i]?.roles.orEmpty().any { it == Role.TRICK_ROOM || it == Role.TAILWIND }
        }
        val ms = members.filterNotNull()
        val best = team.indices.filter { members[it]?.support == false }.maxByOrNull { i -> members[i]!!.cellsOn(ms, ms.any { Role.TRICK_ROOM in it.roles }, brain.doubles).count(::beats) }
        (kept + listOfNotNull(anchorSlot(data, team, anchor) ?: best)).toSet()
    }
    private val search by lazy { FixSearch(board, team, anchor, judge = brain, slack = LOSS_SLACK, stay = stay) }

    /** [id] as it was seen: the revealed item, ability and moves over its most used set. */
    private fun foeSet(id: String): TeamSlot? {
        val open = brain.unblocked
        val usual = open.allThreats.firstOrNull { it.speciesId == id } ?: usualSlot(open, id, List(TEAM_SIZE) { TeamSlot() }, 0) ?: return null
        val seen = match.reveals.firstOrNull { it.speciesId == id } ?: return usual
        val moves = (seen.moves.filter { it in data.movesById } + usual.moves.filterNotNull()).distinct().take(usual.moves.size)
        return usual.copy(
            item = seen.item?.takeIf { it in data.itemsById } ?: usual.item, ability = seen.ability?.takeIf { it in data.abilitiesById } ?: usual.ability,
            moves = moves + List(usual.moves.size - moves.size) { null },
        )
    }

    /** The foes that got the better of the team, the worst first, and the user's Pokémon that were read. */
    private class Trouble(val mine: Set<String>, val foes: List<FoeMatchup>) {
        fun lost(m: FoeMatchup) = m.losesTo.count { it.id in mine }
        fun won(m: FoeMatchup) = m.beatenBy.count { it.id in mine }
    }
    private val trouble: Trouble? by lazy {
        if (!brain.doubles || !canFixLoss(data, match) || foes.size < LOSS_MIN_FOES || brain.membersOf(team).isEmpty()) return@lazy null
        val here = team.mapNotNull { it.speciesId }
        // The ones that came, when the log knows them and the team still has them; else all six.
        val mine = (match.myBrought + match.myLeads).toSet().filter { it in here }.ifEmpty { here }.toSet()
        val theirs = (match.oppBrought + match.oppLeads).toSet()
        val all = worstMatchups(board, team).filter { theirs.isEmpty() || it.foe.id in theirs }
        val read = Trouble(mine, all)
        Trouble(mine, all.filter { read.lost(it) > read.won(it) || read.won(it) == 0 }.sortedWith(compareBy({ read.won(it) - read.lost(it) }, { it.rank })))
    }

    /** The foes as they were seen: only the ones brought, where the log knows them. */
    fun seen(): List<TeamSlot> {
        val theirs = (match.oppBrought + match.oppLeads).toSet()
        return foes.filter { theirs.isEmpty() || it.speciesId in theirs }.ifEmpty { foes }
    }

    /** What [run] says of the loss before it looks for a fix: the worst foe, without one. Null where [run] is null. */
    fun worst(): LossReport? = trouble?.let { t -> t.foes.firstOrNull().let { w -> LossReport(w?.foe, w?.let(t::lost) ?: 0, t.mine.size, null) } }

    /** Null when [canFixLoss] says no, or the team has no Pokémon. */
    fun run(checkCancel: () -> Unit = {}, budgetMs: Long = FIX_BUDGET_MS): LossReport? {
        val end = System.nanoTime() + budgetMs * 1_000_000
        val worst = worst() ?: return null
        if (worst.worst == null) return worst
        var late = false
        for (m in trouble!!.foes.take(LOSS_FOES_TRIED)) {
            val left = (end - System.nanoTime()) / 1_000_000
            if (left <= 0) { late = true; break }
            val change = search.fix(m, checkCancel, budgetMs = left) { late = true }
            val spread = spreadFix(m, end, checkCancel)
            val fix = listOfNotNull(change, spread).maxByOrNull { it.after } ?: continue
            return worst.copy(fix = fix)
        }
        return worst.copy(timedOut = late)
    }

    /** The Stat Points of one member, moved so that it beats [m]'s foe: a hit lived, a Speed passed or a KO reached; what was found by [end]. */
    private fun spreadFix(m: FoeMatchup, end: Long, checkCancel: () -> Unit): MatchupFix? {
        val before = brain.membersOf(team)
        val start = brain.score(team).total
        val rules = ImproveRules(data, team, brain::member, brain.bans, brain = brain)
        val trickRoom = before.any { Role.TRICK_ROOM in it.roles }
        val k = m.rank - 1
        return team.indices.filter { i -> team[i].speciesId != null && team[i].keep.isEmpty() && m.beatenBy.none { it.slot == team[i] } }.flatMap { i ->
            checkCancel()
            spreadGoals(board, team, i, foes.size).filter { it.goal.threatId == m.foe.id && it.state == GoalState.REACH }.mapNotNull { g ->
                if (System.nanoTime() > end) return@mapNotNull null
                val made = makeSpread(board, team, i, listOf(g.goal))?.takeIf { r -> r.results.all { it.met } } ?: return@mapNotNull null
                val next = team.toMutableList().also { it[i] = team[i].copy(sp = made.sp) }
                val now = board.member(next[i]) ?: return@mapNotNull null
                if (next[i] == team[i] || !rules.allowed(next) || !beats(now.cellsOn(board.membersOf(next), trickRoom, true)[k])) return@mapNotNull null
                val why = beatsLine(board, now, m.foe, trickRoom)?.removePrefix("Beats their ") ?: return@mapNotNull null
                val after = brain.score(next).total
                if (after < start - LOSS_SLACK) return@mapNotNull null
                val facts = matchupFacts(brain, team, next, i)
                if (facts.outweighed && after - start < CHANGE_MIN) return@mapNotNull null
                val change = Change(i, ChangeKind.SET, now.name, spShort(team[i].sp), spShort(made.sp), "Fixes $why") { it.copy(sp = made.sp) }
                MatchupFix(change, "Fixes $why", facts.costLines.take(2).joinToString("\n").ifEmpty { null }, start, after)
            }
        }.maxByOrNull { it.after }
    }
}
