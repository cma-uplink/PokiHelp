package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiType

/** M3 ModalBottomSheet restyled: c8 top corners, 1dp outline border, no shadow, 55% scrim, 3-dash handle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = PixelShapes.c8Top,
        // The pixel chrome (fill, stepped border, handle) is drawn inside the content so it moves with the sheet.
        containerColor = Color.Transparent,
        contentColor = c.onSurface,
        tonalElevation = 0.dp,
        scrimColor = c.scrim.copy(alpha = 0.55f),
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            // Top inset first, outside the fill: the strip is transparent, so tall sheets stop below the status bar/cutout.
            Modifier.windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Top))
                .fillMaxWidth().background(c.surfaceContainerLow, PixelShapes.c8Top).pixelBorder(color = c.outline, shape = PixelShapes.c8Top)
                // Nav bar and keyboard in one place; the union is consumed, so callers need no imePadding of their own.
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime).union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally)) { SheetHandle() }
            content()
        }
    }
}

@Composable
private fun SheetHandle() = Row(Modifier.padding(vertical = 12.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    repeat(3) { Box(Modifier.size(8.dp, 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant)) }
}

/** Static look of the sheet for previews and the gallery (a modal sheet can't render inline). */
@Composable
internal fun BottomSheetSamples() = Column(Modifier.padding(16.dp)) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow, PixelShapes.c8Top)
            .pixelBorder(color = MaterialTheme.colorScheme.outline, shape = PixelShapes.c8Top).padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SheetHandle()
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Rough Skin", style = MaterialTheme.pokiType.title)
            Text("Attackers that make contact lose 1/8 of their max HP.", style = MaterialTheme.pokiType.body)
        }
    }
}

@Preview(showBackground = true) @Composable private fun SheetLight() = PokiHelpTheme(darkTheme = false) { Surface { BottomSheetSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SheetDark() = PokiHelpTheme(darkTheme = true) { Surface { BottomSheetSamples() } }
