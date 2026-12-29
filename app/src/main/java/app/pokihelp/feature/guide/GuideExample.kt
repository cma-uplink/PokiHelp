package app.pokihelp.feature.guide

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.PartScore
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.builder.BuildStep
import app.pokihelp.core.domain.builder.BuilderChoice
import app.pokihelp.core.domain.builder.BuilderPick
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.FinishedTeam
import app.pokihelp.core.domain.builder.FinishedTeams
import app.pokihelp.core.domain.builder.HelpKind
import app.pokihelp.core.domain.builder.OwnFit
import app.pokihelp.core.domain.builder.OwnVerdict
import app.pokihelp.core.domain.builder.SpeedChoice
import app.pokihelp.core.domain.builder.StepView
import app.pokihelp.core.domain.builder.Stopper
import app.pokihelp.feature.builder.BuildUi
import app.pokihelp.feature.teams.page.AnalysisCache
import app.pokihelp.feature.teams.page.AnalysisInput
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.SummaryPart
import app.pokihelp.feature.teams.page.TeamAnalysis
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.analysisPart

/**
 * The team the lessons show: built around Mega Pinsir, ready made, held in memory and never saved. Its lines are what the builder said about
 * this very team, so the lessons need no search.
 */
internal object GuideExample {
    const val NAME = "Example"
    const val MAIN = "pinsirmega"

    private fun slot(id: String, ability: String, item: String, nature: Nature, sp: Stats, vararg moves: String, keep: Set<Int> = emptySet(), locks: SlotLocks = SlotLocks.NONE) =
        TeamSlot(id, ability, item, nature, sp, moves.toList(), keep = keep, locks = locks)

    private fun sp(hp: Int = 0, atk: Int = 0, def: Int = 0, spa: Int = 0, spd: Int = 0, spe: Int = 0) = Stats(hp, atk, def, spa, spd, spe)

