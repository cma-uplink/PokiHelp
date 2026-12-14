package app.pokihelp.feature.teams

import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature

// Previews only: the handoff's Garchomp and Incineroar.
internal val previewTeamData = GameData(
    schemaVersion = 2, dataVersion = 0, generatedAt = "", showdownCommit = "", regulation = "Reg M-D",
    rules = Rules(50, 32, 66),
    species = listOf(
        Species(
            "garchomp", 445, "Garchomp", listOf("Dragon", "Ground"), Stats(108, 130, 95, 80, 85, 102),
            Abilities("sandveil", null, "roughskin"), "garchomp", status = "legal", learnset = listOf("earthquake", "protect"), spriteId = "garchomp",
        ),
        Species(
            "incineroar", 727, "Incineroar", listOf("Fire", "Dark"), Stats(95, 115, 90, 80, 90, 60),
            Abilities("blaze", null, "intimidate"), "incineroar", status = "legal", learnset = listOf("fakeout", "protect"), spriteId = "incineroar",
        ),
    ),
    moves = listOf(
        Move("earthquake", "Earthquake", "Ground", "Physical", 100, 100, 10, 0, "allAdjacent", ""),
        Move("fakeout", "Fake Out", "Normal", "Physical", 40, 100, 10, 3, "normal", ""),
        Move("protect", "Protect", "Normal", "Status", 0, null, 10, 4, "self", ""),
    ),
    abilities = listOf(
        Ability("sandveil", "Sand Veil", ""), Ability("roughskin", "Rough Skin", ""),
        Ability("blaze", "Blaze", ""), Ability("intimidate", "Intimidate", ""),
    ),
    items = listOf(Item("lifeorb", "Life Orb", ""), Item("sitrusberry", "Sitrus Berry", "")),
    typeChart = mapOf(
        "Ice" to mapOf("Dragon" to 2.0, "Ground" to 2.0, "Fire" to 0.5),
        "Water" to mapOf("Ground" to 2.0, "Fire" to 2.0),
        "Electric" to mapOf("Ground" to 0.0),
        "Ground" to mapOf("Fire" to 2.0),
    ),
)

internal val previewTeam = Team(
    "preview", "Rain Balance",
    listOf(
        TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "protect", null, null)),
        TeamSlot("incineroar", "intimidate", "lifeorb", Nature.CAREFUL, Stats(32, 0, 32, 0, 2, 0), listOf("fakeout", null, null, null)),
    ) + List(4) { TeamSlot() },
)

internal val previewTeams = listOf(previewTeam, Team("empty", "Sun Offense"))

internal val previewEditorState: TeamEditorUiState get() = buildEditorState(previewTeam, previewTeamData)
