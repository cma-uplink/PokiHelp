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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import app.pokihelp.core.designsystem.components.PixelBottomSheet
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
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import app.pokihelp.feature.meta.usageValueText
import app.pokihelp.feature.teams.Hit
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.speed.Order

private const val ANSWER_RULE = "Beating it means winning one on one: knocking it out before it knocks yours out. So a hit over 100% is not enough when the foe moves first and knocks yours out. Tap a row to see your whole team against it."

/** How to read Threats, behind the headline's "?" (wave 3 item 6). */
internal fun threatsHelp(sets: Boolean = false, fix: Boolean = false): HelpTopic = HelpTopic(
    "Threats",
    listOfNotNull(
        "Foes nobody on your team beats come first, then those only one of yours beats. The most used lead each group.",
        ANSWER_RULE,
        "You beat it if you move first: your Tailwind or Trick Room turns it. The lines under the foe say who wins with it and who wins without it.",
        "You deal and You take show each side's best attack: how much HP it takes, and how many hits a knockout needs.",
        SETS_RULE.takeIf { sets },
        FIX_RULE.takeIf { fix },
    ),
    lesson = LESSON_IMPROVE,
)

/** What a "Beats 78% of its sets" line reads: the hits above it are against the most used set. */
internal const val SETS_RULE = "A foe's common items count too: beating it means at least three quarters of its sets. The hits shown are against its most used one."

/** What a row's "Fix" does. */
internal const val FIX_RULE = "Fix opens the builder with this foe filled in. You see every change before you apply it, and Undo takes it back."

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
 * "Fix" on the rows the team does not handle opens the best changes ([host]), or the builder with the foe filled in ([onFix]) for a foe the
 * grade doesn't know: one of a chosen team, or with a changed set. [onOpen]: Damage for
 * that pair.
 */
@Composable
internal fun ThreatsTab(
    part: ThreatsPart, updating: Boolean, against: @Composable () -> Unit, onFix: ((ThreatRow) -> Unit)? = null,
    wide: Boolean = false, startOpen: String? = null, host: ((ThreatRow) -> FixHost)? = null, onOpen: (ThreatRow) -> Unit,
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
    var fixing by rememberSaveable { mutableStateOf<String?>(null) }
    val fix: (ThreatRow) -> (() -> Unit)? = { r -> if (r.level == ThreatLevel.HANDLED) null else if (host != null && part.foes is Foes.Top && r.foe !in part.foes.edits) ({ fixing = r.foe }) else onFix?.let { f -> { f(r) } } }
    val chosen = if (wide) part.rows.firstOrNull { it.foe == open } ?: shown.firstOrNull() ?: handled.first() else null
    val row: @Composable (ThreatRow) -> Unit = { r ->
        val isOpen = if (wide) r.foe == chosen?.foe else r.foe == open
        ThreatRowView(r, part.foes, foeUsage(part.foes, r), fix(r), isOpen, wide) { open = if (isOpen && !wide) null else r.foe }
        if (isOpen && !wide) ThreatDetail(r, part.foes) { onOpen(r) }
    }
    val list: @Composable () -> Unit = {
        ThreatsHead(part, updating, part.rows.any { fix(it) != null }, against)
        AdviceLine(advice)
        groups.filter { it.first != ThreatLevel.HANDLED }.forEach { (level, rows) ->
            GroupHead(level, rows.size)
            rows.forEach { r ->
                PixelDivider()
                row(r)
            }
            PixelDivider()
        }
        if (handled.isNotEmpty()) {
            FoldRow("${threatWord(ThreatLevel.HANDLED)} · ${handled.size}", more, { more = !more }, mark = StatusTone.GOOD)
            PixelDivider()
            if (more) handled.forEach { r ->
                row(r)
                PixelDivider()
            }
        }
        listOfNotNull(onlyAnswer(part)?.takeIf { it != advice }).plus(part.assumed).forEach { Muted(it, Modifier.padding(top = Spacing.sm)) }
        FoesSource(part.foes, Modifier.padding(top = Spacing.md))
    }
    val top = part.foes as? Foes.Top
    if (host != null && top != null) part.rows.firstOrNull { it.foe == fixing }?.let { r -> FoeFixSheet(r, top, host(r).closing { fixing = null }) { fixing = null } }
    if (chosen == null) Column(Modifier.padding(top = Spacing.sm)) { list() }
    else TwoPanes(list) {
        ThreatTitle(chosen, foeUsage(part.foes, chosen), fix(chosen))
        PixelDivider()
        ThreatDetail(chosen, part.foes) { onOpen(chosen) }
    }
}

