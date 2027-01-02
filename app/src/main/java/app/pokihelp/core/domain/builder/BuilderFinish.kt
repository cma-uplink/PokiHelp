package app.pokihelp.core.domain.builder

import app.pokihelp.core.domain.readTogether
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BEST_KINDS_SHARED
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FieldKind
import app.pokihelp.core.domain.brain.SLOW_BASE_SPEED
import app.pokihelp.core.domain.brain.SearchConstraints
import app.pokihelp.core.domain.brain.SearchTuning
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.TeamSearch
import app.pokihelp.core.domain.brain.TeamStyle
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.attackMix
import app.pokihelp.core.domain.brain.gamePlan
import app.pokihelp.core.domain.brain.idleWeather
import app.pokihelp.core.domain.brain.pickFit
import app.pokihelp.core.domain.brain.pickPlan
import app.pokihelp.core.domain.brain.styleLabel
import app.pokihelp.core.domain.brain.stylesOf
import app.pokihelp.core.domain.brain.teamSetsOwnWeather
import app.pokihelp.core.domain.brain.weatherClash
import app.pokihelp.core.domain.brain.worstMatchups
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.inWords

/*
 * "Finish it for me" and "Build me a strong team": up to three finished teams that play differently. The search is [TeamSearch] (or Best 6
 * where there is nothing to keep); every Pokémon on the request stays in its place with its locks.
 */

/** How many teams "Finish it for me" shows. */
private const val TEAMS = 3
/** Full scores the main search may run: more never found a better team (0.81.0, eight Pokémon measured). */
private const val MAIN_EVALS = 1800
/**
 * The clocks of a build, in ms: safety stops alone. What ends each part is its own work, so a phone five times slower than a PC builds the
 * same teams, only later. [search]: the main search; [other]: each one for another way to play; [fit]: the sets of one member; [sets]: no
 * further member after this.
 */
internal class BuildClocks(val search: Long = 30_000, val other: Long = 10_000, val surprise: Long = SURPRISE_MS, val fit: Long = 8_000, val sets: Long = 40_000)
/** A search for a team that plays differently: one plan, fewer scores. */
private const val OTHER_EVALS = 1500
/** Where the three searches and the tuning of the sets stand on the bar. */
private const val SEARCH_PART = 0.6f
/** Top foes named as a risk. */
private const val RISKS = 2

private val WEATHERS = mapOf(FieldKind.SUN to TeamStyle.SUN, FieldKind.RAIN to TeamStyle.RAIN, FieldKind.SAND to TeamStyle.SAND, FieldKind.SNOW to TeamStyle.SNOW)
/** The other ways to play, in the order they are tried for the second and third team. */
private val OTHER_STYLES = listOf(TeamStyle.TAILWIND, TeamStyle.TRICK_ROOM, TeamStyle.HYPER_OFFENSE, TeamStyle.BALANCE)

fun builderFinish(brain: DefaultTeamBrain, r: BuilderRequest, cancel: () -> Unit = {}, onProgress: (BuilderProgress) -> Unit = {}): FinishedTeams = builderFinish(brain, r, BuildClocks(), cancel, onProgress)

internal fun builderFinish(brain: DefaultTeamBrain, r: BuilderRequest, clocks: BuildClocks, cancel: () -> Unit = {}, onProgress: (BuilderProgress) -> Unit = {}): FinishedTeams {
    if (r.ownedOnly) {
        val kept = r.slots.mapNotNullTo(HashSet()) { it.speciesId }
        val can = (brain.ownedIds - r.exclude - brain.bans.pokemon + kept + setOfNotNull(r.main?.let { app.pokihelp.core.domain.brain.anchorTarget(brain.data, it)?.speciesId })).size
        if (can < TEAM_SIZE) return FinishedTeams(emptyList(), "A team needs six Pokémon, and only $can of yours can be used here.")
    }
    return Finish(brain, r, clocks, cancel, onProgress).run()
}

