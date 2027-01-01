package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FoeSet
import app.pokihelp.core.domain.brain.TeamMatchups
import app.pokihelp.core.domain.brain.answerOf
import app.pokihelp.core.domain.brain.beats
import app.pokihelp.core.domain.brain.foeSets
import app.pokihelp.core.domain.brain.handledShare
import app.pokihelp.core.domain.brain.loses
import app.pokihelp.core.domain.brain.setsLine
import app.pokihelp.core.domain.brain.threatWeight
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.Threat
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.threatOf
import app.pokihelp.feature.teams.usageMon

/**
 * A member's duel with one foe. [slot] is its place in the team. [mineHp], [theirsHp]: and [needs]: see [Judged]. [trickRoom]: judged
 * under the team's own Trick Room, which decides it.
 */
data class Duelist(
    val slot: Int, val species: Species, val mine: Hit?, val mineHp: Int, val theirs: Hit?, val theirsHp: Int, val order: Order, val matchup: Matchup,
    val needs: String? = null, val trickRoom: Boolean = false,
)

/** One of your six against a foe, the way the foe's own row counts it: [beats] is true for an answer, false for a loss, null when it goes either way. */
data class MemberDuel(val duel: Duelist, val beats: Boolean?)

/** How many of a foe's [of] common sets the best answer beats, and the items of those it does not ([lost]). */
data class SetCount(val beaten: Int, val of: Int, val lost: List<String>)

/**
 * One foe: [foe] is its [Foe.key], for the Damage pair; [answers] how many of the team beat it in the field the two bring; [best] the
 * one that does best against it. [turnNote]: who would win or lose instead in a teammate's turn 1 weather or terrain, or null.
 * [sets]: what [best] does against the foe's other common sets, when they don't all go the same way ([setsLine]). [trouble]: how badly
 * the foe is handled, by its usage in a top list, as the team score weighs it ([handledShare], [threatWeight]); 0 = fully answered.
 * [place]: its place in the foes' own order (a top list: by usage). [duels]: the whole team against it, those that win first.
 * [setCount]: [best] against its common sets, null when only one is known. [speed]: what moving first changes, in
 * sentences ([firstLines]), for a foe whose duel turns on it.
 */
data class ThreatRow(
    val foe: String, val species: Species, val answers: Int, val best: Duelist, val turnNote: String? = null, val sets: String? = null, val trouble: Double = 0.0,
    val place: Int = 0, val duels: List<MemberDuel> = emptyList(), val setCount: SetCount? = null, val speed: List<FirstLine> = emptyList(),
) {
    val level: ThreatLevel get() = when (answers) { 0 -> if (speed.any { it.win }) ThreatLevel.SPEED else ThreatLevel.DANGER; 1 -> ThreatLevel.WATCH; else -> ThreatLevel.HANDLED }
}

/** The [foes] with no answer first, then those with one, the worst first in each group ([ThreatRow.trouble]; ties in the foes' own order). Empty without a team ([hasTeam] false) or a known foe. */
data class ThreatsPart(val foes: Foes, val hasTeam: Boolean, val rows: List<ThreatRow>, val assumed: List<String> = emptyList()) {
    val unanswered: Int get() = rows.count { it.level == ThreatLevel.DANGER }
    /** Foes the team beats only with its Tailwind or Trick Room up. */
    val ifFirst: Int get() = rows.count { it.level == ThreatLevel.SPEED }
    /** Foes with a single answer. */
    val thin: Int get() = rows.count { it.level == ThreatLevel.WATCH }
    /** Nobody is unanswered, and fewer than a third hang on one Pokémon. */
    val safe: Boolean get() = unanswered == 0 && thin * 3 < rows.size
}

/** One of a foe's common sets ready to judge. */
private class FoeBuild(val set: FoeSet, val threat: Threat)

/** [foe]'s common sets in the top list, its shown one first; that one alone for a team's foe, a changed set or a Pokémon without usage. */
private fun buildsOf(data: GameData, foes: Foes, foe: Foe): List<FoeBuild> {
    val alone = listOf(FoeBuild(FoeSet(foe.slot, 1.0, 1.0), foe.threat))
    val mon = (foes as? Foes.Top)?.takeIf { foe.fromUsage }?.let { usageMon(it.usage, foe.key) } ?: return alone
    val sets = foeSets(data, foe.slot, mon.items.map { it.id to it.p }, mon.moves.sortedByDescending { it.p }.map { it.id })
    if (sets.size < 2) return alone
    return sets.mapIndexed { i, s -> FoeBuild(s, if (i == 0) foe.threat else threatOf(data, s.slot) ?: return alone) }
}

/** The cache's mark for a duel under the team's own Trick Room. */
private const val UNDER_TRICK_ROOM = "trickroom"

