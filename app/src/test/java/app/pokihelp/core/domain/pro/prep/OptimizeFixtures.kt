package app.pokihelp.core.domain.pro.prep

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.memberSide
import java.io.File

/** The owner's test cases for the optimizers (2026-12-27): Camerupt and Mega Camerupt into Mega Charizard Y, and the bundled usage file's top foes. */
object OptimizeFixtures {
    val data = RealData.data
    val usage by lazy { parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()).doubles!! }
    fun top(n: Int): List<ThreatSet> = threatSets(usage, data, n)

    /** A foe's usual set from the usage file, as the calc's defender. */
    fun usual(id: String): Side {
        val t = threatSets(usage, data, 200).first { it.mon.id == id }
        return memberSide(data, t.slot, battleSpecies(data, t.slot)!!)
    }

    /** A Trick Room Camerupt with a Protect set: Quiet, 32 HP / 2 Def / 32 SpA, Charcoal, Eruption. */
    val camerupt = Side(
        "camerupt", Nature.QUIET, Stats(32, 0, 2, 32, 0, 0), "charcoal", "eruption",
        setMoves = listOf("eruption", "heatwave", "earthpower", "protect"),
    )
    /** The usage file's Mega Camerupt: Quiet 32/0/2/32/0/0, Sheer Force. */
    val megaCamerupt = Side("cameruptmega", Nature.QUIET, Stats(32, 0, 2, 32, 0, 0), "cameruptite", "heatwave", setMoves = listOf("earthpower", "protect", "heatwave", "ancientpower"))
    val zard by lazy { usual("charizardmegay") }
    /** In Doubles, under Mega Charizard Y's own sun, as the calc sets it. */
    fun vsZard(attacker: Side) = CalcInputs(attacker, zard, Field(doubles = true, weather = Weather.SUN))
    /**
     * The owner's Trick Room team (2026-12-27 report): Mega Meganium, Clawitzer, Grimmsnarl, Farigiraf, Heatran with Air Balloon and
     * Swampert, usual sets ([app.pokihelp.core.domain.brain.ImproveOwnerTeamTest.ownerTeam] with Swampert in Primarina's place).
     */
    val ownerTeam by lazy {
        app.pokihelp.core.domain.brain.ImproveOwnerTeamTest.ownerTeam.toMutableList().also {
            it[5] = app.pokihelp.core.domain.brain.BrainFixtures.mon(
                "swampert", "waterfall", "highhorsepower", "icywind", "protect", item = "sitrusberry", nature = Nature.ADAMANT,
                sp = Stats(32, 32, 2, 0, 0, 0), ability = "torrent",
            )
        }.toList()
    }
    val sneasler by lazy {
        val t = threatSets(usage, data, 200).first { it.mon.id == "sneasler" }
        memberSide(data, t.slot, battleSpecies(data, t.slot)!!).copy(moveId = "closecombat", setMoves = t.slot.moves.filterNotNull())
    }
}
