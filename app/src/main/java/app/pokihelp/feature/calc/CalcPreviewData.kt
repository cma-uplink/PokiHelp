package app.pokihelp.feature.calc

import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats

// Previews only. A unit test checks the default calc matches the bundled data.
internal val previewCalcData = GameData(
    schemaVersion = 2, dataVersion = 0, generatedAt = "", showdownCommit = "", regulation = "Reg M-D",
    rules = Rules(50, 32, 66),
    species = listOf(
        Species(
            "garchomp", 445, "Garchomp", listOf("Dragon", "Ground"), Stats(108, 130, 95, 80, 85, 102),
            Abilities("sandveil", null, "roughskin"), "garchomp", status = "legal", learnset = listOf("earthquake"), spriteId = "garchomp",
        ),
        Species(
            "incineroar", 727, "Incineroar", listOf("Fire", "Dark"), Stats(95, 115, 90, 80, 90, 60),
            Abilities("blaze", null, "intimidate"), "incineroar", status = "legal", learnset = listOf("earthquake", "lowkick"), spriteId = "incineroar",
        ),
    ),
    moves = listOf(
        Move("earthquake", "Earthquake", "Ground", "Physical", 100, 100, 10, 0, "allAdjacent", ""),
        Move("lowkick", "Low Kick", "Fighting", "Physical", 0, 100, 20, 0, "normal", ""),
    ),
    // Named, so the fields show "Sand Veil" and never the id.
    abilities = listOf(
        Ability("sandveil", "Sand Veil", ""), Ability("roughskin", "Rough Skin", ""), Ability("blaze", "Blaze", ""), Ability("intimidate", "Intimidate", ""),
    ),
    items = listOf(
        Item("lifeorb", "Life Orb", ""), Item("expertbelt", "Expert Belt", ""), Item("choiceband", "Choice Band", ""),
        Item("choicespecs", "Choice Specs", ""), Item("sitrusberry", "Sitrus Berry", ""),
    ),
    typeChart = mapOf("Ground" to mapOf("Fire" to 2.0)),
)

internal val previewCalcState: CalcUiState get() = buildState(defaultInputs(previewCalcData), previewCalcData)
