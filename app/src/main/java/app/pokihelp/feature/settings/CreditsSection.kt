package app.pokihelp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.R
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.screenPadding

/** Credits body, top to bottom: the disclaimer, the sprite source, one row per license group. */
internal fun LazyListScope.creditsItems() {
    item {
        Surface(
            Modifier.fillMaxWidth().padding(screenPadding()), shape = PixelShapes.c8,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(narrowPad(Spacing.lg, Spacing.md)), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text("Fan-made app", style = MaterialTheme.typography.titleSmall)
                Text(
                    disclaimer(stringResource(R.string.app_name)),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Questions or removal requests: https://github.com/cma-uplink/PokiHelp/issues/new",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    item { Text(SPRITE_CREDIT, Modifier.padding(horizontal = screenPadding()), style = MaterialTheme.typography.bodyMedium) }
    item { LicenseRows() }
}

@Composable
private fun LicenseRows() {
    val context = LocalContext.current
    val groups = remember { noticesByLicense(parseNotices(context.assets.open("licenses/notices.json").bufferedReader().use { it.readText() })) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.padding(horizontal = screenPadding()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        groups.forEach { (license, group) ->
            PixelButton(licenseGroupLabel(license, group), { open = license }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, maxLines = 2)
        }
    }
    open?.let { license ->
        val group = groups[license] ?: return@let
        val text = remember(license) { context.assets.open("licenses/${licenseFile(license)}").bufferedReader().use { it.readText() } }
        PixelBottomSheet({ open = null }) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(licenseGroupLabel(license, group), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                group.forEach { Text(it.name + "\n" + it.url, style = MaterialTheme.typography.bodyMedium) }
                Text(text, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
