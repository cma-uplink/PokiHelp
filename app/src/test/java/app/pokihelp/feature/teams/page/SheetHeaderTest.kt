package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.teams.brainui.NO_USAGE_TEXT
import app.pokihelp.feature.teams.buildEditorState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SheetHeaderTest {
    private val data = RealData.data
    private fun view(slot: TeamSlot) = buildEditorState(Team("t", "T", listOf(slot) + List(5) { TeamSlot() }), data).slots[0]

    @Test fun theMegaToggleOffersTheOwnStones() {
        assertEquals(MegaToggle(on = false, stones = listOf("golurkite")), megaToggle(view(TeamSlot("golurk", "ironfist"))))
        assertEquals(MegaToggle(on = true, stones = listOf("golurkite")), megaToggle(view(TeamSlot("golurk", "ironfist", "golurkite"))))
        assertEquals(listOf("charizarditex", "charizarditey"), megaToggle(view(TeamSlot("charizard", "blaze")))!!.stones)
        assertEquals(listOf("garchompite", "garchompitez"), megaToggle(view(TeamSlot("garchomp", "roughskin")))!!.stones)
        assertNull(megaToggle(view(TeamSlot("incineroar", "intimidate"))))
    }

    @Test fun noUsageSaysWhy() {
        assertEquals("No usage data for this Pokémon yet", NO_USAGE_TEXT)
        assertEquals("Neither the live ladder nor Smogon lists it in Doubles yet. The lists sort by name and the tips use the app's own scoring.", noUsageWhy("Doubles"))
    }

    // Gate finding: "Mega Charizard Y" wrapped with the Y alone at 360 dp x 1.3; both header forms keep the name on one line.
    @Test fun bothHeaderNamesStayOnOneLine() {
        val src = java.io.File("src/main/java/app/pokihelp/feature/teams/page/SheetHeader.kt").readText()
        org.junit.Assert.assertTrue("FitText(look.name, t.title, Modifier.weight(1f).realName(look.name))" in src)
        org.junit.Assert.assertTrue("FitText(look.name, t.cardTitle, Modifier.weight(1f).realName(look.name))" in src)
    }

    // Owner, 0.21: tapping the picture did nothing. Both header forms open the Pokémon page (the form shown), foes' sets too.
    @Test fun thePictureOpensThePokemonPage() {
        val header = java.io.File("src/main/java/app/pokihelp/feature/teams/page/SheetHeader.kt").readText()
        val sheet = java.io.File("src/main/java/app/pokihelp/feature/teams/page/PokemonSheet.kt").readText()
        val app = java.io.File("src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt").readText()
        org.junit.Assert.assertTrue("val pageWords = \"Open \${look.name}'s page\"" in header)
        org.junit.Assert.assertTrue("pixelClickable(onClickLabel = pageWords, role = Role.Button, onClick = onOpenPage)" in header)
        org.junit.Assert.assertEquals(2, Regex("\\btoPage\\b").findAll(header).count() - 1) // the full sprite and the compact picture-and-name row
        org.junit.Assert.assertTrue("onOpenPage = { onDismiss(); nav.onOpenPokemon(form.id) }" in sheet)
        org.junit.Assert.assertTrue("onOpenPokemon = { speciesId -> open(entry, Routes.pokemon(speciesId)) }" in app)
    }

    // Owner, 0.21: a calmer top. The live credit is the scroll's last line, after the tips card, unchanged.
    @Test fun theCreditIsTheSheetsFooter() {
        val sheet = java.io.File("src/main/java/app/pokihelp/feature/teams/page/PokemonSheet.kt").readText()
        val credit = sheet.indexOf("UsageSourceLine(used.first.live, used.second)")
        org.junit.Assert.assertTrue(credit > sheet.lastIndexOf("tipsCard(data!!, state, actions, pageCredit)")) // the tips card at the bottom (B28: it rises once it has a tip)
        org.junit.Assert.assertEquals(credit, sheet.lastIndexOf("UsageSourceLine("))
        org.junit.Assert.assertFalse("nothing left to fill" in sheet)
    }
}
