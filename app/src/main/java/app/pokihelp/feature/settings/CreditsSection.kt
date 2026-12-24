package app.pokihelp.feature.settings

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_LINK_LABEL
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.pokiType

/** Credits body, one card: the disclaimer, the issues link, the sprite source, the ladder data source, one row per license group. */
internal fun LazyListScope.creditsItems() {
    item { Credits(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) }
}

@Composable
private fun Credits(modifier: Modifier) {
    val uri = LocalUriHandler.current
    val context = LocalContext.current
    val groups = remember { noticesByLicense(parseNotices(context.assets.open("licenses/notices.json").bufferedReader().use { it.readText() })) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    SettingsGroup("Credits", IconMeaning.Credits, modifier) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Fan-made app", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold)
            Text(disclaimer(AppIdentity.APP_NAME), style = MaterialTheme.pokiType.body)
            Column(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .pixelClickable(role = Role.Button, onClickLabel = "Open the issues page") { runCatching { uri.openUri(ISSUES_URL) } },
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    buildAnnotatedString {
                        append("Questions or removal requests: ")
                        withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(ISSUES_URL) }
                    },
                    style = MaterialTheme.pokiType.body,
                )
            }
        }
        PixelDivider()
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(SPRITE_CREDIT, style = MaterialTheme.pokiType.body)
            CreditLink(BATTLE_DATA_CREDIT, BATTLE_DATA_SITE, BATTLE_DATA_LINK_LABEL)
        }
        PixelDivider()
        groups.forEach { (license, group) ->
            if (license != groups.keys.first()) PixelDivider()
            LinkSettingRow(licenseGroupLabel(license, group), null, { open = license }, minHeight = 48.dp)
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
                Text(licenseGroupLabel(license, group), Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
                group.forEach { Text(it.name + "\n" + it.url, style = MaterialTheme.pokiType.body) }
                if (terms != null) Text("License: $license\nTerms: $terms", style = MaterialTheme.pokiType.body)
                text?.let { Text(it, style = MaterialTheme.pokiType.caption) }
            }
        }
    }
}

/** A credit with its site: their API rules ask for a link, so the whole 48dp row opens it in the browser. */
@Composable
private fun CreditLink(credit: String, url: String, clickLabel: String) {
    val uri = LocalUriHandler.current
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = clickLabel) { runCatching { uri.openUri(url) } },
        verticalArrangement = Arrangement.Center,
    ) {
        Text(credit, style = MaterialTheme.pokiType.body)
        Text(url, style = MaterialTheme.pokiType.body, textDecoration = TextDecoration.Underline)
    }
}
