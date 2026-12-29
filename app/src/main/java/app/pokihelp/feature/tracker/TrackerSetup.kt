package app.pokihelp.feature.tracker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.BringMark
import app.pokihelp.core.designsystem.components.EmptySlot
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PageBar
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SixRow
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.bottomBarRoom
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.components.mergeHelp
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.BringPlan
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.battle.filledCount
import app.pokihelp.feature.battle.leadCount
import app.pokihelp.feature.battle.opponentChoices
import app.pokihelp.feature.battle.pickCount
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.feature.teams.teamRoster

// Before the battle: set up (both teams), the battle that is still open, and team preview.

private val SETUP_HELP = HelpTopic(
    "Battle tracker",
    listOf(
        "Pick your team and their six from team preview, or paste their open team sheet to mark what it shows. Their six may stay empty: add them as they come in.",
        "Best of 3 keeps what you saw for the next game.",
    ),
    "Their Garchomp shows Choice Scarf in game 1: game 2 starts knowing it.",
)
private val PREVIEW_HELP = HelpTopic(
    "Team preview",
    listOf(
        "Each row shows their likeliest item and how sure that is. Tap it for ability, moves, Speed and Stat Points.",
        "Mark who they lead with, who you bring and who you lead with. The suggestion comes from your team's plan.",
    ),
    "Choice Scarf 46% maybe: about half of the Garchomp in that data hold it.",
)
private val BATTLE_HELP = HelpTopic(
    "Logging a battle",
    listOf(
        "Log moves in the order they happen: that order narrows their Speed. A Mega counts for the whole turn.",
        "Set the HP after each hit as exactly as you can: damage narrows their bulk and item. An HP you leave as calculated tells nothing about their set.",
        "Tap a Pokémon for its HP, status, stages and every guess. Tap a live calc for its full numbers. Undo takes back the last log, More holds the whole log.",
    ),
    "Garchomp moved before your 150-Speed Kingambit: Choice Scarf goes up.",
)

/** The page before a battle: what scrolls, and its main action, which always stands at the bottom. */
@Composable
private fun BeforePage(bar: @Composable ColumnScope.() -> Unit, scrollKey: Any?, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
    Column(
        Modifier.weight(1f).widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(key(scrollKey) { rememberScrollState() }).padding(horizontal = screenPadding()).padding(top = 4.dp, bottom = 12.dp),
        content = content,
    )
    Column(Modifier.fillMaxWidth().bottomBarRoom().background(MaterialTheme.colorScheme.background), horizontalAlignment = Alignment.CenterHorizontally) {
        PixelDivider()
        Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().padding(horizontal = screenPadding()), content = bar)
    }
}

