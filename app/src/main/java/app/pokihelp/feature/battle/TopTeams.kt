package app.pokihelp.feature.battle

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.data.meta.usableMetaTeam
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.domain.brain.BringPlan
import app.pokihelp.core.domain.brain.MatchVerdict
import app.pokihelp.core.domain.brain.MetaMatchup
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.boardVerdict
import app.pokihelp.core.domain.brain.matchNotes
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.inWords

/** Wave 2, item 2: your team against this many tournament teams. */
const val TOP_TEAMS = 20

/** The three biggest tournaments' top 4 lead the list, as in the brain's own pick of meta teams. */
private const val TOP_BIG_EVENTS = 3
private const val TOP_PLACINGS = 4

/** One team to check against. [foeKey] opens it in the planner ([app.pokihelp.feature.meta.tourFoe]); null for a sample team, opened by index. */
data class TopTeam(val team: MetaTeam, val foeKey: String?)

/**
 * The top [n] tournament teams, best first: placings 1-4 of the three tournaments with the most players, then the rest by placing,
 * then by players. Named "1st · <tournament>". Empty for a missing or sample file; teams this data can't use are skipped.
 */
fun topTournamentTeams(file: TournamentFile?, data: GameData, n: Int = TOP_TEAMS): List<TopTeam> {
    if (file == null || file.label == SAMPLE_LABEL) return emptyList()
    val order = file.tournaments.sortedWith(compareByDescending<Tournament> { it.players }.thenByDescending { it.date }.thenBy { it.id })
        .withIndex().associate { it.value.id to it.index }
    return file.tournaments.flatMap { t -> t.teams.mapIndexed { i, team -> Triple(t, team, i) } }
        .sortedWith(compareBy({ (t, team, _) -> order.getValue(t.id) >= TOP_BIG_EVENTS || team.placing > TOP_PLACINGS }, { it.second.placing }, { order.getValue(it.first.id) }))
        .map { (t, team, i) -> TopTeam(MetaTeam("${ordinal(team.placing)} · ${t.name}", team.slots), "${t.id}.$i") }
        .filter { usableMetaTeam(it.team, data) }
        .take(n)
}

/**
 * Their slot as the notes read it: as given when it has moves; else the brain's threat build of that species, else its most used
 * ability, item and moves (from the brain's usage), else the species alone with no ability (one it may have is then read as
 * possible).
 */
fun guessedFoe(brain: TeamBrain, slot: TeamSlot): TeamSlot {
    val id = slot.speciesId ?: return slot
    if (slot.moves.any { it != null }) return slot
    brain.context.threatSource().slots.firstOrNull { it.speciesId == id && it.moves.any { m -> m != null } }?.let { return it.copy(item = slot.item ?: it.item) }
    // A picked species carries its first ability by default, not a choice: it is unknown until usage says.
    val bare = slot.copy(ability = null)
    val sp = brain.context.data.speciesById[id] ?: return bare
    val usage = brain.context.usageFor(id) ?: return bare
    val moves = usage.moves.map { it.first.id }.filter { it in sp.learnset }.distinct().take(MOVES_PER_SLOT)
    return bare.copy(
        ability = usage.abilities.firstOrNull()?.first?.id,
        item = slot.item ?: usage.items.firstOrNull()?.first?.id,
        moves = moves + List(MOVES_PER_SLOT - moves.size) { null },
    )
}

/** The battle notes for [plan]: its brought members against [opponents] (builds guessed where none is given). */
fun planNotes(data: GameData, brain: TeamBrain, mine: List<TeamSlot>, plan: BringPlan, opponents: List<TeamSlot>): List<Reason> {
    val bring = plan.bring.mapNotNull { mine.getOrNull(it)?.let { s -> memberFacts(data, s) } }
    val theirs = opponents.filter { it.speciesId != null }.mapNotNull { memberFacts(data, guessedFoe(brain, it)) }
    return matchNotes(data, bring, theirs)
}