private fun valueOf(m: Matchup): Double = when (m) { Matchup.WINS -> 1.0; Matchup.SPEED_TIE -> 0.5; Matchup.LOSES -> 0.0 }

/** Best first: a win, then the fewest turns to the KO, then the longest time to fall, then the most damage. */
private val BEST_DUEL: Comparator<Judged> = compareBy(
    { it.bout.matchup }, { it.bout.mine?.turns ?: Int.MAX_VALUE }, { -(it.bout.theirs?.turns ?: Int.MAX_VALUE) }, { -(it.mine?.damage?.maxPercent ?: 0.0) },
)

/**
 * Each foe with how the team answers it. A foe of the top list on its usual set is read from the brain's own cells ([TeamMatchups]), as
 * the team score, "Worst matchup" and Fix read it, so a fix that beats a foe moves it here too. A foe whose set the player changed, a
 * team's foe, and every foe while there is no brain keep this tab's own duel ([judge]).
 */
fun threatsPart(input: AnalysisInput, cache: AnalysisCache = AnalysisCache(), checkCancel: () -> Unit): ThreatsPart {
    val data = input.data
    val team = input.slots.mapIndexedNotNull { i, slot -> threatOf(data, slot)?.let { Member(i, battleSpecies(data, slot)!!, slot, it) } }
    if (team.isEmpty()) return ThreatsPart(input.foes, false, emptyList())
    val list = cache.foes(input)
    val mine = team.mapTo(HashSet()) { it.species.id }
    val scored = (input.brain as? DefaultTeamBrain)?.takeIf { input.foes is Foes.Top && it.doubles == input.doubles }?.let { TeamMatchups(it, input.slots) }
    return ThreatsPart(input.foes, true, list.mapIndexed { place, foe ->
        // An answer counts in the field the two bring, never a teammate's: the safe side. Turn 1's field only adds a line.
        val turn = turnOneFor(data, input.slots, turnOneFoes(input, list, foe))
        val known = if (foe.edited) null else scored?.of(foe.species.id)
        val builds = if (known != null) emptyList() else buildsOf(data, input.foes, foe)
        // Each member's result against every common set of the foe, in [builds]' order.
        val values = HashMap<Int, List<Double>>()
        val duels = team.map { m ->
            checkCancel()
            val own = broughtField(data, m.threat.side, foe.threat.side, input.doubles)
            val reversed = known != null && scored!!.underTrickRoom(m.build)
            val honest = cache.pair(m.build, foe.slot, input.doubles, UNDER_TRICK_ROOM.takeIf { reversed }) { judge(data, m.threat, foe.threat, own, trickRoom = reversed) }
            values[m.slot] = builds.mapIndexed { i, b ->
                valueOf((if (i == 0) honest else cache.pair(m.build, b.set.slot, input.doubles) {
                    judge(data, m.threat, b.threat, broughtField(data, m.threat.side, b.threat.side, input.doubles))
                }).bout.matchup)
            }
            // A teammate's Armor Tail (or theirs) changes the duel too, as turn 1's field does: it only adds a line.
            val guards = input.doubles && (turn.guardFor(m.species.id, true) != null || turn.guardFor(foe.species.id, false) != null)
            val other = turnField(turn, input.doubles).let { t -> if (t.weather == own.weather && t.terrain == own.terrain && !guards) null else t }
            Triple(m, honest, other?.let { f -> TurnDuel(cache.pair(m.build, foe.slot, input.doubles, turn to reversed) { judge(data, m.threat, foe.threat, f, turn, reversed) }.bout.matchup, f, own) })
        }
        fun share(m: Member) = known?.let { scored!!.cell(m.build, it) } ?: values.getValue(m.slot).withIndex().sumOf { (i, v) -> v * (builds.getOrNull(i)?.set?.share ?: 1.0) }
        val (m, best) = duels.minWith(compareBy<Triple<Member, Judged, TurnDuel?>> { -answerOf(share(it.first)) }.thenComparing({ it.second }, BEST_DUEL)).let { it.first to it.second }
        // Trick Room is named only when the duel turns on it.
        val byTrickRoom = known != null && scored!!.underTrickRoom(m.build) && best.bout.matchup !=
            cache.pair(m.build, foe.slot, input.doubles) { judge(data, m.threat, foe.threat, broughtField(data, m.threat.side, foe.threat.side, input.doubles)) }.bout.matchup
        val answers = known?.beatenBy?.size ?: duels.count { beats(share(it.first)) }
        // Plain Speed order for everyone: what the team's own help changes is the whole point of the lines.
        val plain = team.associateWith { w -> broughtField(data, w.threat.side, foe.threat.side, input.doubles).let { f -> f to cache.pair(w.build, foe.slot, input.doubles) { judge(data, w.threat, foe.threat, f) }.bout } }
        val speed = if (answers >= 2 && !byTrickRoom) emptyList() else firstLines(
            data, displayName(foe.species), foe.threat, team.map { w -> Racer(w.slot, displayName(w.species), w.build, w.threat, plain.getValue(w).first, plain.getValue(w).second) }, m.slot, answers,
        )
        ThreatRow(foe.key, foe.species, answers, duelist(m.slot, m.species, best).copy(trickRoom = byTrickRoom),
            turnNote(duels, turn, mine, foe.species.id),
            if (known != null) scored!!.setsLine(m.build, known) else setsLine(data, values.getValue(m.slot), builds.map { it.set }),
            // A team's foes weigh the same: only the top list is in usage order.
            place = place,
            duels = duels.sortedWith(compareBy<Triple<Member, Judged, TurnDuel?>> { -answerOf(share(it.first)) }.thenComparing({ it.second }, BEST_DUEL))
                .map { (who, honest) -> MemberDuel(duelist(who.slot, who.species, honest), share(who).let { s -> if (beats(s)) true else if (loses(s)) false else null }) },
            setCount = setCount(data, if (known != null) scored!!.setResults(m.build, known) else builds.map { it.set }.zip(values.getValue(m.slot))),
            speed = speed,
            trouble = known?.trouble ?: (if (input.foes is Foes.Top) threatWeight(place) else 1.0) *
                (1 - handledShare(duels.sumOf { answerOf(share(it.first)) }, duels.count { loses(share(it.first)) }, team.size)))
    }.sortedWith(compareBy({ it.level }, { -it.trouble })), assumedAbilities(data, input.slots))
}

