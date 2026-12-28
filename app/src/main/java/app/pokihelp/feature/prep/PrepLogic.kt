package app.pokihelp.feature.prep

import app.pokihelp.core.domain.brain.FoeSet
import app.pokihelp.core.domain.brain.foeSets
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.feature.teams.defaultBuild
import app.pokihelp.feature.teams.usageMon
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import app.pokihelp.core.domain.pro.prep.DefaultMassCalc
import app.pokihelp.core.domain.pro.prep.Goal
import app.pokihelp.core.domain.pro.prep.KoOdds
import app.pokihelp.core.domain.pro.prep.MassOptions
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.core.domain.pro.prep.OddsHit
import app.pokihelp.core.domain.pro.prep.applyTo
import app.pokihelp.core.domain.pro.prep.chanceText
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.defaultAbility
import app.pokihelp.feature.calc.defaultMoveId
import app.pokihelp.feature.calc.dropBoosts
import app.pokihelp.feature.calc.enumLabel
import app.pokihelp.feature.calc.liveSpreadGuessed
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.meta.regulationNote
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.canLearn
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.slotStats

/** The set a prep tool works on: as the calc sees it ([side]) and as a team slot ([slot]); [team]/[index] when it came from a team. */
data class PrepSet(
    val side: Side, val slot: TeamSlot, val source: String, val team: Team? = null, val index: Int? = null,
    val plain: Boolean = false, // the app's own typical build: no usage data for this Pokémon
    val fromUsage: Boolean = false, // its moves or whole set were read from usage data (live, else Smogon)
)

/** Supported damaging moves of [slot]'s battle form, in slot order. */
fun slotMoves(data: GameData, slot: TeamSlot): List<String> {
    val species = battleSpecies(data, slot) ?: return emptyList()
    val ok = moveOptions(data, species).filter { it.supported }.mapTo(HashSet()) { it.move.id }
    return slot.moves.filterNotNull().filter { it in ok }.distinct()
}

/**
 * "Knock Off: can't learn, skipped.": the moves of [slot] that [slotMoves] leaves out, grouped by why; null when it leaves none
 * out. Status moves are left out by design, so they are not listed. "Can't learn" is the team check's ([canLearn]), so the team
 * Summary and this line name the same moves.
 */
fun skippedMovesLine(data: GameData, slot: TeamSlot): String? {
    val species = slot.speciesId?.let(data.speciesById::get) ?: return null
    val battle = battleSpecies(data, slot) ?: species
    val used = slotMoves(data, slot).toSet()
    val skipped = slot.moves.filterNotNull().distinct().filter { it !in used }.mapNotNull { id ->
        val move = data.movesById[id]
        when {
            move == null -> id to "not in the game data"
            move.category == "Status" -> null
            !canLearn(species, id) || !canLearn(battle, id) -> move.name to "can't learn" // the team check reads the slot's species; the calc its Mega
            else -> move.name to "the calc can't work it out"
        }
    }
    if (skipped.isEmpty()) return null
    return skipped.groupBy({ it.second }, { it.first }).entries.joinToString(" ") { (why, names) -> "${names.joinToString(", ")}: $why, skipped." }
}

/**
 * Vs the meta's note when its usage is another regulation's than the app's: the file holds one month per format, so a new
 * regulation runs on the last one's numbers until its own come out. Worded as on the Meta tab and the Pokédex.
 */
fun vsMetaUsageNote(data: GameData, format: UsageFormat): String? = regulationNote(format, data.regulation)

/** [slot] as the calc sees it (its Mega when it holds the stone), attacking with its first supported move; null when it can't. */
fun slotSide(data: GameData, slot: TeamSlot): Side? {
    val species = battleSpecies(data, slot) ?: return null
    val move = slotMoves(data, slot).firstOrNull() ?: defaultMoveId(data, species) ?: return null
    return memberSide(data, slot, species).copy(moveId = move)
}