/** K1: my team, their six, best of 3. [canStart]: my team has enough Pokémon; [onStart] opens team preview. */
@Composable
internal fun SetupPage(
    data: GameData, s: TrackerSession, teams: List<Team>, canStart: Boolean, onTeam: (Team) -> Unit, onFormat: (Boolean) -> Unit, onFoe: (Int, String?) -> Unit, onClearFoes: () -> Unit,
    onPaste: (PasteResult) -> Unit, onBestOf3: (Boolean) -> Unit, onSetName: (String) -> Unit, onStart: () -> Unit, note: String? = null,
) {
    var picking by rememberSaveable { mutableIntStateOf(-1) }
    var pasting by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val roster = remember(data) { teamRoster(data) }
    val need = pickCount(s.doubles)
    val eligible = teams.filter { filledCount(it.slots) >= need }
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    PageBar("Battle tracker", mergeHelp(listOf(SETUP_HELP, PREVIEW_HELP, BATTLE_HELP)))
    BeforePage(bar = {
        PixelButton("Start", onStart, Modifier.padding(vertical = 12.dp).fillMaxWidth(), enabled = canStart, disabledReason = if (eligible.isEmpty()) "Make a team with at least $need Pokémon in Teams first" else "Choose your team")
    }, scrollKey = Unit) {
        note?.let { HonestyNote(it) }
        SelectRow("Team", if (s.teamId == null) "Choose" else teamLabel(s.teamName), { choosing = true }, empty = s.teamId == null)
        SixRow(Modifier.padding(top = 8.dp)) { i ->
            val sp = s.slots.getOrNull(i)?.speciesId?.let(data.speciesById::get)
            if (sp == null) Box(Modifier.size(48.dp)) else SpriteSlot(sp.spriteId, sp.types.first(), 48.dp, shiny = s.slots[i].shiny, contentDescription = displayName(sp))
        }
        if (eligible.isEmpty()) Text("Make a team with at least $need Pokémon in Teams first.", Modifier.padding(top = 4.dp), style = MaterialTheme.pokiType.caption, color = soft)
        SectionLabel("Their team", Modifier.padding(top = 16.dp), trailing = if (s.oppPreview.any { it != null }) ({ TextLink("Clear", onClearFoes, spoken = "Clear their team") }) else null)
        SixRow { i ->
            val sp = s.oppPreview.getOrNull(i)?.let(data.speciesById::get)
            Box(Modifier.size(48.dp).semantics { contentDescription = "Their slot ${i + 1}, ${sp?.let(::displayName) ?: "empty"}" }.pixelClickable(role = Role.Button, onClickLabel = "Choose") { picking = i }) {
                if (sp == null) EmptySlot(48.dp) else SpriteSlot(sp.spriteId, sp.types.first(), 48.dp, contentDescription = null, peekable = false, tapRetries = false)
            }
        }
        PixelButton("Paste their team", { pasting = true }, Modifier.padding(top = 8.dp, bottom = 12.dp).fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.copy)
        if (s.oppFacts.isNotEmpty()) Text("${s.oppFacts.size} facts from their team sheet count as seen.", Modifier.padding(bottom = 8.dp), style = MaterialTheme.pokiType.caption, color = soft)
        PixelDivider()
        ToggleLine("Best of 3", s.bestOf3, onBestOf3)
        PixelDivider()
        if (s.bestOf3) PixelTextField(s.setName, onSetName, "Set name (optional)", modifier = Modifier.padding(top = 12.dp))
    }
    if (picking >= 0) {
        val slots = s.oppPreview.map { id -> TeamSlot(speciesId = id) }
        val choices = remember(roster, s.oppPreview, picking) { opponentChoices(data, roster, slots, picking) }
        SpeciesPickerSheet(choices, { onFoe(picking, it); picking = -1 }, { picking = -1 })
    }
    if (pasting) PasteSheet(data, { onPaste(it); pasting = false }) { pasting = false }
    if (choosing) ActionSheet("Team", buildList {
        eligible.forEach { t -> add(choiceAction(teamLabel(t.name), t.id == s.teamId) { onTeam(t) }) }
        add(choiceAction("Doubles", s.doubles, PixelIcons.swap) { onFormat(true) }.apart())
        add(choiceAction("Singles", !s.doubles, PixelIcons.swap) { onFormat(false) })
    }) { choosing = false }
}

@Composable
private fun ToggleLine(label: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, role = Role.Switch, onValueChange = onChange), verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
    PixelSwitch(on, null)
}

/** "Turn 3", "Game 2 · Turn 3" or "Team preview". */
internal fun resumeHeading(s: TrackerSession): String = if (s.stage == TrackerStage.BATTLE) turnTitle(s) else (if (s.bestOf3) "Game ${s.gameNumber} · " else "") + "Team preview"