private class Finish(val b: DefaultTeamBrain, val r: BuilderRequest, val clocks: BuildClocks, val cancel: () -> Unit, val onProgress: (BuilderProgress) -> Unit) {
    val start = withMain(b, r).let { s -> s.indices.fold(s) { acc, i -> acc.toMutableList().also { it[i] = filledSet(b, acc, i) } } }
    val kept = start.filter { it.speciesId != null }
    val at = if (r.main == null && r.task != BuilderTask.AROUND) null else centrePlace(b, start, r.main)
    val main = at?.let { b.member(start[it]) }
    /** The searched teams may share this many: the ones the player chose are on all of them. */
    val shared = maxOf(BEST_KINDS_SHARED, kept.size)
    val search = TeamSearch(b)
    var timedOut = false
    val found = ArrayList<List<TeamSlot>>()

    fun run(): FinishedTeams {
        if (kept.size == TEAM_SIZE) return finished(listOf(start))
        val wish = wish()
        if (kept.isEmpty() && wish.isEmpty() && r.style == BuilderStyle.ANY) bestSix() else searched(wish, r.exclude, SearchTuning(maxEvals = MAIN_EVALS, budgetMs = clocks.search, results = TEAMS), 0f, 0.35f)
        if (picked().size < TEAMS) others(wish)
        if (found.isEmpty()) filled()?.let { found += it }
        val teams = picked()
        if (teams.isEmpty()) return FinishedTeams(emptyList(), "No full team was found that keeps what you chose. Take one Pokémon out, or allow more.", timedOut)
        return finished(teams)
    }

    /** The search's name for the style; empty lets the main Pokémon decide. */
    private fun wish(): Set<TeamStyle> = when (r.style) {
        BuilderStyle.ANY -> emptySet()
        BuilderStyle.WEATHER -> {
            val uses = main?.let { m -> (m.sets.keys + m.uses.entries.sortedByDescending { it.value }.map { it.key }).firstOrNull { it.weather } }
            setOf(WEATHERS[uses] ?: TeamStyle.SUN)
        }
        else -> setOfNotNull(TeamStyle.entries.firstOrNull { it.name == r.style.name })
    }

    private fun bestSix() {
        val t = b.bestSix(BestSixOptions(ownedOnly = r.ownedOnly, exclude = r.exclude), { cancel() }) { progress(it * 0.35f, null) }
        timedOut = timedOut || t.timedOut
        found += (listOf(t) + t.alternatives).map { it.slots }
    }

    private fun searched(styles: Set<TeamStyle>, exclude: Set<String>, tuning: SearchTuning, from: Float, to: Float) {
        val only = if (r.ownedOnly) b.ownedIds else null
        val result = search.run(SearchConstraints(locked = listOfNotNull(main?.slot) + kept.filter { it != main?.slot }, styles = styles, exclude = exclude, only = only), tuning, cancel) { p ->
            progress(from + (to - from) * p, styles.firstOrNull()?.label)
        }
        timedOut = timedOut || result.timedOut
        for (t in result.teams + result.finalists) {
            if (t.slots.count { it.speciesId != null } == TEAM_SIZE) found += inPlaces(t.slots)
        }
    }

    /** The kept Pokémon in their own places, the new ones in the empty ones. */
    private fun inPlaces(team: List<TeamSlot>): List<TeamSlot> {
        val incoming = ArrayDeque(team.filter { t -> kept.none { it.speciesId == t.speciesId } })
        return start.map { s -> if (s.speciesId == null) incoming.removeFirstOrNull() ?: TeamSlot() else restoreLocked(b, s, team.firstOrNull { it.speciesId == s.speciesId } ?: s) }
    }

    /** The search asks for a sound plan, which a few own Pokémon can't always make: then the places are filled one by one with what scores most. */
    private fun filled(): List<TeamSlot>? {
        var team = start
        while (true) {
            val at = team.indexOfFirst { it.speciesId == null }
            if (at < 0) return team
            val rest = team.filter { it.speciesId != null }
            val nums = rest.mapTo(HashSet()) { b.data.speciesById[it.speciesId]?.num }
            val pool = (if (r.ownedOnly) b.ownedIds.sorted() else b.threats.map { it.id }).filter { it !in r.exclude && it !in b.bans.pokemon && b.data.speciesById[it]?.num !in nums }
            team = pool.mapNotNull { id -> cancel(); search.setsFor(id, rest).firstOrNull() }.map { s -> team.toMutableList().also { it[at] = s } }.maxByOrNull { score(it) } ?: return null
        }
    }

