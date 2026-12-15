package app.pokihelp.core.domain.drills

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.data.meta.parseSpread
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.LEAD_DOUBLES
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.defaultMoveId
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.calc.itemName
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.slotStats
import app.pokihelp.feature.teams.teamRoster
import app.pokihelp.feature.teams.threatSide
import kotlin.random.Random

enum class DrillMode(val label: String) { SPEED("Who moves first?"), OHKO("Does it OHKO?"), LEAD("Best lead") }

/** [sprites]: species ids (the battle form: a Mega when it holds its stone). LEAD: my six, then their six. */
data class Drill(val mode: DrillMode, val prompt: String, val options: List<String>, val answer: Int, val explanation: String, val sprites: List<String>)

const val DRILL_POOL = 40
const val LEAD_NOTE = "Answers follow the team brain's lead rating."
val OHKO_OPTIONS = listOf("Always", "Sometimes", "Never")
private const val REDRAWS = 50

/** The modes a format offers: LEAD is Doubles only. */
fun drillModes(doubles: Boolean): List<DrillMode> = if (doubles) DrillMode.entries else DrillMode.entries - DrillMode.LEAD

/** The daily set: the same questions for everyone on [epochDay]. */
fun dailySeed(epochDay: Long, mode: DrillMode): Long = epochDay * 31 + mode.ordinal

/**
 * Spec 6.8: [count] drills of [mode], the same for the same [seed] and inputs. SPEED and OHKO draw from the top 40 usage
 * sets, or the team roster with default builds when [usage] is null. LEAD needs a Doubles [brain] and two tournament teams
 * of six; otherwise it gives no drills (as does any mode without enough Pokémon).
 */
fun drillSet(data: GameData, usage: UsageFormat?, tournaments: TournamentFile?, brain: TeamBrain?, mode: DrillMode, seed: Long, count: Int = 10): List<Drill> {
    val rnd = Random(seed)
    return when (mode) {
        DrillMode.SPEED -> pool(data, usage).let { p -> if (p.distinctBy { it.slot.speciesId }.size < 2) emptyList() else List(count) { speedDrill(data, p, rnd) } }
        DrillMode.OHKO -> ohkoDrills(data, pool(data, usage), rnd, count)
        DrillMode.LEAD -> leadDrills(data, tournaments, brain, rnd, count)
    }
}

/** A Pokémon a drill uses: its build, the form it battles as, its second spread and usage items, its most used attack. */
private class DrillMon(val name: String, val slot: TeamSlot, val form: Species, val second: Pair<Nature, Stats>?, val items: Set<String>, val moveId: String?)

private fun supported(data: GameData, species: Species) = moveOptions(data, species).filter { it.supported }.mapTo(HashSet()) { it.move.id }

private fun pool(data: GameData, usage: UsageFormat?): List<DrillMon> {
    if (usage == null) return teamRoster(data).sortedBy { it.id }.mapNotNull { s ->
        val move = defaultMoveId(data, s) ?: return@mapNotNull null
        val side = threatSide(data, s)
        DrillMon(s.name, TeamSlot(s.id, s.abilities.slot0, null, side.nature, side.sp, listOf(move, null, null, null)), s, null, emptySet(), move)
    }
    return threatSets(usage, data, DRILL_POOL).mapNotNull { t ->
        val form = battleSpecies(data, t.slot) ?: return@mapNotNull null
        val base = data.speciesById.getValue(t.slot.speciesId!!)
        val attacks = supported(data, base)
        val move = t.mon.moves.sortedByDescending { it.p }.firstOrNull { it.id in attacks }?.id ?: defaultMoveId(data, base)
        val second = t.mon.spreads.sortedByDescending { it.p }.mapNotNull { parseSpread(it.spread, data.rules) }.getOrNull(1)
        DrillMon(t.label, t.slot, form, second?.let { (n, sp) -> n to legalSp(data, sp) }, t.mon.items.mapTo(HashSet()) { it.id }, move)
    }
}

/** Two entries of different species. */
private fun twoOf(p: List<DrillMon>, rnd: Random): Pair<DrillMon, DrillMon> {
    val a = p[rnd.nextInt(p.size)]
    while (true) { val b = p[rnd.nextInt(p.size)]; if (b.slot.speciesId != a.slot.speciesId) return a to b }
}