/** One foe to solve: who comes closest now, then the best changes. */
@Composable
private fun FoeFixSheet(r: ThreatRow, foes: Foes.Top, host: FixHost, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = displayName(r.species)) {
    val problem = remember(r.foe) { TeamProblem.Foe(r.species.id, displayName(r.species), foes.copy(ids = listOf(r.foe))) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(r.species.spriteId, r.species.types.first(), Sprites.row, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (r.level == ThreatLevel.DANGER) "${threatWord(r.level)}. ${beatenLine(r)}." else "${beatenLine(r)}.", style = MaterialTheme.pokiType.cardTitle)
                DealsAndTakes(r.best, "You deal", "You take")
            }
        }
        FirstLines(r.speed, Modifier.padding(top = Spacing.sm))
        rememberLooking(problem, host.find, true) { host.find(problem, it) }?.let { FixBody(it, host) }
    }
}

/** A group's name over its rows: "Nobody beats it · 2". */
@Composable
private fun GroupHead(level: ThreatLevel, count: Int) =
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        val tone = threatTone(level)
        statusGlyph(tone)?.let { PixelGlyph(it, tint = statusInk(tone)) }
        Text("${threatWord(level)} · $count", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle, color = statusInk(tone))
    }

/** "Beats 17 of 20 foes", who against, and the "?". */
@Composable
private fun ThreatsHead(part: ThreatsPart, updating: Boolean, fix: Boolean, against: @Composable () -> Unit) =
    Row(Modifier.tourSpot(TourSpot.TeamThreats).fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(threatHeadline(part), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.midTitle, maxLines = 2)
        UpdatingText(updating)
        against()
        HelpButton(threatsHelp(part.rows.any { r -> r.sets != null }, fix), Modifier.offset(x = Spacing.md), boxed = false)
    }

@Composable
private fun ThreatBadge(r: ThreatRow) = StatusBadge(threatWord(r.level), threatTone(r.level))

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

/**
 * One foe (T6): its name and place with "Fix" ([onFix]), who beats it in words ([beatenLine]), then what that one deals and takes. A tap
 * opens the whole team against it.
 */
@Composable
private fun ThreatRowView(r: ThreatRow, foes: Foes, usage: String?, onFix: (() -> Unit)?, open: Boolean, wide: Boolean, onToggle: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val large = isLargeText()
    Row(
        (if (wide && open) Modifier.wider(Spacing.sm).background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = Spacing.sm) else Modifier).fillMaxWidth()
            .semantics { contentDescription = threatSpoken(r, foes); stateDescription = if (open) "Open" else "Closed" }
            .pixelClickable(role = Role.Button, onClickLabel = if (open) "Close" else "Show your team against it") { onToggle() }.padding(vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top,
    ) {
        SpriteSlot(r.species.spriteId, r.species.types.first(), Sprites.row, contentDescription = null) // a threat is never shiny
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(Modifier.heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clearAndSetSemantics {}) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Text(breakAfterHyphen(displayName(r.species)), Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = if (large) 2 else 1, overflow = TextOverflow.Ellipsis)
                        if (usage != null) Text(usage, style = t.caption, color = soft, maxLines = 1)
                    }
                    Text(beatenLine(r), style = t.caption, color = MaterialTheme.colorScheme.onSurface)
                }
                onFix?.let { FixAction("Fix ${displayName(r.species)}", it) }
                if (!wide) PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = soft)
            }
            // An open row lists every member, this one first.
            if (!open || wide) Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(2.dp)) { DealsAndTakes(r.best, "You deal", "You take") }
            if (r.answers == 0 && (!open || wide)) FirstLines(r.speed, Modifier.clearAndSetSemantics {})
        }
    }
}