    val pinsir = slot("pinsir", "moxie", "pinsirite", Nature.ADAMANT, sp(hp = 15, atk = 32, spe = 19), "thrash", "quickattack", "closecombat", "lunge")
    val whimsicott = slot("whimsicott", "prankster", "focussash", Nature.TIMID, sp(hp = 2, spa = 32, spe = 32), "tailwind", "moonblast", "encore", "energyball")
    val incineroar = slot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, sp(hp = 28, def = 2, spd = 10, spe = 26), "fakeout", "partingshot", "flareblitz", "darkestlariat")
    val gholdengo = slot("gholdengo", "goodasgold", "lifeorb", Nature.MODEST, sp(hp = 2, spa = 32, spe = 32), "makeitrain", "shadowball", "protect", "nastyplot")
    val garchomp = slot("garchomp", "roughskin", "choicescarf", Nature.ADAMANT, sp(hp = 2, atk = 32, spe = 32), "dragonclaw", "rockslide", "earthquake", "stompingtantrum")
    val milotic = slot("milotic", "competitive", "leftovers", Nature.CALM, sp(hp = 32, def = 14, spd = 20), "protect", "scald", "icebeam", "muddywater")
    val archaludon = slot("archaludon", "stamina", "leftovers", Nature.MODEST, sp(hp = 32, spa = 32, spd = 2), "electroshot", "protect", "dragonpulse", "flashcannon")
    val armarouge = slot("armarouge", "flashfire", "lifeorb", Nature.MODEST, sp(hp = 32, spa = 32, spe = 2), "protect", "heatwave", "armorcannon", "wideguard")
    val raichu = slot("raichu", "lightningrod", "expertbelt", Nature.JOLLY, sp(hp = 2, atk = 32, spe = 32), "fakeout", "volttackle", "voltswitch", "feint")
    val talonflame = slot("talonflame", "galewings", "sharpbeak", Nature.JOLLY, sp(hp = 2, atk = 32, spe = 32), "tailwind", "bravebird", "flareblitz", "protect")
    val hatterene = slot("hatterene", "magicbounce", "sitrusberry", Nature.CALM, sp(hp = 32, def = 20, spd = 14), "healpulse", "dazzlinggleam", "psychic", "protect")

    /** The finished six, in the order of the slot lessons ([slotOf]). */
    val six = listOf(pinsir, whimsicott, incineroar, gholdengo, garchomp, milotic)

    /** Every set that is shown, for the test that the game has them all. */
    val sets = six + listOf(archaludon, armarouge, raichu, talonflame, hatterene)

    val team = Team("guide-example", NAME, six)
    val emptyTeam = Team("guide-example-empty", NAME)

    private fun good(text: String) = Reason(text, text, tone = Tone.GOOD)
    private fun warn(text: String) = Reason(text, text, tone = Tone.WARN)
    private fun bad(text: String) = Reason(text, text, tone = Tone.BAD)

    private fun padded(vararg s: TeamSlot) = s.toList() + List(TEAM_SIZE - s.size) { TeamSlot() }

    private val started = pinsir.copy(keep = setOf(0, 1))
    private val alone = padded(started)
    private val two = padded(started, archaludon)
    private val three = padded(started, archaludon, whimsicott)

    private fun pick(before: List<TeamSlot>, set: TeamSlot, kind: HelpKind, good: List<Reason> = emptyList(), catches: List<Reason> = emptyList(), betterWhen: String? = null): BuilderPick {
        val place = before.indexOfFirst { it.speciesId == null }
        return BuilderPick(set.speciesId!!, place, set, kind, good, catches, 0.0, before.mapIndexed { i, s -> if (i == place) set else s }, betterWhen = betterWhen)
    }

    private val job = listOf(
        good("Physical attacker, base 105 Speed: fast, and it wants to hit first"),
        good("Knocks out 7 of the top 20 in one hit: Sneasler (Thrash), Rillaboom (Thrash) and 5 more"),
        good("Thrash and Quick Attack become Flying through Aerilate"),
        warn("Thrash goes on for two or three turns, hits a foe you can't choose and leaves Mega Pinsir confused"),
    )

    private val speeds = listOf(
        SpeedChoice(
            BuilderStyle.TAILWIND, SpeedPlan.TAILWIND, listOf("Also moves before Sneasler, Garchomp, Whimsicott and 3 more", "Doubles your whole side's Speed"),
            listOf("Lasts four turns, and a partner spends a turn on it"), advised = true, firstBefore = 14, firstAfter = 20, of = 20,
        ),
        SpeedChoice(BuilderStyle.TRICK_ROOM, SpeedPlan.TRICK_ROOM, emptyList(), listOf("It is fast itself, so Trick Room lets foes move first"), advised = false, firstBefore = 14, firstAfter = 6, of = 20),
        SpeedChoice(BuilderStyle.ANY, SpeedPlan.NONE, listOf("Costs no turn"), emptyList(), advised = false, firstBefore = 14, firstAfter = 14, of = 20),
    )

    private val stoppers = listOf(
        Stopper("Rock", 4.0, listOf("Garchomp"), listOf("Rock Slide: 80 to 95%")),
        Stopper("Fire", 2.0, listOf("Incineroar", "Mega Charizard Y"), listOf("Flare Blitz: 85 to 100%", "Weather Ball: 197 to 233%")),
        Stopper("Flying", 2.0, listOf("Mega Salamence", "Pelipper"), listOf("Hyper Voice: 92 to 109%", "Hurricane: 108 to 127%")),
        Stopper("Electric", 2.0, listOf("Archaludon", "Mega Raichu Y"), listOf("Electro Shot: 110 to 131%", "Zap Cannon: 143 to 170%")),
        Stopper("Ice", 2.0, listOf("Milotic"), listOf("Ice Beam: 51 to 61%")),
    )

    private val helpers = BuilderChoice(
        "Who helps Mega Pinsir against Rock?",
        pick(
            alone, archaludon, HelpKind.SAFE,
            listOf(good("Takes Garchomp's Rock Slide: 8 to 10%"), good("Beats Garchomp: Dragon Pulse knocks it out in one hit, while its Stomping Tantrum needs 2"), good("Speed 137: under Tailwind it moves before 20 of the top 20")),
            listOf(bad("Weak to Ground and Fighting: Garchomp's Earthquake hits it hard")),
        ),
        listOf(
            pick(alone, armarouge, HelpKind.BLOCKS, listOf(good("Wide Guard blocks Rock Slide for both"), good("Flash Fire takes the Fire attacks")), listOf(bad("Loses to Garchomp one against one")), "you want Mega Pinsir to stay in and keep attacking"),
            pick(alone, milotic, HelpKind.HITS_BACK, listOf(good("Takes Rock Slide and hits back with Ice Beam")), listOf(bad("Slow: most foes move first")), "you want one that lasts long"),
        ),
    )

    private val tailwind = BuilderChoice(
        "Who sets Tailwind?",
        pick(
            two, whimsicott, HelpKind.FILLS,
            listOf(good("Sets Tailwind for Mega Pinsir and beats 4 of the top 20"), good("Prankster: its Tailwind goes first")),
            listOf(bad("One against one it loses to Sneasler, Rillaboom, Kingambit and 12 more")),
        ),
        listOf(pick(two, talonflame, HelpKind.FILLS, listOf(good("Gale Wings: Tailwind and Brave Bird go first at full HP")), listOf(bad("Rock Slide knocks it out in one hit")), "you want one that also fights")),
    )

    private val holes = BuilderChoice(
        "Who helps Mega Pinsir against Fire, Flying and 3 more?",
        pick(
            three, raichu, HelpKind.THREATENS,
            listOf(good("Beats Mega Charizard Y: Volt Tackle knocks it out in one hit, and Raichu moves first (Speed 178 against 124)"), good("Fake Out stops one foe for a turn while Mega Pinsir attacks")),
            listOf(bad("Takes hits badly: most strong attacks knock it out in one")),
        ),
        listOf(
            pick(three, milotic, HelpKind.SAFE, listOf(good("Takes Heat Wave and Flare Blitz well")), listOf(bad("Slow: most foes move first")), "you want one that lasts long"),
            pick(three, hatterene, HelpKind.FILLS, listOf(good("Heal Pulse keeps Mega Pinsir in longer")), listOf(bad("Slow, and Tailwind does not help it much")), "you want to keep Mega Pinsir healthy"),
        ),
    )

    private val gaps = listOf(
        bad("Nobody can come in on Incineroar's Flare Blitz"), bad("Nobody can come in on Basculegion-M's Wave Crash"), bad("Nobody can come in on Mega Charizard Y's Heat Wave or Weather Ball"),
    )

    private fun score(total: Double, grade: Grade) = TeamScore(
        total,
        listOf(
            PartScore(Part.COVERAGE, 9.4, 10.0, listOf(good("Hits 17 of 18 types hard"))),
            PartScore(Part.THREATS, 15.8, 20.0, listOf(good("Has an answer to 18 of the top 20"))),
            PartScore(Part.SPEED_CONTROL, 8.6, 10.0, listOf(good("Whimsicott sets Tailwind"))),
            PartScore(Part.SWITCH_INS, 4.1, 8.0, listOf(warn("Few safe switches into strong Fire attacks"))),
        ),
        grade, TEAM_SIZE,
    )

    val score: TeamScore = score(79.0, Grade.A)

    private val finished = FinishedTeams(
        listOf(
            FinishedTeam(
                six, score, "Tailwind: start with Whimsicott and Incineroar", null,
                listOf("Has an answer to 18 of the top 20, one against one", "Mega Pinsir beats the most: 13"), listOf("Sylveon: only Gholdengo beats it"),
            ),
            FinishedTeam(
                listOf(pinsir, whimsicott, archaludon, incineroar, garchomp, hatterene), score(74.0, Grade.B), "Tailwind: start with Whimsicott and Mega Pinsir", "Archaludon and Hatterene for Gholdengo and Milotic",
                listOf("Has an answer to 16 of the top 20, one against one"), listOf("Mega Charizard Y: only Garchomp beats it"),
            ),
        ),
        "No third team is about as good and plays differently.",
    )

    /** What "Choose my own" says about a Pokémon that fits, but with a catch. Shown over the step where partners are chosen. */
    val verdict = OwnVerdict(
        "talonflame", OwnFit.CATCH, listOf(good("Sets Tailwind, and Gale Wings makes it go first"), good("Takes Fire attacks for Mega Pinsir")),
        listOf(bad("Rock Slide knocks out both: they share the ×4 weakness")), 1, padded(started, talonflame), null,
    )
    val verdictTeam: List<TeamSlot> = alone

    /** The builder's page for [page]; null for a page that is not one of its steps. */
    fun build(page: GuidePage): BuildUi? = when (page) {
        GuidePage.BUILD_START -> BuildUi(styles = BuilderStyle.entries)
        GuidePage.BUILD_SET -> at(BuildStep.SET, alone, StepView(BuildStep.SET, alone, lines = job, formNote = "Numbers after Mega Evolving"))
        GuidePage.BUILD_SPEED -> at(BuildStep.SPEED, alone, StepView(BuildStep.SPEED, alone, speeds = speeds))
        GuidePage.BUILD_STOPS -> at(BuildStep.STOPS, alone, StepView(BuildStep.STOPS, alone, lines = listOf(warn("Intimidate from Incineroar weakens its hits")), stoppers = stoppers))
        GuidePage.BUILD_HELP, GuidePage.BUILD_OWN -> at(BuildStep.HELP, alone, StepView(BuildStep.HELP, alone, choices = listOf(helpers)))
        GuidePage.BUILD_SUPPORT -> at(BuildStep.SUPPORT, two, StepView(BuildStep.SUPPORT, two, lines = listOf(warn("Nobody sets Tailwind yet")), choices = listOf(tailwind)))
        GuidePage.BUILD_GAPS -> at(BuildStep.GAPS, three, StepView(BuildStep.GAPS, three, lines = gaps, choices = listOf(holes)))
        GuidePage.BUILD_DONE -> at(BuildStep.FINISH, six, null).copy(finished = finished)
        else -> null
    }

    private fun at(step: BuildStep, slots: List<TeamSlot>, view: StepView?) =
        BuildUi(MAIN, slots, step, reached = step, style = if (step >= BuildStep.SPEED) BuilderStyle.TAILWIND else BuilderStyle.ANY, styles = BuilderStyle.entries, view = view)

    /** The place in [six] a slot card opens. */
    fun slotOf(page: GuidePage): Int? = when (page) {
        GuidePage.SLOT_PINSIR, GuidePage.NATURES -> 0
        GuidePage.SLOT_WHIMSICOTT -> 1
        GuidePage.SLOT_INCINEROAR -> 2
        GuidePage.SLOT_GARCHOMP -> 4
        GuidePage.SLOT_MILOTIC -> 5
        else -> null
    }

    fun tabOf(page: GuidePage): TeamTab = when (page) {
        GuidePage.TEAM_DEFENSE -> TeamTab.DEFENSE
        GuidePage.TEAM_OFFENSE -> TeamTab.OFFENSE
        GuidePage.TEAM_THREATS -> TeamTab.THREATS
        GuidePage.TEAM_SPEED -> TeamTab.SPEED
        GuidePage.TEAM_DAMAGE -> TeamTab.DAMAGE
        else -> TeamTab.SUMMARY
    }

    /** A few well-known foes: enough to show what a tab says, and quick to work out. */
    private val foes = listOf("incineroar", "garchomp", "sneasler", "rillaboom", "kingambit", "sylveon", "archaludon", "whimsicott")

    /** The team page's tabs, each really worked out for the example against [foes]; only the grade is ready made. CPU work: off the main thread. */
    fun analysis(data: GameData, rosterIds: Set<String>, cancel: () -> Unit): TeamAnalysis {
        val input = AnalysisInput(data, rosterIds, six, doubles = true, brain = null, foes = Foes.Top(foes.filter { it in data.speciesById }))
        val cache = AnalysisCache()
        return TeamTab.entries.fold(TeamAnalysis(input)) { a, t ->
            val part = analysisPart(t, input, cache, cancel)
            a.with(t, if (part is SummaryPart) part.copy(score = score) else part)
        }
    }
}
