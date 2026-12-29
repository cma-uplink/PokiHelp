package app.pokihelp.boards

import app.pokihelp.feature.tracker.matchRecordOf
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.asBestPair
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.BattleEngines
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.feature.teams.slotStats
import app.pokihelp.feature.tracker.DEF
import app.pokihelp.feature.tracker.FieldKey
import app.pokihelp.feature.tracker.GameLog
import app.pokihelp.feature.tracker.IdeasState
import app.pokihelp.feature.tracker.LoggedEvent
import app.pokihelp.feature.tracker.OppRead
import app.pokihelp.feature.tracker.Ref
import app.pokihelp.feature.tracker.SPD
import app.pokihelp.feature.tracker.TrackerSession
import app.pokihelp.feature.tracker.TrackerStage
import app.pokihelp.feature.tracker.TrackerState
import app.pokihelp.feature.tracker.liveView
import app.pokihelp.feature.tracker.readSession
import app.pokihelp.feature.tracker.theirStateOf

/** Batch 11's sample battle: a real log, replayed and read by the real engine. */
internal object TrackerSample {
    val data get() = BrainFixtures.data
    const val NOW = 1_798_450_000_000
    private val sets get() = MetaBrainFixture.usualSets
    private fun mine(id: String, item: String, vararg moves: String) = sets.getValue(id).let { it.copy(item = item, moves = if (moves.isEmpty()) it.moves else moves.toList()) }
    val TEAM by lazy {
        Team("rain", "Rain Balance", listOf(
            mine("pelipper", "damprock", "hurricane", "weatherball", "tailwind", "protect"), mine("archaludon", "leftovers"), mine("rillaboom", "assaultvest"),
            mine("garchomp", "choicescarf", "earthquake", "stompingtantrum", "dragonclaw", "rockslide"), mine("basculegion", "mysticwater"), mine("incineroar", "sitrusberry"),
        ))
    }
    val FOES = listOf("charizard", "venusaur", "whimsicott", "kingambit", "farigiraf", "sneasler")
    val setup by lazy { TrackerSession("s", NOW - 22 * 60_000, BattleFormat.DOUBLES, "rain", "Rain Balance", TEAM.slots, bestOf3 = true) }

    private fun foe(i: Int) = Ref(false, i)
    private fun my(i: Int) = Ref(true, i)
    /** Turn 4 of the first game, as the boards show it. */
    val battle by lazy {
        val chomp = slotStats(data, TEAM.slots[3])!!.hp
        val peli = slotStats(data, TEAM.slots[0])!!.hp
        val start = setup.copy(
            oppPreview = FOES, stage = TrackerStage.BATTLE, games = listOf(GameLog(myBrought = listOf(0, 1, 3, 4), myLeads = listOf(4, 3), oppLeads = listOf(0, 2), turns = listOf(
                listOf(LoggedEvent.Mega(foe(0), "charizardmegay")),
                listOf(LoggedEvent.Hp(foe(2), 0), LoggedEvent.SwitchIn(foe(3), 1)),
                listOf(LoggedEvent.Hp(foe(0), 0), LoggedEvent.SwitchIn(foe(5), 0), LoggedEvent.SwitchIn(my(0), 0), LoggedEvent.Field(FieldKey.WEATHER.key, Weather.RAIN.name), LoggedEvent.Hp(my(0), peli * 71 / 100)),
                listOf(
                    LoggedEvent.Move(my(0), "tailwind"), LoggedEvent.Move(foe(5), "direclaw", listOf(my(3)), listOf(chomp * 70 / 100), calculatedFor = listOf(my(3))), LoggedEvent.SetStatus(my(3), Status.POISON),
                    LoggedEvent.Hp(foe(5), 64), LoggedEvent.Item(foe(5), "whiteherb", gone = true), LoggedEvent.Stage(foe(5), DEF, -1), LoggedEvent.Stage(foe(5), SPD, -1),
                    LoggedEvent.Move(foe(5), "closecombat", listOf(my(3)), listOf(chomp * 38 / 100), calculatedFor = listOf(my(3))),
                ),
            ))),
        )
        read(start)
    }
    /** The second game, after one in which four of theirs showed something. */
    val second by lazy {
        val first = GameLog(myBrought = listOf(0, 1, 3, 4), myLeads = listOf(3, 4), oppLeads = listOf(2, 0), result = MatchResult.WIN, turns = listOf(listOf(
            LoggedEvent.Move(foe(2), "tailwind"), LoggedEvent.Move(foe(2), "moonblast", listOf(my(3)), listOf(null)), LoggedEvent.Item(foe(2), "focussash"),
            LoggedEvent.Move(foe(0), "heatwave"), LoggedEvent.Move(foe(0), "protect"), LoggedEvent.Item(foe(0), "charizarditey"),
            LoggedEvent.SwitchIn(foe(5), 0), LoggedEvent.Move(foe(5), "closecombat"), LoggedEvent.Move(foe(5), "direclaw"), LoggedEvent.Item(foe(5), "whiteherb"),
            LoggedEvent.SwitchIn(foe(3), 1), LoggedEvent.Move(foe(3), "suckerpunch"),
        )))
        read(battle.session.copy(games = listOf(first, battle.session.game)))
    }
    private val engine by lazy { BattleEngines.create(data, MetaBrainFixture.usageFile.doubles) }
    val usage by lazy { MetaBrainFixture.usageFile.asBestPair() }
    fun read(s: TrackerSession): TrackerState {
        val r = readSession(s, data)
        val field = r.fieldState(true)
        val opp = s.oppPreview.withIndex().filter { it.value != null }.associate { (j, id) ->
            val b = r.observations[j].fold(engine.inference.prior(id!!)) { b, o -> engine.inference.update(b, o) }
            j to OppRead(b, false, engine.inference.speed(b, theirStateOf(r.theirs[j], field), field), engine.inference.speed(b, TheirSpeedState(), field.copy(theirTailwind = false)),
                if (r.earlierSpeedSeen(j)) r.observations[j].take(r.gameStart[j]).fold(engine.inference.prior(id)) { x, o -> engine.inference.update(x, o) }.let { engine.inference.speed(it, TheirSpeedState(), field.copy(theirTailwind = false)) } else null)
        }
        return TrackerState(s, r, opp, engine)
    }
    /** The battle as the match log keeps it, won with a rating and a note. */
    val record by lazy { matchRecordOf(battle.session, battle.read, emptyMap(), MatchResult.WIN, "Fake Out stopped Tailwind", "a", NOW, 1_612) }
    val live by lazy { liveView(battle.session, battle.read, battle.opp!!).let { it.copy(matchups = engine.matchups(it.view)) } }
    val ideas by lazy { IdeasState.Ready(live, engine.turnIdeas(live.view, 3)) }
}