/** Team [index] of [team] as a prep set; null for an empty slot or one that can't attack. */
fun prepSetFromTeam(data: GameData, team: Team, index: Int): PrepSet? {
    val slot = team.slots.getOrNull(index) ?: return null
    val side = slotSide(data, slot) ?: return null
    return PrepSet(side, slot, "${team.name.ifBlank { "Untitled team" }}, slot ${index + 1}", team, index)
}

/** A calc side as a team slot: a Mega becomes its base holding the stone; its one move is the only move. */
fun sideToSlot(data: GameData, side: Side): TeamSlot {
    val species = data.speciesById.getValue(side.speciesId)
    val base = if (species.isMega) species.baseSpecies?.let(data.speciesById::get) ?: species else species
    return TeamSlot(
        speciesId = base.id, ability = if (species.isMega) defaultAbility(base) else side.ability ?: defaultAbility(species),
        item = if (species.isMega) species.megaItem else side.item, nature = side.nature, sp = side.sp,
        moves = List(MOVES_PER_SLOT) { if (it == 0) side.moveId else null },
    )
}

/** The calc's attacker at full HP, healthy, with no boost or ability switch: a build, not a battle moment. */
fun freshSide(side: Side): Side = side.copy(hpPercent = 100, status = Status.NONE, burned = false, boost = 0, stages = emptyMap(), abilityOn = false)

/**
 * The calc's attacker as a prep set: its build, with its whole set's moves rather than only the calc's one (the move the calc
 * holds comes first, then the attacker's own set moves, else the most used live set's moves from [format]).
 */
fun prepSetFromCalc(data: GameData, inputs: CalcInputs, format: UsageFormat? = null): PrepSet {
    val side = freshSide(inputs.attacker)
    val base = sideToSlot(data, side)
    val more = side.setMoves.ifEmpty { usageMon(format, side.speciesId)?.let { topSet(it, data) }?.moves?.filterNotNull().orEmpty() }
    val moves = (listOfNotNull(side.moveId) + more).distinct().take(MOVES_PER_SLOT)
    val fromUsage = side.setMoves.isEmpty() && usageMon(format, side.speciesId) != null
    return PrepSet(side, base.copy(moves = List(MOVES_PER_SLOT) { moves.getOrNull(it) }), "From your calc", fromUsage = fromUsage)
}

/**
 * Any Pokémon as a prep set: the most used set in [best] (live Battle Data, else the Smogon file's whole set), its source named;
 * a Pokémon with no usage entry gets the plain build. Null when the species can't attack in the calc.
 */
fun prepSetFromSpecies(data: GameData, speciesId: String, best: BestUsage?): PrepSet? {
    val species = data.speciesById[speciesId] ?: return null
    val top = usageMon(best?.format, speciesId)?.let { topSet(it, data) }
    val slot = top ?: defaultBuild(data, species)
    val side = slotSide(data, slot) ?: return null
    return if (top != null) PrepSet(side, slot, "Most used set", fromUsage = true) else PrepSet(side, slot, "Typical build", plain = true)
}

/** One threat's rows, one per damaging move of the set (in move order): the one whose move is enabled and hits hardest (highest max %, ties to the earlier move); null when no enabled move hits. */
fun bestEnabledMove(rows: List<MassRow>, enabled: Set<String>): MassRow? =
    rows.filter { r -> r.myHit?.moveId in enabled }.maxByOrNull { it.myHit!!.maxPercent }

/** [enabled] with [id] flipped; the last enabled move can't be switched off. */
fun toggleMove(enabled: Set<String>, id: String): Set<String> = when {
    id !in enabled -> enabled + id
    enabled.size <= 1 -> enabled
    else -> enabled - id
}

/**
 * The Vs the meta rows from [perMove] (the whole run once per move, each with that single move): per threat, the best enabled
 * move's row. A threat none of the enabled moves hits keeps its first row with no hit. [moves] gives the order.
 */
