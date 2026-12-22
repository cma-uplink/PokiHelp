package app.pokihelp.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.HpBarColors
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.MoveCategoryColors
import app.pokihelp.core.designsystem.PixelCornerShape
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.hardShadow
import app.pokihelp.core.designsystem.pixelBevel
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberPixelPressed
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PedestalSize
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.SpriteSlotArt
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Debug-only: `--ez dark true|false --ei page 0..7` (0 Tokens, 1 Chrome, 2 Art, 3 Controls, 4 Data, 5 Containers, 6 Sheet, 7 Calc+Trend); `--ez sheet true` opens the sheet on launch. */
class DesignGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dark = intent.getBooleanExtra("dark", false)
        val openOnLaunch = intent.getBooleanExtra("sheet", false)
        val page = intent.getIntExtra("page", 0).coerceIn(0, 7).let { if (openOnLaunch) 6 else it }
        setContent {
            // Real screens get content color from Scaffold/Surface; the gallery has neither.
            PokiHelpTheme(darkTheme = dark) { CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
                Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                        .safeDrawingPadding().verticalScroll(rememberScrollState())
                        .padding(Spacing.screen),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    when (page) {
                        0 -> Tokens(); 1 -> Chrome(); 2 -> Art(); 3 -> Controls(); 4 -> Data(); 5 -> Containers()
                        6 -> SheetPage(openOnLaunch)
                        else -> CalcTrend()
                    }
                }
            } }
        }
    }
}

private fun Color.hex(): String {
    val a = (alpha * 255f + 0.5f).toInt()
    val rgb = "%06X".format(toArgb() and 0xFFFFFF)
    return "#" + rgb + if (a < 255) "%02X".format(a) else ""
}

@Composable private fun H(text: String) = Text(text, style = MaterialTheme.pokiType.title, color = MaterialTheme.colorScheme.primary)

@Composable private fun Label(text: String) = Text(text, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurface)

@Composable
private fun Swatch(name: String, c: Color) {
    Column(Modifier.width(104.dp)) {
        Box(Modifier.fillMaxWidth().height(36.dp).background(c).pixelBorder(color = MaterialTheme.colorScheme.outline, shape = PixelShapes.c2))
        Label(name); Label(c.hex())
    }
}

@Composable
private fun Swatches(items: List<Pair<String, Color>>) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (n, c) -> Swatch(n, c) }
    }

@Composable
private fun Tokens() {
    val s = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    H("Scheme")
    Swatches(listOf(
        "background" to s.background, "surface" to s.surface, "onSurface" to s.onSurface, "onSurfaceVar" to s.onSurfaceVariant,
        "lowest" to s.surfaceContainerLowest, "low" to s.surfaceContainerLow, "container" to s.surfaceContainer,
        "high" to s.surfaceContainerHigh, "highest" to s.surfaceContainerHighest,
        "outline" to s.outline, "outlineVar" to s.outlineVariant, "scrim" to s.scrim,
        "primary" to s.primary, "onPrimary" to s.onPrimary, "primaryCont" to s.primaryContainer, "onPrimaryCont" to s.onPrimaryContainer,
        "secondary" to s.secondary, "onSecondary" to s.onSecondary, "secondaryCont" to s.secondaryContainer, "onSecondaryCont" to s.onSecondaryContainer,
        "tertiary" to s.tertiary, "onTertiary" to s.onTertiary, "tertiaryCont" to s.tertiaryContainer, "onTertiaryCont" to s.onTertiaryContainer,
        "error" to s.error, "onError" to s.onError, "errorCont" to s.errorContainer, "onErrorCont" to s.onErrorContainer,
        "inverseSurface" to s.inverseSurface, "inverseOnSurf" to s.inverseOnSurface, "inversePrimary" to s.inversePrimary,
    ))
    H("Extended")
    Swatches(listOf(
        "success" to x.success, "onSuccess" to x.onSuccess, "successCont" to x.successContainer, "onSuccessCont" to x.onSuccessContainer,
        "warning" to x.warning, "onWarning" to x.onWarning, "warningCont" to x.warningContainer, "onWarningCont" to x.onWarningContainer,
        "shadow" to x.shadow, "cardShadow" to x.cardShadow, "bevelHi" to x.bevelHi, "bevelLo" to x.bevelLo,
    ))
    H("HP bar")
    Swatches(listOf(
        "track" to HpBarColors.Track, "hpLeft" to HpBarColors.HpLeft, "rollA" to HpBarColors.RollA,
        "rollB" to HpBarColors.RollB, "ink" to HpBarColors.Ink,
    ))
    H("Types")
    val types = listOf("normal", "fire", "water", "electric", "grass", "ice", "fighting", "poison", "ground", "flying",
        "psychic", "bug", "rock", "ghost", "dragon", "dark", "steel", "fairy")
    val tc = LocalPokiTypeColors.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        types.forEach { t ->
            val c = tc[t]
            Column(Modifier.width(104.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(24.dp).background(c.chip).pixelBorder(color = c.rim, shape = PixelShapes.c2),
                    contentAlignment = Alignment.Center,
                ) { Text(t, style = MaterialTheme.pokiType.caption, color = c.onChip) }
                Label("chip " + c.chip.hex()); Label("on " + c.onChip.hex()); Label("rim " + c.rim.hex())
            }
        }
    }
    H("Move category")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(
            Triple("Physical", MoveCategoryColors.Physical, PixelIcons.physical),
            Triple("Special", MoveCategoryColors.Special, PixelIcons.special),
            Triple("Status", MoveCategoryColors.Status, PixelIcons.status),
        ).forEach { (n, c, icon) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(40.dp).background(c).pixelBorder(color = MaterialTheme.colorScheme.outline, shape = PixelShapes.c2), contentAlignment = Alignment.Center) {
                    PixelImage(icon, 32.dp, n, tint = MoveCategoryColors.OnTile)
                }
                Label(n); Label(c.hex())
            }
        }
    }
    H("Type scale")
    val t = MaterialTheme.pokiType
    listOf<Triple<String, TextStyle, String>>(
        Triple("label", t.label, "14"), Triple("eyebrow", t.eyebrow, "13"), Triple("title", t.title, "22 bold"),
        Triple("headline", t.headline, "28 bold"), Triple("display", t.display, "40 bold"),
        Triple("numberDense", t.numberDense, "14"), Triple("numberHero", t.numberHero, "24"),
        Triple("cardTitle", t.cardTitle, "17"), Triple("bodyLarge", t.bodyLarge, "16"), Triple("body", t.body, "14"),
        Triple("caption", t.caption, "12"),
    ).forEach { (n, st, sz) -> Text("$n $sz  0123 Pikachu", style = st, color = MaterialTheme.colorScheme.onSurface) }
    H("Spacing")
    listOf("xs" to Spacing.xs, "sm" to Spacing.sm, "md" to Spacing.md, "lg" to Spacing.lg, "xl" to Spacing.xl).forEach { (n, d) ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(d, 16.dp).background(MaterialTheme.colorScheme.primary))
            Spacer(Modifier.width(8.dp)); Label("$n ${d.value.toInt()}dp")
        }
    }
}