    /** More searches while there are not three: without the most used partners of the teams so far, and in the ways to play not seen yet. */
    private fun others(wish: Set<TeamStyle>) {
        val tries = if (wish.isNotEmpty()) listOf(wish, wish) else {
            val seen = picked().flatMap { stylesOf(b.data, it) }.toSet()
            (OTHER_STYLES.filter { it !in seen && suits(it) } + OTHER_STYLES.filter { it in seen && suits(it) }).map(::setOf)
        }
        for ((n, styles) in tries.withIndex()) {
            val now = picked()
            if (now.size >= TEAMS) return
            cancel()
            val keep = kept.mapNotNullTo(HashSet()) { it.speciesId }
            val used = now.flatMap { t -> t.mapNotNull { it.speciesId }.filter { it !in keep }.sortedBy { b.usageRank(it) ?: Int.MAX_VALUE }.take(TEAM_SIZE - BEST_KINDS_SHARED) }
            searched(styles, r.exclude + used, SearchTuning(maxEvals = OTHER_EVALS, budgetMs = clocks.other, maxPlans = 1), 0.35f + 0.25f * n / tries.size, 0.35f + 0.25f * (n + 1) / tries.size)
        }
    }

    /** A way to play the main Pokémon can use: no Trick Room for a fast one, nothing but Trick Room for a slow one. */
    private fun suits(s: TeamStyle): Boolean {
        val m = main ?: return true
        val slow = m.planSpeed <= SLOW_BASE_SPEED
        return if (s == TeamStyle.TRICK_ROOM) m.planSpeed < app.pokihelp.core.domain.brain.TRICK_ROOM_TOO_FAST else !slow || s == TeamStyle.BALANCE
    }

    /** The teams to show of those [found]: the best, then the best that differ from each other, another way to play before the same one. */
    private fun picked(): List<List<TeamSlot>> {
        val sound = found.distinctBy { t -> t.mapNotNull { it.speciesId }.sorted() }.filter { t -> t.count { it.speciesId != null } == TEAM_SIZE }
        val rows = sound.map { t -> Row(t, score(t), stylesOf(b.data, t), clashes(t)) }.sortedWith(compareBy({ it.clashes }, { -it.score }, { it.slots.toString() }))
        val out = ArrayList<Row>()
        while (out.size < TEAMS) {
            val open = rows.filter { x -> out.none { it === x } && out.all { apart(it, x) } && (x.clashes == 0 || out.isEmpty()) }
            // A team far below the best is no real choice.
            val good = open.filter { x -> out.isEmpty() || x.score >= out[0].score - WITHIN }
            val seen = out.flatMapTo(HashSet()) { it.styles }
            out += good.firstOrNull { x -> out.isNotEmpty() && x.styles.any { it !in seen } } ?: good.firstOrNull() ?: break
        }
        return out.map { it.slots }
    }

    private inner class Row(val slots: List<TeamSlot>, val score: Double, val styles: Set<TeamStyle>, val clashes: Int)
    private val scores = HashMap<List<TeamSlot>, Double>()
    private fun score(t: List<TeamSlot>) = scores.getOrPut(t) { cancel(); b.score(t, cancel).total }

    /** With up to three kept Pokémon two teams share three at most; with more kept, they have to play differently instead. */
    private fun apart(x: Row, y: Row): Boolean {
        val same = x.slots.count { s -> y.slots.any { it.speciesId == s.speciesId } }
        return if (kept.size <= BEST_KINDS_SHARED) same <= BEST_KINDS_SHARED else same < TEAM_SIZE && x.styles != y.styles
    }

