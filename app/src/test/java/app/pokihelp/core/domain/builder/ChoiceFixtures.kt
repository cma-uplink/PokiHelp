package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GuidedBuild
import app.pokihelp.core.domain.brain.ImproveOwnerTeamTest
import app.pokihelp.core.domain.brain.MetaBrainFixture

/** The four example teams of the spec, and a choice printed as the player reads it. */
object ChoiceFixtures {
    val brain: DefaultTeamBrain get() = MetaBrainFixture.brain

    /** Mega Pinsir with Thrash and Quick Attack kept. */
    val pinsir: TeamSlot = mon("pinsir", "thrash", "quickattack", "closecombat", "protect", item = "pinsirite", nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32), ability = "moldbreaker").copy(keep = setOf(0, 1))
    val camerupt: TeamSlot by lazy { GuidedBuild(brain).anchorSlot("cameruptmega")!! }

    /** Mega Meganium, Clawitzer, Grimmsnarl, Farigiraf, Heatran and Swampert. */
    val meganium: List<TeamSlot> by lazy {
        ImproveOwnerTeamTest.ownerTeam.take(5) +
            mon("swampert", "waterfall", "highhorsepower", "icywind", "protect", item = "sitrusberry", nature = Nature.ADAMANT, sp = Stats(32, 32, 2, 0, 0, 0), ability = "torrent")
    }

    fun request(vararg slots: TeamSlot, problem: BuilderProblem? = null) = BuilderRequest(BuilderTask.AROUND, six(*slots), problem = problem)

    /** A choice with no clock, so a busy machine never changes a test's answer. */
    fun choose(r: BuilderRequest, place: Int? = null, b: DefaultTeamBrain = brain) = builderChoose(b, r, place, Long.MAX_VALUE / 2_000_000 / 1_000_000) {}

    fun BuilderChoice.all() = listOfNotNull(best) + alsoGood
    fun BuilderChoice.shown() = listOfNotNull(best) + alsoGood.take(BuilderChoice.SHOWN - 1)

    fun print(label: String, c: BuilderChoice, max: Int = 6) {
        println("=== $label: ${c.title}")
        c.alreadyFine?.let { println("    fine: $it") }
        c.shortBecause?.let { println("    short: $it") }
        c.all().take(max).forEachIndexed { i, p ->
            println("  ${if (i == 0) "BEST" else "also"} ${p.speciesId} #${brain.usageRank(p.speciesId)} [${p.kind.label}] ${"%+.1f".format(p.gain)} ${p.set.nature} ${p.set.item} ${p.set.ability} ${p.set.moves.filterNotNull()}")
            p.good.forEach { println("      + ${it.text}") }
            p.catches.forEach { println("      ! ${it.text}") }
            p.betterWhen?.let { println("      = $it") }
            p.betterAt.forEach { println("      > $it") }
            p.worseAt.forEach { println("      < $it") }
        }
        if (c.all().size > max) println("  more: ${c.all().drop(max).joinToString { "${it.speciesId} [${it.kind}]" }}")
    }

    fun print(v: OwnVerdict) {
        println("=== own ${v.speciesId}: ${v.fit.label} place ${v.place} gain ${v.gain?.let { "%+.1f".format(it) }} ${v.impossible ?: ""}")
        v.good.forEach { println("      + ${it.text}") }
        v.catches.forEach { println("      ! ${it.text}") }
    }
}
