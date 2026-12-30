package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.pokiType
import kotlin.math.hypot

/**
 * What a "?" button explains: a [title], up to five [marks] with their meaning, about three plain [lines], and one worked [example] (blank: none, for a section's note
 * that has nothing to work through) or a real row as example ([exampleRow]). Each track defines its topics next to its screen, e.g.
 * `HelpTopic("Compare", listOf("Pin a calc as A.", "Change anything: that is B.", "Rows show what differs."), "Life Orb → Choice Band: +9% damage.")`.
 * [lesson]: the guide's lesson about this page, offered at the end of the sheet ([LocalShowLesson]).
 */
data class HelpTopic(val title: String, val lines: List<String>, val example: String = "", val marks: List<HelpMark> = emptyList(), val exampleRow: (@Composable () -> Unit)? = null, val lesson: String? = null)

/** Starts a lesson of the guide by its id; provided by the app shell, null in previews. */
val LocalShowLesson = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** One line of a help sheet with the [mark] it explains, drawn as it looks on the page, at its left. */
class HelpMark(val text: String, val mark: @Composable () -> Unit)

/** Several topics on one screen become one: the first topic's lines under its title (the sheet's), then each later topic's title and lines, in the order given; null when there are none. */
fun mergeHelp(topics: List<HelpTopic>): HelpTopic? = when (topics.size) {
    0 -> null
    1 -> topics[0]
    else -> HelpTopic(
        topics[0].title, topics[0].lines + topics.drop(1).flatMap { listOf(it.title) + it.lines }, topics.map { it.example }.filter { it.isNotBlank() }.joinToString("\n"),
        topics.flatMap { it.marks }, topics.firstNotNullOfOrNull { it.exampleRow }, topics.firstNotNullOfOrNull { it.lesson },
    )
}

/** What a screen's "?" in the top bar explains. The app shell provides it; screens add their topics with [HelpInTopBar]. */
class TopBarHelp {
    internal val topics = mutableStateListOf<Pair<Int, HelpTopic>>()
    /** Sorted by each topic's order key (stable), so the sections never depend on which screen part recomposed first. */
    val current: HelpTopic? get() = mergeHelp(topics.sortedBy { it.first }.map { it.second })
}

val LocalTopBarHelp = staticCompositionLocalOf<TopBarHelp?> { null }

/** Puts [topic] behind the top bar's "?" while this screen is shown (a screen with several topics calls it once for each, with [order] rising from the top section to the bottom one). */
@Composable
fun HelpInTopBar(topic: HelpTopic, order: Int = 0) {
    val bar = LocalTopBarHelp.current
    DisposableEffect(bar, topic, order) {
        val entry = order to topic
        bar?.topics?.add(entry)
        onDispose { bar?.topics?.remove(entry) }
    }
}

/** What a screen's More in the top bar says aloud and does. */
data class MoreAction(val spoken: String, val onOpen: () -> Unit)

/** The top bar's More: set by the screen that shows it (Teams), read by the shell. */
class TopBarMore {
    var current: MoreAction? by mutableStateOf(null)
        internal set
}

val LocalTopBarMore = staticCompositionLocalOf<TopBarMore?> { null }

/** Puts [action] behind the top bar's More while this screen is shown. */
@Composable
fun MoreInTopBar(action: MoreAction) {
    val bar = LocalTopBarMore.current
    DisposableEffect(bar, action) {
        bar?.current = action
        onDispose { if (bar?.current === action) bar.current = null }
    }
}

/** A sub-screen's title when it changes with the screen's own state ("Build a team" becomes "Build around a Pokémon"): set by that screen, read by the shell. */
class TopBarTitle {
    var current: String? by mutableStateOf(null)
        internal set
    /** The page has nothing to show ([NotFoundPage]): the bar says the app's name, whatever the page is called. */
    var lost: Boolean by mutableStateOf(false)
        internal set
}

val LocalTopBarTitle = staticCompositionLocalOf<TopBarTitle?> { null }

/** Puts [title] in the top bar while this screen is shown; the shell reads it only for the route that set it. */
@Composable
fun TitleInTopBar(title: String) {
    val bar = LocalTopBarTitle.current
    DisposableEffect(bar, title) {
        bar?.current = title
        onDispose { if (bar?.current == title) bar.current = null }
    }
}

/** A control at the end of a sub-screen's top bar (My Pokémon's gold "Add", the damage line's zoom): set by that screen, drawn by the shell. */
class TopBarEnd {
    var current: (@Composable () -> Unit)? by mutableStateOf(null)
        internal set
}

val LocalTopBarEnd = staticCompositionLocalOf<TopBarEnd?> { null }

/** Puts [content] at the end of the top bar while this is shown. */
@Composable
fun EndOfTopBar(content: @Composable () -> Unit) {
    val bar = LocalTopBarEnd.current
    val latest by rememberUpdatedState(content)
    DisposableEffect(bar) {
        val mine: @Composable () -> Unit = { latest() }
        bar?.current = mine
        onDispose { if (bar?.current === mine) bar.current = null }
    }
}

