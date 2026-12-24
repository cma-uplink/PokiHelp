package app.pokihelp.feature.export

import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.feature.meta.bestSourceText
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.MassCalc
import app.pokihelp.core.domain.pro.prep.MassOptions
import app.pokihelp.core.domain.pro.prep.StubMassCalc
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.slotStats

/** One filled slot as the sheet prints it, names looked up. [nature] and [sp] are null on the open sheet. */
data class SheetMember(
    val name: String, val spriteId: String, val item: String, val ability: String, val moves: List<String>,
    val nature: String? = null, val sp: String? = null,
)

/** A speed-tier row: [speed] with Scarf when [scarf], [tailwind] doubled on top. */
data class SpeedTier(val name: String, val speed: Int, val tailwind: Int, val mine: Boolean, val scarf: Boolean)

/** One threat in a key-calc group: [mine] is my best hit on it, [theirs] its best hit on me; null = no damaging move. */
data class KeyCalc(val threat: String, val mine: String?, val theirs: String?)
data class KeyCalcGroup(val name: String, val rows: List<KeyCalc>)

/** Page 2. [source] is the usage line ("Smogon · Reg M-C · …"), null when no usage data is loaded. */
data class CheatPage(val tiers: List<SpeedTier>, val calcs: List<KeyCalcGroup>, val source: String?, val calcNote: String)

/** Everything the PDF prints, as plain text. [player] "" leaves a line to write on. */
data class SheetContent(
    val teamName: String, val regulation: String, val format: String, val date: String, val player: String,
    val full: Boolean, val members: List<SheetMember>, val cheat: CheatPage?,
)

const val SCARF = "choicescarf"
const val SCARF_MIN_SHARE = 0.15 - 1e-9 // shares are stored rounded: 15% must count
const val SPEED_THREATS = 20
const val CALC_THREATS = 8

/** True while PT3's real mass calc has not replaced the stand-in. */
fun isStubCalc(calc: MassCalc): Boolean = calc === StubMassCalc

/** [live]: the threats' sets are the ladder's most common choices, whose nature and SP are paired as a guess. */
fun calcNote(calc: MassCalc, live: Boolean = false): String = when {
    isStubCalc(calc) -> "Key calcs are quick estimates for now: the full mass calc is still being built. They use each threat's ${if (live) LIVE_CALC_SETS else "most used set"}."
    live -> "Key calcs use each threat's $LIVE_CALC_SETS, at level 50."
    else -> "Key calcs use each threat's most used set and spread, at level 50."
}

private const val LIVE_CALC_SETS = "most common choices on the ladder, with a typical nature and SP"

/** The printed usage line: [bestSourceText], with their site's address after the live credit (paper cannot link). */
fun printedSourceText(usage: BestUsage): String? = bestSourceText(usage)?.let { if (usage.live) "$it · $BATTLE_DATA_SITE" else it }

/** "2 HP / 32 Atk / 32 Spe", as the Showdown export writes SP; "None" when no SP are spent. */
fun spText(sp: Stats): String = Stat.entries.filter { sp[it] > 0 }.joinToString(" / ") { "${sp[it]} ${it.short}" }.ifEmpty { "None" }

fun sheetMembers(team: Team, data: GameData, full: Boolean): List<SheetMember> = team.slots.mapNotNull { slot ->
    val species = slot.speciesId?.let(data.speciesById::get) ?: return@mapNotNull null
    SheetMember(
        name = displayName(species), spriteId = species.spriteId,
        item = slot.item?.let { data.itemsById[it]?.name ?: it } ?: "No item",
        ability = slot.ability?.let { data.abilitiesById[it]?.name ?: it } ?: "No ability",
        moves = slot.moves.filterNotNull().map { data.movesById[it]?.name ?: it },
        nature = if (full) slot.nature.label else null,
        sp = if (full) spText(slot.sp) else null,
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

/** "Earthquake 45.2–53.1% · 2HKO": the range as the calc prints it (one decimal), so it always agrees with the badge. */
fun hitText(data: GameData, cell: CalcCell): String =
    "${data.movesById[cell.moveId]?.name ?: cell.moveId} ${formatRange(cell.minPercent, cell.maxPercent)} · ${cell.badge}" + cell.catch?.let { " · $it" }.orEmpty()

/** For each of my filled slots, the [calc] both ways against the first [CALC_THREATS] threats. */
fun keyCalcs(team: Team, data: GameData, threats: List<ThreatSet>, calc: MassCalc, doubles: Boolean): List<KeyCalcGroup> {
    val top = threats.take(CALC_THREATS)
    if (top.isEmpty()) return emptyList()
    return team.slots.mapNotNull { slot ->
        val species = battleSpecies(data, slot) ?: return@mapNotNull null
        val rows = calc.run(data, slot, top, MassOptions(doubles, abilityIntimidate = true)).map { r ->
            KeyCalc(r.threat.label, r.myHit?.let { hitText(data, it) }, r.theirHit?.let { hitText(data, it) })
        }
        KeyCalcGroup(displayName(species), rows)
    }
}

/**
 * The whole sheet; [usage] is [doubles]' usage (MetaRepository.bestUsage: live sets when usable, else the Smogon file). Null, or
 * no usage for the format, gives a cheat page with my speeds only.
 */
fun sheetContent(
    team: Team, data: GameData, doubles: Boolean, usage: BestUsage?, calc: MassCalc,
    full: Boolean, cheat: Boolean, player: String, date: String,
): SheetContent {
    val format = usage?.format
    val cheatPage = if (!cheat) null else {
        val threats = format?.let { threatSets(it, data, SPEED_THREATS) }.orEmpty()
        CheatPage(
            tiers = speedTiers(team, data, threats),
            calcs = keyCalcs(team, data, threats, calc, doubles),
            source = usage?.let(::printedSourceText),
            calcNote = calcNote(calc, usage?.live == true),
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
