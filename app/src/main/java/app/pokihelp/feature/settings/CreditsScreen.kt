package app.pokihelp.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.FoldLine
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.dex.CODE_SITES

const val CREDITS_TITLE = "Credits"
internal const val SOFTWARE_ROW = "Software licences"

/** One row of the credits: who, what for or which licence, the words under it, and where its licence and its site are. */
internal data class Credit(val name: String, val caption: String, val text: String, val license: String? = null, val site: String? = null)

/** Where the data comes from. The licence of a source that has one is in [notices]. */
internal fun dataCredits(notices: List<Notice>): List<Credit> = listOf(
    Credit("Pokémon Champions Battle Data", "Rankings and sets", "$BATTLE_DATA_CREDIT.", site = BATTLE_DATA_SITE),
    Credit("Smogon", "Usage file", "The monthly usage statistics: every percentage in the app is from this file.", site = "https://www.smogon.com/stats/"),
    Credit("Limitless", "Tournament teams", "Results and team lists of tournaments held on Limitless.", site = "https://play.limitlesstcg.com/"),
) + CODE_SITES.map { (name, url) -> Credit(name, "Gift codes", "One of the pages the Mystery Gift codes are checked against.", site = url) } + notices.filter { it.artifacts.isEmpty() }.map { Credit("Pokémon Showdown", "Sprites, item icons and game data", "$SPRITE_CREDIT ${it.name}: ${licenseName(it.license)}.", it.license, it.url) }

internal val artCredits = listOf(
    Credit("${AppIdentity.APP_NAME} Pixel", "14bit", "The pixel letters, drawn for ${AppIdentity.APP_NAME}. All other text uses the fonts of your phone."),
    Credit("Icons and mascot", "14bit", "Drawn for ${AppIdentity.APP_NAME}."),
    Credit("Sounds and music", "14bit", "Made for ${AppIdentity.APP_NAME} with ElevenLabs."),
)

internal fun softwareCredits(notices: List<Notice>): List<Credit> =
    notices.filter { it.artifacts.isNotEmpty() }.map { Credit(it.name, licenseName(it.license), it.artifacts.joinToString("\n"), it.license, it.url) }

@Composable
fun CreditsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val notices = remember { parseNotices(context.assets.open("licenses/notices.json").bufferedReader().use { it.readText() }) }
    CreditsPage(notices, onBack, modifier)
}

@Composable
internal fun CreditsPage(notices: List<Notice>, onBack: () -> Unit, modifier: Modifier = Modifier, startOpen: String? = null) {
    var open by rememberSaveable { mutableStateOf(startOpen) } // one at a time
    var softwareOpen by rememberSaveable { mutableStateOf(startOpen == SOFTWARE_ROW) }
    var licence by rememberSaveable { mutableStateOf<String?>(null) }
    val uri = LocalUriHandler.current
    val row: @Composable (Credit) -> Unit = { c ->
        FoldLine(c.name, open == c.name, { open = c.name.takeIf { it != open } }, caption = c.caption, edge = settingsEdge()) {
            Text(c.text, style = MaterialTheme.pokiType.caption)
            // The whole text is in the app; terms that are not ours to copy open on their own page.
            if (c.license != null) {
                val terms = licenseTermsUrl(c.license)
                TextLink("Open the licence", { if (terms == null) licence = c.license else runCatching { uri.openUri(terms) } }, atEnd = false, icon = if (terms == null) Glyphs.note else Glyphs.external)
            }
            if (c.site != null) TextLink("Open the site", { runCatching { uri.openUri(c.site) } }, atEnd = false, icon = Glyphs.external)
        }
    }
    fun LazyListScope.group(title: String, icon: IconMeaning, first: Boolean, credits: List<Credit>) {
        item(key = title) { SectionLabel(title, Modifier.padding(top = if (first) 4.dp else 16.dp), icon = icon) }
        items(credits, key = { "$title-${it.name}" }) { row(it) }
    }
    SettingsPage(CREDITS_TITLE, onBack, modifier) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = settingsPadding()) {
            group("Data", IconMeaning.GameData, true, dataCredits(notices))
            group("Fonts and icons", IconMeaning.Appearance, false, artCredits)
            val software = softwareCredits(notices)
            group("Software", IconMeaning.App, false, emptyList())
            item(key = SOFTWARE_ROW) {
                // Every library with its licence, behind one line: the licences ask for it, few people read it.
                FoldLine(SOFTWARE_ROW, softwareOpen, { softwareOpen = !softwareOpen }, caption = "${software.size} libraries", edge = settingsEdge()) { software.forEach { row(it) } }
            }
            item(key = "legal") {
                Column(Modifier.padding(top = 12.dp)) {
                    Text(disclaimer(AppIdentity.APP_NAME), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextLink("Questions or removal requests", { runCatching { uri.openUri(ISSUES_URL) } }, atEnd = false, icon = Glyphs.external, spoken = "Questions or removal requests: open the issues page")
                }
            }
        }
    }
    licence?.let { LicenceSheet(it) { licence = null } }
}

/** The complete text of a licence we ship. */
@Composable
private fun LicenceSheet(license: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val text = remember(license) { licenseFile(license)?.let { f -> context.assets.open("licenses/$f").bufferedReader().use { it.readText() } }.orEmpty() }
    PixelBottomSheet(onDismiss, title = licenseName(license)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) { Text(text, style = MaterialTheme.pokiType.caption) }
    }
}
