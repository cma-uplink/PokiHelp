package app.pokihelp.feature.export

import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import android.provider.DocumentsContract
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import app.pokihelp.feature.teams.share.SHARE_FAILED
import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import app.pokihelp.core.designsystem.components.BottomActionBar
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.sprites.SpriteStore
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.pro.prep.MassCalcs
import app.pokihelp.feature.calc.SwitchRow
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.PixelTextBox
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.feature.teams.share.shareTeamCard
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Gates the team sheet (P10) and its entry points. PT9 sets it to true in its last commit. */
const val SHEET_READY = true

private const val PLAYER_MAX_CHARS = 40
const val SAVE_FAILED = "Couldn't save the file."

/** Everything a sheet is made from; a sheet is current only while its inputs equal the screen's. */
private data class SheetInputs(
    val team: Team, val dataVersion: Long, val doubles: Boolean, val usage: BestUsage?, val full: Boolean, val cheat: Boolean, val player: String,
)

/** A laid-out sheet: what Save PDF, Save image and Share image use. [fonts] belong to this sheet alone (paints aren't thread-safe). */
private class SheetDoc(
    val inputs: SheetInputs, val teamName: String, val pages: List<SheetPage>, val fonts: SheetFonts, val sprites: Map<String, SpriteArt>, val preview: Bitmap,
) {
    fun recycle() { preview.recycle(); recycleSprites(sprites) }
}

/** How long a save that arrives before the sheet is rebuilt (after a rotation or process death) waits for it. */
private const val SHEET_WAIT_MS = 15_000L

