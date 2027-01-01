package app.pokihelp.feature.builder

import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.midTitle
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.builder.BuilderChoice
import app.pokihelp.core.domain.builder.BuilderPick
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.AccentToggle
import app.pokihelp.feature.teams.brainui.EngineGain
import app.pokihelp.feature.teams.brainui.EngineLinkRow
import app.pokihelp.feature.teams.brainui.MarkedLine
import app.pokihelp.feature.teams.brainui.buildSummary
import app.pokihelp.feature.teams.megaTypesByItem

/** Why a pick is not for this player. [DISLIKE] counts for this team from now on, the others for this search. */
enum class NotForMe(val label: String, val detail: String) {
    DISLIKE("I don't like it", "Never suggested for this team again"),
    NOT_OWNED("I don't own it", "Only your own Pokémon from now on"),
    WRONG_STYLE("It is the wrong style", "Left out of this search"),
}

internal const val BEST_PICK = "Best pick"
internal const val ALSO_GOOD = "Also good"
internal const val OWN_CHOICE = "Pick any Pokémon by hand"
internal const val COMPARED = "Compared with the best pick"
internal const val NOT_FOR_ME = "Not for me"
internal const val NO_PICK = "No Pokémon helps here within what may change."

/** "The better choice when it rains": the engine's words, with or without the opening. */
internal fun betterWhenLine(words: String): String =
    BETTER_WHEN + words.trim().let { w -> if (w.startsWith(BETTER_WHEN, ignoreCase = true)) w.drop(BETTER_WHEN.length) else w }.removeSuffix(".")

private const val BETTER_WHEN = "The better choice when "

/** The name a pick battles under: its Mega when it holds the stone. */
internal fun slotName(data: GameData, slot: TeamSlot?): String = slot?.let { s -> battleSpecies(data, s)?.let(::displayName) ?: s.speciesId } ?: "Empty place"

/**
 * The three-part choice for one place, never one answer: the best pick with all its reasons, the other good ones, each with its own way to
 * help, and the player's own Pokémon. A tap on an alternative opens its reasons and how it compares with the best pick. "Not for me" asks
 * why; the caller takes the pick away and gives the next one. It does not scroll by itself.
 */
