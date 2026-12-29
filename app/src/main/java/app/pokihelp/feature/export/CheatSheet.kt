package app.pokihelp.feature.export

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.designsystem.rollRange
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GamePlan
import app.pokihelp.core.domain.brain.GridSide
import app.pokihelp.core.domain.brain.GridTone
import app.pokihelp.core.domain.brain.PlanPair
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.gamePlan
import app.pokihelp.core.domain.brain.matchupGrid
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.MassCalc
import app.pokihelp.core.domain.pro.prep.MassCalcs
import app.pokihelp.core.domain.pro.prep.MassOptions
import app.pokihelp.feature.meta.bestSourceText
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.slotStats

/** One filled slot as the sheet prints it, names looked up. [nature], [sp] and [stats] are null on the open sheet. */
data class SheetMember(
    val name: String, val item: String, val ability: String, val moves: List<String>,
    val nature: String? = null, val sp: String? = null, val stats: Stats? = null,
)

/** A row of the speed order: [speed] is with the Choice Scarf when [scarf], [tailwind] the same with Tailwind on top. */
data class SpeedTier(val name: String, val speed: Int, val tailwind: Int, val mine: Boolean, val scarf: Boolean)

/** My best hit on a threat with the matchup's mark: "✓ Earthquake 53–64%". */
data class BestHit(val tone: GridTone, val text: String)

/** [names]: my Pokémon; one row per threat with one cell for each of them. */
data class BestHits(val names: List<String>, val rows: List<Pair<String, List<BestHit>>>)

/** [names]: my Pokémon; one row per threat with its best hit on each of them: "Flare Blitz 45–53% · 2HKO". */
data class TheirHits(val names: List<String>, val rows: List<Pair<String, List<String>>>)

/** One line of the game plan: "Lead", the two names, the reason. */
data class PlanLine(val part: String, val names: String, val why: String)

/** The cheat sheet. [source] is the usage line ("Smogon · Reg M-C · …"), null when no usage data is loaded. */
data class CheatPage(val plan: List<PlanLine>, val hits: BestHits?, val tiers: List<SpeedTier>, val source: String?, val calcNote: String, val theirs: TheirHits? = null)

/** Everything the PDF prints, as plain text. [player] "" leaves a line to write on. */
data class SheetContent(
    val teamName: String, val regulation: String, val format: String, val date: String, val player: String,
    val full: Boolean, val members: List<SheetMember>, val cheat: CheatPage?,
)

const val SCARF = "choicescarf"
const val SCARF_MIN_SHARE = 0.15 - 1e-9 // shares are stored rounded: 15% must count
const val SPEED_THREATS = 20
const val HIT_THREATS = 8

/** [live]: the threats' sets are the ladder's most common choices, whose nature and SP are paired as a guess. */
fun calcNote(live: Boolean = false): String =
    if (live) "Hits use each threat's most common choices on the ladder, with a typical nature and SP, at level 50."
    else "Hits use each threat's most used set and spread, at level 50."

/** The printed usage line: [bestSourceText], with their site's address after the live credit (paper cannot link). */
fun printedSourceText(usage: BestUsage): String? = bestSourceText(usage)?.let { if (usage.live) "$it · $BATTLE_DATA_SITE" else it }

/** "2 HP 32 Atk 32 Spe"; "None" when no SP are spent. */
fun spText(sp: Stats): String = Stat.entries.filter { sp[it] > 0 }.joinToString(" ") { "${sp[it]} ${it.short}" }.ifEmpty { "None" }

fun sheetMembers(team: Team, data: GameData, full: Boolean): List<SheetMember> = team.slots.mapNotNull { slot ->
    val species = slot.speciesId?.let(data.speciesById::get) ?: return@mapNotNull null
    SheetMember(
        name = displayName(species),
        item = slot.item?.let { data.itemsById[it]?.name ?: it } ?: "No item",
        ability = slot.ability?.let { data.abilitiesById[it]?.name ?: it } ?: "No ability",
        moves = slot.moves.filterNotNull().map { data.movesById[it]?.name ?: it },
        nature = if (full) slot.nature.displayName else null,
        sp = if (full) spText(slot.sp) else null,
        stats = if (full) slotStats(data, slot, species) else null,
    )
}

/**
 * My six at their battle speed (Scarf when held), then the [threats] (first [SPEED_THREATS]) at their top spread's speed,
 * plus a Scarf row when at least 15% of them hold one. Fastest first; ties put mine first, then by name.
 */
fun speedTiers(team: Team, data: GameData, threats: List<ThreatSet>): List<SpeedTier> {
    fun tier(slot: app.pokihelp.core.data.TeamSlot, mine: Boolean, scarf: Boolean): SpeedTier? {
        val species = battleSpecies(data, slot) ?: return null
        val spe = slotStats(data, slot, species)?.spe ?: return null
        return SpeedTier(displayName(species), effectiveSpeed(spe, SpeedMods(scarf = scarf)), effectiveSpeed(spe, SpeedMods(scarf = scarf, tailwind = true)), mine, scarf)
    }
    val mine = team.slots.mapNotNull { tier(it, mine = true, scarf = it.item == SCARF) }
    val theirs = threats.take(SPEED_THREATS).flatMap { t ->
        val scarfShare = t.mon.items.filter { it.id == SCARF }.sumOf { it.p }
        listOfNotNull(tier(t.slot, mine = false, scarf = false), if (scarfShare >= SCARF_MIN_SHARE) tier(t.slot, mine = false, scarf = true) else null)
    }
    return (mine + theirs).sortedWith(compareBy({ -it.speed }, { !it.mine }, { it.name }, { it.scarf }))
}

