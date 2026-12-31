package app.pokihelp.feature.regulation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.meta.RegulationFile
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LinkedSource
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelVerticalDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.ranked.OneLineText
import java.time.LocalDate

/** The "?" of the list. */
internal val RegulationHelp = HelpTopic(
    "Regulation",
    listOf(
        "A regulation is the list of Pokémon and items you may use in ranked battles.",
        "The days left show only when the end date is known.",
        "Your teams says whether every saved team is allowed in it. Tap a team that needs a change to open it.",
        "Tap a regulation for what it added and removed, and for all its legal Pokémon.",
    ),
)

/** The "?" of one regulation. */
internal val RegulationDetailHelp = HelpTopic(
    "One regulation",
    listOf(
        "Added and Removed compare it with the regulation before it.",
        "Legal Pokémon lists everything you may use in it. The current one starts with the most used today; for any other the list has no usage, because today's belongs to another list.",
        "Tap a Pokémon to open its page.",
    ),
)

/** The current regulation: its days, its rules in one line, then every regulation there was. [regulation] is the data's own ("Reg M-D"). */
@Composable
fun RegulationScreen(
    regulation: String, rules: Rules, file: RegulationFile?, onOpen: (String) -> Unit, modifier: Modifier = Modifier, today: LocalDate = remember { LocalDate.now() },
    teams: List<TeamUnder> = emptyList(), onOpenTeam: (String) -> Unit = {},
) {
    val t = MaterialTheme.pokiType
    val reg = remember(file, regulation, today) { file?.regulations?.firstOrNull { it.name == regulation } ?: file?.let { currentRegulation(it, today) } }
    val rows = remember(file, today) { file?.let { regulationRows(it, today) }.orEmpty() }
    HelpInTopBar(RegulationHelp)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.xs, bottom = Spacing.lg)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).semantics(mergeDescendants = true) { heading() }, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(regulationName(regulation), Modifier.weight(1f), style = t.title)
            if (reg == null || rows.any { it.id == reg.id && it.current }) StatusBadge("Current", StatusTone.GOOD)
        }
        RegulationDays(reg?.start, reg?.end, today, Modifier.padding(bottom = Rhythm.block))
        PixelDivider()
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            RuleValue("${rules.level}", "Level", Modifier.weight(1f))
            PixelVerticalDivider(Modifier.fillMaxHeight())
            RuleValue("${rules.maxSpPerStat}", "SP per stat", Modifier.weight(1f))
            PixelVerticalDivider(Modifier.fillMaxHeight())
            RuleValue("${rules.maxSpTotal}", "SP total", Modifier.weight(1f))
        }
        PixelDivider()
        if (teams.isNotEmpty()) YourTeams(teams, onOpenTeam)
        if (file != null) {
            SectionLabel("All regulations", Modifier.padding(top = Rhythm.block))
            rows.forEachIndexed { i, r ->
                RegulationLine(r) { onOpen(r.id) }
                if (i < rows.lastIndex) PixelDivider()
            }
            val source = "${file.source} · updated ${regulationDay(file.generatedAt)}"
            LinkedSource(source, source, file.sourceUrl.ifEmpty { null }, "Open the source", Modifier.padding(top = Rhythm.block))
        }
    }
}

/** Whether the saved teams are allowed: one line, then a row for each that needs a change. */
@Composable
private fun YourTeams(teams: List<TeamUnder>, onOpen: (String) -> Unit) = Column {
    val changed = teams.filter { it.out.isNotEmpty() }
    SectionLabel("Your teams", Modifier.padding(top = Rhythm.block))
    if (changed.isEmpty()) Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        StatusMark(StatusTone.GOOD)
        Text(teamsUnderText(teams).orEmpty(), style = MaterialTheme.pokiType.body)
    }
    changed.forEachIndexed { i, team ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).pixelClickable(role = Role.Button, onClickLabel = "Open team") { onOpen(team.id) }
                .semantics(mergeDescendants = true) {}.padding(top = 7.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusMark(StatusTone.WARN)
            Column(Modifier.weight(1f)) {
                OneLineText(team.name, style = MaterialTheme.pokiType.cardTitle)
                Text("Not allowed: ${team.out.joinToString()}", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (i < changed.lastIndex) PixelDivider()
    }
}

/** The dates with the days that are left, and how much of the time is over; without an end date there is nothing to count to, so no bar. */
@Composable
internal fun RegulationDays(start: String?, end: String?, today: LocalDate, modifier: Modifier = Modifier, bar: Boolean = true) = Column(modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val progress = remember(start, end, today) { regulationProgress(start, end, today) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(regulationDates(start, end), Modifier.weight(1f), style = t.body, color = soft)
        if (progress != null) Text(daysLeftText(progress.daysLeft), style = t.cardTitle)
        else if (end == null) Text("End date not announced", Modifier.weight(1f), style = t.body, color = soft, textAlign = TextAlign.End)
    }
    if (progress != null && bar) PixelProgressBar(progress.fraction, Modifier.padding(top = Spacing.sm).clearAndSetSemantics {})
}

/** One rule: its number over its words. */
@Composable
private fun RuleValue(value: String, words: String, modifier: Modifier) = Column(
    modifier.padding(vertical = Spacing.sm).clearAndSetSemantics { contentDescription = "$words $value" }, horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(value, style = MaterialTheme.pokiType.numberMid)
    Text(words, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun RegulationLine(r: RegRow, onClick: () -> Unit) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val name = regulationName(r.name)
    val state = if (r.current) "current" else if (r.upcoming) "not started" else "ended"
    val spoken = listOfNotNull("$name, $state", "${r.dates}, ${r.legalCount} legal", changeLine(r.added, r.removed)).joinToString(". ")
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).pixelClickable(role = Role.Button, onClickLabel = "Open regulation", onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick("Open regulation") { onClick(); true } }.padding(top = 7.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            OneLineText(name, style = MaterialTheme.pokiType.cardTitle)
            OneLineText(r.dates, style = MaterialTheme.pokiType.caption, color = soft)
        }
        if (r.current) StatusBadge("Current", StatusTone.GOOD)
        else Text(if (r.upcoming) "Not started" else "Ended", style = MaterialTheme.pokiType.caption, color = soft)
        PixelGlyph(Glyphs.chevronRight, tint = soft)
    }
}

@Preview(showBackground = true) @Composable private fun RegLight() =
    PokiHelpTheme(darkTheme = false) { Surface { RegulationScreen("Reg M-D", Rules(50, 32, 66), null, {}) } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun RegDark() =
    PokiHelpTheme(darkTheme = true) { Surface { RegulationScreen("Reg M-D", Rules(50, 32, 66), null, {}) } }
