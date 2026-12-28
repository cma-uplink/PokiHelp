package app.pokihelp.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.PixelCheckbox
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.ProvideSkeletonClock
import app.pokihelp.core.designsystem.pokiType

/**
 * Debug builds only: every shared part of the design in all its states, light and dark. This file is in src/debug, and so is its
 * manifest entry, so a release build has neither. Start it with
 * `adb shell am start -n <package>/app.pokihelp.debug.DesignGalleryActivity --ez dark true --ei page 0..2`
 * (0 parts of A9, 1 the small parts of the hand-off, 2 the shared states Z).
 */
class DesignGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val startDark = intent.getBooleanExtra("dark", false)
        val startPage = intent.getIntExtra("page", 0).coerceIn(0, GALLERY_PAGES.lastIndex)
        setContent {
            var dark by rememberSaveable { mutableStateOf(startDark) }
            var page by rememberSaveable { mutableIntStateOf(startPage) }
            PokiHelpTheme(darkTheme = dark) { ProvideSkeletonClock { Gallery(page, { page = it }, dark) { dark = it } } }
        }
    }
}

private val GALLERY_PAGES = listOf("Parts" to A9_PARTS, "Small parts" to SMALL_PARTS, "States" to STATE_PARTS)

@Composable
private fun Gallery(page: Int, onPage: (Int) -> Unit, dark: Boolean, onDark: (Boolean) -> Unit) =
    // Real screens get their content colour from the Scaffold; the gallery has none.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                PixelCheckbox(dark, onDark, label = "Dark")
                SegmentedControl(GALLERY_PAGES.map { it.first }, page, onPage, Modifier.fillMaxWidth())
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                items(GALLERY_PAGES[page].second, key = { it.id }) { part ->
                    Column(Modifier.padding(top = 16.dp)) {
                        Text(part.title, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.pokiType.title)
                        PixelDivider()
                        PartBox(part)
                    }
                }
            }
        }
    }

/** One part on the page colour, with the page's 16dp sides unless it draws edge to edge. */
@Composable
fun PartBox(part: GalleryPart, modifier: Modifier = Modifier) = Box(
    modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).then(if (part.bleed) Modifier else Modifier.padding(16.dp)), contentAlignment = Alignment.TopStart,
) { part.content() }