/** Who wins when yours moves first, and who when the foe does ([ThreatRow.speed]). */
@Composable
private fun FirstLines(lines: List<FirstLine>, modifier: Modifier = Modifier) {
    if (lines.isNotEmpty()) Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        lines.forEach { l ->
            val tone = if (l.win) StatusTone.GOOD else StatusTone.BAD
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                statusGlyph(tone)?.let { PixelGlyph(it, 10.dp, Modifier.padding(top = 3.dp), tint = statusInk(tone)) }
                Text(l.text, style = MaterialTheme.pokiType.caption)
            }
        }
    }
}

/** Attacks that take their user out with the foe: a knockout by one is a trade, not a win. */
private val TRADE_MOVES = setOf("explosion", "selfdestruct", "mistyexplosion", "finalgambit")

/** Who beats the foe, in words: "Only Heatran beats it", "Primarina, Heatran and 1 more beat it"; when nobody does, who comes closest, and that a trade is no win. */
internal fun beatenLine(r: ThreatRow): String {
    val best = displayName(r.best.species)
    if (r.level == ThreatLevel.WATCH) return "Only $best beats it"
    if (r.level == ThreatLevel.SPEED) return "It comes down to who moves first"
    if (r.level == ThreatLevel.DANGER) {
        val m = r.best.mine
        return if (m != null && m.move.id in TRADE_MOVES && m.uses == 1 && r.best.mineHp == 100) "$best can knock it out, but faints too"
        else "$best comes closest"
    }
    val names = r.duels.filter { it.beats == true }.map { displayName(it.duel.species) }.ifEmpty { listOf(best) }
    val rest = r.answers - 2
    return when {
        names.size < 2 -> "${r.answers} of yours beat it"
        rest <= 0 -> "${names[0]} and ${names[1]} beat it"
        else -> "${names[0]}, ${names[1]} and $rest more beat it"
    }
}

/** [b]'s best attack and the foe's, one line each. */
@Composable
private fun DealsAndTakes(b: Duelist, deals: String, takes: String) {
    HitLine(deals, b.mine, b.mineHp, b.theirs, "No attack it can use", MaterialTheme.colorScheme.onSurface)
    HitLine(takes, b.theirs, b.theirsHp, b.mine, "Nothing: it has no attack", MaterialTheme.colorScheme.onSurfaceVariant)
}

/** "You deal  Leech Life  44–53%  KO in 2": the numbers stay whole in their own columns; a long move takes a second line. */
@Composable
private fun HitLine(label: String, h: Hit?, hp: Int, other: Hit?, none: String, color: Color) {
    val style = MaterialTheme.pokiType.caption
    val note = h?.let { hitNote(it, hp, other) }
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
        Text(label, Modifier.width(52.dp * scale), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        if (h == null || note == KO_BEFORE) Text(if (h == null) none else "Nothing: $KO_BEFORE", Modifier.weight(1f), style = style, color = color)
        else {
            Text(listOfNotNull(h.move.name, note).joinToString(", "), Modifier.weight(1f), style = style, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(wholeRange(h), style = style.copy(fontWeight = FontWeight.SemiBold), color = color, maxLines = 1, softWrap = false)
            Text(koIn(h), Modifier.width(48.dp * scale), style = style, color = color, maxLines = 1, softWrap = false, textAlign = TextAlign.End)
        }
    }
}

/** "KO in 2": the hits a likely knockout needs, as the duel counts them. */
internal fun koIn(h: Hit): String = h.uses?.let { "KO in $it" } ?: "No KO"

/** What stands under an open foe (T6a): each of your six with its best hit and the foe's, then its common sets and "Open damage". */
@Composable
internal fun ThreatDetail(r: ThreatRow, foes: Foes, onDamage: () -> Unit) = Column(Modifier.fillMaxWidth().padding(top = Spacing.xs, bottom = Spacing.md)) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    r.duels.forEachIndexed { i, d ->
        if (i > 0) PixelDivider()
        val b = d.duel
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp).clearAndSetSemantics { contentDescription = duelSpoken(d) },
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.width(Sprites.row), contentAlignment = Alignment.TopCenter) { SpriteSlot(b.species.spriteId, b.species.types.first(), Sprites.inline, shiny = LocalSlotShiny.current(b.slot), ownSet = LocalSlotSet.current(b.slot), contentDescription = null) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val (word, tone) = duelWord(d)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(displayName(b.species), Modifier.weight(1f), style = t.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    statusGlyph(tone)?.let { PixelGlyph(it, 10.dp, tint = statusInk(tone)) }
                    Text(word, style = t.label, color = if (tone == StatusTone.NEUTRAL) soft else statusInk(tone))
                }
                DealsAndTakes(b, "Deals", "Takes")
            }
        }
    }
    FirstLines(r.speed, Modifier.padding(top = Spacing.xs))
    listOfNotNull(needsWords(r.best.copy(trickRoom = r.best.trickRoom && r.speed.isEmpty()))?.let { "${displayName(r.best.species)}: $it" }, r.turnNote?.let { "Turn 1: $it." }).forEach { Text(it, Modifier.padding(top = Spacing.xs), style = t.caption, color = soft) }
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
    ThreatLevel.SPEED, ThreatLevel.WATCH -> StatusTone.WARN
    ThreatLevel.HANDLED -> StatusTone.GOOD
}