/** The mark a square prints: it says the same without colour. */
fun toneMark(tone: GridTone): String = when (tone) {
    GridTone.STRONG, GridTone.GOOD -> "✓"
    GridTone.EVEN -> "="
    GridTone.BAD, GridTone.WEAK -> "▲"
}

/** Each filled slot's best hit on the first [HIT_THREATS] threats, from the same duels as the Battle plan's matchup grid (under Trick Room when the plan is); null without any. */
fun bestHits(brain: TeamBrain, team: Team, data: GameData, threats: List<ThreatSet>, checkCancel: () -> Unit = {}): BestHits? {
    val top = threats.take(HIT_THREATS)
    if (top.isEmpty()) return null
    val plan = brain.bringFour(team.slots, top.map { it.slot }, checkCancel)
    val grid = matchupGrid(plan.board, plan.trickRoom) ?: return null
    fun text(side: GridSide?) = side?.let { "${data.movesById[it.moveId]?.name ?: it.moveId} ${rollRange(it.minPercent, it.maxPercent)}" } ?: "No damage"
    return BestHits(
        grid.rows.map { battleSpecies(data, team.slots[it])?.let(::displayName).orEmpty() },
        grid.cols.mapIndexed { c, foe -> top[foe].label to grid.cells.map { BestHit(it[c].tone, text(it[c].mine)) } },
    )
}

/** The first [HIT_THREATS] threats' best hit on each filled slot with how it ends, from the [calc] of "Vs the meta"; null without any. */
fun theirHits(team: Team, data: GameData, threats: List<ThreatSet>, calc: MassCalc, doubles: Boolean, checkCancel: () -> Unit = {}): TheirHits? {
    val top = threats.take(HIT_THREATS)
    if (top.isEmpty()) return null
    fun text(cell: CalcCell?) =
        cell?.let { "${data.movesById[it.moveId]?.name ?: it.moveId} ${rollRange(it.minPercent, it.maxPercent)} · ${it.badge}" + it.catch?.let { c -> " · $c" }.orEmpty() } ?: "No damage"
    val mine = team.slots.mapNotNull { slot ->
        battleSpecies(data, slot)?.let { displayName(it) to calc.run(data, slot, top, MassOptions(doubles, abilityIntimidate = true), checkCancel).associate { r -> r.threat to text(r.theirHit) } }
    }
    if (mine.isEmpty()) return null
    return TheirHits(mine.map { it.first }, top.map { t -> t.label to mine.map { (_, hits) -> hits[t] ?: "No damage" } })
}

/** The Summary's game plan as lines: the two leads and the back pair with their whole reasons. Empty when there is no plan. */
fun planLines(plan: GamePlan?): List<PlanLine> {
    if (plan == null) return emptyList()
    fun line(part: String, pair: PlanPair) = PlanLine(part, pair.names, pair.why.replaceFirstChar { it.uppercaseChar() })
    return plan.leads.take(2).mapIndexed { i, p -> line(if (i == 0) "Lead" else "Or lead", p) } + listOfNotNull(plan.back?.let { line("Back", it) })
}

/**
 * The whole sheet; [usage] is [doubles]' usage (MetaRepository.bestUsage: live sets when usable, else the Smogon file). Null, or
 * no usage for the format, gives a cheat page with my speeds only. Without a [brain] the game plan and my best hits stay off.
 */
fun sheetContent(
    team: Team, data: GameData, doubles: Boolean, usage: BestUsage?, brain: TeamBrain?,
    full: Boolean, cheat: Boolean, player: String, date: String, checkCancel: () -> Unit = {}, calc: MassCalc = MassCalcs.create(),
): SheetContent {
    val format = usage?.format
    val cheatPage = if (!cheat) null else {
        val threats = format?.let { threatSets(it, data, SPEED_THREATS) }.orEmpty()
        CheatPage(
            plan = planLines((brain as? DefaultTeamBrain)?.let { gamePlan(it, team.slots, checkCancel) }),
            hits = brain?.let { bestHits(it, team, data, threats, checkCancel) },
            tiers = speedTiers(team, data, threats),
            source = usage?.let(::printedSourceText),
            calcNote = calcNote(usage?.live == true),
            theirs = theirHits(team, data, threats, calc, doubles, checkCancel),
        )
    }
    return SheetContent(
        teamName = team.name.trim().ifEmpty { "Untitled team" }, regulation = data.regulation,
        format = if (doubles) "Doubles" else "Singles", date = date, player = player.trim(),
        full = full, members = sheetMembers(team, data, full), cheat = cheatPage,
    )
}

/** True when the cheat page's threats come from the Sample fixture, so the screen shows the Sample tag. */
fun isSampleUsage(usage: BestUsage?): Boolean = usage?.label == SAMPLE_LABEL

private val UNSAFE_FILE_CHARS = Regex("""[\\/:*?"<>|\p{Cntrl}]+""")

/** "<team>.<ext>" with characters file systems refuse replaced, at most 60 characters of name (never half an emoji); "team-sheet" when nothing is left. */
fun sheetFileName(teamName: String, ext: String): String {
    val clean = teamName.replace(UNSAFE_FILE_CHARS, "-").trim().trim('.')
    val cut = if (clean.length > 60 && clean[59].isHighSurrogate()) clean.take(59) else clean.take(60)
    return "${cut.trim().ifEmpty { "team-sheet" }}.$ext"
}
