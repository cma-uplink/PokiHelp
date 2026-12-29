@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.pokihelp.feature.teams.share

import android.app.Activity
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.DialogTitle
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.qr.QrCode
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.copyText
import app.pokihelp.ui.LocalAppContainer
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private enum class ShareSheet { IMAGE, QR }

const val NEEDS_A_POKEMON = "Add a Pokémon first, then share the team."
const val SCANNER_UNAVAILABLE = "Scanning needs Google Play services, which isn't available here. Paste the team as text instead."
const val SCANNER_DOWNLOAD_FAILED = "Couldn't download the scanner. Check your connection and try again, or paste the team as text."
const val SCANNER_DOWNLOADING = "The scanner is still downloading. Try again in a minute."
/** What a copy says once it is on the clipboard. */
const val COPIED = "Copied"
const val SHARE_FAILED = "Couldn't share the picture. Try again."

/**
 * Hosts the picture's preview and the QR sheet for the team editor and hands [content] their openers, for the Share menu. They sit
 * outside [content], so an open one adds nothing to the editor's layout.
 */
@Composable
fun TeamEditorWithShare(team: Team, data: GameData, onMessage: (String) -> Unit, content: @Composable (onShareImage: () -> Unit, onShowQr: () -> Unit) -> Unit) {
    var sheet by rememberSaveable { mutableStateOf<ShareSheet?>(null) }
    fun open(s: ShareSheet) { if (team.slots.any { it.speciesId != null }) sheet = s else onMessage(NEEDS_A_POKEMON) }
    content({ open(ShareSheet.IMAGE) }, { open(ShareSheet.QR) })
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    when (sheet) {
        ShareSheet.IMAGE -> TeamPicture(team, data, onMessage) { sheet = null }
        ShareSheet.QR -> QrSheet(team, data, { code -> sheet = null; scope.launch { copyText(clipboard, team.name, code); onMessage(COPIED) } }) { sheet = null }
        null -> {}
    }
}

private fun teamTitle(team: Team) = team.name.trim().ifEmpty { "Untitled team" }

@Composable
private fun TeamPicture(team: Team, data: GameData, onMessage: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    val brains = remember(container, data) { container.brainHub.brains(data) }
    val names = remember(team, data) { cardMembers(team, data).joinToString(", ") { it.name } }
    CardShareSheet(
        "Team picture of ${teamTitle(team)}: $names", listOf(team, data, format),
        // The format setting hasn't loaded yet: one picture, not two.
        format?.let { f ->
            { dark ->
                // The grade the Summary shows; a brain that isn't there in time leaves it off, never the picture.
                val grade = withContext(Dispatchers.Default) {
                    withTimeoutOrNull(GRADE_WAIT_MS) { brains.first() }?.let { b -> try { cardGrade(b.score(team.slots) { ensureActive() }) } catch (e: CancellationException) { throw e } catch (e: Exception) { null } }
                }
                renderTeamCard(context, team, data, dark, cardSubLine(f, data.regulation, null), grade)
            }
        },
        teamTitle(team), "Share team picture", "team-card.png", onMessage, onDismiss,
    )
}

/** How long a picture waits for the team's scorer to be there. */
private const val GRADE_WAIT_MS = 5_000L

/** The picture in its preview (V7a), in dp. */
private val PREVIEW = DpSize(240.dp, 300.dp)

/**
 * A picture's preview: "Share picture", the picture drawn by [render] in the app's theme (a skeleton while it draws, or while [render] is null
 * because its inputs are still loading), a tap on it shows it as large as the screen allows, then Close and Share. [key] redraws it when its
 * inputs change; [description] is what TalkBack reads for the picture; [shareTitle] and [chooser] go to the phone's share sheet; [debugName] is
 * the debug build's copy. A failed share goes to [onMessage], or with none (a screen without a snackbar) shows as a note here.
 */