/** Builds the sheet for [inputs]; [check] throws when the build is no longer wanted. */
private fun buildDoc(context: Context, store: SpriteStore, data: GameData, inputs: SheetInputs, check: () -> Unit): SheetDoc {
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
    val content = with(inputs) { sheetContent(team, data, doubles, usage, MassCalcs.create(), full, cheat, player, date) }
    check()
    val fonts = SheetFonts(context)
    val pages = sheetPages(content, fonts.measure)
    check()
    val sprites = loadSheetSprites(
        store, content.members.map { it.spriteId },
        inputs.team.slots.filter { it.shiny }.mapNotNull { s -> s.speciesId?.let(data.speciesById::get)?.spriteId }.toSet(),
    )
    try {
        check()
        return SheetDoc(inputs, content.teamName, pages, fonts, sprites, renderSheetBitmap(pages[0], fonts, sprites))
    } catch (e: Throwable) {
        recycleSprites(sprites)
        throw e
    }
}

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
    val inputs = team?.takeIf { t -> t.slots.any { it.speciesId != null } }?.let { SheetInputs(it, data.dataVersion, doubles, usage, full, cheat, player) }
    val currentInputs by rememberUpdatedState(inputs)
    // Save and Image only act on the sheet made from what the screen shows now, never one still being redrawn.
    val ready = inputs != null && doc?.inputs == inputs && !busy

    LaunchedEffect(inputs) {
        val want = inputs ?: return@LaunchedEffect
        delay(250) // typing a name re-renders once, after a pause
        failed = false
        doc = try {
            withContext(Dispatchers.Default) { buildDoc(context, container.spriteStore, data, want) { ensureActive() } }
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

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when {
            teams == null -> SkeletonRows(Modifier.padding(screenPadding()), count = 4)
            team == null -> EmptyState(BittoPose.Error, "Team not found", "It may have been deleted.", Modifier.fillMaxWidth().padding(screenPadding()))
            inputs == null ->
                EmptyState(BittoPose.NoTeams, "No Pokémon yet", "Add a Pokémon to this team, then make its sheet.", Modifier.fillMaxWidth().padding(screenPadding()))
            else -> Column(
                Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = screenPadding()).padding(top = Spacing.md, bottom = with(LocalDensity.current) { barHeight.toDp() } + Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(LocalDenseTokens.current.cardGap),
            ) {
                SheetOptions(full, { full = it }, cheat, { cheat = it }, player, { player = it.take(PLAYER_MAX_CHARS) }, isSampleUsage(usage), hasThreats = usage?.format != null)
                Preview(doc, failed, team, data, cheat)
            }
        }
        val barDp = if (inputs != null) with(LocalDensity.current) { barHeight.toDp() } else 0.dp // no bar, no offset
        if (inputs != null) BottomActionBar(Modifier.align(Alignment.BottomCenter).onSizeChanged { barHeight = it.height }) {
            PixelButton("Save PDF", { doc?.let { d -> pick { pdfLauncher.launch(sheetFileName(d.teamName, "pdf")) } } }, Modifier.weight(1f), enabled = ready, icon = PixelIcons.download)
            PixelButton("Image", { imageMenu = true }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = ready, icon = ShareIcons.image, spokenText = "Image of page 1")
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = barDp))
    }

    if (imageMenu) ActionSheet("Image of page 1", listOf(
        SheetAction("Save image", PixelIcons.download, "Save page 1 as a PNG file.") { doc?.let { d -> pick { pngLauncher.launch(sheetFileName(d.teamName, "png")) } } },
        SheetAction("Share image", ShareIcons.share, "Send page 1 to another app.") {
            scope.launch {
                busy = true
                try {
                    val d = currentDoc()
                    if (d == null) snackbar.showResult(SHARE_FAILED, ResultKind.Failure)
                    else shareTeamCard(context, d.preview, d.teamName) // the share card's provider and cache/shared/ folder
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

private val writePdf: (SheetDoc, OutputStream) -> Boolean = { d, out -> writeSheetPdf(out, d.pages, d.fonts, d.sprites); true }
private val writePng: (SheetDoc, OutputStream) -> Boolean = { d, out -> d.preview.compress(Bitmap.CompressFormat.PNG, 100, out) }

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun SheetOptions(
    full: Boolean, onFull: (Boolean) -> Unit, cheat: Boolean, onCheat: (Boolean) -> Unit, player: String, onPlayer: (String) -> Unit, sample: Boolean, hasThreats: Boolean,
) = Column(verticalArrangement = Arrangement.spacedBy(LocalDenseTokens.current.cardGap)) {
    SegmentedControl(listOf("Open sheet", "Full sheet"), if (full) 1 else 0, { onFull(it == 1) })
    Body(if (full) "Adds nature and Stat Points to each Pokémon." else "Species, item, ability and moves: what an open team sheet shows.")
    SwitchRow("Add cheat sheet page", "Speed tiers and key calcs against the most used Pokémon.", cheat, onChange = onCheat)
    if (cheat) {
        if (sample) SampleTag(label = SAMPLE_LABEL) // sample usage, even when the meta teams are real
        if (!hasThreats) HonestyNote("No meta data yet, so the speed tiers list your team only.")
        val calc = MassCalcs.create()
        if (isStubCalc(calc)) HonestyNote(calcNote(calc))
    }
    PixelTextBox(player, onPlayer, "Name on sheet", "Name on sheet (optional)")
    Body("Printed on the sheet only. It isn't saved.")
}

@Composable
private fun Preview(doc: SheetDoc?, failed: Boolean, team: Team, data: GameData, cheat: Boolean) = Column(
    Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm),
) {
    val c = MaterialTheme.colorScheme
    val page = Modifier.widthIn(max = 560.dp).fillMaxWidth().aspectRatio(SheetSpec.W / SheetSpec.H)
    when {
        failed -> NoteRow("Couldn't make the sheet. Go back and try again.")
        doc != null -> {
            val names = remember(team, data) { sheetMembers(team, data, full = false).joinToString(", ") { it.name } }
            // Downscaled to the screen smoothly so small print stays readable; the saved files are drawn exactly.
            Image(
                doc.preview.asImageBitmap(), "Preview of page 1, the team sheet for ${doc.teamName}: $names",
                // The paper stays white in dark too: it shows what comes out of the printer.
                page.background(Color.White).border(1.dp, c.outline), contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium,
            )
        }
        else -> SkeletonBlock(page)
    }
    if (cheat) Body("The cheat sheet pages come after this one in the PDF.")
}
