package app.pokihelp

import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats

object TestData {
    fun species(
        id: String, num: Int, name: String, types: List<String>, stats: Stats,
        forme: String? = null, status: String = "legal", learnset: List<String> = emptyList(),
        ability: String = "pressure",
    ) = Species(id, num, name, types, stats, Abilities(ability), id, forme, null, status, learnset, id)

    val garchomp = species("garchomp", 445, "Garchomp", listOf("Dragon", "Ground"), Stats(108, 130, 95, 80, 85, 102), learnset = listOf("earthquake"))
    val garchompMega = species("garchompmega", 445, "Garchomp-Mega", listOf("Dragon", "Ground"), Stats(108, 170, 115, 120, 95, 92), forme = "Mega")
    val gardevoir = species("gardevoir", 282, "Gardevoir", listOf("Psychic", "Fairy"), Stats(68, 65, 65, 125, 115, 80))
    val flabebe = species("flabebe", 669, "Flabébé", listOf("Fairy"), Stats(44, 38, 39, 61, 79, 42))
    val darkraiMega = species("darkraimega", 491, "Darkrai-Mega", listOf("Dark"), Stats(70, 120, 130, 185, 130, 85), forme = "Mega", status = "upcoming")

    fun data(species: List<Species> = listOf(garchomp, garchompMega, gardevoir, flabebe, darkraiMega)) = GameData(
        schemaVersion = 1, dataVersion = 202612130, generatedAt = "", showdownCommit = "",
        regulation = "Reg M-D", rules = Rules(50, 32, 66),
        species = species,
        moves = listOf(
            Move("earthquake", "Earthquake", "Ground", "Physical", 100, 100, 10, 0, "allAdjacent", ""),
            Move("garchompslash", "Gar Slash", "Dragon", "Physical", 80, 100, 10, 0, "normal", ""),
        ),
        abilities = listOf(Ability("pressure", "Pressure", "")),
        items = listOf(Item("garchompite", "Garchompite", "")),
        typeChart = mapOf("Ice" to mapOf("Dragon" to 2.0, "Ground" to 2.0)),
    )
}
