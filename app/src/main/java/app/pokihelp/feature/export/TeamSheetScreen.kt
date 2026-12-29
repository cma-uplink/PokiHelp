package app.pokihelp.feature.export

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.calc.SwitchRow
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.feature.teams.share.LargePicture
import app.pokihelp.feature.teams.share.SHARE_FAILED
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.feature.teams.share.shareTeamCard
import app.pokihelp.ui.LocalAppContainer
import java.io.OutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Gates the team sheet (P10) and its entry points. PT9 sets it to true in its last commit. */
const val SHEET_READY = true

private const val PLAYER_MAX_CHARS = 40
const val SAVE_FAILED = "Couldn't save the file."

/** Everything a sheet is made from; a sheet is current only while its inputs equal the screen's. */
private data class SheetInputs(
    val team: Team, val dataVersion: Long, val doubles: Boolean, val usage: BestUsage?, val brain: TeamBrain?, val full: Boolean, val cheat: Boolean, val player: String,
)

/** A laid-out sheet: what Save PDF, Save image and Share image use, with a picture of every page. [fonts] belong to this sheet alone (paints aren't thread-safe). */
private class SheetDoc(val inputs: SheetInputs, val teamName: String, val pages: List<SheetPage>, val fonts: SheetFonts, val pictures: List<Bitmap>) {
    fun recycle() = pictures.forEach { it.recycle() }
}

/** How long a save that arrives before the sheet is rebuilt (after a rotation or process death) waits for it. */
private const val SHEET_WAIT_MS = 15_000L

/** Builds the sheet for [inputs]; [check] throws when the build is no longer wanted. */
private fun buildDoc(data: GameData, inputs: SheetInputs, check: () -> Unit): SheetDoc {
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
    val content = with(inputs) { sheetContent(team, data, doubles, usage, brain, full, cheat, player, date, check) }
    check()
    val fonts = SheetFonts()
    val pages = sheetPages(content, fonts.measure)
    val pictures = mutableListOf<Bitmap>()
    try {
        for (p in pages) { check(); pictures += renderSheetBitmap(p, fonts) }
        return SheetDoc(inputs, content.teamName, pages, fonts, pictures)
    } catch (e: Throwable) {
        pictures.forEach { it.recycle() }
        throw e
    }
}

/** What the screen shows of a sheet; [pictures] empty while it is being made. */
internal data class SheetView(
    val title: String, val names: String, val full: Boolean, val cheat: Boolean, val player: String, val pictures: List<Bitmap>,
    val failed: Boolean = false, val sample: Boolean = false, val hasThreats: Boolean = true,
)

internal val TEAM_SHEET_HELP = HelpTopic(
    "Team sheet",
    listOf(
        "Open sheet: species, item, ability and moves, what a foe may see. Full sheet adds nature, SP and stats.",
        "The name is printed on the sheet only. It stays on the phone and isn't saved with the team.",
        "The cheat sheet has your game plan, your best hits, theirs on you and the speed order against the most used Pokémon, and room for notes.",
        "The marks: ✓ you win, = even, ▲ they win.",
        "Image makes a picture of page 1.",
    ),
)