/**
 * One top team's matchup: the brain's bring plan against it, its verdict from the duels ([boardVerdict]), and reasons worst
 * first: their Pokémon nothing in your bring beats, the mechanics notes that warn, members that lose to 3 or more, foes with
 * one sure answer, then the notes and plan lines that go well.
 */
fun topMatchup(data: GameData, brain: TeamBrain, index: Int, top: TopTeam, mine: List<TeamSlot>, checkCancel: () -> Unit = {}): MetaMatchup {
    val plan = brain.bringFour(mine, top.team.slots, checkCancel)
    val v = boardVerdict(plan)
    val pick = plan.bring.size
    fun theirName(j: Int) = top.team.slots.getOrNull(j)?.speciesId?.let { displayName(data, it) }
    val notes = planNotes(data, brain, mine, plan, top.team.slots)
    val unanswered = v.unanswered.mapNotNull(::theirName).takeIf { it.isNotEmpty() }?.let {
        Reason("top:none", "Nothing in your $pick beats ${inWords(it.take(3))}", 0.0, Tone.BAD)
    }
    val losers = v.losers.mapNotNull { s -> mine.getOrNull(s)?.speciesId?.let { displayName(data, it) } }.takeIf { it.isNotEmpty() }?.let {
        Reason("top:loses", "${inWords(it)} ${if (it.size == 1) "loses" else "lose"} to 3 or more of theirs", 0.0, Tone.WARN)
    }
    val thin = v.thin.mapNotNull(::theirName).takeIf { it.isNotEmpty() }?.let {
        Reason("top:thin", "Only one sure answer to ${inWords(it.take(3))}", 0.0, Tone.WARN)
    }
    val warn = notes.filter { it.tone == Tone.WARN || it.tone == Tone.BAD }
    val good = notes.filter { it.tone == Tone.GOOD } + plan.reasons.filter { it.tone == Tone.GOOD && it.key.startsWith("bring") }
    val info = notes.filter { it.tone == Tone.INFO }
    val reasons = if (v.verdict == MatchVerdict.GOOD) good + listOfNotNull(unanswered) + warn + listOfNotNull(losers, thin) + info
    else listOfNotNull(unanswered) + warn + listOfNotNull(losers, thin) + good + info
    return MetaMatchup(index, top.team, v.verdict, v.value, reasons, plan)
}

/** [topMatchup] for each of [tops], in their order; the view model sorts them. */
fun topMatchups(data: GameData, brain: TeamBrain, mine: List<TeamSlot>, tops: List<TopTeam>, checkCancel: () -> Unit = {}): List<MetaMatchup> =
    tops.mapIndexed { i, t -> checkCancel(); topMatchup(data, brain, i, t, mine, checkCancel) }

/** "Lead Incineroar and Rillaboom" and "Back Urshifu and Amoonguss" for a plan's card; the back line is null with nobody in the back. */
fun leadBackLines(data: GameData, plan: BringPlan, mine: List<TeamSlot>): Pair<String, String?> {
    fun names(slots: List<Int>) = slots.mapNotNull(mine::getOrNull).filter { it.speciesId != null }.joinToString(" and ") { nameOf(data, it) }
    val back = names(plan.back)
    return "Lead ${names(plan.lead)}" to back.takeIf { it.isNotEmpty() }?.let { "Back $it" }
}

/** The plan's lead reason without its names ("Fake Out + Trick Room on turn 1; …"), or null (coach item 2: the card says why). */
fun leadWhyLine(plan: BringPlan): String? = plan.reasons.firstOrNull { it.key.startsWith("lead") }?.text?.substringAfter(": ", "")?.ifBlank { null }

/** "Home: Heatran and Primarina": who stays home on a meta-team card; null when all of the team is brought. */
fun homeLine(data: GameData, plan: BringPlan, mine: List<TeamSlot>): String? {
    val home = mine.indices.filter { mine[it].speciesId != null && it !in plan.bring }
    return home.takeIf { it.isNotEmpty() }?.joinToString(" and ", prefix = "Home: ") { nameOf(data, mine[it]) }
}
