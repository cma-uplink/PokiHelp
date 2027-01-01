package app.pokihelp.feature.teams.page

import app.pokihelp.feature.guide.LESSON_IMPROVE
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.statusGlyph
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.components.wider
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.midTitle
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.beats
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.meta.usageValueText
import app.pokihelp.feature.teams.Hit
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.feature.teams.ThreatLevel

private const val ANSWER_RULE = "An answer beats it one on one. Tap a row to see your whole team against it."

/** How to read Threats, behind the headline's "?" (wave 3 item 6): the answer rule, and the clock's legend when a row shows it. */
internal fun threatsHelp(clock: Boolean, sets: Boolean = false, fix: Boolean = false): HelpTopic = HelpTopic(
    "Threats",
    listOfNotNull(
        "Each foe is grouped by how many of your team answer it: no answer, one answer, or handled. The most used come first in each group.",
        ANSWER_RULE,
        FALLS_RULE.takeIf { clock },
        "The percentages are each side's best hit on the other.",
        SETS_RULE.takeIf { sets },
        FIX_RULE.takeIf { fix },
    ),
    lesson = LESSON_IMPROVE,
)

/** What a "Beats 78% of its sets" line reads: the hits above it are against the most used set. */
internal const val SETS_RULE = "A foe's common items count too: an answer beats at least three quarters of its sets. The hits shown are against its most used one."

/** What a row's "Fix" does. */
internal const val FIX_RULE = "Fix opens the builder with this foe filled in. You see every change before you apply it, and Undo takes it back."

/** The legend for the speed glyph beside a range (B22): it replaces the words that wrapped onto a second line. */
internal const val FALLS_RULE = "Clock: that attack's user is knocked out before it moves."

/** The foes in their groups, No answer, One answer, Handled, the most used first in each (else in their given order); a group with no rows is left out. */
internal fun threatGroups(rows: List<ThreatRow>): List<Pair<ThreatLevel, List<ThreatRow>>> =
    ThreatLevel.entries.mapNotNull { level -> rows.filter { it.level == level }.sortedBy { it.place }.ifEmpty { null }?.let { level to it } }

/** "41.4%" from Smogon, "#4" from live data, which has places only; null for a team's foe or one the list does not know. */
internal fun foeUsage(foes: Foes, row: ThreatRow): String? {
    val usage = (foes as? Foes.Top)?.usage ?: return null
    return usage.pokemon.firstOrNull { it.id == row.foe }?.let { usageValueText(it, usage.rankOnly) }
}

/** What Fix asks about [row]: the foe with the set it is judged by, when that is not its most used one. */
internal fun foeProblem(foes: Foes, row: ThreatRow): BuilderProblem.Foe =
    BuilderProblem.Foe(row.species.id, foes.edits[row.foe] ?: (foes as? Foes.Team)?.let { t -> row.foe.toIntOrNull()?.let(t.slots::getOrNull) })

/** Under an open row: "Beats 3 of 4 common sets". */
internal fun setCountText(c: SetCount): String = "Beats ${c.beaten} of ${c.of} common sets"

/**
 * Threats (T6): how many foes are answered, then a row for each that is not handled, no answer first, and the handled ones behind one
 * row. A row opens in place (T6a), one at a time; on a [wide] page it opens at the right. [updating]: newer rows are on their way.
 * [onFix]: the builder with a row's foe filled in, offered on the rows the team does not handle; null for none. [onOpen]: Damage for
 * that pair.
 */
