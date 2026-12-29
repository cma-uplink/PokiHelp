package app.pokihelp.feature.tracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.NumberBox
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSlider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.ShareRow
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.StepButton
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.components.drawnSize
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.abilityShares
import app.pokihelp.core.domain.pro.itemShares
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.megaTeamForm
import kotlinx.coroutines.delay

// One Pokémon of the battle: what it looks like now, its pop-up (HP, status, stages, every guess) and the sheet with its likely set.

/** Mega forms [speciesId] can take in this data (not upcoming ones). */
internal fun megaForms(data: GameData, speciesId: String): List<Species> = data.species.filter { it.isMega && !it.isUpcoming && megaTeamForm(data, it) == speciesId }

internal fun monNow(st: TrackerState, r: Ref): MonNow = (if (r.mine) st.read.mine else st.read.theirs)[r.index]

internal fun baseId(s: TrackerSession, r: Ref): String? = if (r.mine) s.slots.getOrNull(r.index)?.speciesId else s.oppPreview.getOrNull(r.index)

internal fun refName(data: GameData, s: TrackerSession, r: Ref): String = name(data, baseId(s, r))

/** My Mega form when this build holds its stone. */
private fun myMega(data: GameData, st: TrackerState, i: Int): Species? = battleSpecies(data, st.session.slots[i])?.takeIf { it.isMega }

/** The forms [r] can still Mega Evolve into: none once its side has used its Mega. */
internal fun megaChoices(data: GameData, st: TrackerState, r: Ref): List<Species> {
    if ((if (r.mine) st.read.mine else st.read.theirs).any { it.megaForm != null }) return emptyList()
    return if (r.mine) listOfNotNull(myMega(data, st, r.index)) else baseId(st.session, r)?.let { megaForms(data, it) }.orEmpty()
}

/** Its ability as far as it is known: mine as built, a Mega's own, theirs once it showed. */
private fun abilityNow(st: TrackerState, r: Ref, sp: Species): String? = when {
    sp.isMega -> abilityIds(sp).firstOrNull()
    r.mine -> st.session.slots[r.index].ability
    else -> st.read.facts[r.index].ability
}

/** The Pokémon as it looks now: its Mega form once it evolved. */
internal fun shownSpecies(data: GameData, st: TrackerState, r: Ref): Species? {
    val base = baseId(st.session, r)?.let(data.speciesById::get) ?: return null
    val form = monNow(st, r).megaForm ?: return base
    return (if (r.mine) myMega(data, st, r.index) else data.speciesById[form]) ?: base
}

/** One of theirs in team preview: its Mega form when a stone is all but sure, else the Pokémon itself. */
internal fun previewSpecies(data: GameData, speciesId: String, opp: OppRead?, facts: SeenFacts): Species? {
    val item = if (facts.itemKnown) facts.item else opp?.itemShares?.first()?.takeIf { it.p >= STONE_SURE }?.value
    return item?.let { i -> megaForms(data, speciesId).firstOrNull { it.megaItem == i } } ?: data.speciesById[speciesId]
}

/** Who is out, theirs first, by position. */
internal fun activeRefs(read: TrackerRead): List<Ref> = listOf(false, true).flatMap { mine ->
    (if (mine) read.mine else read.theirs).withIndex().filter { it.value.active }.sortedBy { it.value.position }.map { Ref(mine, it.index) }
}

/** Who can still come in on a side: mine of the four I brought, theirs those already seen first, then the rest of their six. */
internal fun benchRefs(st: TrackerState, mine: Boolean): List<Ref> {
    val s = st.session
    val read = st.read
    if (mine) return s.game.myBrought.filter { read.mine[it].position == null && !read.mine[it].fainted }.map { Ref(true, it) }
    return s.oppPreview.indices.filter { s.oppPreview[it] != null && read.theirs[it].position == null && !read.theirs[it].fainted }.sortedBy { it !in read.oppBrought }.map { Ref(false, it) }
}

@Composable
internal fun RefSprite(data: GameData, st: TrackerState, r: Ref, size: Dp) {
    val sp = shownSpecies(data, st, r)
    SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", size, shiny = r.mine && st.session.slots[r.index].shiny, contentDescription = null, peekable = false, tapRetries = false)
}

/** "HP", the slider and the exact number: a percent for theirs, my real HP for mine. [onType] and [onLeave]: the number while it is typed. */
@Composable
internal fun HpSliderRow(hp: Int, max: Int, percent: Boolean, who: String, onSlide: (Int) -> Unit, onType: (Int) -> Unit = onSlide, onLeave: () -> Unit = {}) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        val soft = MaterialTheme.colorScheme.onSurfaceVariant
        Text("HP", style = MaterialTheme.pokiType.body, color = soft)
        PixelSlider(hp, onSlide, max, "$who HP", if (percent) "$hp%" else "$hp of $max", Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            NumberBox(hp, max, onType, "$who HP, out of $max", onLeave = onLeave, suffix = if (percent) "%" else "")
            if (!percent) Text("/ $max", style = MaterialTheme.pokiType.numberDense, color = soft)
        }
    }

