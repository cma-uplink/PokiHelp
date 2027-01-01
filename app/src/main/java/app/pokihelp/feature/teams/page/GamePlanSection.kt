package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusGlyph
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Combo
import app.pokihelp.core.domain.brain.GamePlan
import app.pokihelp.core.domain.brain.Invite
import app.pokihelp.core.domain.brain.Invites
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.OrderFix
import app.pokihelp.core.domain.brain.OwnOrder
import app.pokihelp.feature.meta.dateText

/** The section's label (coach item 1). */
internal const val GAME_PLAN = "Game plan"

/** While the leads are still being read against the top teams. */
internal const val GAME_PLAN_WORKING = "Reading leads against the top teams…"

/** The label column's width: "Or lead" fits, with large text too. */
private val LABEL_WIDTH = 56.dp

/** A closed plan's row: the [label] and its [value], one line. */
@Composable
private fun PlanLine(label: String, value: String, modifier: Modifier = Modifier, strong: Boolean = false, arrow: Glyph? = null, lines: Int = 1) =
    Row(modifier.fillMaxWidth().heightIn(min = 18.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = if (lines == 1) Alignment.CenterVertically else Alignment.Top) {
        val t = MaterialTheme.pokiType
        val soft = MaterialTheme.colorScheme.onSurfaceVariant
        Text(label, Modifier.width(LABEL_WIDTH), style = t.body, color = soft, maxLines = 1, softWrap = false)
        Text(value, Modifier.weight(1f), style = if (strong) t.cardTitle else t.cardTitle.copy(fontWeight = FontWeight.Medium), maxLines = lines, overflow = TextOverflow.Ellipsis)
        if (arrow != null) PixelGlyph(arrow, Modifier.padding(top = if (lines == 1) 0.dp else 6.dp), tint = soft)
    }

/**
 * The win condition as the closed plan's one line has room for it: what the team wins under or with, without who it is for and the count
 * behind it. "Tailwind from Pelipper for Garchomp and Archaludon: even before it, …" reads "Tailwind from Pelipper".
 */
internal fun winShort(win: String): String {
    if (win.startsWith("Late game: ")) return win.removePrefix("Late game: ").removeSuffix(" without speed control")
    FROM_BACK.find(win)?.let { return "Tailwind from ${it.groupValues[1]}" }
    return win.substringBefore(":").substringBefore(", ").substringBefore(" for ")
}

private val FROM_BACK = Regex("^(.+) comes in from the back to set Tailwind")

/** An open plan's row (T3a): the choice, and under it its [details], which its own arrow folds away. */
@Composable
private fun PlanRow(label: String, value: String, details: List<String>) {
    var open by rememberSaveable(label) { mutableStateOf(true) }
    val tap = if (details.isEmpty()) Modifier else Modifier.semantics(mergeDescendants = true) { stateDescription = if (open) "Open" else "Closed" }
        .pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide why" else "Show why") { open = !open }
    Column(Modifier.fillMaxWidth().then(tap).heightIn(min = if (details.isEmpty()) 0.dp else 48.dp).padding(vertical = Spacing.sm), verticalArrangement = Arrangement.Center) {
        PlanLine(label, value, strong = true, arrow = if (details.isEmpty()) null else if (open) Glyphs.chevronUp else Glyphs.chevronDown, lines = if (open) Int.MAX_VALUE else 1)
        if (open) details.forEach { Text(it, Modifier.padding(start = LABEL_WIDTH + Spacing.sm, top = 2.dp, end = 20.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** What only the brain knows for the open plan: [combos], [invites] and the ties inside the team ([orders]). Each comes when it is ready. */
internal class PlanExtras(val combos: List<Combo> = emptyList(), val invites: Invites? = null, val orders: List<OwnOrder> = emptyList())

/**
 * "Game plan" (T3 7): closed, the style, the first lead and how it wins; open (T3a), each choice with its reason, then what two of the
 * team do together, what the team draws in and keeps home, and a Speed tie that breaks the plan with its fix. [plan] is null while it is
 * worked out ([working]); the style is then the team's own first plan. [source]: where the leads and the duel counts come from.
 */
@Composable
internal fun GamePlanBlock(
    plan: GamePlan?, plans: List<WinPlan>, working: Boolean, extras: PlanExtras, source: String?, startOpen: Boolean = false,
    onFix: ((Invite) -> Unit)? = null, onOrder: (OrderFix) -> Unit = {},
) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    val style = plan?.style ?: plans.firstOrNull()?.text ?: NO_PLAN_YET
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth()) {
        FoldSection(GAME_PLAN, open) { open = !open }
        if (!open) {
            Column(Modifier.padding(bottom = Spacing.sm)) {
                PlanLine("Style", style, Modifier.padding(vertical = 3.dp))
                plan?.leads?.firstOrNull()?.let { PlanLine("Lead", it.names, Modifier.padding(vertical = 3.dp), lines = 2) }
                plan?.let { PlanLine("Win", winShort(it.winCondition), Modifier.padding(vertical = 3.dp), lines = 2) }
                if (plan == null && working) Text(GAME_PLAN_WORKING, Modifier.padding(vertical = 3.dp), style = MaterialTheme.pokiType.caption, color = soft)
            }
            return@Column
        }
        PlanRow("Style", style, plans.map { it.text })
        if (plan == null) {
            if (working) Text(GAME_PLAN_WORKING, Modifier.padding(bottom = Spacing.sm), style = MaterialTheme.pokiType.caption, color = soft)
            return@Column
        }
        val combined = extras.combos.map { it.line }
        PixelDivider()
        PlanRow("Win", plan.winCondition, plan.winDetail - combined.toSet())
        extras.combos.forEach { c -> PlanFact(c.taker.sprite, AnnotatedString(c.line)) }
        plan.leads.getOrNull(0)?.let { PixelDivider(); PlanRow("Lead", it.names, listOf(it.why)) }
        plan.leads.getOrNull(1)?.let { PixelDivider(); PlanRow("Or lead", it.names, listOf(it.why)) }
        plan.back?.let { PixelDivider(); PlanRow("Back", it.names, listOf(it.why)) }
        extras.invites?.let { v ->
            // The mark asks for a fix, and only the top foes have one: a foe outside them is told without it.
            v.drawsIn.forEach { i ->
                PixelDivider()
                PlanFact(i.foe.sprite, inviteWords(i, true), if (i.beaten) StatusTone.GOOD else StatusTone.WARN.takeIf { i.top }) {
                    if (onFix != null && !i.beaten && i.top) FixAction("Fix ${i.foe.name}", { onFix(i) })
                }
            }
            v.keepsHome.forEach { i -> PixelDivider(); PlanFact(i.foe.sprite, inviteWords(i, false)) }
        }
        extras.orders.forEach { o -> PixelDivider(); OrderRow(o, onOrder) }
        source?.let {
            PixelDivider()
            Text(it, Modifier.padding(vertical = Spacing.sm), style = MaterialTheme.pokiType.caption, color = soft)
        }
    }
}

/** A Pokémon's picture as a row needs it: the sprite id and its first type. */
private val app.pokihelp.core.domain.brain.Member.sprite: Pair<String?, String> get() = form.spriteId to form.types.first()

/** A full sentence beside the Pokémon it is about, with its mark after the last word. */
@Composable
private fun PlanFact(sprite: Pair<String?, String>, words: AnnotatedString, mark: StatusTone? = null, action: (@Composable () -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    SpriteSlot(sprite.first, sprite.second, Sprites.inline, contentDescription = null)
    Row(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(words, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.body)
        mark?.let(::statusGlyph)?.let { PixelGlyph(it, tint = statusInk(mark)) }
    }
    action?.invoke()
}

/** "Farigiraf and Terrakion tie at 73 Speed. 1 Speed point less on Farigiraf makes it move first under Trick Room", with Apply under it. */
@Composable
internal fun OrderRow(o: OwnOrder, onApply: (OrderFix) -> Unit) = Column(Modifier.fillMaxWidth().padding(vertical = Spacing.sm)) {
    val fix = o.fix
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelGlyph(Glyphs.watch, Modifier.padding(top = 5.dp), tint = statusInk(StatusTone.WARN))
        Column(Modifier.weight(1f)) {
            Text(orderWords(o), style = MaterialTheme.pokiType.body)
            fix?.cost?.let { Text(it, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    if (fix != null) EndButton("Apply", "Apply: ${fix.line}", { onApply(fix) }, Modifier.padding(top = Spacing.xs))
}

/** The tie, then its fix, or why the order matters when both sets are kept. */
internal fun orderWords(o: OwnOrder): String = "${o.tie} Speed. ${o.fix?.line ?: o.why}"

/** "Draws in Heatran (8 of 9 top teams with it bring it): you beat it"; "Keeps home Rillaboom (9 of 20)". */
internal fun inviteLine(i: Invite, drawn: Boolean): String = when {
    !drawn -> "Keeps home ${i.foe.name} (${i.brought} of ${i.seen})"
    else -> "Draws in ${i.foe.name} (${i.brought} of ${i.seen} top teams with it bring it)" + if (i.beaten) ": you beat it" else ""
}

/** [inviteLine] with "Draws in" and "Keeps home" strong. */
private fun inviteWords(i: Invite, drawn: Boolean): AnnotatedString = buildAnnotatedString {
    val line = inviteLine(i, drawn)
    append(line)
    addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), 0, if (drawn) "Draws in".length else "Keeps home".length)
}

/** The Game plan's source line: where the leads and the duel counts come from, with the threats' date. */
internal fun gamePlanSource(plan: GamePlan, threats: BrainThreats?): String {
    val date = threats?.liveUpdated?.let { " · ${dateText(it)}" }.orEmpty()
    val against = threats?.let { "duels vs ${it.short}$date" } ?: "duels vs the top ${plan.threats}"
    return if (plan.teams > 0) "Leads: bring 4 vs ${plan.teams} top tournament teams · $against" else against.replaceFirstChar { it.uppercase() }
}