@Composable
internal fun ThreatsTab(
    part: ThreatsPart, updating: Boolean, against: @Composable () -> Unit, onFix: ((ThreatRow) -> Unit)? = null,
    wide: Boolean = false, startOpen: String? = null, onOpen: (ThreatRow) -> Unit,
) {
    if (!part.hasTeam || part.rows.isEmpty()) {
        Column(if (wide) Modifier.padding(horizontal = WIDE_PAGE_PAD) else Modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), horizontalArrangement = Arrangement.End) { against() }
            Text(if (part.hasTeam) "There is nobody to check against yet. Pick a team above." else "Add Pokémon to see how your team handles them.", style = MaterialTheme.pokiType.body)
            FoesSource(part.foes)
        }
        return
    }
    val groups = remember(part) { threatGroups(part.rows) }
    val advice = remember(part) { threatsAdvice(part) }
    val shown = groups.filter { it.first != ThreatLevel.HANDLED }.flatMap { it.second }
    val handled = groups.firstOrNull { it.first == ThreatLevel.HANDLED }?.second.orEmpty()
    var open by rememberSaveable { mutableStateOf(startOpen) }
    var more by rememberSaveable { mutableStateOf(shown.isEmpty()) }
    val fix: (ThreatRow) -> (() -> Unit)? = { r -> onFix?.takeIf { r.level != ThreatLevel.HANDLED }?.let { f -> { f(r) } } }
    val chosen = if (wide) part.rows.firstOrNull { it.foe == open } ?: shown.firstOrNull() ?: handled.first() else null
    val row: @Composable (ThreatRow) -> Unit = { r ->
        val isOpen = if (wide) r.foe == chosen?.foe else r.foe == open
        ThreatRowView(r, part.foes, foeUsage(part.foes, r), fix(r), isOpen, wide) { open = if (isOpen && !wide) null else r.foe }
        if (isOpen && !wide) ThreatDetail(r, part.foes) { onOpen(r) }
    }
    val list: @Composable () -> Unit = {
        ThreatsHead(part, updating, part.rows.any { fix(it) != null }, against)
        AdviceLine(advice)
        shown.forEachIndexed { i, r ->
            if (i > 0) PixelDivider()
            row(r)
        }
        if (shown.isNotEmpty()) PixelDivider()
        if (handled.isNotEmpty()) {
            FoldRow("${handled.size} handled", more, { more = !more }, mark = StatusTone.GOOD)
            PixelDivider()
            if (more) handled.forEach { r ->
                row(r)
                PixelDivider()
            }
        }
        listOfNotNull(onlyAnswer(part)?.takeIf { it != advice }).plus(part.assumed).forEach { Muted(it, Modifier.padding(top = Spacing.sm)) }
        FoesSource(part.foes, Modifier.padding(top = Spacing.md))
    }
    if (chosen == null) Column(Modifier.padding(top = Spacing.sm)) { list() }
    else TwoPanes(list) {
        ThreatTitle(chosen, foeUsage(part.foes, chosen), fix(chosen))
        PixelDivider()
        ThreatDetail(chosen, part.foes) { onOpen(chosen) }
    }
}

/** "17 of 20 answered", who against, and the "?". */
@Composable
private fun ThreatsHead(part: ThreatsPart, updating: Boolean, fix: Boolean, against: @Composable () -> Unit) =
    Row(Modifier.tourSpot(TourSpot.TeamThreats).fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(threatHeadline(part), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.midTitle, maxLines = 2)
        UpdatingText(updating)
        against()
        HelpButton(threatsHelp(part.rows.any { r -> fallsFirst(r.best) }, part.rows.any { r -> r.sets != null }, fix), Modifier.offset(x = Spacing.md), boxed = false)
    }

@Composable
private fun ThreatBadge(r: ThreatRow) = if (r.level == ThreatLevel.HANDLED) StatusBadge("${r.answers} answers", StatusTone.GOOD) else StatusBadge(threatWord(r.level), threatTone(r.level))