@Composable
internal fun CardShareSheet(
    description: String, key: Any?, render: (suspend (dark: Boolean) -> Bitmap)?, shareTitle: String, chooser: String,
    debugName: String, onMessage: ((String) -> Unit)?, onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var card by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var shareFailed by remember { mutableStateOf(false) }
    var large by rememberSaveable { mutableStateOf(false) }
    fun shareProblem() { if (onMessage != null) onMessage(SHARE_FAILED) else shareFailed = true }
    // The picture follows the app's theme.
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    LaunchedEffect(key, dark, render != null) {
        val draw = render ?: return@LaunchedEffect
        failed = false
        // renderCard turns out-of-memory into IllegalStateException, so every failure lands here.
        card = try { draw(dark) } catch (e: CancellationException) { throw e } catch (e: Exception) { failed = true; null }
        card?.let { b -> try { writeDebugCard(context, b, debugName) } catch (e: java.io.IOException) { /* a debug aid only: never fails the preview */ } }
    }
    val bmp = card
    PixelDialog(onDismiss, Modifier.semantics { paneTitle = SHARE_PICTURE }) {
        DialogTitle(SHARE_PICTURE, onDismiss)
        val frame = Modifier.align(Alignment.CenterHorizontally).size(PREVIEW)
        when {
            failed -> NoteRow("Couldn't make the picture. Close this and try again.")
            // Made smaller smoothly, so text stays readable; the shared file itself is pixel-exact.
            bmp != null -> Image(
                bmp.asImageBitmap(), description,
                frame.border(1.dp, MaterialTheme.colorScheme.outlineVariant).pixelClickable(onClickLabel = "Show it large", role = Role.Button) { large = true },
                contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium,
            )
            else -> SkeletonBlock(frame)
        }
        if (shareFailed) NoteRow(SHARE_FAILED)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton("Close", onDismiss, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
            PixelButton("Share", {
                val b = bmp ?: return@PixelButton
                shareFailed = false
                scope.launch {
                    try {
                        shareTeamCard(context, b, shareTitle, chooser)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) { // write failed, provider refused the file, or no app can take it
                        shareProblem()
                    } catch (e: OutOfMemoryError) {
                        shareProblem()
                    }
                }
            }, Modifier.weight(1f), enabled = bmp != null)
        }
    }
    if (large && bmp != null) LargePicture(bmp, description) { large = false }
}

private const val SHARE_PICTURE = "Share picture"

/** [bitmap] over the whole screen; a tap anywhere, the cross and Back close it. */
@Composable
internal fun LargePicture(bitmap: Bitmap, description: String, onClose: () -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).pixelClickable(onClickLabel = "Close", role = Role.Button, onClick = onClose)) {
            Image(
                bitmap.asImageBitmap(), description, Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium,
            )
            PixelIconButton(PixelIcons.close, "Close", onClose, Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing))
        }
    }
}

/** The code's size (V8): it is drawn in whole pixels a module, so at most this. */
private val QR_SIDE = 264.dp
const val QR_TOO_BIG = "Too big for a QR code"
const val QR_HINT = "Scan it with ${AppIdentity.APP_NAME}"