    /** What works against the team's own plan among the Pokémon the search brought; the player's own choices are never held against it. */
    private fun clashes(t: List<TeamSlot>): Int {
        val ms = b.membersOf(t)
        val mine = kept.mapNotNullTo(HashSet()) { it.speciesId }
        val misfits = ms.indices.count { i -> ms[i].id !in mine && pickFit(b.data, ms.filterIndexed { j, _ -> j != i }, ms[i]).clashes }
        val idle = ms.count { it.id !in mine && idleWeather(it, ms) != null }
        // Archaludon on a team without rain is half a Pokémon.
        val unset = main != null && main.ownWeather != null && !teamSetsOwnWeather(main, ms)
        val weather = main != null && weatherClash(b, listOf(main.slot) + t.filter { it.speciesId != main.id }, main)
        // A slow main Pokémon with nobody to set Trick Room, or a fast one on a team that wants to be slow.
        val plan = pickPlan(ms)
        val speed = main != null && r.style == BuilderStyle.ANY && (if (main.planSpeed <= SLOW_BASE_SPEED) plan != SpeedPlan.TRICK_ROOM && plan != SpeedPlan.DUAL
        else main.planSpeed >= app.pokihelp.core.domain.brain.TRICK_ROOM_TOO_FAST && plan == SpeedPlan.TRICK_ROOM)
        return misfits + idle + (if (unset) 1 else 0) + (if (weather) 1 else 0) + (if (speed) 1 else 0) +
            (if (attackMix(b, ms)?.oneSided == true) 1 else 0) // Intimidate or one screen would weaken everybody
    }

    // ---------------------------------------------------------------- the finished teams

    private fun finished(safe: List<List<TeamSlot>>): FinishedTeams {
        val only = if (r.ownedOnly) b.ownedIds else null
        // All six chosen: the player wants these Pokémon, so nothing is swapped for a surprise.
        val odd = if (kept.size == TEAM_SIZE) null else {
            progress(SEARCH_PART, null)
            surpriseTeam(b, search, safe, kept.mapNotNullTo(HashSet()) { it.speciesId }, only, r.exclude, clocks.surprise, cancel)?.team
        }
        val teams = safe + listOfNotNull(odd)
        val end = System.nanoTime() + clocks.sets * 1_000_000
        // The teams have nothing to do with each other, so their sets are finished side by side; the bar counts the members of all of them.
        val begun = java.util.concurrent.atomic.AtomicInteger()
        val bar = Any()
        val tried = teams.readTogether(cancel) { t ->
            runCatching {
                val sets = finishSets(b, t, cancel, { System.nanoTime() > end }, clocks.fit) { i, _ ->
                    synchronized(bar) {
                        val at = SEARCH_PART + (1 - SEARCH_PART) * begun.getAndIncrement() / (teams.size * TEAM_SIZE)
                        onProgress(BuilderProgress(at, t.filter { it.speciesId != null }.getOrNull(i - 1)?.speciesId?.let { "Finishing ${displayName(b.data, it)}" }))
                    }
                }
                sets to b.score(sets, cancel)
            }
        }.map { it.getOrThrow() }
        val sure = checkedAgain(tried.take(safe.size).sortedByDescending { it.second.total })
        val done = sure + tried.drop(safe.size)
        val first = done.first().first
        val wished = wish()
        val out = done.mapIndexedNotNull { i, (tuned, score) ->
            // The halves of the plan were locked for the search alone.
            val slots = if (i < sure.size) tuned else tuned.map { s -> start.firstOrNull { it.speciesId != null && it.speciesId == s.speciesId }.let { own -> s.copy(keep = own?.keep.orEmpty(), locks = own?.locks ?: SlotLocks.NONE) } }
            val surprise = if (i < sure.size) null else surprisePlan(b, slots, safe)?.takeIf { _ -> freshTeam(slots, sure.map { it.first }) }?.takeIf { score.total >= done[0].second.total - WITHIN } ?: return@mapIndexedNotNull null
            val ms = b.membersOf(slots)
            val worst = worstMatchups(b, slots)
            val beaten = worst.count { it.beatenBy.isNotEmpty() }
            val risks = worst.filter { it.beatenBy.size <= 1 && it.trouble > 1e-9 }.take(RISKS).map { m -> "${m.foe.name}: " + if (m.beatenBy.isEmpty()) "nobody beats it one against one" else "only ${m.beatenBy[0].name} beats it" }
            // The style is a wish: a team that isn't one says so.
            val off = if (r.style == BuilderStyle.ANY || stylesOf(b.data, slots).any { it in wished }) null else "Not a ${r.style.label} team: with what you chose, none was found that is as good"
            val plan = gamePlan(b, slots, cancel)
            val lead = plan?.leads?.firstOrNull()?.names?.replace(" + ", " and ")
            FinishedTeam(
                slots, score, listOfNotNull(plays(slots), lead?.let { startLine(ms, it) }).joinToString(": "), if (i == 0) null else differs(first, slots),
                listOf("Has an answer to $beaten of the top ${worst.size}, one against one") + listOfNotNull(ms.maxByOrNull { m -> m.cells.count { it >= 0.75 } }?.let { m -> "${m.name} beats the most: ${m.cells.count { it >= 0.75 }}" }), listOfNotNull(off, attackMix(b, ms)?.text) + risks, surprise,
            )
        }
        onProgress(BuilderProgress(1f))
        return FinishedTeams(out, fewer(out.count { it.surprise == null }), timedOut)
    }

