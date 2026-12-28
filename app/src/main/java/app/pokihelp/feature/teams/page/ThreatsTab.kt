package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.designsystem.components.CardKind
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.Hit
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusIcon
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.tracker.widestDp

private const val ANSWER_RULE = "An answer beats it one on one. Tap a row for all moves."

/** How to read Threats, behind the headline's "?" (wave 3 item 6): the answer rule, and the clock's legend when a row shows it. */
internal fun threatsHelp(clock: Boolean, sets: Boolean = false, fix: Boolean = false): HelpTopic = HelpTopic(
    "Threats",
    listOfNotNull(
        "Each foe is grouped by how many of your team answer it: no answer, one answer, or handled. The worst come first in each group.",
        ANSWER_RULE,
        FALLS_RULE.takeIf { clock },
        "The percentages are each side's best hit on the other.",
        SETS_RULE.takeIf { sets },
        FIX_RULE.takeIf { fix },
    ),
)

/** What a "Beats 78% of its sets" line reads: the hits above it are against the most used set. */
internal const val SETS_RULE = "A foe's common items count too: an answer beats at least three quarters of its sets. The hits shown are against its most used one."

/** What a row's "Fix" does. */
internal const val FIX_RULE = "Fix looks for one change that beats the foe without costing the team score. You see it before you apply it, and Undo takes it back."

/** The legend for the speed glyph beside a range (B22): it replaces the words that wrapped onto a second line. */
internal const val FALLS_RULE = "Clock: that attack's user is knocked out before it moves."

/** The foes in their groups, No answer, One answer, Handled, each row in its given order; a group with no rows is left out. */
internal fun threatGroups(rows: List<ThreatRow>): List<Pair<ThreatLevel, List<ThreatRow>>> =
    listOf(ThreatLevel.DANGER, ThreatLevel.WATCH, ThreatLevel.HANDLED).mapNotNull { level -> rows.filter { it.level == level }.takeIf { it.isNotEmpty() }?.let { level to it } }

/**
 * The headline with its "vs Top 20" chip ([against]), then each foe under how many of the team answer it, and the source as the
 * footer (A4). A row opens Damage for that pair. [updating]: newer rows are on their way. [onFix]: one change that beats a row's foe
 * ([MatchupFixSheet]), offered on the rows [fixable] allows and the team does not handle; null for none.
 */
@Composable
internal fun ThreatsTab(part: ThreatsPart, updating: Boolean, against: @Composable () -> Unit, fixable: (ThreatRow) -> Boolean = { true }, onFix: ((ThreatRow) -> Unit)? = null, onOpen: (ThreatRow) -> Unit) {
    val t = MaterialTheme.pokiType
    val fix: (ThreatRow) -> (() -> Unit)? = { r -> onFix?.takeIf { r.level != ThreatLevel.HANDLED && fixable(r) }?.let { f -> { f(r) } } }
    when {
        !part.hasTeam -> {
            against()
            PixelCard { Text("Add Pokémon to see how your team handles them.", style = t.body) }
        }
        part.rows.isEmpty() -> {
            against()
            PixelCard { Text("There is nobody to check against yet. Pick a team above.", style = t.body) }
        }
        else -> {
            ThreatsHero(part, updating, part.rows.any { fix(it) != null }, against)
            threatGroups(part.rows).forEach { (level, rows) -> ThreatGroup(level, rows, fix, onOpen) }
        }
    }
    FoesSource(part.foes)
}

@Composable
private fun ThreatsHero(part: ThreatsPart, updating: Boolean, fix: Boolean, against: @Composable () -> Unit) {
    val t = MaterialTheme.pokiType
    PixelCard(
        kind = CardKind.Hero, band = bandFor(threatsHeadline(part, false).tone),
        contentPadding = PaddingValues(start = 18.dp, top = 10.dp, end = 12.dp, bottom = 10.dp), contentGap = 2.dp,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(threatHeadline(part), Modifier.weight(1f).semantics { heading() }, style = t.cardTitle)
            UpdatingText(updating)
            HelpButton(threatsHelp(part.rows.any { r -> fallsFirst(r.best) }, part.rows.any { r -> r.sets != null }, fix), boxed = false)
        }
        onlyAnswer(part)?.let { Text(it, style = t.body) }
        part.assumed.forEach { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        against() // B22: the Against choice as a chip inside the card, not a row of its own
    }
}

