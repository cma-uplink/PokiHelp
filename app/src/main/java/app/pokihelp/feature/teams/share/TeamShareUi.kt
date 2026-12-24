@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.pokihelp.feature.teams.share

import android.app.Activity
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.qr.QrCode
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.ui.LocalAppContainer
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

private enum class ShareSheet { IMAGE, QR }

const val NEEDS_A_POKEMON = "Add a Pokémon first, then share the team."
const val SCANNER_UNAVAILABLE = "Scanning needs Google Play services, which isn't available here. Paste the team as text instead."
const val SCANNER_DOWNLOAD_FAILED = "Couldn't download the scanner. Check your connection and try again, or paste the team as text."
const val SCANNER_DOWNLOADING = "The scanner is still downloading. Try again in a minute."
const val SHARE_FAILED = "Couldn't share the picture. Try again."

/**
 * Hosts the image and QR sheets for the team editor and hands [content] their openers, for the Share menu. The sheets sit
 * outside [content], so an open one adds nothing to the editor's layout.
 */
@Composable
fun TeamEditorWithShare(team: Team, data: GameData, onMessage: (String) -> Unit, content: @Composable (onShareImage: () -> Unit, onShowQr: () -> Unit) -> Unit) {
    var sheet by rememberSaveable { mutableStateOf<ShareSheet?>(null) }
    fun open(s: ShareSheet) { if (team.slots.any { it.speciesId != null }) sheet = s else onMessage(NEEDS_A_POKEMON) }
    content({ open(ShareSheet.IMAGE) }, { open(ShareSheet.QR) })
    when (sheet) {
        ShareSheet.IMAGE -> CardPreviewSheet(team, data, onMessage) { sheet = null }
        ShareSheet.QR -> QrSheet(team, data) { sheet = null }
        null -> {}
    }
}

private fun teamTitle(team: Team) = team.name.trim().ifEmpty { "Untitled team" }

@Composable
private fun SheetTitle(text: String) = Text(text, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)

@Composable
private fun CardPreviewSheet(team: Team, data: GameData, onMessage: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var card by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    // The card follows the app's theme, and its sub-line shows the battle format, the regulation and today's date.
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val format by LocalAppContainer.current.preferences.format.collectAsStateWithLifecycle(null)
    val subLine = format?.let { cardSubLine(it, data.regulation, LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))) }
    LaunchedEffect(team, data, dark, subLine) {
        if (subLine == null) return@LaunchedEffect // the format setting hasn't loaded yet: one render, not two
        failed = false
        // renderTeamCard turns out-of-memory into IllegalStateException, so every failure lands here.
        card = try { renderTeamCard(context, team, data, dark, subLine) } catch (e: CancellationException) { throw e } catch (e: Exception) { failed = true; null }
        card?.let { b -> try { writeDebugCard(context, b) } catch (e: java.io.IOException) { /* a debug aid only: never fails the sheet */ } }
    }
    PixelBottomSheet(onDismiss) {
        // A weight inside the scrolling column measured the picture at zero height, so it is capped by the sheet's own height
        // instead (as the QR sheet does), leaving room for the buttons below it.
        BoxWithConstraints {
            val cardMax = maxHeight * 0.6f
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SheetTitle("Share as image")
                val bmp = card
                val names = remember(team, data) { cardMembers(team, data).joinToString(", ") { it.name } }
                when {
                    failed -> NoteRow("Couldn't make the picture. Close this and try again.")
                    // Downscaled to fit the sheet (smoothly, so text stays readable); the shared file itself is pixel-exact.
                    bmp != null -> Image(
                        bmp.asImageBitmap(), "Team picture of ${teamTitle(team)}: $names",
                        Modifier.fillMaxWidth().heightIn(max = cardMax), contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium,
                    )
                    else -> SkeletonBlock(Modifier.align(Alignment.CenterHorizontally).heightIn(max = cardMax).aspectRatio(0.58f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixelButton("Share", {
                        val b = bmp ?: return@PixelButton
                        scope.launch {
                            try {
                                shareTeamCard(context, b, teamTitle(team))
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) { // write failed, provider refused the file, or no app can take it
                                onMessage(SHARE_FAILED)
                            } catch (e: OutOfMemoryError) {
                                onMessage(SHARE_FAILED)
                            }
                        }
                    }, Modifier.weight(1f), enabled = bmp != null, icon = ShareIcons.image)
                    PixelButton("Close", onDismiss, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
                }
            }
        }
    }
}

@Composable
private fun QrSheet(team: Team, data: GameData, onDismiss: () -> Unit) {
    val qr = remember(team, data) { runCatching { QrCode.encode(encodeTeamCode(team, data)) }.getOrNull() }
    PixelBottomSheet(onDismiss) {
        // The sheet's own height bounds the code (landscape), and the column scrolls so Close is always reachable.
        BoxWithConstraints {
            val qrMax = minOf(maxWidth - 32.dp, maxHeight * 0.6f, 420.dp)
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SheetTitle(teamTitle(team))
                if (qr == null) NoteRow("This team is too big for a QR code. Copy it as Showdown text instead.")
                else {
                    Text("Scan it in ${AppIdentity.APP_NAME}: Teams, then Scan QR.", style = MaterialTheme.pokiType.body)
                    QrImage(qr, "QR code for ${teamTitle(team)}", Modifier.fillMaxWidth(), maxSide = qrMax)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        PixelIcon(PixelIcons.info, "Tip", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Turn your screen brightness up if it won't scan.", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
                    }
                }
                PixelButton("Close", onDismiss, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
            }
        }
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