@Composable
fun ChoiceCards(
    choice: BuilderChoice, data: GameData, onAdd: (BuilderPick) -> Unit, onNotForMe: (BuilderPick, NotForMe) -> Unit, onOwn: () -> Unit, slots: List<TeamSlot> = emptyList(),
) = Column(Modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    var asking by remember(choice) { mutableStateOf<BuilderPick?>(null) }
    if (choice.title.isNotBlank()) Text(choice.title, Modifier.padding(bottom = Spacing.sm).semantics { heading() }, style = t.midTitle)
    // Nobody should find out after "Add" who had to go.
    choice.best?.place?.takeIf { slots.getOrNull(it)?.speciesId != null }?.let {
        Text(placeLine(it, slots, data), Modifier.padding(bottom = Spacing.sm), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    choice.alreadyFine?.let { MarkedLine(it, StatusTone.GOOD, Modifier.padding(bottom = Spacing.sm)) }
    val best = choice.best
    if (best != null) {
        SectionLabel(BEST_PICK)
        PickCard(best, data, best = true, onAdd = { onAdd(best) }, onNotForMe = { asking = best })
        PixelDivider()
    } else if (choice.alreadyFine == null) MarkedLine(NO_PICK, StatusTone.WARN, Modifier.padding(bottom = Spacing.sm))
    if (choice.alsoGood.isNotEmpty()) {
        var all by rememberSaveable(choice.title) { mutableStateOf(false) }
        SectionLabel(ALSO_GOOD, Modifier.padding(top = 12.dp))
        val rest = choice.alsoGood.size - BuilderChoice.SHOWN
        Column(Modifier.tourSpot(TourSpot.BuilderAlso)) {
            (if (all) choice.alsoGood else choice.alsoGood.take(BuilderChoice.SHOWN)).forEach { p ->
                PickCard(p, data, best = false, onAdd = { onAdd(p) }, onNotForMe = { asking = p })
                PixelDivider()
            }
        }
        if (rest > 0) {
            EngineLinkRow(if (all) "Show fewer" else "Show $rest more", null, { all = !all }, open = all)
            PixelDivider()
        }
    }
    choice.shortBecause?.let { Text(it, Modifier.padding(vertical = Spacing.sm), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    EngineLinkRow(OWN_CHOICE, "See how it fits before you add it", onOwn, Modifier.tourSpot(TourSpot.BuilderOwn))
    asking?.let { p ->
        val icons = listOf(PixelIcons.close, Glyphs.ban.icon, PixelIcons.swap)
        ActionSheet(
            "Why not ${slotName(data, p.set)}?",
            NotForMe.entries.mapIndexed { i, why -> SheetAction(why.label, icons[i], why.detail) { onNotForMe(p, why) } },
        ) { asking = null }
    }
}

/**
 * Whether the points a pick adds say something: only on a full team. Before that they mostly measure that a place is filled, and an alternative
 * could show more than the best pick.
 */
internal fun gainCounts(slots: List<TeamSlot>): Boolean = slots.size == TEAM_SIZE && slots.all { it.speciesId != null }

/** One pick: picture, name with what it does to the score, how it helps, Add. The best pick stands open; an alternative opens with a tap on its words. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickCard(p: BuilderPick, data: GameData, best: Boolean, onAdd: () -> Unit, onNotForMe: () -> Unit) {
    val form = battleSpecies(data, p.set) ?: return
    val t = MaterialTheme.pokiType
    val name = displayName(form)
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    var opened by rememberSaveable(p.speciesId, p.place) { mutableStateOf(false) }
    val open = best || opened
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.tourSpot(TourSpot.BuilderBest.takeIf { best }).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.weight(1f).heightIn(min = 56.dp).then(
                    if (best) Modifier.semantics(mergeDescendants = true) {}
                    else Modifier.semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
                        .pixelClickable(role = Role.Button, onClickLabel = if (open) "Show less" else "Show why") { opened = !opened },
                ).padding(vertical = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(16.dp), // the item stands 8dp out of the picture
            ) {
                SpriteSlot(form.spriteId, form.types.first(), Sprites.row, contentDescription = null, itemId = p.set.item, itemMegaTypes = p.set.item?.let(megaTypes::get))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.realName(name), style = t.cardTitle)
                        if (gainCounts(p.slots)) EngineGain(p.gain)
                        if (p.owned) MiniTag("Owned", dense = true)
                    }
                    Text(p.kind.label, style = t.label)
                    if (!open) (p.betterWhen?.let(::betterWhenLine) ?: p.good.firstOrNull()?.text)?.let {
                        Text(it, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (isLargeText()) PixelIconButton(PixelIcons.plus, "Add $name", onAdd, Modifier.padding(top = Spacing.xs))
            else PixelButton(
                "Add", onAdd, Modifier.offset(y = 2.dp), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.plus,
                maxLines = 1, spokenText = "Add $name", tight = true, pad = 12.dp,
            )
        }
        if (open) Column(Modifier.fillMaxWidth().padding(bottom = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (!best) p.betterWhen?.let { MarkedLine(betterWhenLine(it), StatusTone.GOOD) }
            Column(Modifier.tourSpot(TourSpot.BuilderWhy.takeIf { best }), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                // The top reasons first; the rest behind a tap. What speaks against it always shows.
                var more by rememberSaveable(p.speciesId, p.place) { mutableStateOf(false) }
                val rest = p.good.size - LINES_SHOWN
                BothSides(if (more || rest <= 0) p.good else p.good.take(LINES_SHOWN), p.catches)
                if (rest > 0) AccentToggle(if (more) "Show less" else "+$rest more", more, if (rest == 1) "1 more reason" else "$rest more reasons") { more = !more }
            }
            if (!best && (p.betterAt.isNotEmpty() || p.worseAt.isNotEmpty())) {
                Text(COMPARED, Modifier.padding(top = Spacing.xs).semantics { heading() }, style = t.cardTitle)
                p.betterAt.forEach { MarkedLine("Better: $it", StatusTone.GOOD) }
                p.worseAt.forEach { MarkedLine("Worse: $it", StatusTone.BAD) }
            }
            Text(buildSummary(p.set, data), Modifier.padding(top = 2.dp), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PixelButton(NOT_FOR_ME, onNotForMe, Modifier.tourSpot(TourSpot.BuilderNotForMe.takeIf { best }), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1, spokenText = "$name is not for me")
        }
    }
}

/** What speaks for it (✓) over what speaks against it (▲): always both, so nothing is hidden. */
@Composable
internal fun ColumnScope.BothSides(good: List<Reason>, catches: List<Reason>) {
    good.forEach { MarkedLine(it.text, if (it.tone == Tone.INFO) StatusTone.NEUTRAL else StatusTone.GOOD) }
    catches.forEach { MarkedLine(it.text, StatusTone.BAD) }
}
