package app.pokihelp.feature.dex

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class DexPagesStillPlacedTest {
    // Imports and comments are not placements: strip them so a piece must be drawn or called.
    private fun code(name: String) = File("src/main/java/app/pokihelp/feature/dex/$name").readText().lines().filterNot { l ->
        val t = l.trim()
        t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
    }.joinToString("\n")
    private val ability = code("AbilityPage.kt")
    private val item = code("ItemPage.kt")

    @Test fun abilityPageKeepsEveryPart() {
        for (piece in listOf("NotFoundPage(", "NotInChampionsTag()", "No description yet.", "\"Holders\"",
            "No Champions Pokémon can have it yet.", "legalHolders(")) assertTrue("AbilityPage lost $piece", piece in ability)
    }

    @Test fun abilityPageNeverSaysHidden() {
        assertTrue("Hidden" !in ability && "eyeOff" !in ability && "slot.label" !in ability)
    }

    @Test fun itemPageKeepsEveryPart() {
        for (piece in listOf("NotFoundPage(", "HelpInTopBar(ITEM_USAGE_HELP)", "NotInChampionsTag()", "No description yet.", "\"Top users\"",
            "No top users yet.", "shareText(", "of its sets", "shareSource(", "rememberPageUsage(")) assertTrue("ItemPage lost $piece", piece in item)
    }
}
