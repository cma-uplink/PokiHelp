package app.pokihelp.feature.prep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.OptionsDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelStepper
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.ExpandRow
import app.pokihelp.feature.calc.MovePickerSheet
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.SmallSwitch
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.SwitchRow
import app.pokihelp.feature.calc.calcItems
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.itemName
import app.pokihelp.feature.calc.liveSetNote
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.teams.ItemSheet
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.moveCatch

/** The fields of a goal, drawn from [form]; every change goes to [onForm] and every picker to its own callback. */
internal interface GoalFieldActions {
    fun onForm(form: GoalForm) {}
    fun onFoe() {}
    fun onMove() {}
    fun onItem() {}
    fun onSpeed() {}
}

/**
 * "Add goal" (C16a, C16a2), also for changing one ([editing]): the kind, the fields it needs, Must and the button. The rarer choices
 * (the top threats, the foe's build and item, the roll, my Choice Scarf, Trick Room) are behind "More".
 */
@Composable
internal fun GoalSheet(
    data: GameData, me: Side, doubles: Boolean, threats: List<ThreatSet>, usage: BestUsage?, start: GoalForm, editing: Boolean, onForm: (GoalForm) -> Unit, onDone: (GoalEntry) -> Unit, onDismiss: () -> Unit,
) {
    var sheet by rememberSaveable { mutableStateOf<String?>(null) } // foe, move, item, speed
    val draft = remember(data, me, doubles, threats, start) { goalDraft(data, me, doubles, threats, start) }
    val actions = object : GoalFieldActions {
        override fun onForm(form: GoalForm) { onForm(form) }
        override fun onFoe() { sheet = "foe" }
        override fun onMove() { sheet = "move" }
        override fun onItem() { sheet = "item" }
        override fun onSpeed() { sheet = "speed" }
    }
    PixelBottomSheet(onDismiss, title = if (editing) "Change goal" else "Add goal") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            GoalFields(data, me, threats, usage, start, draft, actions)
            SwitchRow("Must", null, start.must, oneLineTitle = true) { onForm(start.copy(must = it)) }
            PixelButton(
                if (editing) "Change goal" else "Add goal", { draft.goal?.let { onDone(GoalEntry(start, it)) } }, Modifier.fillMaxWidth().padding(top = 8.dp),
                enabled = draft.goal != null, disabledReason = if (start.foe == null) "Choose a Pokémon first" else if (draft.goal == null) "Choose a move first" else null, maxLines = 1,
            )
        }
    }
    val close = { sheet = null }
    when (sheet) {
        "foe" -> SpeciesPickerSheet(calcRoster(data), { onForm(start.withFoe(it)); sheet = null }, close, usage = usage?.format, source = usage?.label)
        "item" -> ItemSheet(calcItems(data), start.item, emptyMap(), { onForm(start.copy(item = it)); sheet = null }, close, data.notInChampionsItems)
        "move" -> {
            val user = if (start.kind == GoalKind.KO) me else draft.foe
            if (user == null) sheet = null
            else MovePickerSheet(moveOptions(data, data.speciesById.getValue(user.speciesId)), {
                onForm(if (start.kind == GoalKind.KO) start.copy(myMove = it) else start.copy(theirMove = it)); sheet = null
            }, close, doubles = doubles, setMoves = user.setMoves, current = draft.moveId)
        }
        "speed" -> OptionsDialog("Its Speed", speedOptions(data, threats, start, draft) { onForm(start.copy(speed = it)); sheet = null }, single = true, onDismiss = close)
    }
}

/** The Speeds to choose from, each with its number: the usual set only for a foe that has one. */
private fun speedOptions(data: GameData, threats: List<ThreatSet>, form: GoalForm, draft: GoalDraft, onPick: (FoeSpeed) -> Unit): List<FilterOption> =
    FoeSpeed.entries.mapNotNull { s ->
        if (s == FoeSpeed.NUMBER) return@mapNotNull FilterOption(s.label, s == draft.speed, { onPick(s) })
        val d = goalDraft(data, Side(form.foe ?: return@mapNotNull null, Nature.SERIOUS, Stats.ZERO, null, null), true, threats, form.copy(kind = GoalKind.OUTSPEED, speed = s))
        if (d.speed != s) null else FilterOption("${s.label} ${d.target}", s == draft.speed, { onPick(s) })
    }