fun mergeMoveRows(perMove: Map<String, List<MassRow>>, moves: List<String>, enabled: Set<String>): List<MassRow> {
    val first = moves.firstNotNullOfOrNull { perMove[it] } ?: return emptyList()
    return first.map { base ->
        val candidates = moves.mapNotNull { m -> perMove[m]?.firstOrNull { it.threat.mon.id == base.threat.mon.id } }
        bestEnabledMove(candidates, enabled) ?: base.copy(myHit = null)
    }
}

/** [threat]'s common sets, the row's own first ([foeSets]): one for each item that changes play on at least 15% of its sets. */
fun threatFoeSets(data: GameData, threat: ThreatSet): List<FoeSet> =
    foeSets(data, threat.slot, threat.mon.items.map { it.id to it.p }, threat.mon.moves.sortedByDescending { it.p }.map { it.id })

/** [team] with slot [index] given [nature] and [sp]; null when that slot no longer battles as [speciesId]. */
fun applySpread(data: GameData, team: Team, index: Int, speciesId: String, nature: Nature, sp: Stats): Team? {
    val slot = team.slots.getOrNull(index) ?: return null
    if (battleSpecies(data, slot)?.id != speciesId) return null
    return team.copy(slots = team.slots.mapIndexed { i, s -> if (i == index) s.copy(nature = nature, sp = sp) else s })
}

/** An Outspeed goal starts with Scarf on when the set already holds one. */
fun scarfDefault(me: Side): Boolean = me.item == "choicescarf"

const val PREP_ERROR = "Couldn't work this out with the current data. Try another Pokémon or move."

/** [block]'s answer, or its failure (never a cancel, which is rethrown), so a stale id shows an error instead of crashing the app. */
suspend fun <T> safely(block: suspend () -> T): Result<T> =
    try { Result.success(block()) } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }

/** "HP 20 · Atk 32 · Def 6 · Spe 8 (66 of 66)": the stats with SP, then the total. */
fun spLine(sp: Stats, maxTotal: Int): String {
    val parts = Stat.entries.filter { sp[it] > 0 }.joinToString(" · ") { "${it.short} ${sp[it]}" }.ifEmpty { "No SP" }
    return "$parts (${sp.total} of $maxTotal)"
}

/** " · Sun · Grassy Terrain": the weather and terrain a goal counts. */
private fun fieldWords(f: Field): String =
    listOfNotNull(f.weather.takeIf { it != Weather.NONE }?.let(::enumLabel), f.terrain.takeIf { it != Terrain.NONE }?.let { "${enumLabel(it)} Terrain" }).joinToString("") { " · $it" }

/** The goal before it is checked: "Survive Garchomp Earthquake · 2 hits · always". */
fun goalLabel(data: GameData, goal: Goal): String {
    fun name(id: String) = displayName(data, id)
    fun move(id: String?) = id?.let { data.movesById[it]?.name ?: it } ?: "?"
    fun hits(n: Int) = if (n == 1) "1 hit" else "$n hits"
    return when (goal) {
        is Goal.Survive -> "Survive ${name(goal.attacker.speciesId)} ${move(goal.attacker.moveId)} · ${hits(goal.hits)} · " +
            (if (goal.maxKoChance <= 0.0) "always" else "15 of 16 rolls") + fieldWords(goal.field)
        is Goal.Ko -> "KO ${name(goal.defender.speciesId)} with ${move(goal.moveId)} · ${hits(goal.hits)} · " +
            (if (goal.minKoChance >= 1.0) "guaranteed" else "50% or more") + fieldWords(goal.field)
        is Goal.Outspeed -> {
            val mods = listOfNotNull("Tailwind".takeIf { goal.mods.tailwind }, "Scarf".takeIf { goal.mods.scarf }).joinToString("") { " · $it" }
            (if (goal.under) "Slower than ${goal.label} (${goal.target}) · Trick Room" else "Outspeed ${goal.label} (${goal.target})") + mods
        }
    }
}