/** P10, route TEAM_SHEET: a printable team list (open or full) with optional cheat sheet pages, as PDF or PNG. */
@Composable
fun TeamSheetScreen(data: GameData, teamId: String) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val teams by container.teams.teams.collectAsStateWithLifecycle(null)
    val pending by container.teamSaver.pending.collectAsStateWithLifecycle()
    val format by container.preferences.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    // Live sets once the top 20 are held, else the Smogon file; opening the sheet asks for them.
    val usage = rememberBestUsage(data, format == BattleFormat.DOUBLES, SPEED_THREATS, fetch = true)
    val brains = remember(container, data) { container.brainHub.brains(data) }
    val brain by brains.collectAsStateWithLifecycle(null)
    var full by rememberSaveable { mutableStateOf(false) }
    var cheat by rememberSaveable { mutableStateOf(true) }
    var player by rememberSaveable { mutableStateOf("") } // printed only, never saved
    var imageMenu by rememberSaveable { mutableStateOf(false) }
    var doc by remember { mutableStateOf<SheetDoc?>(null) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var barHeight by remember { mutableIntStateOf(0) } // the pinned bar's measured height, so the page never hides under it
    val snackbar = remember { SnackbarHostState() }
    val team = teams?.teams?.firstOrNull { it.id == teamId }?.let { pending[teamId] ?: it }
    val doubles = format == BattleFormat.DOUBLES
    val inputs = team?.takeIf { t -> t.slots.any { it.speciesId != null } }?.let { SheetInputs(it, data.dataVersion, doubles, usage, brain.takeIf { cheat }, full, cheat, player) }
    val currentInputs by rememberUpdatedState(inputs)
    // Save and Image only act on the sheet made from what the screen shows now, never one still being redrawn.
    val ready = inputs != null && doc?.inputs == inputs && !busy

    LaunchedEffect(inputs) {
        val want = inputs ?: return@LaunchedEffect
        delay(250) // typing a name re-renders once, after a pause
        failed = false
        doc = try {
            withContext(Dispatchers.Default) { buildDoc(data, want) { ensureActive() } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) { // renderSheetBitmap turns out-of-memory into IllegalStateException
            failed = true
            null
        } catch (e: OutOfMemoryError) {
            failed = true
            null
        }
    }
    // A replaced sheet frees its bitmaps, unless a save or share is still reading it (then the GC takes it).
    DisposableEffect(doc) {
        val d = doc
        onDispose { if (d != null && !busy) d.recycle() }
    }

    /** The current sheet, waiting for a rebuild still in progress; null when it failed or took too long. */
    suspend fun currentDoc(): SheetDoc? = withTimeoutOrNull(SHEET_WAIT_MS) {
        snapshotFlow { doc?.takeIf { it.inputs == currentInputs } to failed }.first { (d, f) -> d != null || f }.first
    }

    fun save(uri: Uri?, ext: String, write: (SheetDoc, OutputStream) -> Boolean) {
        if (uri == null) return // the picker was cancelled: nothing happens
        scope.launch {
            busy = true
            val d = currentDoc()
            val ok = d != null && withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { write(d, it) } ?: false
                } catch (e: Exception) {
                    false
                } catch (e: OutOfMemoryError) {
                    false
                }
            }
            // The picker already made the file: a failed or partial write must not leave a broken one behind.
            if (!ok) withContext(Dispatchers.IO) { runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) } }
            busy = false
            snackbar.showResult(if (!ok) SAVE_FAILED else if (ext == "pdf") "Team sheet saved" else "Image saved", if (ok) ResultKind.Success else ResultKind.Failure)
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { save(it, "pdf", writePdf) }
    val pngLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { save(it, "png", writePng) }
    fun pick(block: () -> Unit) = try { block() } catch (e: ActivityNotFoundException) { scope.launch { snackbar.showResult("This phone has no file picker.", ResultKind.Failure) } }

    HelpInTopBar(TEAM_SHEET_HELP)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when {
            teams == null -> SkeletonRows(Modifier.padding(screenPadding()), count = 4)
            team == null -> EmptyState(BittoPose.Error, "Team not found", "It may have been deleted.", Modifier.fillMaxWidth().padding(screenPadding()))
            inputs == null ->
                EmptyState(BittoPose.NoTeams, "No Pokémon yet", "Add a Pokémon to this team, then make its sheet.", Modifier.fillMaxWidth().padding(screenPadding()))
            else -> {
                val names = remember(team, data) { sheetMembers(team, data, full = false).joinToString(", ") { it.name } }
                TeamSheetContent(
                    SheetView(doc?.teamName ?: team.name, names, full, cheat, player, doc?.pictures.orEmpty(), failed, cheat && isSampleUsage(usage), usage?.format != null),
                    { full = it }, { cheat = it }, { player = it.take(PLAYER_MAX_CHARS) }, with(LocalDensity.current) { barHeight.toDp() },
                )
            }
        }
        val barDp = if (inputs != null) with(LocalDensity.current) { barHeight.toDp() } else 0.dp // no bar, no offset
        if (inputs != null) SheetBar(
            ready, { doc?.let { d -> pick { pdfLauncher.launch(sheetFileName(d.teamName, "pdf")) } } }, { imageMenu = true },
            Modifier.align(Alignment.BottomCenter).onSizeChanged { barHeight = it.height },
        )
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = barDp))
    }

    if (imageMenu) ActionSheet("Image of page 1", listOf(
        SheetAction("Save image", PixelIcons.download) { doc?.let { d -> pick { pngLauncher.launch(sheetFileName(d.teamName, "png")) } } },
        SheetAction("Share image", ShareIcons.share) {
            scope.launch {
                busy = true
                try {
                    val d = currentDoc()
                    if (d == null) snackbar.showResult(SHARE_FAILED, ResultKind.Failure)
                    else shareTeamCard(context, d.pictures[0], d.teamName) // the share card's provider and cache/shared/ folder
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) { // write failed, provider refused the file, or no app can take it
                    snackbar.showResult(SHARE_FAILED, ResultKind.Failure)
                } catch (e: OutOfMemoryError) {
                    snackbar.showResult(SHARE_FAILED, ResultKind.Failure)
                } finally {
                    busy = false
                }
            }
        },
    )) { imageMenu = false }
}