/** One sentence on what moving first does to a duel; [win]: yours wins that way. */
data class FirstLine(val win: Boolean, val text: String)

/** A member in a race with the foe: its duel in plain Speed order is [bout]. */
private class Racer(val slot: Int, val name: String, val build: TeamSlot, val threat: Threat, val field: Field, val bout: Bout)

private fun hits(n: Int) = if (n == 1) "1 hit" else "$n hits"
private fun List<Racer>.names() = nameList(map { it.name }, 2)

/**
 * Who wins when yours moves first and who when [foe] does, in plain sentences (owner 2027-01-01): one line for each speed help the team has
 * that turns the duel, then what happens without it. Whoever sets Tailwind or Trick Room spends its turn on that, so it only counts when a
 * teammate can set it. With nothing that helps, one line says the foe moves first and what the team lacks. Empty when Speed decides nothing.
 */
private fun firstLines(data: GameData, foe: String, theirs: Threat, team: List<Racer>, best: Int, answers: Int): List<FirstLine> {
    fun setters(move: String) = team.filter { move in it.build.moves }
    val lines = ArrayList<FirstLine>()
    var told: Racer? = null
    for (move in listOf("trickroom", "tailwind")) {
        val turned = team.filter { r -> r.bout.matchup != Matchup.WINS && setters(move).any { it.slot != r.slot } }
            .map { it to helpedBout(data, it.threat, theirs, it.field, move == "tailwind") }.filter { it.second.matchup == Matchup.WINS }
            .sortedWith(compareBy({ it.second.mine?.turns ?: Int.MAX_VALUE }, { it.first.slot != (told?.slot ?: best) }))
        val (r, b) = turned.firstOrNull() ?: continue
        val ko = b.mine?.turns?.let { "knocks it out in ${hits(it)}" } ?: "beats it"
        val also = turned.drop(1).map { it.first }.let { if (it.isEmpty()) "" else " ${it.names()} ${if (it.size == 1) "wins" else "win"} too." }
        val first = b.order == Order.FIRST
        lines += FirstLine(true, when {
            move == "trickroom" && first && r.bout.order == Order.LAST -> "Under your Trick Room, ${r.name} is slower, so it moves first and $ko.$also"
            first -> "${if (move == "trickroom") "Under your Trick Room" else "With your Tailwind"}, ${r.name} moves first and $ko.$also"
            else -> "${if (move == "trickroom") "Under your Trick Room" else "With your Tailwind"}, ${r.name} $ko.$also"
        })
        if (told == null) told = r
    }
    val r = told ?: if (answers == 0) team.firstOrNull { it.slot == best } else null
    if (r == null || r.bout.matchup == Matchup.WINS) return lines
    val without = if (lines.isEmpty()) "" else "Without it, "
    val ko = r.bout.theirs?.turns?.let { "knocks out ${r.name} in ${hits(it)}" } ?: "wins"
    val mine = r.bout.mine?.turns
    val its = r.bout.theirs?.turns
    val ahead = r.bout.theirs?.let { data.movesById[it.moveId] }?.takeIf { it.priority > 0 && r.bout.order == Order.LAST }
    when {
        r.bout.matchup == Matchup.SPEED_TIE -> lines += FirstLine(false, "${without}both have the same Speed, so either can move first and win.".replaceFirstChar(Char::uppercase))
        lines.isEmpty() && mine != null && its != null && mine > its ->
            lines += FirstLine(false, "$foe wins whoever moves first: it $ko, and ${r.name} needs ${hits(mine)}.")
        // Nothing to say when Speed is not what decides it.
        lines.isEmpty() && (r.bout.order != Order.LAST || mine == null) -> {}
        lines.isEmpty() && ahead != null ->
            lines += FirstLine(false, "$foe's ${ahead.name} goes first at any Speed and $ko. Tailwind and Trick Room do not change that.")
        else -> {
            val lacks = if (lines.isNotEmpty()) "" else if (setters("tailwind").isEmpty() && setters("trickroom").isEmpty()) " Your team has no Tailwind or Trick Room to change that." else " Your speed control does not change that."
            lines += FirstLine(false, (without + if (r.bout.order == Order.LAST) "$foe moves first and $ko.$lacks" else "$foe $ko.$lacks").replaceFirstChar(Char::uppercase))
        }
    }
    return lines
}