@Composable
private fun Sample(name: String, shape: PixelCornerShape, offset: Dp = 4.dp, w: Dp = 96.dp, h: Dp = 56.dp) {
    val s = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    Column {
        Box(
            Modifier.padding(end = 4.dp, bottom = 4.dp).size(w, h)
                .hardShadow(offset, x.cardShadow, shape).background(s.surfaceContainerLowest, shape)
                .pixelBevel(x.bevelHi, x.bevelLo, shape).pixelBorder(color = s.outline, shape = shape),
            contentAlignment = Alignment.Center,
        ) { Label(name) }
    }
}

@Composable
private fun PressBox(label: String, progress: Float, enabled: Boolean = true) {
    val s = MaterialTheme.colorScheme
    Box(Modifier.padding(end = 6.dp, bottom = 6.dp)) {
        Box(
            Modifier.size(104.dp, 48.dp).pixelSurface(PixelShapes.c4, s.primaryContainer, bevel = true, shadowOffset = 4.dp, pressProgress = progress, enabled = enabled),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = MaterialTheme.pokiType.label, color = s.onPrimaryContainer) }
    }
}

@Composable
private fun Chrome() {
    H("Shapes")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Sample("c2", PixelShapes.c2); Sample("c4", PixelShapes.c4); Sample("c6", PixelShapes.c6)
        Sample("c8", PixelShapes.c8); Sample("c8Top", PixelShapes.c8Top); Sample("c8Bottom", PixelShapes.c8Bottom)
        Sample("c4 2dp", PixelShapes.c4, offset = 2.dp)
    }
    H("Press")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PressBox("Rest", 0f); PressBox("Pressed", 1f)
    }
    val src = remember { MutableInteractionSource() }
    Box(Modifier.clickable(src, null) {}) { PressBox("Tap me", rememberPixelPressed(src)) }
    H("Disabled")
    PressBox("Disabled", 0f, enabled = false)
    Label("6dp block bar: no shared helper, skipped")
    H("Navigation: bar (compact) / rail (medium+)")
    NavigationSamples()
}

