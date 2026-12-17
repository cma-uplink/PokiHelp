package app.pokihelp.feature.teams.page

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.data.meta.ThreatSettings
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.tracker.widestDp

private const val ANSWER_RULE = "An answer beats it one on one. Tap a row for all moves."

/** Each foe with how many of the team beat it and the duel of the one that does best. A row opens Damage for that pair. [updating]: newer rows are on their way. */
@Composable
internal fun ThreatsTab(part: ThreatsPart, updating: Boolean, choices: FoeChoices = FoeChoices(), onOpen: (ThreatRow) -> Unit) = PixelCard {
    val t = MaterialTheme.pokiType
    var sheet by rememberSaveable { mutableStateOf(false) }
    // Where the list comes from, and a way to change it; a chosen team has no such list.
    (part.foes as? Foes.Top)?.header?.let { header ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(header, Modifier.weight(1f), style = t.body)
            PixelButton("Change", { sheet = true }, style = PixelButtonStyle.Secondary, icon = PixelIcons.settings, spokenText = "Change the threat list")
        }
        DashedDivider()
    }
    if (sheet) ThreatListSheet(choices.threats, choices.onThreatCount, choices.onThreatSource) { sheet = false }
    when {
        !part.hasTeam -> Text("Add Pokémon to see how your team handles them.", style = t.body)
        part.rows.isEmpty() -> Text("There is nobody to check against yet. Pick a team above.", style = t.body)
        else -> {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(if (part.safe) PixelIcons.check else PixelIcons.warn, null)
                Text(threatHeadline(part), Modifier.weight(1f).semantics { heading() }, style = t.cardTitle)
                UpdatingText(updating)
            }
            onlyAnswer(part)?.let { Text(it, style = t.body) }
            part.assumed.forEach { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(ANSWER_RULE, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            part.rows.forEach { row ->
                DashedDivider()
                Threat(row) { onOpen(row) }
            }
        }
    }
}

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
    return "${r.species.name}. ${threatLabel(r)}. Your best, ${b.species.name}: ${words(b.mine, b.mineHp, b.theirs, "no attack it can use")}. Its best: ${words(b.theirs, b.theirsHp, b.mine, "no attack")}." +
        b.needs?.let { " ${needsWords(it)}" }.orEmpty() + r.turnNote?.let { " Turn 1: $it." }.orEmpty()
}

/** Under a row whose win depends on it: "Only in Torkoal's Sun." */
private fun needsWords(needs: String) = "Only in $needs."

@Composable
private fun Threat(r: ThreatRow, onOpen: () -> Unit) {
    val (icon, tone) = when (r.level) {
        ThreatLevel.DANGER -> PixelIcons.warn to StatusTone.BAD
        ThreatLevel.WATCH -> PixelIcons.shield to StatusTone.WARN // one answer: thin cover, not "time"
        ThreatLevel.HANDLED -> PixelIcons.check to StatusTone.GOOD
    }
    val name: @Composable (Modifier) -> Unit = { Text(breakAfterHyphen(r.species.name), it.realName(r.species.name), style = MaterialTheme.pokiType.cardTitle) }
    val tag: @Composable () -> Unit = { StatusTag(r.level.label, icon, tone) }
    Column(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Open damage") { onOpen() }.clearAndSetSemantics { contentDescription = threatSpoken(r) },
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(r.species.spriteId, r.species.types.first(), Dense.listSprite, contentDescription = null)
            // One layout for every row of a window, so the tags line up.
            if (LocalNarrowWindow.current) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { name(Modifier); tag() }
            else { name(Modifier.weight(1f)); tag() }
            PixelIcon(PixelIcons.chevronRight, null)
        }
        val b = r.best
        HitLine("You", b.species.name, b.mine, b.mineHp, b.theirs, "no attack it can use")
        HitLine("Foe", null, b.theirs, b.theirsHp, b.mine, "no attack")
        b.needs?.let { Text(needsWords(it), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        r.turnNote?.let { Text("Turn 1: $it.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

private val WHO = listOf("You", "Foe")

/** "You  Garchomp, Earthquake    159–188%": who hits, with what, and the range in the value column. */
@Composable
private fun HitLine(who: String, user: String?, h: Hit?, hp: Int, other: Hit?, none: String) {
    val t = MaterialTheme.pokiType
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(who, Modifier.width(widestDp(WHO, t.body).dp), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false)
        Text(listOfNotNull(user, h?.move?.name ?: none, h?.let { hitNote(it, hp, other) }).joinToString(", "), Modifier.weight(1f), style = t.body)
        if (h != null) Text(wholeRange(h), style = t.table14, softWrap = false)
    }
}