/** [results] as a count; null for a foe with one known set. */
private fun setCount(data: GameData, results: List<Pair<FoeSet, Double>>): SetCount? = if (results.size < 2) null else SetCount(
    results.count { it.second >= 1.0 }, results.size, results.filter { it.second < 1.0 }.map { (s, _) -> s.slot.item?.let { data.itemsById[it]?.name ?: it } ?: "no item" }.distinct(),
)

/** "Venusaur wins in your Torkoal's Sun", or "Garchomp loses in your Rillaboom's Grassy Terrain": wins first, one line. */
/** A duel judged again in turn 1's [field], which differs from the pair's [own]. */
private class TurnDuel(val matchup: Matchup, val field: Field, val own: Field)

private fun turnNote(duels: List<Triple<Member, Judged, TurnDuel?>>, turn: TurnOne, mine: Set<String>, foe: String): String? {
    fun flipped(win: Boolean) = duels.filter { (_, honest, t) -> t != null && (honest.bout.matchup == Matchup.WINS) != win && (t.matchup == Matchup.WINS) == win }
    val (win, who) = flipped(true).let { if (it.isNotEmpty()) true to it else false to flipped(false) }
    if (who.isEmpty()) return null
    val t = who.first().third!!
    val field = turn.setters.filter { (_, w) -> t.field.weather != t.own.weather && w == weatherWord(t.field.weather) || t.field.terrain != t.own.terrain && w == terrainWord(t.field.terrain) }
        .joinToString(" and ") { (sp, w) -> "${if (sp.id in mine) "your" else "their"} ${displayName(sp)}'s $w" }
    // "with your Farigiraf's Armor Tail" when the guards beside the first of them and beside the foe are all that changed.
    val guards = if (field.isNotEmpty()) "" else listOfNotNull(turn.guardFor(who.first().first.species.id, true), turn.guardFor(foe, false))
        .joinToString(" and ") { g -> "${if (g.mine) "your" else "their"} ${displayName(g.species)}'s ${g.abilityName}" }
    val what = listOfNotNull(field.ifEmpty { null }?.let { "in $it" }, guards.ifEmpty { null }?.let { "with $it" }).joinToString(" and ")
    if (what.isEmpty()) return null
    val names = who.map { displayName(it.first.species) }.distinct()
    return "${names.joinToString(" and ")} ${if (names.size == 1) (if (win) "wins" else "loses") else (if (win) "win" else "lose")} $what"
}

private class Member(val slot: Int, val species: Species, val build: TeamSlot, val threat: Threat)

fun duelist(slot: Int, species: Species, j: Judged) =
    Duelist(slot, species, j.mine, j.mineHp, j.theirs, j.theirsHp, j.bout.order, j.bout.matchup, j.needs)

/** "Nobody beats it", "Only one beats it" or "3 of yours beat it". */
fun threatLabel(r: ThreatRow): String = if (r.level == ThreatLevel.HANDLED) "${r.answers} of yours beat it" else r.level.label

/** "Beats 17 of 20 foes": those at least one of the six beats. */
fun threatHeadline(part: ThreatsPart): String = "Beats ${part.rows.size - part.unanswered - part.ifFirst} of ${part.rows.size} ${if (part.rows.size == 1) "foe" else "foes"}"

/** "Only Garchomp beats 5 of them": the member most foes hang on, from three foes up. */
fun onlyAnswer(part: ThreatsPart): String? {
    val (_, rows) = part.rows.filter { it.level == ThreatLevel.WATCH }.groupBy { it.best.slot }.maxByOrNull { it.value.size } ?: return null
    return if (rows.size < 3) null else "Only ${displayName(rows.first().best.species)} beats ${rows.size} of them. Keep it healthy, or add a second one that does."
}