/** A tap on a Pokémon in the battle: what you change (HP, status, five stages), then every guess about it, or my real set. Closing it saves. */
@Composable
internal fun MonCard(data: GameData, st: TrackerState, r: Ref, calls: TrackerCalls, onDismiss: () -> Unit) {
    val sp = shownSpecies(data, st, r) ?: return
    val m = monNow(st, r)
    val who = displayName(sp)
    var status by rememberSaveable { mutableStateOf(false) }
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    PickerDialog(who, { calls.commitTyped(); onDismiss() }, titleLines = 2, maxShare = MON_CARD_SHARE) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            HpSliderRow(m.hp, m.maxHp, !r.mine, who, { calls.setHp(r, it) }, { calls.typeHp(r, it) }, calls::commitTyped)
            SelectRow("Status", if (m.status == Status.NONE) "None" else m.status.label, { status = true }, Modifier.padding(vertical = 4.dp))
            StageGrid(m, who) { stat, d -> calls.stepStage(r, stat, d) }
            listOfNotNull(statusNote(m.status), STAGE_NOTE.takeIf { m.def != 0 || m.spa != 0 || m.spd != 0 || (!r.mine && m.atk != 0) })
                .forEach { Text(it, Modifier.padding(bottom = 4.dp), style = MaterialTheme.pokiType.caption, color = soft) }
            PixelDivider()
            Column(Modifier.padding(top = 8.dp)) {
                if (r.mine) OwnSet(data, st.session.slots[r.index], m.itemGone) else GuessTable(data, st.opp?.get(r.index), st.read.facts[r.index], now = true, gone = m.itemGone, maybe = true)
            }
        }
    }
    if (status) ActionSheet("Status", buildList {
        add(choiceAction("None", m.status == Status.NONE, PixelIcons.cross) { calls.log(LoggedEvent.SetStatus(r, Status.NONE)) })
        statusChoices(sp.types, abilityNow(st, r, sp), m.status).forEach { s -> add(choiceAction(s.label, m.status == s, PixelIcons.status) { calls.log(LoggedEvent.SetStatus(r, s)) }) }
    }) { status = false }
}

/** Of the window's height: the card reaches from the top line to the log bar's last row, so its guesses are in view. */
private const val MON_CARD_SHARE = 0.89f

private const val STAGE_NOTE = "The live numbers count Speed stages and your own Attack stages. The others are only noted here."

/** The five stages, two in a line; one a line with large text. */
@Composable
private fun StageGrid(m: MonNow, who: String, onStep: (String, Int) -> Unit) = STAGES.chunked(if (isLargeText()) 1 else 2).forEach { line ->
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        line.forEach { (stat, label) -> StageStepper(label, m.stage(stat), who, Modifier.weight(1f)) { onStep(stat, it) } }
        if (line.size == 1 && !isLargeText()) Spacer(Modifier.weight(1f))
    }
}

@Composable
internal fun StageStepper(label: String, value: Int, who: String, modifier: Modifier = Modifier, onStep: (Int) -> Unit) =
    Row(modifier.heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 1, softWrap = false)
        StepButton(false, "$who $label stage down", { onStep(-1) }, Modifier.drawnSize(40.dp, 48.dp), enabled = value > -6)
        Text(if (value > 0) "+$value" else if (value < 0) "\u2212${-value}" else "0", Modifier.widthIn(min = 24.dp), style = MaterialTheme.pokiType.cardTitle, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
        StepButton(true, "$who $label stage up", { onStep(1) }, Modifier.drawnSize(40.dp, 48.dp), enabled = value < 6)
    }