/** Puts [note] at the end of the top bar while this screen is shown ("3 of 10" beside a quiz's title). */
@Composable
fun NoteInTopBar(note: String) = EndOfTopBar {
    Text(note, Modifier.padding(end = Spacing.lg), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The top bar's "?": no tile, a 48dp target; opens the same sheet as [HelpButton]. */
@Composable
internal fun TopBarHelpAction(topic: HelpTopic, modifier: Modifier = Modifier) = HelpButton(topic, modifier.tourSpot(TourSpot.Help), boxed = false)

/**
 * The "?" with no tile: the HD glyph in a 48dp target, read as [spoken]. For a "?" that opens a sheet of its own (Vs the meta's
 * "How to read this"); a plain [HelpTopic] uses [HelpButton] with `boxed = false`.
 */
@Composable
fun HelpQuestion(spoken: String, onClick: () -> Unit, modifier: Modifier = Modifier) = Box(
    modifier.size(48.dp).pixelClickable(role = Role.Button, onClickLabel = "Open help", onClick = onClick).semantics { contentDescription = spoken },
    contentAlignment = Alignment.Center,
) { BarGlyph(HelpGlyph.question) }

/**
 * A 48dp "?" with the HD glyph, read as "Help: <title>", that opens a small [PixelBottomSheet] with the [topic]'s title, lines
 * and example. [boxed] (the gallery's form) draws it as a [PixelIconButton] tile. Where it may go (F6, as of the compact look):
 * a screen's help sits in the top bar ([HelpInTopBar]), and a page section's label may hold a "?" in its trailing
 * ([SectionLabel], `boxed = false`: no tile) for help about that section only. Never a tile on a card.
 */
@Composable
fun HelpButton(topic: HelpTopic, modifier: Modifier = Modifier, boxed: Boolean = true) {
    var open by rememberSaveable { mutableStateOf(false) }
    if (boxed) PixelIconButton(HelpGlyph.question, "Help: ${topic.title}", { open = true }, modifier)
    else HelpQuestion("Help: ${topic.title}", { open = true }, modifier)
    if (open) HelpSheet(topic) { open = false }
}

@Composable
internal fun HelpSheet(topic: HelpTopic, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = topic.title) {
    val show = LocalShowLesson.current
    HelpSheetBody(topic, Modifier.verticalScroll(rememberScrollState()), topic.lesson?.takeIf { show != null }?.let { id -> { onDismiss(); show?.invoke(id) } })
}

/** The sheet's content under its title: each line in its own row over a divider, the marks first, then the example and the way to its lesson. */
@Composable
internal fun HelpSheetBody(topic: HelpTopic, modifier: Modifier = Modifier, onLesson: (() -> Unit)? = null) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    @Composable
    fun Line(text: String, mark: (@Composable () -> Unit)?) {
        Row(Modifier.fillMaxWidth().heightIn(min = 39.dp).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (mark != null) Box(Modifier.width(HELP_MARK_COLUMN), contentAlignment = Alignment.CenterStart) { ProvideTextStyle(t.cardTitle) { mark() } }
            Text(text, Modifier.weight(1f), style = t.body, color = soft)
        }
        PixelDivider()
    }
    Column(modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        topic.marks.forEach { Line(it.text, it.mark) }
        topic.lines.forEach { Line(it, null) }
        if (topic.example.isNotBlank() || topic.exampleRow != null) {
            SectionLabel("Example", Modifier.padding(top = 12.dp))
            topic.exampleRow?.invoke()
            if (topic.example.isNotBlank()) Text(topic.example, style = t.body)
        }
        if (onLesson != null) PixelButton("Show me how", onLesson, Modifier.fillMaxWidth().padding(top = 12.dp), style = PixelButtonStyle.Secondary, spokenText = "Show me how, opens the guide")
    }
}

/** The marks' column at the left of a help sheet's lines. */
private val HELP_MARK_COLUMN = 76.dp

/** The HD "?" utility glyph: single colour on the 32 grid (tinted by the button), 4px strokes. */
internal object HelpGlyph {
    val question: ImageVector by lazy {
        // 20x28: a hook (a ring missing its lower-left quarter) curling into a stem, then a dot.
        val rows = PixelArt.shape(20, 28) { x, y ->
            val d = hypot(x - 9.5, y - 9.0)
            val hook = d in 5.4..9.6 && !(x < 9.5 && y > 9.0) && !(x >= 9.5 && y > 15.0 && x > 13)
            val stem = x in 8..11 && y in 14..20
            val dot = x in 8..11 && y in 24..27
            hook || stem || dot
        }
        PixelArt.icon("help-hd", rows, PixelArt.ICON_GRID)
    }
}
