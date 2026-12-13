package app.pokihelp.feature.dex

import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.sample.PokemonSample
import app.pokihelp.core.data.sample.SampleBuild
import app.pokihelp.core.domain.Stat

// Previews only; every value is copied from the bundled data. Unit tests use the real data.
private val chompMoves = listOf("earthquake", "dragonclaw", "rockslide", "stompingtantrum", "scaleshot", "dracometeor", "protect")

internal val previewDetailData = GameData(
    schemaVersion = 1, dataVersion = 0, generatedAt = "", showdownCommit = "", regulation = "Reg M-D",
    rules = Rules(50, 32, 66),
    species = listOf(
        Species(
            "garchomp", 445, "Garchomp", listOf("Dragon", "Ground"), Stats(108, 130, 95, 80, 85, 102),
            Abilities("sandveil", null, "roughskin"), "garchomp", status = "legal", learnset = chompMoves, spriteId = "garchomp",
        ),
        Species(
            "garchompmega", 445, "Garchomp-Mega", listOf("Dragon", "Ground"), Stats(108, 170, 115, 120, 95, 92),
            Abilities("sandforce"), "garchomp", forme = "Mega", megaItem = "garchompite", status = "legal",
            learnset = chompMoves, spriteId = "garchomp-mega", battleOnly = "Garchomp",
        ),
        Species(
            "zeraoramega", 807, "Zeraora-Mega", listOf("Electric"), Stats(88, 157, 75, 147, 80, 153),
            Abilities("voltabsorb"), "zeraora", forme = "Mega", megaItem = "zeraorite", status = "upcoming",
            learnset = emptyList(), spriteId = "zeraora-mega", battleOnly = "Zeraora",
        ),
    ),
    moves = listOf(
        Move("earthquake", "Earthquake", "Ground", "Physical", 100, 100, 10, 0, "allAdjacent", "Hits adjacent Pokemon. Double damage on Dig."),
        Move("dragonclaw", "Dragon Claw", "Dragon", "Physical", 80, 100, 15, 0, "normal", "No additional effect."),
        Move("rockslide", "Rock Slide", "Rock", "Physical", 75, 95, 10, 0, "allAdjacentFoes", "20% chance to make the foe(s) flinch."),
        Move("stompingtantrum", "Stomping Tantrum", "Ground", "Physical", 75, 100, 10, 0, "normal", "Power doubles if the user's last move failed."),
        Move("scaleshot", "Scale Shot", "Dragon", "Physical", 25, 90, 20, 0, "normal", "Hits 2-5 times. User: -1 Def, +1 Spe after last hit."),
        Move("dracometeor", "Draco Meteor", "Dragon", "Special", 130, 90, 5, 0, "normal", "Lowers the user's Sp. Atk by 2."),
        Move("protect", "Protect", "Normal", "Status", 0, null, 5, 4, "self", "Prevents moves from affecting the user this turn."),
    ),
    abilities = listOf(
        Ability("sandveil", "Sand Veil", "If Sandstorm is active, this Pokemon's evasiveness is 1.25\u00d7; immunity to Sandstorm."),
        Ability("roughskin", "Rough Skin", "Pokemon making contact with this Pokemon lose 1/8 of their max HP."),
        Ability("sandforce", "Sand Force", "This Pokemon's Ground/Rock/Steel attacks do 1.3\u00d7 in Sandstorm; immunity to it."),
        Ability("voltabsorb", "Volt Absorb", "This Pokemon heals 1/4 of its max HP when hit by Electric moves; Electric immunity."),
    ),
    items = listOf(Item("lifeorb", "Life Orb", "Holder's attacks do 1.3\u00d7 damage, and it loses 1/10 its max HP after the attack."),
        Item("garchompite", "Garchompite", "If held by a Garchomp, this item allows it to Mega Evolve into Mega Garchomp."),
        Item("zeraorite", "Zeraorite", "If held by a Zeraora, this item allows it to Mega Evolve in battle."),),
    typeChart = mapOf(
        "Ice" to mapOf("Dragon" to 2.0, "Ground" to 2.0),
        "Dragon" to mapOf("Dragon" to 2.0),
        "Fairy" to mapOf("Dragon" to 2.0),
        "Fire" to mapOf("Dragon" to 0.5),
        "Poison" to mapOf("Ground" to 0.5),
        "Rock" to mapOf("Ground" to 0.5),
        "Electric" to mapOf("Ground" to 0.0, "Dragon" to 0.5, "Electric" to 0.5),
        "Grass" to mapOf("Dragon" to 0.5, "Ground" to 2.0),
        "Water" to mapOf("Dragon" to 0.5, "Ground" to 2.0),
    ),
)

internal val previewSamples = listOf(
    PokemonSample("garchomp", "Reg M-D", 18.7, 54.6, 48.8, SampleBuild("lifeorb", "roughskin", listOf("dragonclaw", "rockslide", "stompingtantrum", "protect"))),
)

internal fun previewDetailState(
    tab: DetailTab = DetailTab.STATS,
    id: String = "garchomp",
    shiny: Boolean = false,
    sp: Stats = Stats.ZERO,
    plus: Stat? = null,
): DetailUiState = buildDetail(
    DetailInputs(id, shiny = shiny, tab = tab, sp = sp, plus = plus), previewDetailData, previewSamples,
    favorites = setOf("garchomp"), calcAttackers = setOf("garchomp", "garchompmega"),
)
