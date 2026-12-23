package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.LiveRankings
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.brainThreats
import app.pokihelp.feature.calc.metaSourceText
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.PickSort
import app.pokihelp.feature.teams.page.PickerSources
import app.pokihelp.feature.teams.page.UsedNote
import app.pokihelp.feature.teams.page.detailFor
import app.pokihelp.feature.teams.page.foesLabel
import app.pokihelp.feature.teams.page.foesSource
import app.pokihelp.feature.teams.page.pickerUsedNote
import app.pokihelp.feature.teams.usageSourceLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 0.18.0 labels guard (recon-labels-widget A3.4): every source label built from usage names Pokémon Champions Battle Data
 * (the exact credit where it is a source line) and never Smogon when the data is live; with the Smogon fallback it names the
 * file's own label and month. A scan keeps hard-coded Smogon dates out of the app's source.
 */
class SourceLabelsTest {
    private val smogonFormat = format(mon("garchomp", 1, 0.3), mon("incineroar", 2, 0.2))
    private val liveFormat = format(mon("garchomp", 1, 0.0), mon("incineroar", 2, 0.0)).copy(rankOnly = true)
    private val live = BestUsage(liveFormat, BATTLE_DATA_NAME, "2026-12-22", BATTLE_DATA_SITE)
    private val smogon = BestUsage(smogonFormat, "Smogon", url = "https://www.smogon.com/stats/2026-11/")

    private fun liveFull(text: String?) {
        assertTrue("$text", text != null && BATTLE_DATA_CREDIT in text && "22 Dec 2026" in text); assertFalse("$text", "Smogon" in text!!)
    }
    private fun liveShort(text: String?) {
        assertTrue("$text", text != null && BATTLE_DATA_NAME in text && "22 Dec 2026" in text); assertFalse("$text", "Smogon" in text!!)
    }
    private fun fallback(text: String?) = assertTrue("$text", text != null && "Smogon" in text && "Nov 2026" in text && BATTLE_DATA_NAME !in text)

    @Test fun liveLabelsNameBattleDataAndNeverSmogon() {
        liveFull(bestSourceText(live)); liveShort(bestShortSource(live)); liveShort(metaSourceText(live))
        liveFull(usageSourceLabel(true, "2026-12-22", "Smogon", liveFormat))
        val foes = Foes.Top(listOf("garchomp", "incineroar"), BATTLE_DATA_NAME, liveFormat, updated = "2026-12-22")
        liveShort(foesLabel(foes)); foesSource(foes)!!.let { liveFull(it.source); assertEquals(BATTLE_DATA_SITE, it.url) }
        for (doubles in listOf(true, false)) liveFull(brainThreats(doubles, live, null, null, RealData.data).line)
        val note = pickerUsedNote(PickerSources(true, usageFile(), live = LiveRankings(liveFormat, "2026-12-22", 0L))) as UsedNote.Live
        liveFull("${note.lines.credit} · ${note.lines.detail}"); assertFalse("Smogon" in note.text)
        assertFalse("Share" in PickSort.USED.detailFor(rankOnly = true))
    }

    @Test fun theSmogonFallbackNamesItsFileAndMonth() {
        fallback(bestSourceText(smogon)); fallback(bestShortSource(smogon)); fallback(metaSourceText(smogon))
        fallback(usageSourceLabel(false, null, "Smogon", smogonFormat))
        val foes = Foes.Top(listOf("garchomp", "incineroar"), "Smogon", smogonFormat)
        fallback(foesLabel(foes)); fallback(foesSource(foes)!!.source)
        fallback(brainThreats(false, smogon, null, null, RealData.data).line)
        fallback((pickerUsedNote(PickerSources(true, usageFile(doubles = smogonFormat))) as UsedNote.File).text)
        assertEquals("Share of ladder teams", PickSort.USED.detailFor(rankOnly = false))
    }

    @Test fun noShippingFileHardCodesASmogonDate() {
        val month = "(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec) 20\\d\\d"
        val label = Regex("\"[^\"]*(Smogon|Reg [A-Z]-[A-Z])[^\"]*\\b$month[^\"]*\"")
        val hits = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.flatMap { f ->
            f.readLines().withIndex().filterNot { (_, l) -> l.trim().let { it.startsWith("//") || it.startsWith("*") || it.startsWith("/*") } }
                .filter { (_, l) -> label.containsMatchIn(l.substringBefore(" // ")) }.map { (i, _) -> "${f.name}:${i + 1}" }
        }.toList()
        assertEquals(emptyList<String>(), hits)
    }
}
