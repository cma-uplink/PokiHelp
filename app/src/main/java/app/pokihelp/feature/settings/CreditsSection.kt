package app.pokihelp.feature.settings

import app.pokihelp.AppIdentity
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_LINK_LABEL
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.screenPadding

/** Credits body, top to bottom: the disclaimer, the sprite source, the ladder data source, one row per license group. */
internal fun LazyListScope.creditsItems() {
    item {
        Surface(
            Modifier.fillMaxWidth().padding(screenPadding()), shape = PixelShapes.c8,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(narrowPad(Spacing.lg, Spacing.md)), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text("Fan-made app", style = MaterialTheme.typography.titleSmall)
                Text(
                    disclaimer(AppIdentity.APP_NAME),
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
    item { CreditLink(BATTLE_DATA_CREDIT, BATTLE_DATA_SITE, BATTLE_DATA_LINK_LABEL) }
    item { LicenseRows() }
}

/** A credit with its site: their API rules ask for a link, so the whole 48dp row opens it in the browser. */
@Composable
private fun CreditLink(credit: String, url: String, clickLabel: String) {
    val uri = LocalUriHandler.current
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = clickLabel) { runCatching { uri.openUri(url) } }
            .padding(horizontal = screenPadding()),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(credit, style = MaterialTheme.typography.bodyMedium)
        Text(url, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    }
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
        val file = licenseFile(license)
        val terms = licenseTermsUrl(license)
        val text = remember(license) { file?.let { f -> context.assets.open("licenses/$f").bufferedReader().use { it.readText() } } }
        PixelBottomSheet({ open = null }) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(licenseGroupLabel(license, group), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                group.forEach { Text(it.name + "\n" + it.url, style = MaterialTheme.typography.bodyMedium) }
                if (terms != null) Text("License: $license\nTerms: $terms", style = MaterialTheme.typography.bodyMedium)
                text?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