/** The kind and its fields. */
@Composable
internal fun GoalFields(data: GameData, me: Side, threats: List<ThreatSet>, usage: BestUsage?, form: GoalForm, draft: GoalDraft, actions: GoalFieldActions) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val species = form.foe?.let(data.speciesById::get)
    SegmentedControl(GoalKind.entries.map { it.label }, form.kind.ordinal, { actions.onForm(form.copy(kind = GoalKind.entries[it])) })
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectRow(
            when (form.kind) { GoalKind.SURVIVE -> "From"; GoalKind.KO -> "Target"; GoalKind.OUTSPEED -> "Foe" }, species?.let(::displayName) ?: "Choose Pokémon", actions::onFoe, empty = species == null,
            leading = species?.let { s -> { SpriteSlot(s.spriteId, s.types.first(), 32.dp, contentDescription = null) } },
        )
        if (form.kind == GoalKind.OUTSPEED) {
            SelectRow("Its Speed", draft.target?.let { "$it · ${draft.speed.label}" } ?: "Choose a Pokémon first", actions::onSpeed, empty = draft.target == null, enabled = species != null)
            if (draft.speed == FoeSpeed.NUMBER) PixelStepper("Speed", form.number, { actions.onForm(form.copy(number = (form.number + it).coerceIn(1, 400))) }, range = 1..400, signed = false)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                SmallSwitch("My Tailwind", "My Tailwind", form.myTailwind, { actions.onForm(form.copy(myTailwind = it)) }, Modifier.weight(1f))
                SmallSwitch("Their Tailwind", "Their Tailwind", form.theirTailwind, { actions.onForm(form.copy(theirTailwind = it)) }, Modifier.weight(1f))
            }
        } else {
            val user = if (form.kind == GoalKind.KO) me else draft.foe
            val move = draft.moveId?.let(data.movesById::get)
            val catch = if (user != null && move != null) moveCatch(data, user, move.id, draft.field) else null
            SelectRow(
                if (form.kind == GoalKind.KO) "With" else "Move", move?.let { it.name + catch?.let { c -> ", $c" }.orEmpty() } ?: if (user == null) "Choose a Pokémon first" else "Choose a move", actions::onMove,
                empty = move == null, enabled = user != null, leading = move?.let { m -> { TypeIcon(m.type) } },
            )
            SegmentedControl(listOf("1 hit", "2 hits", "3 hits"), form.hits - 1, { actions.onForm(form.copy(hits = it + 1)) }, allowStack = false)
        }
        MoreFields(data, threats, usage, form, draft, actions)
        if (form.trickRoom && form.kind == GoalKind.OUTSPEED) Text("Trick Room: the goal is to be slower.", style = t.caption, color = soft)
    }
}

/** What most goals leave as it is. */
@Composable
private fun MoreFields(data: GameData, threats: List<ThreatSet>, usage: BestUsage?, form: GoalForm, draft: GoalDraft, actions: GoalFieldActions) {
    var open by rememberSaveable { mutableStateOf(false) }
    val species = form.foe?.let(data.speciesById::get)
    val outspeed = form.kind == GoalKind.OUTSPEED
    val usual = threats.firstOrNull { it.mon.id == form.foe || battleSpecies(data, it.slot)?.id == form.foe }
    val on = listOfNotNull(
        if (!outspeed && draft.foe != null) draft.build.label else null, if (!outspeed && !form.strict) (if (form.kind == GoalKind.KO) "50% or more" else "15 of 16 rolls") else null,
        if (outspeed && form.myScarf) "My Choice Scarf" else null, if (outspeed && form.trickRoom) "Trick Room" else null,
    )
    Column {
        ExpandRow("More", open, { open = !open }, "more choices", trailing = if (open) null else on.joinToString(" · ").ifEmpty { null })
        if (!open) return@Column
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (outspeed) Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                SmallSwitch("My Scarf", "My Choice Scarf", form.myScarf, { actions.onForm(form.copy(myScarf = it)) }, Modifier.weight(1f))
                SmallSwitch("Trick Room", "Trick Room, the goal is to be slower", form.trickRoom, { actions.onForm(form.copy(trickRoom = it)) }, Modifier.weight(1f))
            } else {
                SegmentedControl(if (form.kind == GoalKind.KO) listOf("Guaranteed", "50% or more") else listOf("Always", "15 of 16 rolls"), if (form.strict) 0 else 1, { actions.onForm(form.copy(strict = it == 0)) })
                if (species != null) {
                    val builds = FoeBuild.entries.filter { it != FoeBuild.TOP || usual != null }
                    LabelGroup(builds.map { it.label }) {
                        CompactFilterRow("Its set", builds.map { b -> FilterOption(b.label, b == draft.build, { actions.onForm(form.copy(build = b, theirMove = null)) }) }, single = true, pickedFirst = true)
                    }
                    if (draft.build != FoeBuild.TOP && !species.isMega) SelectRow("Item", itemName(data, form.item), actions::onItem, empty = form.item == null)
                }
            }
            if (threats.isNotEmpty()) {
                SectionLabel("Top ${threats.size}")
                ThreatGrid(data, threats, usual?.mon?.id, if (outspeed) ({ threatSpeed(data, it) }) else null) { id ->
                    threats.firstOrNull { it.mon.id == id }?.let { battleSpecies(data, it.slot)?.id }?.let { actions.onForm(form.withFoe(it)) }
                }
                usual?.let { liveSetNote(data, usage, it.mon.id) }?.let { Text(it, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                usage?.let { BestSourceLine(it, selectedRegulation = data.regulation) }
            }
        }
    }
}