/** The team's QR code, or for a team too big for one its code to copy ([onCopyCode]). */
@Composable
internal fun QrSheet(team: Team, data: GameData, onCopyCode: (String) -> Unit, onDismiss: () -> Unit) {
    val code = remember(team, data) { encodeTeamCode(team, data) }
    val qr = remember(code) { runCatching { QrCode.encode(code) }.getOrNull() }
    PixelBottomSheet(onDismiss, title = shortTitle(teamTitle(team))) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (qr == null) {
                Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    StatusMark(StatusTone.WARN, tight = true)
                    Text(QR_TOO_BIG, style = MaterialTheme.pokiType.cardTitle)
                }
                PixelButton("Copy team code", { onCopyCode(code) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
            } else {
                FullBrightness()
                QrImage(qr, "QR code for ${teamTitle(team)}", Modifier.border(1.dp, MaterialTheme.colorScheme.outline), maxSide = QR_SIDE)
                Text(QR_HINT, Modifier.padding(bottom = Spacing.xs), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The screen at full brightness while this is shown, so a camera reads the code; the phone's own setting comes back after. */
@Composable
private fun FullBrightness() {
    val view = LocalView.current
    val activity = LocalActivity.current
    DisposableEffect(view, activity) {
        // A sheet is a window of its own, and the one on top decides.
        val window = generateSequence(view.parent) { it.parent }.filterIsInstance<DialogWindowProvider>().firstOrNull()?.window ?: (view.parent as? DialogWindowProvider)?.window ?: activity?.window
        val before = window?.attributes?.screenBrightness
        fun set(value: Float) { window?.run { attributes = attributes.apply { screenBrightness = value } } }
        set(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL)
        onDispose { if (before != null) set(before) }
    }
}

/** Whole device pixels per module, a 4-module white quiet zone, black modules: as crisp as the screen allows. */
@Composable
fun QrImage(qr: QrCode, description: String, modifier: Modifier = Modifier, maxSide: Dp = 420.dp) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val modules = qr.size + 8
        val maxPx = with(density) { minOf(maxWidth, maxSide).roundToPx() }
        val cell = (maxPx / modules).coerceAtLeast(1)
        val side = with(density) { (cell * modules).toDp() }
        Canvas(Modifier.size(side).semantics { contentDescription = description; role = Role.Image }) {
            drawRect(Color.White)
            val c = cell.toFloat()
            for (y in 0 until qr.size) {
                var x = 0
                while (x < qr.size) {
                    if (!qr[x, y]) { x++; continue }
                    val start = x
                    while (x < qr.size && qr[x, y]) x++
                    drawRect(Color.Black, Offset((start + 4) * c, (y + 4) * c), Size((x - start) * c, c))
                }
            }
        }
    }
}

/**
 * Opens the Play services code scanner (no camera permission). Whatever it reads goes into [incoming], the app-wide flow
 * shared texts use, so one preview handles Bitto codes, Showdown text and pokepast.es links, and the result survives
 * a rotation mid-scan. Problems starting the scanner come back through [onMessage].
 */
fun startTeamScan(activity: Activity, incoming: MutableStateFlow<String?>, onMessage: (String) -> Unit) {
    try {
        val api = GoogleApiAvailability.getInstance()
        val status = api.isGooglePlayServicesAvailable(activity)
        if (status != ConnectionResult.SUCCESS) {
            // Out of date or disabled: Play services' own dialog offers the fix. Missing for good: say so.
            if (api.isUserResolvableError(status)) api.getErrorDialog(activity, status, 0)?.show() else onMessage(SCANNER_UNAVAILABLE)
            return
        }
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        val scanner = GmsBarcodeScanning.getClient(activity, options)
        val installer = ModuleInstall.getClient(activity.applicationContext)
        // The scanner is a Play services module fetched on first use. Ask for it and say so, rather than starting a scan
        // that silently waits on the download, so the next tap works.
        fun download() {
            installer.installModules(ModuleInstallRequest.newBuilder().addApi(scanner).build())
                // No network or no space: say the scanner can't be fetched instead of "try again" forever.
                .addOnFailureListener(activity) { onMessage(SCANNER_DOWNLOAD_FAILED) }
            onMessage(SCANNER_DOWNLOADING)
        }
        // Every listener that can message is tied to the activity: dropped when it stops, so a gone activity is never kept alive or messaged.
        installer.areModulesAvailable(scanner)
            .addOnSuccessListener(activity) { r ->
                try {
                    if (!r.areModulesAvailable()) return@addOnSuccessListener download()
                    scanner.startScan()
                        // Not tied to the activity: the scanner is its own screen, so ours may stop or be recreated before the result.
                        .addOnSuccessListener { incoming.value = it.rawValue.orEmpty() }
                        .addOnFailureListener(activity) { e ->
                            if ((e as? MlKitException)?.errorCode == MlKitException.UNAVAILABLE) download() else onMessage(SCANNER_UNAVAILABLE)
                        }
                } catch (e: Exception) {
                    onMessage(SCANNER_UNAVAILABLE) // runs later than the try below, so it needs its own
                }
            }
            .addOnFailureListener(activity) { onMessage(SCANNER_UNAVAILABLE) }
    } catch (e: Exception) {
        onMessage(SCANNER_UNAVAILABLE) // never crash on a phone with odd or missing Play services
    }
}

/** An imported name can be thousands of letters long; it must not push the sheet's button off the screen. */
private fun shortTitle(name: String): String = if (name.length <= TITLE_MAX) name else name.take(TITLE_MAX - 1).trimEnd() + "…"
private const val TITLE_MAX = 60