private val writePdf: (SheetDoc, OutputStream) -> Boolean = { d, out -> writeSheetPdf(out, d.pages, d.fonts); true }
private val writePng: (SheetDoc, OutputStream) -> Boolean = { d, out -> d.pictures[0].compress(Bitmap.CompressFormat.PNG, 100, out) }

/** "Save PDF" and "Image", pinned over the bottom of the page. */
@Composable
internal fun SheetBar(ready: Boolean, onPdf: () -> Unit, onImage: () -> Unit, modifier: Modifier = Modifier) = BottomActionBar(modifier) {
    PixelButton("Save PDF", onPdf, Modifier.weight(1.5f), enabled = ready)
    PixelButton("Image", onImage, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = ready, spokenText = "Image of page 1")
}

/** V10: the choices, then every page small; a tap on one shows it over the whole screen. [barHeight]: what the pinned bar covers. */
@Composable
internal fun TeamSheetContent(v: SheetView, onFull: (Boolean) -> Unit, onCheat: (Boolean) -> Unit, onPlayer: (String) -> Unit, barHeight: Dp) {
    val c = MaterialTheme.colorScheme
    var large by rememberSaveable { mutableStateOf<Int?>(null) }
    Column(
        Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = screenPadding()).padding(top = Spacing.xs, bottom = barHeight + Spacing.sm),
    ) {
        SegmentedControl(listOf("Open sheet", "Full sheet"), if (v.full) 1 else 0, { onFull(it == 1) })
        PixelTextField(v.player, onPlayer, "Name on the sheet", modifier = Modifier.padding(top = Spacing.sm))
        SwitchRow("Add cheat sheet page", null, v.cheat, strong = true, onChange = onCheat)
        if (v.cheat) {
            if (v.sample) SampleTag(label = SAMPLE_LABEL) // sample usage, even when the meta teams are real
            if (!v.hasThreats) HonestyNote("No meta data yet, so the speed order lists your team only.")
        }
        PixelDivider()
        if (v.failed) NoteRow("Couldn't make the sheet. Go back and try again.")
        else Column(Modifier.fillMaxWidth().padding(top = Spacing.md), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val slots = v.pictures.size.takeIf { it > 0 } ?: if (!v.cheat) 1 else if (v.hasThreats) 3 else 2
            for (row in (0 until slots).chunked(2)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally)) {
                for (i in row) {
                    val page = Modifier.weight(1f, fill = false).widthIn(max = PAGE_MAX_WIDTH).fillMaxWidth().aspectRatio(SheetSpec.W / SheetSpec.H)
                    val picture = v.pictures.getOrNull(i)
                    if (picture == null) SkeletonBlock(page)
                    // The paper stays white in dark too: it shows what comes out of the printer.
                    else Image(
                        picture.asImageBitmap(), if (i == 0) "Page 1, the team sheet for ${v.title}: ${v.names}" else "Page ${i + 1}, the cheat sheet",
                        page.background(Color.White).border(1.dp, c.outline).pixelClickable(onClickLabel = "Show large", role = Role.Button) { large = i },
                        contentScale = ContentScale.Fit, filterQuality = FilterQuality.High,
                    )
                }
                if (row.size == 1 && slots > 1) Spacer(Modifier.weight(1f, fill = false).widthIn(max = PAGE_MAX_WIDTH).fillMaxWidth())
            }
            if (v.pictures.isNotEmpty()) Text(if (slots == 1) "1 page, A4" else "$slots pages, A4", style = MaterialTheme.pokiType.caption, color = c.onSurfaceVariant)
        }
    }
    large?.let { i -> v.pictures.getOrNull(i)?.let { LargePicture(it, "Page ${i + 1}") { large = null } } }
}

/** A page's width on a wide screen; a phone gives two of them half the screen each. */
private val PAGE_MAX_WIDTH = 240.dp