@Composable
private fun ThreatGroup(level: ThreatLevel, rows: List<ThreatRow>, fix: (ThreatRow) -> (() -> Unit)?, onOpen: (ThreatRow) -> Unit) {
    val (icon, tone) = threatBadge(level)
    PixelCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), contentGap = 0.dp) {
        Row(Modifier.heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(threatWord(level), icon, tone)
            Text("${rows.size} Pokémon", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        rows.forEachIndexed { i, row ->
            if (i > 0) PixelDivider()
            Threat(row, fix(row)) { onOpen(row) }
        }
    }
}

/** The status system (A5): no answer is a Problem, one answer a Watch, handled Good; each with its own glyph. */
private fun threatBadge(level: ThreatLevel) = threatTone(level).let { statusIcon(it) to it }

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

/** The glyph for "falls first": a clock, the attack comes too late. */
private val FALLS_GLYPH get() = PixelIcons.clock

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

/** What TalkBack says for a row. */
internal fun threatSpoken(r: ThreatRow): String {
    val b = r.best
    fun words(h: Hit?, hp: Int, other: Hit?, none: String) = h?.let { "${it.move.name}, ${wholeRange(it).replace("–", " to ")}" + hitNote(it, hp, other)?.let { n -> ", $n" }.orEmpty() } ?: none
    return "${displayName(r.species)}. ${threatLabel(r)}. Your best, ${displayName(b.species)}: ${words(b.mine, b.mineHp, b.theirs, "no attack it can use")}. Its best: ${words(b.theirs, b.theirsHp, b.mine, "no attack")}." +
        needsWords(b)?.let { " $it" }.orEmpty() + r.sets?.let { " ${it.replace(" · ", ". ")}." }.orEmpty() + r.turnNote?.let { " Turn 1: $it." }.orEmpty()
}

/** Under a row whose win depends on it: "Only in Torkoal's Sun."; or whose duel turns on Trick Room: "Under your Trick Room." */
private fun needsWords(b: Duelist): String? = listOfNotNull(b.needs?.let { "Only in $it." }, "Under your Trick Room.".takeIf { b.trickRoom }).joinToString(" ").ifEmpty { null }

/** Room at the end of a row's first line for its chevron, which "Fix" stands beside. */
private val CHEVRON_ROOM = 28.dp

/** A row's padding above its first line and the gap below that line: the parts of the "Fix" button's height the name line need not hold. */
private val ROW_PAD = 8.dp

/**
 * One foe. "Fix" ([onFix]) lies over the end of the name line as a button of its own, so the row stays one target for Damage. The name
 * line is as tall as the button needs, so it never covers the hits below.
 */
@Composable
private fun Threat(r: ThreatRow, onFix: (() -> Unit)?, onOpen: () -> Unit) = Box {
    val t = MaterialTheme.pokiType
    val density = LocalDensity.current
    var fixSize by remember { mutableStateOf(DpSize.Zero) }
    Row(
        Modifier.fillMaxWidth().pixelClickable(role = Role.Button, onClickLabel = "Open damage") { onOpen() }.padding(vertical = ROW_PAD)
            .clearAndSetSemantics { contentDescription = threatSpoken(r) },
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top,
    ) {
        SpriteSlot(r.species.spriteId, r.species.types.first(), Dense.listSprite, contentDescription = null) // a threat is never shiny
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                Modifier.heightIn(min = if (onFix != null) (fixSize.height - ROW_PAD - Spacing.xs).coerceAtLeast(0.dp) else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(breakAfterHyphen(displayName(r.species)), Modifier.weight(1f).realName(displayName(r.species)), style = t.body.copy(fontWeight = FontWeight.SemiBold))
                if (r.level == ThreatLevel.HANDLED) Text("${r.answers} answers", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (onFix != null) Spacer(Modifier.width(fixSize.width))
                PixelIcon(PixelIcons.chevronRight, null)
            }
            val b = r.best
            HitLine("You", displayName(b.species), b.mine, b.mineHp, b.theirs, "no attack it can use")
            HitLine("Foe", null, b.theirs, b.theirsHp, b.mine, "no attack")
            needsWords(b)?.let { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            r.sets?.let { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            r.turnNote?.let { Text("Turn 1: $it.", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    onFix?.let {
        PixelButton(
            FIX_BUTTON, it, Modifier.align(Alignment.TopEnd).padding(end = CHEVRON_ROOM).onSizeChanged { s -> fixSize = with(density) { DpSize(s.width.toDp(), s.height.toDp()) } },
            style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1, spokenText = "Fix ${displayName(r.species)}",
        )
    }
}

private val WHO = listOf("You", "Foe")

/**
 * "You  Garchomp, Earthquake    159–188%": who hits, with what, and the range in the value column. "Falls first" is the clock glyph
 * beside the range (B22), so the line stays one line; the row's spoken text keeps the words.
 */
@Composable
private fun HitLine(who: String, user: String?, h: Hit?, hp: Int, other: Hit?, none: String) {
    val t = MaterialTheme.pokiType
    val note = h?.let { hitNote(it, hp, other) }
    val falls = isFallsNote(note)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(who, Modifier.width(widestDp(WHO, t.body).dp), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false)
        // Wave 3 item 8: one line that shrinks to the floor, then ends in an ellipsis (it wrapped at 1.3x).
        OneLineText(listOfNotNull(user, h?.move?.name ?: none, note.takeUnless { falls }).joinToString(", "), Modifier.weight(1f), style = t.body)
        if (falls) PixelIcon(FALLS_GLYPH, null, size = Dense.glyph, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (h != null) Text(wholeRange(h), style = t.numberDense, softWrap = false)
    }
}