private enum class Mod { NONE, TAILWIND, TRICK_ROOM, SCARF, PARALYSIS }

private fun speedDrill(data: GameData, p: List<DrillMon>, rnd: Random): Drill {
    val (a, b) = twoOf(p, rnd)
    fun build(m: DrillMon) = if (m.second != null && rnd.nextInt(10) >= 7) m.second else m.slot.nature to m.slot.sp
    val builds = listOf(build(a), build(b))
    val r = rnd.nextInt(100)
    var side = rnd.nextInt(2)
    var mod = when { r < 50 -> Mod.NONE; r < 65 -> Mod.TAILWIND; r < 80 -> Mod.TRICK_ROOM; r < 90 -> Mod.SCARF; else -> Mod.PARALYSIS }
    val mons = listOf(a, b)
    if (mod == Mod.SCARF) {
        val holders = mons.indices.filter { "choicescarf" in mons[it].items }
        if (holders.isEmpty()) mod = Mod.NONE else if (side !in holders) side = holders.first()
    }
    val raw = mons.indices.map { slotStats(data, mons[it].slot.copy(nature = builds[it].first, sp = builds[it].second), mons[it].form)!!.spe }
    val eff = mons.indices.map { i ->
        val on = i == side
        effectiveSpeed(raw[i], SpeedMods(tailwind = on && mod == Mod.TAILWIND, scarf = on && mod == Mod.SCARF, paralyzed = on && mod == Mod.PARALYSIS))
    }
    val order = orderOf(eff[0], eff[1], reversed = mod == Mod.TRICK_ROOM)
    val answer = when (order) { Order.FIRST -> 0; Order.LAST -> 1; Order.TIE -> 2 }
    val who = mons[side].name
    val context = when (mod) {
        Mod.NONE -> ""
        Mod.TAILWIND -> " Tailwind is up on $who's side."
        Mod.TRICK_ROOM -> " Trick Room is up."
        Mod.SCARF -> " $who holds a Choice Scarf."
        Mod.PARALYSIS -> " $who is paralyzed."
    }
    fun named(i: Int) = "${builds[i].first.displayName} ${mons[i].name} (${builds[i].second.spe} Spe SP)"
    fun line(i: Int): String {
        val base = "${mons[i].name}: ${builds[i].first.displayName}, ${builds[i].second.spe} Spe SP = ${raw[i]}"
        val with = when {
            i != side || mod == Mod.NONE || mod == Mod.TRICK_ROOM -> ""
            mod == Mod.TAILWIND -> "; with Tailwind ${eff[i]}"
            mod == Mod.SCARF -> "; with Choice Scarf ${eff[i]}"
            else -> "; paralyzed ${eff[i]}"
        }
        return "$base$with."
    }
    val tr = if (mod == Mod.TRICK_ROOM) " Trick Room: the slower one moves first." else ""
    val end = if (answer == 2) " Speed tie: either can move first." else " ${mons[answer].name} moves first."
    return Drill(
        DrillMode.SPEED, "${named(0)} or ${named(1)}: who moves first?$context",
        listOf("${a.name} moves first", "${b.name} moves first", "Speed tie"), answer, "${line(0)} ${line(1)}$tr$end", listOf(a.form.id, b.form.id),
    )
}

/** One hit, one target, no crit: 0 Always, 1 Sometimes, 2 Never. Null for an immune pair or an attacker with no attack. */
private fun ohkoDrill(data: GameData, a: DrillMon, d: DrillMon): Drill? {
    val moveId = a.moveId ?: return null
    val atk = memberSide(data, a.slot, a.form).copy(moveId = moveId, intimidate = false)
    val def = memberSide(data, d.slot, d.form).copy(intimidate = false)
    val dmg = damageOf(data, CalcInputs(atk, def, Field(doubles = true, spreadHitsMultiple = false)))
    if (dmg.effectiveness == 0.0) return null
    val p = dmg.koByUse(1, sitrus = false).first()
    val answer = when { p >= SURE_KO -> 0; p <= 0.0 -> 2; else -> 1 }
    val move = data.movesById.getValue(moveId)
    val stat = if (move.category == "Special") "SpA" else "Atk"
    val atkSp = if (stat == "SpA") a.slot.sp.spa else a.slot.sp.atk
    val item = atk.item?.let { "${itemName(data, it)}, " } ?: ""
    val build = "$item${a.slot.nature.displayName} $atkSp $stat into ${d.slot.sp.hp} HP ${d.slot.nature.displayName}"
    val verdict = when (answer) {
        0 -> "Always OHKOs."
        1 -> "OHKOs ${Math.round(p * 100).coerceIn(1, 99)}% of the time."
        else -> "Never OHKOs without a crit."
    }
    return Drill(
        DrillMode.OHKO, "Does ${a.name}'s ${move.name} OHKO ${d.name}? One hit, no crit.", OHKO_OPTIONS, answer,
        "${move.name}: ${formatRange(dmg.minPercent, dmg.maxPercent)} ($build). $verdict", listOf(a.form.id, d.form.id),
    )
}

