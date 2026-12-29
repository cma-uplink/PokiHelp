package app.pokihelp.feature.builder

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.builder.BuildStep
import app.pokihelp.core.domain.builder.BuilderCheck
import app.pokihelp.core.domain.builder.BuilderChoice
import app.pokihelp.core.domain.builder.BuilderPick
import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderResult
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.ChangeLimit
import app.pokihelp.core.domain.builder.FinishedTeam
import app.pokihelp.core.domain.builder.FinishedTeams
import app.pokihelp.core.domain.builder.HelpKind
import app.pokihelp.core.domain.builder.LockConflict
import app.pokihelp.core.domain.builder.OwnFit
import app.pokihelp.core.domain.builder.OwnVerdict
import app.pokihelp.core.domain.builder.StepView
import app.pokihelp.core.domain.builder.StyleNeed
import app.pokihelp.core.domain.builder.TeamBuilder

/** A Mega Pinsir team with a hole against Rock, and what the builder could say about it: the words are as long as the real ones. */
object BuilderSamples {
    private fun set(id: String, ability: String, item: String, nature: Nature, sp: Stats, vararg moves: String) = TeamSlot(id, ability, item, nature, sp, moves.toList())

    val pinsir = set("pinsir", "hypercutter", "pinsirite", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "bodyslam", "closecombat", "quickattack", "protect")
    val whimsicott = set("whimsicott", "prankster", "focussash", Nature.TIMID, Stats(2, 0, 0, 32, 0, 32), "tailwind", "moonblast", "encore", "protect")
    val incineroar = set("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 0, 10, 0, 24, 0), "fakeout", "partingshot", "flareblitz", "knockoff")
    val garchomp = set("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "earthquake", "dragonclaw", "rockslide", "protect")
    val gholdengo = set("gholdengo", "goodasgold", "leftovers", Nature.MODEST, Stats(20, 0, 0, 32, 0, 14), "makeitrain", "shadowball", "protect", "nastyplot")
    val rillaboom = set("rillaboom", "grassysurge", "assaultvest", Nature.ADAMANT, Stats(32, 20, 0, 0, 14, 0), "fakeout", "grassyglide", "woodhammer", "uturn")
    val swampert = set("swampert", "damp", "mysticwater", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "wavecrash", "highhorsepower", "icepunch", "protect")
    val corviknight = set("corviknight", "mirrorarmor", "rockyhelmet", Nature.IMPISH, Stats(32, 0, 32, 0, 2, 0), "bravebird", "ironhead", "tailwind", "protect")
    val archaludon = set("archaludon", "stamina", "chopleberry", Nature.MODEST, Stats(32, 0, 2, 32, 0, 0), "flashcannon", "dragonpulse", "bodypress", "protect")
    val milotic = set("milotic", "competitive", "lumberry", Nature.BOLD, Stats(32, 0, 32, 2, 0, 0), "muddywater", "icywind", "recover", "protect")
    val sylveon = set("sylveon", "pixilate", "choicescarf", Nature.MODEST, Stats(20, 0, 0, 32, 0, 14), "hypervoice", "psyshock", "shadowball", "hyperbeam")
    val kingambit = set("kingambit", "defiant", "blackglasses", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "kowtowcleave", "suckerpunch", "ironhead", "protect")

    val team = listOf(pinsir, whimsicott, incineroar, garchomp, gholdengo, rillaboom)
    val empty = List(TEAM_SIZE) { TeamSlot() }

    fun score(total: Double) = TeamScore(total, emptyList(), Grade.entries.first { total >= it.min }, TEAM_SIZE)
    private fun good(text: String) = Reason(text, text, 1.0, Tone.GOOD)
    private fun bad(text: String) = Reason(text, text, -1.0, Tone.BAD)
    fun put(at: Int, slot: TeamSlot, slots: List<TeamSlot> = team) = slots.toMutableList().also { it[at] = slot }

    val swap = Change(
        5, ChangeKind.SWAP, "Slot 6", "Rillaboom", "Swampert",
        "Beats their Tyranitar: OHKO with High Horsepower, its Rock Slide needs 4 hits\nBeats their Kingambit: 2HKO with High Horsepower, its Sucker Punch needs 3 hits\nLoses: their Rillaboom (its Grassy Glide OHKOs Swampert; Rillaboom took 3 hits)",
        4.6, "Often paired with Pinsir · In 3 of 12 top teams",
    ) { swampert }
    val item = Change(3, ChangeKind.ITEM, "Garchomp", "Life Orb", "Choice Scarf", "Outspeeds their Dragapult and Sneasler", 1.9) { it.copy(item = "choicescarf") }
    val points = Change(2, ChangeKind.SET, "Incineroar", "24 SpD", "16 SpD and 8 Spe", "Moves before their Incineroar", 0.7) { it.copy(sp = Stats(32, 0, 10, 0, 16, 8)) }
    val more = Change(4, ChangeKind.SWAP, "Slot 5", "Gholdengo", "Corviknight", "Takes Earthquake and Rock Slide from Garchomp\nLoses: their Sylveon (was a 2HKO with Make It Rain)", -0.8, "Live rank #38") { corviknight }

    fun pick(at: Int, slot: TeamSlot, kind: HelpKind, gain: Double, good: List<String>, catches: List<String>, whenWords: String? = null, better: List<String> = emptyList(), worse: List<String> = emptyList(), owned: Boolean = false) =
        BuilderPick(slot.speciesId!!, at, slot, kind, good.map(::good), catches.map(::bad), gain, put(at, slot), owned, whenWords, better, worse)

    val best = pick(
        5, swampert, HelpKind.HITS_BACK, 4.6,
        listOf("Takes Tyranitar's Rock Slide for 21 to 25% and knocks it out with High Horsepower", "Beats 3 of the 4 top Pokémon with Rock moves"),
        listOf("Rillaboom's Grassy Glide knocks it out in one hit"), owned = true,
    )
    val others = listOf(
        pick(5, corviknight, HelpKind.SAFE, 2.8, listOf("Immune to Earthquake, takes Rock Slide for 30%"), listOf("Hits Tyranitar for only 24 to 29%"), "you also want a second Tailwind", listOf("Intimidate raises nothing against it", "a second Tailwind if Whimsicott falls"), listOf("it can't knock out Tyranitar")),
        pick(5, kingambit, HelpKind.THREATENS, 2.1, listOf("Threatens Tyranitar with Iron Head: 88 to 104%"), listOf("Weak to Fighting, as your Gholdengo's partner"), "they bring Intimidate", listOf("it gains Attack from Intimidate"), listOf("Rock Slide hits it for 38%", "it is slower under Tailwind")),
        pick(5, rillaboom.copy(moves = listOf("fakeout", "grassyglide", "highhorsepower", "uturn")), HelpKind.BLOCKS, 0.6, listOf("Fake Out stops one Rock Slide on turn 1"), listOf("Only one turn, and not against Ghost types")),
        pick(5, archaludon, HelpKind.FILLS, 0.4, listOf("Resists Rock and gets bulkier with each hit"), listOf("Earthquake from Garchomp knocks it out in two hits"), "it rains"),
        pick(5, milotic, HelpKind.SAFE, -0.3, listOf("Takes any single Rock move and heals it back"), listOf("The team gets slower and loses Fake Out"), "they lower your stats"),
    )
    val choice = BuilderChoice("Who helps against Rock attacks?", best, others)

    val result = BuilderResult(
        BuilderRequest(BuilderTask.BETTER, team), score(69.2), score(76.4), listOf(swap, item, points),
        listOf("Tyranitar", "Kingambit", "Dragapult", "Sneasler", "Incineroar").map { "Their $it" }, listOf("Their Rillaboom: its Grassy Glide knocks out Swampert"), listOf(more),
        lockCost = "Keeping Garchomp's moves costs 1.8 points.",
    )
    val nothing = BuilderResult(
        BuilderRequest(BuilderTask.BETTER, team), score(86.1), score(86.1), emptyList(), emptyList(), emptyList(), listOf(more),
        verdict = "Nothing scored higher. Your team beats 16 of the top 20; the risk left is Tyranitar in the sand.",
    )

    val risky = OwnVerdict(
        "sylveon", OwnFit.RISKY, listOf(good("Hyper Voice hits both of their Pokémon for 40 to 48%"), good("Beats their Garchomp and Dragapult")),
        listOf(bad("Your team would have two slow attackers and no Trick Room"), bad("Kingambit's Iron Head knocks it out in one hit"), bad("Without Rillaboom you lose Fake Out")), 5, put(5, sylveon), -5.2,
    )

    val conflict = BuilderCheck(listOf(LockConflict(setOf(3, 4), "Garchomp and Gholdengo are both locked with Leftovers. A team may hold each item only once: free one of them.")))
    fun styleNeed(r: BuilderRequest) = BuilderCheck(
        style = StyleNeed("Trick Room needs a setter and two slow attackers: at least 3 Pokémon would change, and you allow 2.", 3, setOf(1), r.copy(limit = ChangeLimit.ANY), r.copy(style = BuilderStyle.ANY)),
    )

    val teams = FinishedTeams(
        listOf(
            FinishedTeam(put(5, swampert), score(84.2), "Tailwind with Mega Pinsir", null, listOf("Beats 16 of the top 20"), listOf("Tyranitar in the sand")),
            FinishedTeam(listOf(pinsir, corviknight, milotic, kingambit, sylveon, incineroar), score(80.6), "Bulky balance", "Slower, but it switches into almost everything", listOf("Beats 14 of the top 20"), listOf("Trick Room teams")),
        ),
        "Only two teams play differently enough within these limits.",
    )
}

/** Answers with the samples, or with what a test sets. [calls]: what was asked, in order. */
class FakeTeamBuilder(
    var checks: (BuilderRequest) -> BuilderCheck = { BuilderCheck() },
    var improves: (BuilderRequest) -> BuilderResult = { BuilderSamples.result.copy(request = it) },
    var scores: (List<Change>) -> TeamScore = { c -> BuilderSamples.score(69.2 + c.sumOf { it.gain } * 0.9) },
    var chooses: (BuilderRequest) -> BuilderChoice = { r ->
        val left = (listOf(BuilderSamples.best) + BuilderSamples.others).filter { it.speciesId !in r.exclude }
        BuilderSamples.choice.copy(best = left.firstOrNull(), alsoGood = left.drop(1))
    },
    var owns: (String) -> OwnVerdict = { BuilderSamples.risky.copy(speciesId = it) },
    var finishes: (BuilderRequest) -> FinishedTeams = { BuilderSamples.teams },
) : TeamBuilder {
    val calls = ArrayList<String>()

    override fun check(request: BuilderRequest): BuilderCheck { calls += "check"; return checks(request) }
    override fun improve(request: BuilderRequest, cancel: () -> Unit, onProgress: (BuilderProgress) -> Unit): BuilderResult {
        calls += "improve"; cancel(); onProgress(BuilderProgress(0.4f, "Trying Swampert")); return improves(request)
    }
    override fun scoreOf(slots: List<TeamSlot>, changes: List<Change>, cancel: () -> Unit): TeamScore { calls += "score"; cancel(); return scores(changes) }
    override fun choose(request: BuilderRequest, place: Int?, cancel: () -> Unit): BuilderChoice { calls += "choose $place"; cancel(); return chooses(request) }
    override fun ownChoice(request: BuilderRequest, speciesId: String, place: Int?, cancel: () -> Unit): OwnVerdict { calls += "own $speciesId"; cancel(); return owns(speciesId) }
    override fun step(request: BuilderRequest, step: BuildStep, cancel: () -> Unit): StepView { calls += "step $step"; return StepView(step, request.slots) }
    override fun finish(request: BuilderRequest, cancel: () -> Unit, onProgress: (BuilderProgress) -> Unit): FinishedTeams { calls += "finish"; cancel(); return finishes(request) }
}
