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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import app.pokihelp.core.domain.builder.OwnTech
import app.pokihelp.feature.teams.brainui.scorePair
import app.pokihelp.core.domain.brain.GamePlan
import app.pokihelp.core.domain.brain.Invite
import app.pokihelp.core.domain.brain.Invites
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.OrderFix
import app.pokihelp.core.domain.brain.OwnOrder
import app.pokihelp.core.domain.brain.PlanTurns
import app.pokihelp.feature.meta.dateText

/** The section's label (coach item 1). */
internal const val GAME_PLAN = "Game plan"

/** While the leads are still being read against the top teams. */
internal const val GAME_PLAN_WORKING = "Reading leads against the top teams…"

/** The label column's width: "Late game" fits, with large text too. */
private val LABEL_DP = 68.dp
private val labelWidth: Dp @Composable get() = LABEL_DP * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)

/** One step of the open plan: when, what to do in one short sentence, and [why] behind a tap. */
internal data class PlanStep(val label: String, val text: String, val why: List<String>)

private val BEATS = Regex("^(.+) beats (\\d+) of the top (\\d+) without speed control$")
private fun lateLine(line: String): String? = listOf("Late game: ", "When Trick Room ends: ").firstNotNullOfOrNull { p -> line.takeIf { it.startsWith(p) }?.removePrefix(p) }
private fun String.sentence() = trimEnd('.') + "."

/**
 * [plan] as a player runs it: who leads and what they do on turn 1, what the next turns are for, and who finishes. Every reason the plan
 * has stands behind the step it belongs to; [told]: lines the page already shows by themselves. Perish Song keeps its own three turns.
 */
internal fun planSteps(plan: GamePlan, told: Set<String> = emptySet()): List<PlanStep> {
    plan.partner?.let { return partnerSteps(plan, it, told) }
    val lead = plan.leads.getOrNull(0)
    val other = plan.leads.getOrNull(1)?.let { "Or lead ${it.names}: ${it.why}" }
    val back = plan.back
    val details = plan.winDetail - told
    val win = plan.winCondition
    val late = (details + win).firstOrNull { lateLine(it) != null }
    val song = win.startsWith("Perish Song")
    val (first, rest) = details.filter { it != late }.partition { "covers the turn " in it || "on the Trick Room turn" in it || it.startsWith("The turn of the song") }
    val jobs = lead?.why?.takeIf { " on turn 1" in it }?.substringBefore(" on turn 1")?.split(" + ")?.minus("Intimidate")?.joinToString(" + ")?.ifEmpty { null } // it works by itself
    val turn1 = lead?.let { l ->
        PlanStep("Turn 1", "Lead ${l.names}. " + (if (song) "Sing Perish Song." else if (jobs != null) "Use $jobs." else "Attack at once."), listOf(l.why) + first + listOfNotNull(other))
    }
    val fromBack = FROM_BACK.find(win)?.groupValues?.get(1)
    val next = when {
        song -> "Protect or switch while the count runs."
        win.startsWith("Tailwind or Trick Room") -> "Trick Room against faster foes, Tailwind against the rest."
        win.startsWith("Under Trick Room") -> "Attack with your slow Pokémon while Trick Room is up."
        fromBack != null -> "Bring in $fromBack to set Tailwind, then attack."
        win.startsWith("Tailwind from") -> "Attack while Tailwind is up."
        else -> "Keep attacking and save your finisher."
    } + (if (back == null) "" else " In the back: ${back.names}.")
    val turn2 = PlanStep("Turn 2", next, (listOf(win).filter { it != late } + rest.filter { !(song && it.startsWith("Third turn")) } + listOfNotNull(back?.let { "${it.names}: ${it.why}" })))
    val end = when {
        song -> details.firstOrNull { it.startsWith("Third turn: ") }?.removePrefix("Third turn: ")?.substringBefore(". ")?.replaceFirstChar(Char::uppercase)?.let { PlanStep("Turn 3", it.sentence(), listOfNotNull(details.first { d -> d.startsWith("Third turn: ") })) }
        late != null -> BEATS.find(lateLine(late)!!)?.destructured?.let { (who, n, of) -> PlanStep("Late game", "Keep $who healthy: it beats $n of the top $of by itself.", listOf(late)) } ?: PlanStep("Late game", lateLine(late)!!.sentence(), emptyList())
        else -> null
    }
    return listOfNotNull(turn1, turn2, end)
}

/** The steps of a team with a plan of its own ([PlanTurns]): its turns as they are played, then who finishes. Every reason stands behind one of them. */
private fun partnerSteps(plan: GamePlan, p: PlanTurns, told: Set<String>): List<PlanStep> {
    val details = plan.winDetail - told
    val late = details.firstOrNull { lateLine(it) != null }
    val lead = plan.leads.firstOrNull()
    val other = plan.leads.getOrNull(1)?.let { "When they stop it, lead ${it.names}: ${it.why}" }
    val last = p.turns.lastIndex
    val turns = p.turns.mapIndexed { i, t ->
        val text = (if (i == 0 && lead != null) "Lead ${lead.names}. " else "") + t.sentence() + (if (i == last && i > 0 && plan.back != null) " In the back: ${plan.back.names}." else "")
        PlanStep("Turn ${i + 1}", text, when (i) {
            0 -> listOfNotNull(lead?.why, "What stops it: ${p.stops}", other)
            last -> listOf(plan.winCondition) + details.filter { it != late } + listOfNotNull(plan.back?.let { "${it.names}: ${it.why}" })
            else -> emptyList()
        })
    }
    val end = late?.let { l -> BEATS.find(lateLine(l)!!)?.destructured?.let { (who, n, of) -> PlanStep("Late game", "Keep $who healthy: it beats $n of the top $of by itself.", listOf(l)) } ?: PlanStep("Late game", lateLine(l)!!.sentence(), emptyList()) }
    return turns + listOfNotNull(end)
}