    /**
     * [all] with the first team as "Improve this team" would leave it (0.79.0): nobody should save a new team and be told at once what is wrong with
     * it. The player's own Pokémon stay. It may then be the same six as a later one, which goes.
     */
    private fun checkedAgain(all: List<Pair<List<TeamSlot>, TeamScore>>): List<Pair<List<TeamSlot>, TeamScore>> {
        val (team, score) = all.firstOrNull() ?: return all
        if (kept.size == TEAM_SIZE) return all
        onProgress(BuilderProgress(0.97f, "Checking the team once more"))
        val mine = kept.mapNotNullTo(HashSet()) { it.speciesId }
        val ask = BuilderRequest(BuilderTask.BETTER, team.map { if (it.speciesId in mine) it.copy(locks = it.locks.copy(pokemon = true)) else it }, r.main, ChangeLimit.FEW, r.style, ownedOnly = r.ownedOnly, exclude = r.exclude)
        val next = builderImprove(b, ask, cancel) { _, _, _ -> BuilderChoice("", null, emptyList()) }.takeIf { it.changes.isNotEmpty() } ?: return all
        val after = applyChanges(ask.slots, next.changes).mapIndexed { i, s -> if (s.speciesId == team[i].speciesId) s.copy(locks = team[i].locks) else s }
        val now = b.score(after, cancel)
        if (now.total < score.total + 1.0 || clashes(after) > clashes(team)) return all
        val ids = after.mapNotNullTo(HashSet()) { it.speciesId }
        return listOf(after to now) + all.drop(1).filter { (t, _) -> t.any { it.speciesId !in ids } }
    }

    /** "start with Whimsicott and Garchomp"; when the one that sets the team's speed mode is not in that lead, who sets it comes first. */
    private fun startLine(ms: List<Member>, lead: String): String {
        val setters = ms.filter { Role.TAILWIND in it.roles || Role.TRICK_ROOM in it.roles }
        val away = setters.isNotEmpty() && setters.none { it.name in lead }
        return if (away) "${setters.first().name} sets it, and most games start with $lead" else "start with $lead"
    }

    private fun plays(slots: List<TeamSlot>) = styleLabel(stylesOf(b.data, slots)).ifEmpty { TeamStyle.BALANCE.label }

    private fun differs(first: List<TeamSlot>, slots: List<TeamSlot>): String {
        val now = plays(slots)
        val was = plays(first)
        val ids = first.mapNotNull { it.speciesId }
        val new = slots.mapNotNull { it.speciesId }.filter { it !in ids }.map { displayName(b.data, it) }
        if (new.isEmpty()) return "The same six with other sets" + if (now != was) ": $now instead of $was" else ""
        val with = inWords(new)
        return if (now != was) "$now instead of $was, with $with" else "The same plan with other Pokémon: $with"
    }

    private fun fewer(n: Int): String? = when {
        n >= TEAMS -> null
        kept.size == TEAM_SIZE -> "You chose all six, so only their sets were finished."
        kept.size > BEST_KINDS_SHARED -> "You chose ${kept.size} Pokémon, so there is little room for a team that plays differently."
        timedOut -> "The time ran out before three different teams were found."
        r.ownedOnly -> "Your own Pokémon make no third team that is about as good and plays differently.".let { if (n == 1) it.replace("no third team", "no other team") else it }
        n == 1 -> "No other team is about as good and plays differently."
        else -> "No third team is about as good and plays differently."
    }

    private fun progress(share: Float, style: String?) = onProgress(BuilderProgress(share, style?.let { "Trying $it" }))
}

/** Score points a team may lie under the best one and still be shown beside it. */
private const val WITHIN = 12.0