/** A line of facts, 32dp: no percent, because it is known. [seen]: it showed itself in the battle. */
@Composable
private fun KnownRow(text: String, seen: Boolean = false) = Row(
    Modifier.fillMaxWidth().heightIn(min = 32.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    if (seen) StatusMark(StatusTone.GOOD)
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    if (seen) Text("Seen", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun OwnSet(data: GameData, slot: TeamSlot, gone: Boolean) {
    SectionLabel("Item")
    KnownRow((if (slot.item == null) "No item" else guessItemName(data, slot.item)) + if (gone) ", used" else "")
    slot.ability?.let { SectionLabel("Ability", Modifier.padding(top = 8.dp)); KnownRow(abilityName(data, it)) }
    val moves = slot.moves.filterNotNull()
    if (moves.isNotEmpty()) { SectionLabel("Moves", Modifier.padding(top = 8.dp)); moves.forEach { KnownRow(moveName(data, it)) } }
    SectionLabel("Nature and SP", Modifier.padding(top = 8.dp))
    KnownRow(spreadText(slot.nature, slot.sp))
}

/**
 * Every guess about one of theirs with its percent, seen facts first. [now]: Speed with the field and stages of this turn, else its plain
 * Speed. [maybe]: each section says "maybe" itself.
 */
@Composable
internal fun GuessTable(data: GameData, opp: OppRead?, facts: SeenFacts, now: Boolean, gone: Boolean = false, maybe: Boolean = false) {
    if (opp == null) { SkeletonRows(count = 4, sprite = false); return }
    var all by rememberSaveable { mutableStateOf(false) }
    val b = opp.belief
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val word: (@Composable () -> Unit)? = if (maybe) { { Text("maybe", style = MaterialTheme.pokiType.caption, color = soft) } } else null
    if (opp.misfit) HonestyNote(MISFIT_TEXT)
    if (b.noUsage) HonestyNote(NO_USAGE_TEXT)
    val items = shownShares(opp.itemShares, if (all) 8 else 2)
    val itemKnown = facts.itemKnown || gone
    SectionLabel("Item", trailing = word.takeIf { !itemKnown })
    if (itemKnown) KnownRow(if (!facts.itemKnown) "Item gone" else (if (facts.item == null) "No item" else guessItemName(data, facts.item)) + if (gone) ", used" else "", seen = facts.itemKnown)
    else items.forEach { ShareRow(guessItemName(data, it.value), it.p.toFloat(), pct(it.p)) }
    SectionLabel("Ability", Modifier.padding(top = 8.dp), trailing = word.takeIf { facts.ability == null })
    val abilities = opp.abilityShares.let { l -> if (all) l else l.filter { it.p >= 0.2 }.ifEmpty { l.take(1) } }
    if (facts.ability != null) KnownRow(abilityName(data, facts.ability), seen = true) else abilities.forEach { ShareRow(abilityName(data, it.value), it.p.toFloat(), pct(it.p)) }
    val moves = if (all) b.moves.filter { it.revealed || it.p >= 0.05 }.sortedWith(compareBy({ !it.revealed }, { -it.p })) else shownMoves(b)
    if (moves.isNotEmpty()) SectionLabel("Moves", Modifier.padding(top = 8.dp), trailing = word.takeIf { moves.any { !it.revealed } })
    moves.forEach { if (it.revealed) KnownRow(moveName(data, it.moveId), seen = true) else ShareRow(moveName(data, it.moveId), it.p.toFloat(), pct(it.p)) }
    val spreads = remember(b) { spreadShares(b) }
    SectionLabel("Nature and SP", Modifier.padding(top = 8.dp), trailing = word)
    spreads.take(if (all) 4 else 1).forEach { ShareRow(it.value, it.p.toFloat(), pct(it.p)) }
    val speed = if (now) opp.speedNow else opp.speedBase
    SectionLabel(if (now) "Speed now" else "Speed", Modifier.padding(top = 8.dp), trailing = word.takeIf { speed.min != speed.max })
    ShareRow(if (speed.min == speed.max) "${speed.min}" else "${speed.likely}, from ${speed.min} to ${speed.max}", speed.likelyP.toFloat(), pct(speed.likelyP))
    if (opp.hardToRead) HonestyNote(HARD_TO_READ_TEXT)
    if (!all) TextLink("All guesses", { all = true }, atEnd = false)
}

/** "Likely set": every guess about one of theirs in team preview, from its row. */
@Composable
internal fun GuessSheet(data: GameData, st: TrackerState, index: Int, usage: BestUsagePair?, onOpenPokemon: (String) -> Unit, onDismiss: () -> Unit) {
    val id = st.session.oppPreview.getOrNull(index) ?: return
    val sp = previewSpecies(data, id, st.opp?.get(index), st.read.facts[index]) ?: return
    PixelBottomSheet(onDismiss, title = "Likely set") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(sp.spriteId, sp.types.first(), 40.dp, contentDescription = null)
                Text(displayName(sp), Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
                Text("maybe", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            GuessTable(data, st.opp?.get(index), st.read.facts[index], now = false)
            SourceRow(usage, st.session.doubles, data.regulation)
            PixelButton("Open in the Dex", { onDismiss(); onOpenPokemon(id) }, Modifier.padding(top = 8.dp).fillMaxWidth(), style = PixelButtonStyle.Secondary)
        }
    }
}

/** The screen's one source line (spec 8.0): the shared compact row, or the Sample tag. */
@Composable
internal fun SourceRow(usage: BestUsagePair?, doubles: Boolean, appRegulation: String) {
    usage?.of(doubles)?.let { BestSourceLine(it, selectedRegulation = appRegulation) }
}

/** Said when there is no usage for the format. */
@Composable
internal fun NoUsageNote(usage: BestUsagePair?, doubles: Boolean) {
    // The file loads just after the app starts: only say there is none once it had time to.
    val waited by produceState(false) { delay(USAGE_WAIT_MS); value = true }
    noUsageNote(usage?.of(doubles), waited)?.let { HonestyNote(it) }
}

private const val USAGE_WAIT_MS = 3_000L

/** The widest of [texts] on one line, in dp. */
@Composable
internal fun widestDp(texts: List<String>, style: TextStyle): Float {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(texts, style, measurer, density) { (texts.maxOfOrNull { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width } ?: 0) / density.density }
}
