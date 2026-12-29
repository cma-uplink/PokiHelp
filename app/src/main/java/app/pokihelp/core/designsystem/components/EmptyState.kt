package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.isRoomyWindow
import app.pokihelp.core.designsystem.mascot.BubbleLine
import app.pokihelp.core.designsystem.mascot.LocalMascotSetting
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.MascotPlayer
import app.pokihelp.core.designsystem.mascot.MascotScreen
import app.pokihelp.core.designsystem.mascot.MascotSetting
import app.pokihelp.core.designsystem.mascot.rememberMascotState
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberOnline

/**
 * Handoff EmptyState: mascot pose + card-title title + body + one button, with no card of its own (Q20). The mascot plays its pose and answers taps like a corner spot
 * (the tip shows under the art), then rests on its pose with the 2dp bob and blink (still under reduced motion). Under the Off setting it keeps the bob and blink but
 * takes no taps; pro mode hides it. A null title or body draws no such line. [room] is kept free all round.
 */
@Composable
fun EmptyState(pose: BittoPose, title: String?, body: String?, modifier: Modifier = Modifier, room: Dp = Spacing.lg, action: (@Composable () -> Unit)? = null) =
    EmptyStateLayout(modifier.padding(room), { if (!LocalProMode.current) BittoArt(pose) }, title, body, action)

/**
 * Bitto for a load that failed (spec item 21): Searching while a retry is running, Offline when the phone has no network,
 * Error when it has one and the load still failed.
 */
fun loadProblemPose(online: Boolean, checking: Boolean): BittoPose = when {
    checking -> BittoPose.Searching
    !online -> BittoPose.Offline
    else -> BittoPose.Error
}

/** Spec §5: a stepped 2dp bob (a whole-pixel translation, so the layout never moves) and a blink at random gaps. Still under reduced motion. */
@Composable
private fun BittoArt(pose: BittoPose) {
    // On a narrow phone or with large text, the keyboard leaves too little room for the full size and the text.
    @OptIn(ExperimentalLayoutApi::class) val tight = !isRoomyWindow() && WindowInsets.isImeVisible
    val setting = LocalMascotSetting.current
    val off = setting == MascotSetting.OFF
    val state = rememberMascotState(MascotScreen.EMPTY)
    // One child of the spaced column, so the closed bubble adds no gap.
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        MascotPlayer(
            MascotCue(pose, null), state, if (tight) Dense.emptyArtTight else Dense.emptyArt,
            if (off) MascotSetting.QUIET else setting, rest = pose, taps = !off,
        )
        BubbleLine(state, alignEnd = false)
    }
}

/** The body stays a short block of even lines, not one long one. */
private val EMPTY_BODY_WIDTH = 280.dp

@Composable
private fun EmptyStateLayout(modifier: Modifier, art: @Composable () -> Unit, title: String?, body: String?, action: (@Composable () -> Unit)?) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        art()
        if (title != null) Text(title, Modifier.padding(top = Spacing.xs).semantics { heading() }, style = MaterialTheme.pokiType.title, textAlign = TextAlign.Center)
        if (body != null) Text(
            body, Modifier.padding(top = if (title == null) Spacing.sm else 0.dp).widthIn(max = EMPTY_BODY_WIDTH), style = MaterialTheme.pokiType.body.copy(lineBreak = LineBreak.Heading),
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        if (action != null) Box(Modifier.padding(top = Spacing.sm)) { action() }
    }
}

/** The three states of a page that could not load, with one plain "Try again" (or "Go to Home"): the design's Z2, Z3 and Z4. */
enum class LoadProblem(val pose: BittoPose, val title: String, val body: String, val action: String) {
    /** No network and nothing saved to show. */
    Offline(BittoPose.Offline, "No connection", "Connect to load data", "Try again"),
    /** A file or an answer is broken. */
    Unreadable(BittoPose.Error, "Data could not be read", "Your teams are safe", "Try again"),
    /** An old link, a deleted team, or a Pokémon that is not in the data. */
    NotFound(BittoPose.NoResults, "Not found", "This page is not in ${AppIdentity.APP_NAME}", "Go to Home"),
}

/** [busy]: a try is running, so the mascot searches and the button shows its dots. */
@Composable
fun LoadProblemState(problem: LoadProblem, onAction: () -> Unit, modifier: Modifier = Modifier, busy: Boolean = false) =
    EmptyState(if (busy) BittoPose.Searching else problem.pose, problem.title, problem.body, modifier) { PixelButton(problem.action, onAction, style = PixelButtonStyle.Secondary, loading = busy) }

/** Goes to the Home tab: provided by the app shell, for a page that has nothing to show. */
val LocalGoHome = staticCompositionLocalOf<() -> Unit> { {} }

/** A page whose Pokémon, team or other subject is not there (Z4), in the middle of the page. The shell's bar shows the app's name meanwhile; a page with a bar of its own puts it there itself. */
@Composable
fun NotFoundPage(modifier: Modifier = Modifier) {
    val bar = LocalTopBarTitle.current
    DisposableEffect(bar) {
        bar?.lost = true
        onDispose { bar?.lost = false }
    }
    // It scrolls where a low window or large text leaves too little room.
    BoxWithConstraints(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight), contentAlignment = Alignment.Center) { LoadProblemState(LoadProblem.NotFound, LocalGoHome.current) }
    }
}

/** One line under the top bar while there is no network and saved data is shown (Z2): "Offline" and how old the data is (null: not known). [divider] false: no line under it (Home). */
@Composable
fun OfflineLine(dataFrom: String?, modifier: Modifier = Modifier, divider: Boolean = true) = Column(modifier.fillMaxWidth()) {
    Row(Modifier.heightIn(min = 24.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelGlyph(Glyphs.watch, height = 11.dp, tint = statusInk(StatusTone.WARN))
        PixelText("Offline")
        if (dataFrom != null) Text("Data from $dataFrom", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (divider) PixelDivider()
}

/** The day of the saved live data the app shows ("26 Dec 2026"), else of the usage file; null when neither is there. Provided by the app shell. */
val LocalDataDate = compositionLocalOf<String?> { null }

/** [OfflineLine] for a page with live data: only while there is no network and saved data stands in. */
@Composable
fun SavedDataLine(modifier: Modifier = Modifier, day: String? = LocalDataDate.current, online: Boolean = rememberOnline()) {
    if (!online && day != null) OfflineLine(day, modifier)
}

/** Beside a list with nothing chosen yet (Z13): the mascot and one sentence, in the middle of the empty pane. */
@Composable
fun NothingSelected(text: String, modifier: Modifier = Modifier) = Column(
    modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
) {
    if (!LocalProMode.current) BittoArt(BittoPose.Idle)
    Text(text, Modifier.widthIn(max = 220.dp), style = MaterialTheme.pokiType.body.copy(lineBreak = LineBreak.Heading), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}
