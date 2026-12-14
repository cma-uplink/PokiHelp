@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.pokihelp.feature.teams.share

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.qr.QrCode
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.parseShowdownTeam
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

private enum class ShareSheet { IMAGE, QR }

const val NEEDS_A_POKEMON = "Add a Pokémon first, then share the team."
const val SCANNER_UNAVAILABLE = "Scanning needs Google Play services, which isn't available here. Paste the team as text instead."
const val NOT_A_TEAM = "That QR code isn't a team."
const val SCANNER_DOWNLOADING = "The scanner is still downloading. Try again in a minute."

/** "Share as image" and "Show QR" for the team editor; each opens its own sheet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamShareButtons(team: Team, data: GameData, onMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    var sheet by rememberSaveable { mutableStateOf<ShareSheet?>(null) }
    fun open(s: ShareSheet) { if (team.slots.any { it.speciesId != null }) sheet = s else onMessage(NEEDS_A_POKEMON) }
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        PixelButton("Share as image", { open(ShareSheet.IMAGE) }, style = PixelButtonStyle.Secondary, icon = ShareIcons.image)
        PixelButton("Show QR", { open(ShareSheet.QR) }, style = PixelButtonStyle.Secondary, icon = ShareIcons.qr)
    }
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
    LaunchedEffect(team, data) {
        failed = false
        card = try { renderTeamCard(context, team, data) } catch (e: CancellationException) { throw e } catch (e: Exception) { failed = true; null }
    }
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTitle("Share as image")
            val bmp = card
            val names = remember(team, data) { cardMembers(team, data).joinToString(", ") { it.name } }
            when {
                failed -> NoteRow("Couldn't make the picture. Close this and try again.")
                // Downscaled to fit the sheet (smoothly, so text stays readable); the shared file itself is pixel-exact.
                bmp != null -> Image(
                    bmp.asImageBitmap(), "Team picture of ${teamTitle(team)}: $names",
                    Modifier.weight(1f, fill = false).fillMaxWidth(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium,
                )
                else -> SkeletonBlock(Modifier.fillMaxWidth().aspectRatio(0.65f).weight(1f, fill = false))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PixelButton("Share", {
                    val b = bmp ?: return@PixelButton
                    scope.launch {
                        try { shareTeamCard(context, b, teamTitle(team)) } catch (e: IOException) { onMessage("Couldn't save the picture. Try again.") }
                    }
                }, Modifier.weight(1f), enabled = bmp != null, icon = ShareIcons.image)
                PixelButton("Close", onDismiss, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
            }
        }
    }
}

@Composable
private fun QrSheet(team: Team, data: GameData, onDismiss: () -> Unit) {
    val qr = remember(team, data) { runCatching { QrCode.encode(encodeTeamCode(team, data)) }.getOrNull() }
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTitle(teamTitle(team))
            if (qr == null) NoteRow("This team is too big for a QR code. Copy it as Showdown text instead.")
            else {
                Text("Scan it in PokiHelp: Teams, then Scan QR.", style = MaterialTheme.pokiType.body)
                QrImage(qr, "QR code for ${teamTitle(team)}", Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    PixelIcon(PixelIcons.info, "Tip", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Turn your screen brightness up if it won't scan.", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
                }
            }
            PixelButton("Close", onDismiss, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
        }
    }
}

/** Whole device pixels per module, a 4-module white quiet zone, black modules: as crisp as the screen allows. */
@Composable
fun QrImage(qr: QrCode, description: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val modules = qr.size + 8
        val maxPx = with(density) { minOf(maxWidth, 420.dp).roundToPx() }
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
 * Opens the Play services code scanner (no camera permission). A team hands its Showdown text to [onTeam];
 * anything else ends in one plain message. Cancelling says nothing.
 */
fun startTeamScan(context: Context, data: GameData, onTeam: (String) -> Unit, onMessage: (String) -> Unit) {
    try {
        if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) { onMessage(SCANNER_UNAVAILABLE); return }
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        val scanner = GmsBarcodeScanning.getClient(context, options)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue.orEmpty()
                if (scanTeam(raw, data) != null) decodeTeamCode(raw)?.let(onTeam) else onMessage(NOT_A_TEAM)
            }
            .addOnFailureListener { e ->
                if ((e as? MlKitException)?.errorCode == MlKitException.UNAVAILABLE) {
                    // The scanner is a Play services module fetched on first use: ask for it now so the next tap works.
                    ModuleInstall.getClient(context).installModules(ModuleInstallRequest.newBuilder().addApi(scanner).build())
                    onMessage(SCANNER_DOWNLOADING)
                } else onMessage(SCANNER_UNAVAILABLE)
            }
    } catch (e: Exception) {
        onMessage(SCANNER_UNAVAILABLE) // never crash on a phone with odd or missing Play services
    }
}

/** What a scanned code holds, before it is saved: name, Pokémon and the import notes. */
@Composable
fun ScanPreviewSheet(text: String, data: GameData, onImport: () -> Unit, onCancel: () -> Unit) {
    val result = remember(text, data) { parseShowdownTeam(text, data) }
    PixelBottomSheet(onCancel) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTitle("Import this team?")
            Text(result.name ?: "Untitled team", style = MaterialTheme.pokiType.cardTitle)
            val species = result.slots.mapNotNull { s -> s.speciesId?.let(data.speciesById::get) }
            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(species) { sp ->
                    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        SpriteSlot(sp.spriteId, sp.types.first(), 40.dp, contentDescription = null)
                        Text(breakAfterHyphen(sp.name), Modifier.realName(sp.name), style = MaterialTheme.pokiType.body)
                    }
                }
                items(result.notes) { NoteRow(it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PixelButton("Import", onImport, Modifier.weight(1f), icon = PixelIcons.check)
                PixelButton("Cancel", onCancel, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
            }
        }
    }
}