/** Threats' fixed words, over each group and as the badge on a wide page. */
internal fun threatWord(level: ThreatLevel): String = level.label

/** What [hitNote] says of an attack whose user is surely, or perhaps, knocked out before it moves. */
internal const val KO_BEFORE = "knocked out before it moves"
internal const val KO_MAYBE = "if it survives"

/** "63–75%", or "108%" for a hit that always does the same: whole percents rounded down, so a hit that falls just short never reads as 100. */
internal fun wholeRange(h: Hit): String = (h.damage.minPercent.toInt() to h.damage.maxPercent.toInt()).let { (min, max) -> if (min == max) "$max%" else "$min–$max%" }

/**
 * What limits a best hit: "charges first", "at 42% HP" when that changes it, [KO_BEFORE] or
 * [KO_MAYBE] when [other], the hit that comes before it, is likely to end its user. */
internal fun hitNote(h: Hit, hp: Int, other: Hit?): String? = h.catch ?: when (hp) { 100 -> null; 0 -> if (other != null && other.damage.minPercent < 100) KO_MAYBE else KO_BEFORE; else -> "at $hp% HP" }

/** What TalkBack says for a row. The common sets are counted, and named with their share only where [sharesText] knows it. */
internal fun threatSpoken(r: ThreatRow, foes: Foes): String {
    val b = r.best
    fun words(h: Hit?, hp: Int, other: Hit?, none: String) = h?.let { "${it.move.name}, ${wholeRange(it).replace("–", " to ")}" + hitNote(it, hp, other)?.let { n -> ", $n" }.orEmpty() } ?: none
    return "${displayName(r.species)}. ${threatLabel(r)}. ${r.speed.joinToString("") { "${it.text} " }}Your best, ${displayName(b.species)}: ${words(b.mine, b.mineHp, b.theirs, "no attack it can use")}. Its best: ${words(b.theirs, b.theirsHp, b.mine, "no attack")}." +
        needsWords(b)?.let { " $it" }.orEmpty() + (sharesText(r, foes) ?: r.setCount?.let(::setCountText))?.let { " ${it.replace(" · ", ". ")}." }.orEmpty() + r.turnNote?.let { " Turn 1: $it." }.orEmpty()
}

/** Under a row whose win depends on it: "Only in Torkoal's Sun."; or whose duel turns on Trick Room: "Under your Trick Room." */
private fun needsWords(b: Duelist): String? = listOfNotNull(b.needs?.let { "Only in $it." }, "Under your Trick Room.".takeIf { b.trickRoom }).joinToString(" ").ifEmpty { null }