/** K1a: an unfinished battle is on the phone. End opens the end of the game, so its result can still be saved. */
@Composable
internal fun ResumeDialog(data: GameData, s: TrackerSession, now: Long, onResume: () -> Unit, onEnd: () -> Unit) = PixelDialog(onResume, dismissOnOutside = false) {
    Column {
        Text("Battle in progress", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
        Column(Modifier.heightIn(min = 48.dp), verticalArrangement = Arrangement.Center) {
            Text(resumeHeading(s), style = MaterialTheme.pokiType.cardTitle)
            Text(listOfNotNull(s.teamName.ifBlank { null }, agoText(s.startedAt, now)).joinToString(" · "), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val foes = s.oppPreview.filterNotNull().mapNotNull(data.speciesById::get)
        if (foes.isNotEmpty()) FlowRow(Modifier.padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            foes.forEach { SpriteSlot(it.spriteId, it.types.first(), 40.dp, contentDescription = displayName(it)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton("End", onEnd, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "End the battle")
            PixelButton("Resume", onResume, Modifier.weight(1f))
        }
    }
}

/** What team preview lets you mark. */
internal class PreviewCalls(
    val theirLead: (Int) -> Unit = {}, val bring: (Int) -> Unit = {}, val lead: (Int) -> Unit = {}, val usePlan: (BringPlan) -> Unit = {}, val start: () -> Unit = {}, val openPokemon: (String) -> Unit = {},
)

/** "Pick your lead" for one, "Pick their 2 leads" for more: the Start battle reason names the count only when it is plural. */
internal fun pickLeadsText(n: Int, whose: String): String = if (n == 1) "Pick $whose lead" else "Pick $whose $n leads"

/** "bring Pelipper, Garchomp, Rillaboom, Incineroar · lead the first two". */
internal fun planLine(data: GameData, s: TrackerSession, p: BringPlan): String =
    "bring " + (p.lead + (p.bring - p.lead.toSet())).joinToString(", ") { name(data, s.slots[it].speciesId) } + if (p.lead.size == 1) " · lead the first" else " · lead the first two"

/** K2: their six with their likeliest items, who I bring and lead with, and the plan's suggestion. */
@Composable
internal fun PreviewPage(data: GameData, st: TrackerState, plan: PlanState?, usage: BestUsagePair?, theirLeads: Int, calls: PreviewCalls) {
    val s = st.session
    val g = s.game
    val pick = pickCount(s.doubles)
    val lead = leadCount(s.doubles)
    var reading by rememberSaveable { mutableIntStateOf(-1) }
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    PageBar("Team preview")
    val reason = when { g.myBrought.size != pick -> "Pick your $pick"; g.myLeads.size != lead -> pickLeadsText(lead, "your"); g.oppLeads.size != theirLeads -> pickLeadsText(theirLeads, "their"); else -> null }
    BeforePage(bar = {
        Row(Modifier.padding(top = 4.dp).heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Bring ${g.myBrought.size} of $pick · Lead ${g.myLeads.size} of $lead", style = MaterialTheme.pokiType.label)
        }
        PixelButton("Start battle", calls.start, Modifier.padding(bottom = 12.dp).fillMaxWidth(), enabled = reason == null, disabledReason = reason)
    }, scrollKey = s.gameNumber) {
        if (st.error) HonestyNote(ENGINE_ERROR)
        SectionLabel("Their team")
        s.oppPreview.forEachIndexed { j, id -> if (id != null) FoeRow(data, st, j, id, j in g.oppLeads, { reading = j }) { calls.theirLead(j) } }
        if (s.oppPreview.all { it == null }) Text("Empty: log a Switch in the battle to add who comes in.", style = MaterialTheme.pokiType.body, color = soft)
        SectionLabel("Your team", Modifier.padding(top = 8.dp))
        val mine = s.slots.map { it.speciesId?.let(data.speciesById::get) }
        SixRow { i -> mine.getOrNull(i).let { sp -> if (sp == null) Box(Modifier.size(48.dp)) else SpriteSlot(sp.spriteId, sp.types.first(), 48.dp, shiny = s.slots[i].shiny, contentDescription = null) } }
        SixRow(Modifier.padding(top = 4.dp)) { i -> mine.getOrNull(i).let { sp -> if (sp == null) Box(Modifier.size(48.dp)) else BringMark("Bring", i in g.myBrought, { calls.bring(i) }, "Bring ${displayName(sp)}") } }
        SixRow(Modifier.padding(top = 4.dp)) { i -> mine.getOrNull(i).let { sp -> if (sp == null) Box(Modifier.size(48.dp)) else BringMark("Lead", i in g.myLeads, { calls.lead(i) }, "Lead with ${displayName(sp)}") } }
        Suggested(data, s, plan, calls.usePlan)
        if (st.read.history.isNotEmpty()) EarlierGames(data, st)
        NoUsageNote(usage, s.doubles)
    }
    if (reading >= 0) GuessSheet(data, st, reading, usage, calls.openPokemon) { reading = -1 }
}

/** 52dp: one of theirs, its likeliest item with its chance (a tap shows every guess), and whether they lead with it. */
@Composable
private fun FoeRow(data: GameData, st: TrackerState, index: Int, id: String, leads: Boolean, onRead: () -> Unit, onLead: () -> Unit) {
    val opp = st.opp?.get(index)
    val facts = st.read.facts[index]
    val sp = previewSpecies(data, id, opp, facts)
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 51.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp).pixelClickable(onClickLabel = "Show every guess", role = Role.Button, onClick = onRead), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", 40.dp, contentDescription = null, peekable = false, tapRetries = false)
                Column(Modifier.weight(1f)) {
                    Text(sp?.let(::displayName) ?: name(data, id), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (opp == null) SkeletonBlock(Modifier.padding(top = 2.dp).size(96.dp, 12.dp))
                    else previewItem(data, opp, facts).let { (item, note) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(item, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            note?.let { Text(it, style = MaterialTheme.pokiType.caption, color = soft, maxLines = 1, softWrap = false) }
                        }
                    }
                }
                PixelGlyph(Glyphs.chevronRight, tint = soft)
            }
            BringMark("Lead", leads, { onLead() }, "They lead with ${sp?.let(::displayName) ?: name(data, id)}", width = 56.dp)
        }
        PixelDivider()
    }
}

/** The plan's four and "Use"; a tap on the words shows why. */
@Composable
private fun Suggested(data: GameData, s: TrackerSession, plan: PlanState?, onUse: (BringPlan) -> Unit) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    var why by rememberSaveable { mutableStateOf(false) }
    if (plan == null) return SkeletonBlock(Modifier.padding(top = 12.dp).fillMaxWidth().height(40.dp))
    val p = plan.plan ?: return Unit.also { plan.note?.let { HonestyNote(it) } }
    Row(Modifier.padding(top = 4.dp).fillMaxWidth().heightIn(min = 56.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = if (why) "Hide the reasons" else "Show the reasons") { why = !why }, verticalArrangement = Arrangement.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Suggested", style = MaterialTheme.pokiType.caption, color = soft)
                PixelGlyph(if (why) Glyphs.chevronUp else Glyphs.chevronDown, 6.dp, tint = soft)
            }
            Text(planLine(data, s, p), style = MaterialTheme.pokiType.caption, fontWeight = FontWeight.SemiBold)
        }
        PixelButton("Use", { onUse(p) }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Use the suggested picks")
    }
    if (why) {
        if (LocalMetaSource.current.isSample) SampleTag()
        ReasonList(p.reasons, max = 3)
    }
}

/** From game 2 of a set: how the games before went, what theirs showed and the notes, behind its own line. */
@Composable
private fun EarlierGames(data: GameData, st: TrackerState) {
    var open by rememberSaveable { mutableStateOf(false) }
    SectionLabel(seenTitle(st.read.history.size), Modifier.padding(top = 8.dp), open = open, onToggle = { open = !open })
    if (!open) return
    st.read.history.forEach { g ->
        val result = st.session.games.getOrNull(g.number - 1)?.result?.label
        Text("Game ${g.number}" + (result?.let { " · $it" } ?: ""), style = MaterialTheme.pokiType.label)
        Text(gameLine(data, st.session.oppPreview, g), style = MaterialTheme.pokiType.body)
        if (g.note.isNotBlank()) Text("Note: ${g.note}", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SeenRows(data, st)
}