/** A threat's Speed from its top set: Scarf counted when it is the top item. */
fun threatSpeed(data: GameData, threat: ThreatSet): Int? {
    val species = battleSpecies(data, threat.slot) ?: return null
    val stats = slotStats(data, threat.slot, species) ?: return null
    return effectiveSpeed(stats.spe, SpeedMods(scarf = threat.slot.item == "choicescarf"))
}

/** A species' top Speed: a +Speed nature and full Speed SP. */
fun maxSpeed(data: GameData, speciesId: String): Int =
    statsAt50(data.speciesById.getValue(speciesId).baseStats, Stats(0, 0, 0, 0, 0, data.rules.maxSpPerStat), Nature.JOLLY, data.rules.maxSpPerStat).spe

/** Custom opponent presets: nature and SP. */
enum class Preset(val label: String, val nature: Nature, val sp: Stats) {
    MAX_ATK("Max Atk", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32)),
    MAX_SPA("Max SpA", Nature.MODEST, Stats(2, 0, 0, 32, 0, 32)),
    BULKY("Bulky", Nature.BOLD, Stats(32, 0, 32, 0, 2, 0)),
    NONE("No SP", Nature.SERIOUS, Stats.ZERO),
}

/**
 * The calc matchup behind a Vs the meta row: my move into the threat's most common spread, or its move into me, with [options]'
 * Intimidate and drops. Each side's drops become its stepper stage for its own row move ([dropsOnStepper]), so the calc page
 * shows them and its numbers match the row; the other side's ride along for the calc's swap.
 */
fun massCalcInputs(data: GameData, mine: TeamSlot, row: MassRow, mineAttacks: Boolean, options: MassOptions): CalcInputs? {
    val mySpecies = battleSpecies(data, mine) ?: return null
    val theirSpecies = battleSpecies(data, row.threat.slot) ?: return null
    val me = options.applyTo(memberSide(data, mine, mySpecies), mine = true)
    val them = options.applyTo(memberSide(data, DefaultMassCalc.threatSpreads(data, row.threat, 1).first().first, theirSpecies), mine = false)
    val cell = (if (mineAttacks) row.myHit else row.theirHit) ?: return null
    val field = broughtField(data, me, them, options.doubles)
    val myCalc = dropsOnStepper(data, me, row.myHit?.moveId)
    val theirCalc = dropsOnStepper(data, them, row.theirHit?.moveId)
    return if (mineAttacks) CalcInputs(myCalc.copy(moveId = cell.moveId), theirCalc, field) else CalcInputs(theirCalc.copy(moveId = cell.moveId), myCalc, field)
}

/**
 * [side] for the calc page: its drops ([dropBoosts]) as the stepper stage of [moveId]'s attack stat, and none left hidden. No move,
 * Foul Play (the stepper is the target's Attack there) or Body Press (Defense): the drops don't change it, so the stage is 0.
 */
internal fun dropsOnStepper(data: GameData, side: Side, moveId: String?): Side {
    val move = moveId?.let(data.movesById::get)
    val stage = if (move == null || move.id in TARGET_ATTACK) 0 else dropBoosts(data, side)[offenseStat(move)] ?: 0
    return side.copy(boost = (side.boost + stage).coerceIn(-6, 6), atkOnly = false, intimidated = 0, snarled = 0)
}

/** A Doubles spread move among [hits]: only then does KO odds offer "hits one target" (Singles never cuts spread damage). */
fun hasSpreadHit(data: GameData, field: Field, hits: List<OddsHit>): Boolean =
    field.doubles && hits.any { h -> h.attacker.moveId?.let(data.movesById::get)?.target in SPREAD_TARGETS }

/** "KO by end of turn 1": the label half of a result line; the screen draws it beside the chance. */
fun turnLabel(turn: Int): String = "KO by end of turn ${turn + 1}"