/** A closed plan's row: the [label] and its [value], one line. */
@Composable
private fun PlanLine(label: String, value: String, modifier: Modifier = Modifier, strong: Boolean = false, arrow: Glyph? = null, lines: Int = 1) =
    Row(modifier.fillMaxWidth().heightIn(min = 18.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = if (lines == 1) Alignment.CenterVertically else Alignment.Top) {
        val t = MaterialTheme.pokiType
        val soft = MaterialTheme.colorScheme.onSurfaceVariant
        Text(label, Modifier.width(labelWidth), style = t.body, color = soft, maxLines = 1, softWrap = false)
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

/** An open plan's row (T3a): the choice or the step, and behind a tap its [details]. */
@Composable
private fun PlanRow(label: String, value: String, details: List<String>) {
    var open by rememberSaveable(label) { mutableStateOf(false) }
    val tap = if (details.isEmpty()) Modifier else Modifier.semantics(mergeDescendants = true) { stateDescription = if (open) "Open" else "Closed" }
        .pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide why" else "Show why") { open = !open }
    Column(Modifier.fillMaxWidth().then(tap).heightIn(min = if (details.isEmpty()) 0.dp else 48.dp).padding(vertical = Spacing.sm), verticalArrangement = Arrangement.Center) {
        PlanLine(label, value, strong = true, arrow = if (details.isEmpty()) null else if (open) Glyphs.chevronUp else Glyphs.chevronDown, lines = Int.MAX_VALUE)
        if (open) details.forEach { Text(it, Modifier.padding(start = labelWidth + Spacing.sm, top = 2.dp, end = 20.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** What only the brain knows for the open plan: [combos], [invites] and the ties inside the team ([orders]). Each comes when it is ready. */
internal class PlanExtras(val combos: List<Combo> = emptyList(), val invites: Invites? = null, val orders: List<OwnOrder> = emptyList())

/**
 * "Game plan" (T3 7): closed, the style, the first lead and how it wins; open (T3a), the steps turn by turn ([planSteps]), then what two of the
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
                val own = plan?.partner
                if (own != null) own.turns.take(2).forEachIndexed { i, t -> PlanLine("Turn ${i + 1}", t, Modifier.padding(vertical = 3.dp), lines = 3) }
                else plan?.let { PlanLine("Win", winShort(it.winCondition), Modifier.padding(vertical = 3.dp), lines = 2) }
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
        planSteps(plan, combined.toSet()).forEach { s -> PixelDivider(); PlanRow(s.label, s.text, s.why) }
        extras.combos.forEach { c -> PixelDivider(); PlanFact(c.taker.sprite, AnnotatedString(c.line)) }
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

internal const val OWN_TECH = "Fun tech for this team"

/** What the one button under a team's own tech says. */
internal fun ownTechButton(t: OwnTech): String = when { t.add == null -> "Change the sets"; t.leaves != null -> "Swap in ${t.add}"; else -> "Add ${t.add}" }

/** What a team's own tech does to it: "Team score 74 to 79. Grimmsnarl leaves. New set for Torkoal." */
internal fun ownTechCost(t: OwnTech): String {
    val (was, now) = scorePair(t.before, t.after)
    return listOfNotNull(
        if (t.full) "Team score $was to $now" else "Team score $now, or $was with the best other pick", t.leaves?.let { "$it leaves" },
        t.changed.takeIf { it.isNotEmpty() }?.let { "New set for ${it.joinToString(" and ")}" },
    ).joinToString(". ") + "."
}

/** A tech the team has one half of already (0.82.0): closed, the one line, what it does to the score and the button; open, what to do on each turn too. */
@Composable
internal fun OwnTechBlock(t: OwnTech, startOpen: Boolean = false, onUse: () -> Unit) {
    var open by rememberSaveable(t.line) { mutableStateOf(startOpen) }
    Column(Modifier.fillMaxWidth().padding(bottom = Spacing.sm)) {
        FoldSection(OWN_TECH, open) { open = !open }
        Text(t.line, style = MaterialTheme.pokiType.cardTitle)
        Text(ownTechCost(t), Modifier.padding(top = 2.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (open) Column(Modifier.padding(top = Spacing.xs)) {
            t.tech.turns.forEachIndexed { i, x -> PlanLine("Turn ${i + 1}", x, Modifier.padding(vertical = 3.dp), lines = Int.MAX_VALUE) }
            PlanLine("Result", t.tech.gain, Modifier.padding(vertical = 3.dp), lines = Int.MAX_VALUE)
            PlanLine("Stops it", t.tech.stops, Modifier.padding(vertical = 3.dp), lines = Int.MAX_VALUE)
        }
        EndButton(ownTechButton(t), "${ownTechButton(t)}: ${t.line}", onUse, Modifier.padding(top = Spacing.sm))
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