/** The open foe's name on a wide page, over its team. */
@Composable
private fun ThreatTitle(r: ThreatRow, usage: String?, onFix: (() -> Unit)?) =
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(r.species.spriteId, r.species.types.first(), Sprites.row, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(displayName(r.species), Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
            usage?.let { Text(it, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        ThreatBadge(r)
        onFix?.let { FixAction("Fix ${displayName(r.species)}", it) }
    }

/** One foe (T6): its name, usage and badge, then both best hits with "Fix" ([onFix]) beside them. A tap opens the team against it. */
@Composable
private fun ThreatRowView(r: ThreatRow, foes: Foes, usage: String?, onFix: (() -> Unit)?, open: Boolean, wide: Boolean, onToggle: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val large = isLargeText()
    Row(
        (if (wide && open) Modifier.wider(Spacing.sm).background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = Spacing.sm) else Modifier).fillMaxWidth()
            .semantics { contentDescription = threatSpoken(r, foes); stateDescription = if (open) "Open" else "Closed" }
            .pixelClickable(role = Role.Button, onClickLabel = if (open) "Close" else "Show your team against it") { onToggle() }.padding(top = Spacing.sm, bottom = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SpriteSlot(r.species.spriteId, r.species.types.first(), Sprites.row, contentDescription = null) // a threat is never shiny
            if (large && usage != null) Text(usage, Modifier.padding(top = Spacing.xs).clearAndSetSemantics {}, style = t.caption, color = soft)
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(Modifier.clearAndSetSemantics {}.heightIn(min = 24.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text(breakAfterHyphen(displayName(r.species)), Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = if (large) 2 else 1, overflow = TextOverflow.Ellipsis)
                    if (!large && usage != null) Text(usage, style = t.caption, color = soft, maxLines = 1)
                }
                ThreatBadge(r)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                val b = r.best
                Column(Modifier.weight(1f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    HitLine("You: ${displayName(b.species)}, ", b.mine, b.mineHp, b.theirs, "no attack it can use", MaterialTheme.colorScheme.onSurface, large)
                    HitLine("Foe: ", b.theirs, b.theirsHp, b.mine, "no attack", soft, large)
                }
                onFix?.let { FixAction("Fix ${displayName(r.species)}", it) }
            }
        }
    }
}

/** "You: Garchomp, Earthquake 47–55%": the range always stays whole; a long name gives way, or with [large] text takes a second line. */
@Composable
private fun HitLine(who: String, h: Hit?, hp: Int, other: Hit?, none: String, color: Color, large: Boolean, style: TextStyle = MaterialTheme.pokiType.caption) {
    val note = h?.let { hitNote(it, hp, other) }
    val falls = isFallsNote(note)
    val words = who + listOfNotNull(h?.move?.name ?: none, note.takeUnless { falls }).joinToString(", ")
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) { // a space
        if (large) Text(words + h?.let { " ${wholeRange(it).replace("–", "\u2060–\u2060")}" }.orEmpty(), Modifier.weight(1f, fill = false), style = style, color = color)
        else {
            Text(words, Modifier.weight(1f, fill = false), style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (h != null) Text(wholeRange(h), style = style, color = color, maxLines = 1, softWrap = false)
        }
        if (falls) PixelGlyph(Glyphs.clock, 11.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** What stands under an open foe (T6a): each of your six with its best hit and the foe's, then its common sets and "Open damage". */
@Composable
internal fun ThreatDetail(r: ThreatRow, foes: Foes, onDamage: () -> Unit) = Column(Modifier.fillMaxWidth().padding(top = Spacing.xs, bottom = Spacing.md)) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val large = isLargeText()
    Text("You, then foe", Modifier.padding(start = 40.dp).heightIn(min = 20.dp), style = t.caption, color = soft)
    r.duels.forEach { d ->
        val b = d.duel
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clearAndSetSemantics { contentDescription = duelSpoken(d) },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteSlot(b.species.spriteId, b.species.types.first(), Sprites.inline, shiny = LocalSlotShiny.current(b.slot), ownSet = LocalSlotSet.current(b.slot), contentDescription = null)
            Column(Modifier.weight(1f)) {
                HitLine("", b.mine, b.mineHp, b.theirs, "No attack it can use", MaterialTheme.colorScheme.onSurface, large, t.caption.copy(fontWeight = FontWeight.SemiBold))
                HitLine("", b.theirs, b.theirsHp, b.mine, "No attack", soft, large)
            }
            val (word, tone) = duelWord(d)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                statusGlyph(tone)?.let { PixelGlyph(it, 10.dp, tint = statusInk(tone)) }
                Text(word, style = t.label, color = if (tone == StatusTone.NEUTRAL) soft else statusInk(tone))
            }
        }
    }
    listOfNotNull(needsWords(r.best)?.let { "${displayName(r.best.species)}: $it" }, r.turnNote?.let { "Turn 1: $it." }).forEach { Text(it, Modifier.padding(top = Spacing.xs), style = t.caption, color = soft) }
    var names by rememberSaveable(r.foe) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        val c = r.setCount
        if (c == null) Spacer(Modifier.weight(1f))
        else Box(
            Modifier.weight(1f).heightIn(min = 48.dp).then(if (c.lost.isEmpty()) Modifier else Modifier.pixelClickable(role = Role.Button, onClickLabel = if (names) "Hide the sets" else "Name the sets it does not beat") { names = !names }),
            contentAlignment = Alignment.CenterStart,
        ) { Text(setCountText(c), style = t.body, color = soft) }
        PixelButton("Open damage", onDamage, style = PixelButtonStyle.Secondary, icon = PixelIcons.calc, size = PixelButtonSize.Compact, maxLines = 1, spokenText = "Open damage against ${displayName(r.species)}")
    }
    // Live data has places only, so its sets are named without their share.
    if (names) r.setCount?.let { c ->
        Text(sharesText(r, foes) ?: "Not beaten: ${c.lost.joinToString(", ")}", style = t.caption, color = soft)
    }
}

/** The foe's sets with their share ("Beats 78% of its sets · …"), only where the shares are known: live data has places only. */
internal fun sharesText(r: ThreatRow, foes: Foes): String? = r.sets?.takeIf { (foes as? Foes.Top)?.usage?.rankOnly == false }

/** "Beats it", "Loses", or "Even" for a duel that goes either way. */
internal fun duelWord(d: MemberDuel): Pair<String, StatusTone> = when (d.beats) { true -> "Beats it" to StatusTone.GOOD; false -> "Loses" to StatusTone.BAD; null -> "Even" to StatusTone.NEUTRAL }

/** A member's row for TalkBack. */
internal fun duelSpoken(d: MemberDuel): String {
    val b = d.duel
    fun words(h: Hit?, hp: Int, other: Hit?, none: String) = h?.let { "${it.move.name}, ${wholeRange(it).replace("–", " to ")}" + hitNote(it, hp, other)?.let { n -> ", $n" }.orEmpty() } ?: none
    return "${displayName(b.species)}. ${duelWord(d).first}. You: ${words(b.mine, b.mineHp, b.theirs, "no attack it can use")}. Foe: ${words(b.theirs, b.theirsHp, b.mine, "no attack")}."
}

internal fun threatTone(level: ThreatLevel): StatusTone = when (level) {
    ThreatLevel.DANGER -> StatusTone.BAD
    ThreatLevel.WATCH -> StatusTone.WARN
    ThreatLevel.HANDLED -> StatusTone.GOOD
}

/** Threats' fixed words (A5): "No answer", "1 answer", "Handled". */
internal fun threatWord(level: ThreatLevel): String = when (level) {
    ThreatLevel.DANGER -> THREATS_NONE
    ThreatLevel.WATCH -> THREATS_ONE
    ThreatLevel.HANDLED -> THREATS_HANDLED
}

/** The notes a glyph stands in for beside the range ([hitNote]): the user is knocked out before it moves. */
internal fun isFallsNote(note: String?): Boolean = note == "falls first" || note == "may fall first"

/** Either side of the row's duel falls before it moves, so the legend line shows. */
private fun fallsFirst(b: Duelist): Boolean =
    b.mine?.let { isFallsNote(hitNote(it, b.mineHp, b.theirs)) } == true || b.theirs?.let { isFallsNote(hitNote(it, b.theirsHp, b.mine)) } == true

/** "63–75%": whole percents rounded down, so a hit that falls just short never reads as 100. */
internal fun wholeRange(h: Hit): String = "${h.damage.minPercent.toInt()}–${h.damage.maxPercent.toInt()}%"

/**
 * What limits a best hit: "charges first", "at 42% HP" when that changes it, "falls first" or
 * "may fall first" when [other], the hit that comes before it, is likely to end its user. */
internal fun hitNote(h: Hit, hp: Int, other: Hit?): String? = h.catch ?: when (hp) { 100 -> null; 0 -> if (other != null && other.damage.minPercent < 100) "may fall first" else "falls first"; else -> "at $hp% HP" }

/** What TalkBack says for a row. The common sets are counted, and named with their share only where [sharesText] knows it. */
internal fun threatSpoken(r: ThreatRow, foes: Foes): String {
    val b = r.best
    fun words(h: Hit?, hp: Int, other: Hit?, none: String) = h?.let { "${it.move.name}, ${wholeRange(it).replace("–", " to ")}" + hitNote(it, hp, other)?.let { n -> ", $n" }.orEmpty() } ?: none
    return "${displayName(r.species)}. ${threatLabel(r)}. Your best, ${displayName(b.species)}: ${words(b.mine, b.mineHp, b.theirs, "no attack it can use")}. Its best: ${words(b.theirs, b.theirsHp, b.mine, "no attack")}." +
        needsWords(b)?.let { " $it" }.orEmpty() + (sharesText(r, foes) ?: r.setCount?.let(::setCountText))?.let { " ${it.replace(" · ", ". ")}." }.orEmpty() + r.turnNote?.let { " Turn 1: $it." }.orEmpty()
}

/** Under a row whose win depends on it: "Only in Torkoal's Sun."; or whose duel turns on Trick Room: "Under your Trick Room." */
private fun needsWords(b: Duelist): String? = listOfNotNull(b.needs?.let { "Only in $it." }, "Under your Trick Room.".takeIf { b.trickRoom }).joinToString(" ").ifEmpty { null }
