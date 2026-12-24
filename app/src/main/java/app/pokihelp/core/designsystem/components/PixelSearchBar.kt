package app.pokihelp.core.designsystem.components

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.IconButton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.slabRampFor
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/**
 * 48dp (grows with large text) field on raisedFill, c6, 1dp outline border and 2dp slab depth, 2× search icon, Inter 16 text.
 * [focusRequester] lets a caller focus it; [onClear] adds a 48dp clear button while there is a query; [onFocusChange] reports focus.
 * Item 23: every bar gets the clear button by default (it empties the query); pass null to leave it out.
 * Item 25: the keyboard's Search key closes the keyboard, then runs [onSearch].
 */
@Composable
fun PixelSearchBar(
    query: String, onQueryChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, onSearch: () -> Unit = {},
    focusRequester: FocusRequester? = null, onClear: (() -> Unit)? = { onQueryChange("") }, onFocusChange: ((Boolean) -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    val focus = focusRequester ?: remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val text = MaterialTheme.pokiType.bodyLarge.copy(color = c.onSurface)
    Row(
        modifier.fillMaxWidth().heightIn(min = Dense.searchHeight).pointerInput(Unit) { detectTapGestures { focus.requestFocus() } }.pixelSurface(
            shape = PixelShapes.c6, fill = ext.raisedFill, borderColor = c.outline, depth = depthForShadow(2.dp), ramp = slabRampFor(ext.raisedFill),
        ).padding(start = 12.dp, end = if (onClear != null && query.isNotEmpty()) 0.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PixelIcon(PixelIcons.search, null, size = Dense.glyphButton, tint = c.onSurface)
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(placeholder, style = text, color = c.onSurfaceVariant, maxLines = 1)
            BasicTextField(
                query, onQueryChange, Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { onFocusChange?.invoke(it.isFocused) },
                textStyle = text, singleLine = true, cursorBrush = SolidColor(c.onSurface),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { keyboard?.hide(); onSearch() }),
            )
        }
        // The bar glyph (square press, Tap feedback) instead of Material's round IconButton.
        if (onClear != null && query.isNotEmpty()) CompositionLocalProvider(LocalContentColor provides c.onSurface) {
            PixelIconButton(PixelIcons.cross, "Clear search", onClear, boxed = false)
        }
    }
}

@Composable
internal fun PixelSearchBarSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    PixelSearchBar("", {}, "Search 370 Pokémon")
    PixelSearchBar("garch", {}, "Search 370 Pokémon")
}

@Preview(showBackground = true) @Composable private fun SearchLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelSearchBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SearchDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelSearchBarSamples() } }
