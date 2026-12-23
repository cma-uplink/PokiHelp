package app.pokihelp.feature.collection

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionRowsTest {
    // Code only: import lines and comment lines don't count as "placed".
    private val collection = File("src/main/java/app/pokihelp/feature/collection/CollectionScreen.kt").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")

    @Test fun eachRowSaysItsBuilds() = assertEquals(listOf("No build", "1 build", "2 builds"), listOf(0, 1, 2).map(::buildsTrailing))

    @Test fun myPokemonKeepsEveryPart() {
        for (piece in listOf("Add Pokémon", "Add from my teams", "Search ", "pokemonCount(", "buildsCount(", "No Pokémon yet", "Nothing found", "Progress",
            "Usable Megas", "Missing picks", "Unmarked", "By type", "New build", "Open page", "Remove from My Pokémon")) assertTrue("CollectionScreen lost $piece", piece in collection)
    }
}
