package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.Hit
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.tracker.widestDp

private const val ANSWER_RULE = "An answer beats it one on one. Tap a row for all moves."

/** The foes in their groups, No answer, One answer, Handled, each row in its given order; a group with no rows is left out. */
internal fun threatGroups(rows: List<ThreatRow>): List<Pair<ThreatLevel, List<ThreatRow>>> =
    listOf(ThreatLevel.DANGER, ThreatLevel.WATCH, ThreatLevel.HANDLED).mapNotNull { level -> rows.filter { it.level == level }.takeIf { it.isNotEmpty() }?.let { level to it } }

/**
 * The headline, the Against control, then each foe under how many of the team answer it. A row opens Damage for that pair.
 * [updating]: newer rows are on their way.
 */
@Composable
internal fun ThreatsTab(part: ThreatsPart, updating: Boolean, against: @Composable () -> Unit, onOpen: (ThreatRow) -> Unit) {
    val t = MaterialTheme.pokiType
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
            ThreatsHero(part, updating)
            against()
            threatGroups(part.rows).forEach { (level, rows) -> ThreatGroup(level, rows, onOpen) }
        }
    }
}

@Composable
private fun ThreatsHero(part: ThreatsPart, updating: Boolean) {
    val t = MaterialTheme.pokiType
    PixelCard(
        kind = CardKind.Hero, band = bandFor(threatsHeadline(part, false).tone),
        contentPadding = PaddingValues(start = 18.dp, top = 10.dp, end = 12.dp, bottom = 10.dp), contentGap = 2.dp,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(threatHeadline(part), Modifier.weight(1f).semantics { heading() }, style = t.cardTitle)
            UpdatingText(updating)
        }
        onlyAnswer(part)?.let { Text(it, style = t.body) }
        part.assumed.forEach { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Text(ANSWER_RULE, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ThreatGroup(level: ThreatLevel, rows: List<ThreatRow>, onOpen: (ThreatRow) -> Unit) {
    val (icon, tone) = threatBadge(level)
    PixelCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), contentGap = 0.dp) {
        Row(Modifier.heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(level.label, icon, tone)
            Text("${rows.size} Pokémon", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        rows.forEachIndexed { i, row ->
            if (i > 0) PixelDivider()
            Threat(row) { onOpen(row) }
        }
    }
}

private fun threatBadge(level: ThreatLevel) = when (level) {
    ThreatLevel.DANGER -> PixelIcons.warn to StatusTone.BAD
    ThreatLevel.WATCH -> PixelIcons.shield to StatusTone.WARN // one answer: thin cover, not "time"
    ThreatLevel.HANDLED -> PixelIcons.check to StatusTone.GOOD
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
    return "${displayName(r.species)}. ${threatLabel(r)}. Your best, ${displayName(b.species)}: ${words(b.mine, b.mineHp, b.theirs, "no attack it can use")}. Its best: ${words(b.theirs, b.theirsHp, b.mine, "no attack")}." +
        b.needs?.let { " ${needsWords(it)}" }.orEmpty() + r.turnNote?.let { " Turn 1: $it." }.orEmpty()
}

/** Under a row whose win depends on it: "Only in Torkoal's Sun." */
private fun needsWords(needs: String) = "Only in $needs."

@Composable
private fun Threat(r: ThreatRow, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Open damage") { onOpen() }.padding(vertical = 8.dp)
            .clearAndSetSemantics { contentDescription = threatSpoken(r) },
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top,
    ) {
        SpriteSlot(r.species.spriteId, r.species.types.first(), Dense.listSprite, contentDescription = null) // a threat is never shiny
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(breakAfterHyphen(displayName(r.species)), Modifier.weight(1f).realName(displayName(r.species)), style = t.body.copy(fontWeight = FontWeight.SemiBold))
                if (r.level == ThreatLevel.HANDLED) Text("${r.answers} answers", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PixelIcon(PixelIcons.chevronRight, null)
            }
            val b = r.best
            HitLine("You", displayName(b.species), b.mine, b.mineHp, b.theirs, "no attack it can use")
            HitLine("Foe", null, b.theirs, b.theirsHp, b.mine, "no attack")
            b.needs?.let { Text(needsWords(it), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            r.turnNote?.let { Text("Turn 1: $it.", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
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
        if (h != null) Text(wholeRange(h), style = t.numberDense, softWrap = false)
    }
}