@Composable
private fun Art() {
    val ink = MaterialTheme.colorScheme.onSurface
    H("Icons 1x / 2x")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelIcons.all.forEach { (n, v) ->
            Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom) {
                    PixelImage(v, 16.dp, n, tint = ink); Spacer(Modifier.width(4.dp)); PixelImage(v, 32.dp, n, tint = ink)
                }
                Label(n)
            }
        }
    }
    H("Voxel icons")
    val voxel = listOf("home" to VoxelIcons.home, "dex" to VoxelIcons.dex, "calc" to VoxelIcons.calc, "teams" to VoxelIcons.teams, "meta" to VoxelIcons.meta)
    listOf(Color(0xFF3A2414), Color(0xFF2E2560)).forEach { strip ->
        Row(Modifier.fillMaxWidth().background(strip).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            voxel.forEach { (n, v) -> PixelImage(v, 48.dp, n) }
        }
        Spacer(Modifier.height(8.dp))
    }
    H("Wardeko")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // The new moods have no frames until Task 2.
        BittoPose.entries.filter { app.pokihelp.core.designsystem.art.Bitto.key(it, app.pokihelp.core.designsystem.art.Bitto.SMALL, false) in app.pokihelp.core.designsystem.art.BittoFrames.data }.forEach {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { BittoImage(it, 74.dp); Label(it.name) }
        }
    }
    H("Silhouette + pedestals")
    val bg = MaterialTheme.colorScheme.background
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
        PixelImage(SpriteSlotArt.silhouette, 72.dp, "silhouette", tint = ink.copy(alpha = 0.45f))
        PedestalSize.entries.forEach {
            PixelImage(SpriteSlotArt.pedestal(it, Color(0xFF4C8DFF), Color(0xFF2F5FB8), bg), (it.width * 2).dp, it.name)
        }
    }
}

@Composable private fun Sample() = Label("Sample data")

@Composable
private fun Controls() {
    H("Slab depth"); SlabSamples()
    H("Buttons"); PixelButtonSamples()
    H("Filter chips"); PixelFilterChipSamples()
    H("Segmented"); SegmentedSamples()
    H("Tabs"); PixelTabRowSamples()
    H("Search"); PixelSearchBarSamples()
    H("Type chips"); TypeChipSamples()
    H("Cards")
    SectionCard("Section card") { Label("Body text inside a section card.") }
    PixelCardSamples()
}

@Composable
private fun SlabSamples() {
    val s = MaterialTheme.colorScheme
    val card = MaterialTheme.pokiColors.slabFill
    @Composable fun Slab(label: String, fill: Color, depth: SlabDepth, mod: Modifier = Modifier, progress: Float = 0f, ink: Color = s.onSurface) =
        Box(
            Modifier.padding(end = 12.dp).size(120.dp, 56.dp).then(mod).pixelSurface(PixelShapes.c4, fill = fill, depth = depth, pressProgress = progress),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = MaterialTheme.pokiType.label, color = ink) }
    Row { Slab("None", card, SlabDepth.None); Slab("Low", card, SlabDepth.Low); Slab("High", card, SlabDepth.High) }
    Spacer(Modifier.height(12.dp))
    Row { Slab("Gold Low", s.primaryContainer, SlabDepth.Low, ink = s.onPrimaryContainer); Slab("Gold High", s.primaryContainer, SlabDepth.High, ink = s.onPrimaryContainer) }
    Spacer(Modifier.height(12.dp))
    val src = remember { MutableInteractionSource() }
    val p = rememberPixelPressed(src)
    Slab("Press me", card, SlabDepth.High, Modifier.clickable(src, indication = null) {}, p)
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun Data() {
    Sample()
    H("Stat bars"); StatBarSamples()
    H("Usage bars"); UsageBarSamples()
    H("SP slider"); SpSliderSamples()
    H("Weaknesses"); WeaknessSamples()
    H("KO verdicts"); BadgeSamples()
    H("Threat matrix"); ThreatCellSamples()
}

@Composable
private fun CalcTrend() {
    Sample()
    H("Calc result"); CalcResultSamples()
    H("Trend chart"); TrendChartSamples()
}

@Composable
private fun Containers() {
    Sample()
    H("Sprite slots"); SpriteSlotSamples()
    H("Pokemon rows"); PokemonRowSamples()
    H("Move rows"); MoveRowSamples()
    H("Dashed divider"); DashedDivider(Modifier.fillMaxWidth())
    H("Team card"); TeamCardSamples()
    H("Skeleton"); SkeletonSamples()
    H("Empty state"); EmptyStateSamples()
    H("Snackbar"); SnackbarSamples()
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SheetPage(openOnLaunch: Boolean) {
    var open by remember { mutableStateOf(openOnLaunch) }
    H("Bottom sheet")
    PixelButton("Open sheet", onClick = { open = true })
    BottomSheetSamples()
    if (open) PixelBottomSheet(onDismissRequest = { open = false }) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Rough Skin", style = MaterialTheme.pokiType.title)
            Text("Attackers that make contact lose 1/8 of their max HP.", style = MaterialTheme.pokiType.body)
        }
    }
}