/** Quotas: each answer 3 or 4 times in 10 (count / 3 to (count + 2) / 3); at most 50 re-draws per drill, then the last is kept. */
private fun ohkoDrills(data: GameData, p: List<DrillMon>, rnd: Random, count: Int): List<Drill> {
    if (p.distinctBy { it.slot.speciesId }.size < 2) return emptyList()
    val lo = count / 3
    val hi = (count + 2) / 3
    val counts = IntArray(OHKO_OPTIONS.size)
    val out = ArrayList<Drill>(count)
    repeat(count) { k ->
        val left = count - k - 1
        var pick: Drill? = null
        for (attempt in 0..REDRAWS) {
            val (a, d) = twoOf(p, rnd)
            val drill = ohkoDrill(data, a, d) ?: continue
            pick = drill
            val need = counts.indices.filter { it != drill.answer }.sumOf { maxOf(0, lo - counts[it]) }
            if (counts[drill.answer] < hi && left >= need) break
        }
        pick?.let { counts[it.answer]++; out += it }
    }
    return out
}

private fun teamName(t: Tournament, team: TourTeam) = "${ordinal(team.placing)} · ${t.name}"

private fun leadDrills(data: GameData, tournaments: TournamentFile?, brain: TeamBrain?, rnd: Random, count: Int): List<Drill> {
    if (brain == null || !brain.context.doubles || tournaments == null) return emptyList()
    val teams = tournaments.tournaments.flatMap { t -> t.teams.map { t to it } }
        .filter { (_, team) -> team.slots.size == TEAM_SIZE && team.slots.all { it.speciesId in data.speciesById } }
    if (teams.size < 2) return emptyList()
    return List(count) {
        val i = rnd.nextInt(teams.size)
        val j = rnd.nextInt(teams.size - 1).let { if (it >= i) it + 1 else it }
        leadDrill(data, brain, teams[i], teams[j])
    }.filterNotNull()
}

/** Null when the brain's lead is not a pair (it always is for a Doubles brain with six Pokémon). */
private fun leadDrill(data: GameData, brain: TeamBrain, mine: Pair<Tournament, TourTeam>, theirs: Pair<Tournament, TourTeam>): Drill? {
    val slots = mine.second.slots
    val plan = brain.bringFour(slots, theirs.second.slots)
    fun id(i: Int) = slots[i].speciesId!!
    fun label(pair: List<Int>) = pair.joinToString(" + ") { data.speciesById.getValue(id(it)).name }
    val bring = plan.bring.sorted()
    val others = bring.flatMapIndexed { k, x -> bring.drop(k + 1).map { y -> listOf(x, y) } }.sortedBy { pair -> pair.joinToString("+") { id(it) } }
    val answer = plan.lead.sorted().takeIf { it.size == LEAD_DOUBLES } ?: return null
    val pairs = (listOf(answer) + plan.alternatives.map { it.lead.sorted() } + others).filter { it.size == LEAD_DOUBLES }.distinct().take(3)
        .sortedBy(::label) // a fixed order that doesn't give the answer away
    val why = plan.reasons.filter { it.key.startsWith("lead") }.ifEmpty { plan.reasons.take(2) }
        .joinToString(" ") { it.text.trimEnd('.') + "." }.ifEmpty { "The brain rates this pair highest." }
    return Drill(
        DrillMode.LEAD, "You: ${teamName(mine.first, mine.second)}. Them: ${teamName(theirs.first, theirs.second)}. Which two should lead?",
        pairs.map(::label), pairs.indexOf(answer), why, slots.map { it.speciesId!! } + theirs.second.slots.map { it.speciesId!! },
    )
}
