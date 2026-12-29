package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.toggleFeedback
import app.pokihelp.core.domain.brain.LEARN_DAYS
import app.pokihelp.core.domain.brain.LEARN_MIN_GAMES
import app.pokihelp.core.domain.brain.LEARN_MIN_SEEN
import app.pokihelp.core.domain.brain.learnableGames
import app.pokihelp.core.domain.brain.learnedShown
import app.pokihelp.core.domain.displayName
import app.pokihelp.ui.LocalAppContainer
import java.util.Locale
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

/** The switch and what it does now: [games] counted so far, and the scored foes that count more, by name, the highest factor first. */
data class LearnState(val on: Boolean, val games: Int, val foes: List<Pair<String, Double>> = emptyList(), val unreadable: Boolean = false)

/** How many foes the closed line names; the rest are behind its arrow. */
internal const val LEARN_NAMED = 1

internal val LEARN_HELP = HelpTopic(
    "Learn from my games",
    listOf(
        "The Pokémon you lose to more often than usual count more in every score and suggestion, up to 2×.",
        "It reads your match log: this format, the last $LEARN_DAYS days, games where you noted the other team.",
        "It starts after $LEARN_MIN_GAMES such games, for Pokémon you met in $LEARN_MIN_SEEN or more.",
        "Hard ones outside your Top N are checked too, at most three.",
    ),
    "You lose half your games but 5 of 5 to Sneasler: Sneasler counts 1.5×.",
)

/** The line under the switch; null while it is off. */
internal fun learnLine(s: LearnState): String? = when {
    !s.on -> null
    s.unreadable -> "Your match log couldn't be read"
    s.games < LEARN_MIN_GAMES -> "Learns after $LEARN_MIN_GAMES logged games (${s.games} so far)"
    s.foes.isEmpty() -> "No Pokémon counts more after ${s.games} games"
    else -> s.foes.first().let { (name, f) -> "Your games: $name counts ${timesText(f)}" }
}

/** A state for previews and screenshot tests, which have no app container. */
internal val LocalLearnState = staticCompositionLocalOf<LearnState?> { null }

/** "Learn from my games" beside every Top N choice, bound to Preferences.learnFromGames: a change gives every open screen a new brain. */
@Composable
internal fun LearnRow(help: Boolean = true) {
    LocalLearnState.current?.let { given -> LearnRowBody(given, help) {}; return }
    if (LocalInspectionMode.current) return // previews and screenshot tests have no app container
    val container = LocalAppContainer.current
    val state by remember(container) {
        flow {
            val data = container.repository.data.filterNotNull().first()
            emitAll(combine(container.preferences.learnFromGames, container.matches.state, container.preferences.format, container.brainHub.brains(data)) { on, log, format, brain ->
                LearnState(
                    on, learnableGames(log.matches, format, System.currentTimeMillis()).size,
                    brain.context.learnedShown().map { (id, f) -> displayName(data, id) to f }, log.error,
                )
            }.distinctUntilChanged())
        }
    }.collectAsStateWithLifecycle(null)
    state?.let { s -> LearnRowBody(s, help) { on -> container.appScope.launch { container.preferences.setLearnFromGames(on) } } }
}

/**
 * "Learn from my games" and its switch, then [learnLine] ([LEARN_NAMED] foe; an arrow opens the others, one row each). [help]: the "?"
 * beside the name, in the Top N choice; the Summary has none.
 */
@Composable
internal fun LearnRowBody(s: LearnState, help: Boolean = true, startOpen: Boolean = false, onChange: (Boolean) -> Unit) {
    val fire = rememberFeedback()
    var all by rememberSaveable { mutableStateOf(startOpen) }
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (help) HelpButton(LEARN_HELP, boxed = false)
            Row(
                Modifier.weight(1f).drawnHeight(44.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)).heightIn(min = 48.dp).toggleable(s.on, role = Role.Switch) { fire(toggleFeedback(it)); onChange(it) },
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(LEARN_HELP.title, Modifier.weight(1f), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                PixelSwitch(s.on, null)
            }
        }
        val line = learnLine(s) ?: return@Column
        val rest = if (s.games >= LEARN_MIN_GAMES && !s.unreadable) s.foes.drop(LEARN_NAMED) else emptyList()
        Row(
            Modifier.fillMaxWidth().closeUnderSwitch().then(
                if (rest.isEmpty()) Modifier else Modifier.semantics(mergeDescendants = true) { stateDescription = if (all) "Open" else "Closed" }
                    .pixelClickable(role = Role.Button, onClickLabel = if (all) "Show fewer" else "Show all") { all = !all },
            ).padding(top = LINE_ABOVE, bottom = LINE_BELOW),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(line, Modifier.weight(1f), style = t.caption, color = soft)
            if (rest.isNotEmpty()) PixelGlyph(if (all) Glyphs.chevronUp else Glyphs.chevronDown, tint = soft)
        }
        if (all) rest.forEach { (name, f) ->
            Row(Modifier.fillMaxWidth().offset(y = (-2).dp).heightIn(min = 28.dp).padding(start = Spacing.xl), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f), style = t.body)
                Text(timesText(f), style = t.numberDense, color = MaterialTheme.pokiColors.value)
            }
        }
    }
}

/** The empty part of the line's 48dp target over and under its words. */
private val LINE_ABOVE = 6.dp
private val LINE_BELOW = 26.dp

/** The line under the switch: its words start 6dp into the switch's row and end 8dp over what follows; its target reaches further down. */
private fun Modifier.closeUnderSwitch(): Modifier = layout { m, k ->
    val p = m.measure(k)
    val up = 6.dp.roundToPx()
    layout(p.width, (p.height - LINE_ABOVE.roundToPx() - LINE_BELOW.roundToPx() + 8.dp.roundToPx() - up).coerceAtLeast(0)) { p.placeRelative(0, -up - LINE_ABOVE.roundToPx()) }
}

private fun timesText(f: Double): String = String.format(Locale.ROOT, "%.1f", f) + "×"
