package app.pokihelp.core.designsystem.components

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.coerceAtLeast
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding

/**
 * The bar of a pushed page that draws its own: the back arrow on the page's edge, [title], the "?" for [help], then [actions]. The arrow
 * goes through the back dispatcher, so a page's own BackHandler sees it. [beside]: the page stands beside a list, where the bar is one
 * 36dp line without the arrow and the "?".
 */
@Composable
fun PageBar(title: String, help: HelpTopic? = null, beside: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) {
    if (beside) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title)
            Row(Modifier.drawnHeight(36.dp), content = actions)
        }
        return
    }
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    PixelTopAppBar(
        title, help = help, actions = actions,
        // The bar and its icon keep 16dp of their own; the arrow stands on the page's edge.
        navigationIcon = { PixelIconButton(PixelIcons.back, "Back", { back?.onBackPressed() }, Modifier.padding(start = (screenPadding() - 16.dp).coerceAtLeast(0.dp)), boxed = false) },
    )
}

/**
 * One line of a team's six: [cell] draws each 48dp part, 8dp apart where the page has the room and closer on a narrow phone. Lines under
 * each other (sprites, "Bring", "Lead") line up.
 */
@Composable
fun SixRow(modifier: Modifier = Modifier, count: Int = 6, cell: @Composable (Int) -> Unit) = Row(
    modifier.widthIn(max = 328.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
) { repeat(count) { cell(it) } }