/** "KO by end of turn 1: 12.5%". */
fun turnLine(turn: Int, p: Double): String = "${turnLabel(turn)}: ${chanceText(p)}"

/** The result stays above the scrolling page only where the screen leaves room for the rest (height / text scale of 560 dp or more). */
internal fun koResultPinned(windowHeightDp: Float, fontScale: Float): Boolean = windowHeightDp / fontScale >= 560f

/** "Crits add 4.1%" and "Misses cost 9.8% (Rock Slide, 90% accuracy)", at the last turn; only the effects that are counted and change it. */
fun oddsNotes(data: GameData, odds: KoOdds, hits: List<OddsHit>, countCrits: Boolean, countAccuracy: Boolean): List<String> {
    val last = odds.byTurn.lastOrNull() ?: return emptyList()
    val out = ArrayList<String>()
    val crits = last - odds.noCrits.last()
    if (countCrits && crits > 1e-9) out += "Crits add ${chanceText(crits)}"
    val misses = odds.alwaysHit.last() - last
    if (countAccuracy && misses > 1e-9) {
        val which = hits.filter { it.accuracy < 1.0 }.distinctBy { it.attacker.moveId }
            .joinToString("; ") { "${data.movesById[it.attacker.moveId]?.name ?: it.attacker.moveId} at ${Math.round(it.accuracy * 100)}%" }
        out += "Misses cost ${chanceText(misses)}" + if (which.isNotEmpty()) " ($which)" else ""
    }
    return out
}

/**
 * MassCalc's note on its threats ([ids]): Smogon's most used set and spreads, or the ladder's most common choices when [best] is
 * live, saying so when some took a typical nature and SP (liveSpreadGuessed); then what the rows leave out.
 */
fun massThreatsNote(data: GameData, best: BestUsage?, ids: Collection<String>): String {
    val sets = when {
        best?.live != true -> "Each threat uses its most used item, ability and moves with its most common spread (or top 3, weighted by use)."
        liveSpreadGuessed(data, best, ids) -> "Each threat uses the most common choices on the ladder. Some have a typical nature and SP instead."
        else -> "Each threat uses the most common choices on the ladder."
    }
    return "$sets Unusual sets are not covered. A row says so when another common item changes its result. Speed is without Trick Room, Tailwind or stat changes; Choice Scarf counts. " +
        "Weather and terrain that either Pokémon's ability sets are counted."
}

/**
 * The usage a picked Pokémon [id] starts from. Live data drives usage and Smogon is only the fallback, so it runs [load] (the
 * species' own live set) and collects [usage] until: (a) a live set for [id] is present; (b) the load failed, or finished and
 * [graceMs] later still no live entry came; or (c) [timeoutMs] passed. Only then it returns the latest usage (the Smogon file or
 * nothing). A Smogon set seen on the way never ends the wait. The failure and the give-up are passed to [log].
 */
suspend fun awaitPickedUsage(
    id: String, usage: Flow<BestUsage?>, load: suspend () -> Unit, timeoutMs: Long, graceMs: Long = 500, log: (String, Throwable?) -> Unit,
): BestUsage? = coroutineScope {
    var latest: BestUsage? = null
    val over = MutableStateFlow(false) // the load failed, or ended and its re-emit did not come
    val job = launch {
        try { load(); kotlinx.coroutines.delay(graceMs) } catch (e: CancellationException) { throw e } catch (e: Exception) { log("Live set for $id did not load; using what there is", e) }
        over.value = true
    }
    val done = withTimeoutOrNull(timeoutMs) {
        combine(usage, over) { u, o -> u to o }.onEach { latest = it.first }.first { (u, o) -> o || (u?.live == true && usageMon(u.format, id) != null) }
    }
    if (done == null) log("Live set for $id was not ready after $timeoutMs ms; using what there is", null)
    job.cancel()
    latest
}
