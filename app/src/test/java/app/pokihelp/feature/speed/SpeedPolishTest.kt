package app.pokihelp.feature.speed

import androidx.lifecycle.SavedStateHandle
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.asBestPair
import app.pokihelp.core.domain.MetaSpeedEntry
import app.pokihelp.core.domain.MetaSpeedShare
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** J3: weather on the list and the pin, the You difference column, the meta outspeed share, the new actions. */
@OptIn(ExperimentalCoroutinesApi::class)
class SpeedPolishTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)

    // Garchomp Jolly 32 Spe -> 169; Rillaboom Adamant 0 Spe -> 105; Incineroar Careful 0 Spe -> 80.
    private val usage = usageFile(
        doubles = format(
            mon("garchomp", 1, 0.40, spreads = listOf(SpreadShare("Jolly:0/32/0/0/2/32", 0.5))),
            mon("rillaboom", 2, 0.30, spreads = listOf(SpreadShare("Adamant:32/32/0/0/2/0", 0.6))),
            mon("incineroar", 3, 0.25, spreads = listOf(SpreadShare("Careful:32/0/32/0/2/0", 0.7))),
        ),
    )
    private val garchomp = SpeedInputs(pin = PinConfig("garchomp", 32, SpeedNature.PLUS))

    @Test fun weatherDoublesRowsWhoseAbilityMatches() {
        val swim = sp("basculegion") // Swift Swim is one of its abilities
        assertTrue(weatherRush(swim, Weather.RAIN))
        assertFalse(weatherRush(swim, Weather.SUN))
        assertFalse(weatherRush(swim, Weather.NONE))
        val raw = statRow(swim, StatKind.SPE).raw
        assertEquals(Bench(raw.zero * 2, raw.n32 * 2, raw.max * 2), statRow(swim, StatKind.SPE, weather = Weather.RAIN).shown)
        assertEquals(raw, statRow(swim, StatKind.SPE, weather = Weather.RAIN).raw) // the small unmodified number stays
        assertEquals(Bench(raw.zero * 4, raw.n32 * 4, raw.max * 4), statRow(swim, StatKind.SPE, tailwind = true, weather = Weather.RAIN).shown)
        assertEquals(raw, statRow(swim, StatKind.SPE, weather = Weather.SUN).shown)
        val atk = statRow(swim, StatKind.ATK, weather = Weather.RAIN)
        assertEquals(atk.raw, atk.shown) // weather is Speed only
        assertEquals(statRow(sp("garchomp"), StatKind.SPE).raw, statRow(sp("garchomp"), StatKind.SPE, weather = Weather.RAIN).shown)
    }

    @Test fun thePinGetsItsOwnWeatherAbility() {
        val i = SpeedInputs(pin = PinConfig("basculegion", 32, SpeedNature.PLUS))
        val dry = buildSpeedState(data, i)
        assertEquals(dry.pinnedValue * 2, buildSpeedState(data, i.copy(weather = Weather.RAIN)).pinnedValue)
        assertEquals(dry.pinnedValue, buildSpeedState(data, i.copy(weather = Weather.SUN)).pinnedValue)
        assertEquals(169, buildSpeedState(data, garchomp.copy(weather = Weather.RAIN)).pinnedValue)
        // Off Spe the weather does nothing.
        assertEquals(buildSpeedState(data, i.copy(kind = StatKind.ATK)).pinnedValue, buildSpeedState(data, i.copy(kind = StatKind.ATK, weather = Weather.RAIN)).pinnedValue)
    }

    @Test fun eachRowCarriesItsDifferenceFromThePin() {
        val st = buildSpeedState(data, garchomp)
        val tiers = st.entries
        assertTrue(tiers.all { it.diff == 169 - it.row.key })
        assertTrue(buildSpeedState(data, SpeedInputs()).entries.all { it.diff == null })
        assertEquals("+12", signedDiff(12))
        assertEquals("-5", signedDiff(-5))
    }

    @Test fun spokenDifference() {
        assertEquals("Yours is 12 faster, you move first.", diffSpoken(12, Order.FIRST, StatKind.SPE, null))
        assertEquals("Yours is 5 slower, you move first.", diffSpoken(-5, Order.FIRST, StatKind.SPE, null)) // Trick Room
        assertEquals("Yours is 5 lower.", diffSpoken(-5, Order.LAST, StatKind.ATK, null))
        assertEquals("Ties yours at Max 169.", diffSpoken(15, Order.TIE, StatKind.SPE, "Max 169"))
    }

    @Test fun metaShareForThePin() {
        val st = buildSpeedState(data, garchomp, usage = usage.asBestPair())
        val m = st.meta!!
        assertEquals(listOf("rillaboom", "incineroar"), m.outspeeds.map { it.id })
        assertEquals("Outspeeds 67% of top 3, ties 1", metaSpeedText(m, trickRoom = false))
        assertEquals("Moves first vs 0% of top 3, ties 1", metaSpeedText(m, trickRoom = true))
        // Tailwind doubles the whole list, so the meta compare ignores it; Scarf is the pin's own and counts.
        assertEquals(m, buildSpeedState(data, garchomp.copy(tailwind = true), usage = usage.asBestPair()).meta)
        val scarf = garchomp.copy(pin = garchomp.pin!!.copy(mods = SpeedMods(scarf = true)))
        assertEquals(1.0, buildSpeedState(data, scarf, usage = usage.asBestPair()).meta!!.share, 1e-9)
        assertNull(buildSpeedState(data, garchomp, usage = null).meta)
        assertNull(buildSpeedState(data, garchomp, usage = usage.asBestPair(), doubles = false).meta) // the fixture has no singles
        assertNull(buildSpeedState(data, garchomp.copy(kind = StatKind.ATK), usage = usage.asBestPair()).meta)
        assertNull(buildSpeedState(data, garchomp.copy(teamMode = true), usage = usage.asBestPair()).meta)
        assertNull(buildSpeedState(data, SpeedInputs(), usage = usage.asBestPair()).meta)
    }

    @Test fun metaTextRounds() {
        fun e(n: Int) = List(n) { MetaSpeedEntry("x$it", "X", 100, 0.1) }
        val m = MetaSpeedShare(2.0 / 3, e(2), emptyList(), e(1))
        assertEquals("Outspeeds 67% of top 3", metaSpeedText(m, false))
        assertEquals("Moves first vs 33% of top 3", metaSpeedText(m, true))
    }

    @Test fun viewModelTypesWeatherRepinAndMeta() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val usageFlow = MutableStateFlow<UsageFile?>(null)
            val formatFlow = MutableStateFlow(BattleFormat.DOUBLES)
            val vm = SpeedViewModel(data, usage = usageFlow.map { it.asBestPair() }, format = formatFlow, work = kotlinx.coroutines.Dispatchers.Unconfined)
            vm.onTypes(setOf("Dragon", "Ground"))
            assertEquals(setOf("Dragon", "Ground"), vm.state.value.inputs.types)
            vm.onWeather(Weather.RAIN)
            assertEquals(Weather.RAIN, vm.state.value.inputs.weather)
            vm.onPin("garchomp")
            vm.onPinMods(SpeedMods(scarf = true, stage = 1))
            vm.onPin("weavile") // the Scarf was Garchomp's
            assertEquals(PinConfig("weavile", 32, SpeedNature.PLUS), vm.state.value.inputs.pin)
            vm.onPin(null)
            vm.onPin("garchomp")
            assertEquals(PinConfig("garchomp"), vm.state.value.inputs.pin) // after unpinning it starts fresh
            assertNull(vm.state.value.meta)
            usageFlow.value = usage
            assertNotNull(vm.state.value.meta)
            formatFlow.value = BattleFormat.SINGLES
            assertNull(vm.state.value.meta)
        } finally {
            releaseMain()
        }
    }

    // Review fixes

    @Test fun scarfAndParalysisMatchTheCalc() {
        assertEquals(126, effectiveSpeed(169, SpeedMods(scarf = true, paralyzed = true))) // calc: 253, then 253 * 50 / 100
        val pin = garchomp.copy(pin = garchomp.pin!!.copy(mods = SpeedMods(scarf = true, paralyzed = true)))
        assertEquals(126, buildSpeedState(data, pin).pinnedValue)
        assertEquals(84, effectiveSpeed(169, SpeedMods(paralyzed = true)))
        assertEquals(169, effectiveSpeed(169, SpeedMods(tailwind = true, paralyzed = true))) // 338 halved
    }

    @Test fun theYouColumnReservesTheWidestDifference() {
        assertEquals(4, diffChars(buildSpeedState(data, SpeedInputs()).entries)) // unpinned: the ordinary 4
        assertEquals(4, diffChars(buildSpeedState(data, garchomp).entries)) // an ordinary pin keeps the same width: no reflow
        val fast = garchomp.copy(tailwind = true, pin = garchomp.pin!!.copy(mods = SpeedMods(scarf = true, stage = 2)))
        val st = buildSpeedState(data, fast)
        val widest = st.entries.maxOf { signedDiff(it.diff!!).length }
        assertTrue(widest >= 4)
        assertEquals(widest.coerceAtLeast(4), diffChars(st.entries)) // "+1014" gets 5, never clipped
        assertEquals("+1014", signedDiff(1014))
    }

    @Test fun inputsSurviveProcessDeath() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val handle = SavedStateHandle()
            val vm = SpeedViewModel(data, saved = handle, work = kotlinx.coroutines.Dispatchers.Unconfined)
            vm.onPin("garchomp")
            vm.onPinMods(SpeedMods(scarf = true, stage = -1))
            vm.onWeather(Weather.RAIN)
            vm.onTypes(setOf("Dragon"))
            vm.onTailwind(true)
            val restored = SpeedViewModel(data, saved = SavedStateHandle(mapOf<String, Any?>("speed-inputs" to handle.get<String>("speed-inputs"))), work = kotlinx.coroutines.Dispatchers.Unconfined)
            assertEquals(vm.state.value.inputs, restored.state.value.inputs)
            assertEquals(vm.state.value.pinnedValue, restored.state.value.pinnedValue)
            // Unreadable saved data starts fresh instead of crashing.
            assertEquals(SpeedInputs(), SpeedViewModel(data, saved = SavedStateHandle(mapOf<String, Any?>("speed-inputs" to "{bad")), work = kotlinx.coroutines.Dispatchers.Unconfined).state.value.inputs)
        } finally {
            releaseMain()
        }
    }

    @Test fun trickRoomAndTieShowTheRealMargin() {
        // Trick Room: yours is 20 slower ("-20") and moves first (green).
        assertEquals(Order.FIRST, orderOf(100, 120, reversed = true))
        assertEquals("Yours is 20 slower, you move first.", diffSpoken(-20, Order.FIRST, StatKind.SPE, null))
        assertTrue(SPEED_HELP.lines.any { "Trick Room" in it && "a minus turns green" in it })
        // Pin at 122 = Garchomp's 0 SP: a tie on that column, but its Max (169) is 47 ahead, and that number is kept.
        val st = buildSpeedState(data, SpeedInputs(pin = PinConfig("garchomp", 0, SpeedNature.NEUTRAL)))
        val row = st.entries.first { it.row.species.id == "garchomp" }
        assertEquals(Order.TIE, row.vsPinned)
        assertEquals(-47, row.diff)
        assertEquals("Ties yours at 0 SP 122.", diffSpoken(row.diff!!, row.vsPinned!!, StatKind.SPE, row.tie))
    }

    @Test fun metaWeatherDoublesMetaSwiftSwimUsers() {
        val rain = usageFile(
            doubles = format(
                mon("basculegion", 1, 0.3, abilities = listOf(Share("swiftswim", 0.9), Share("adaptability", 0.1))),
                mon("incineroar", 2, 0.2),
            ),
        )
        val dry = metaSpeedIn(150, Weather.NONE, true, data, rain)!!
        val wet = metaSpeedIn(150, Weather.RAIN, true, data, rain)!!
        val id = sp("basculegion").id // the species id MetaSpeed reports
        val bascDry = (dry.outspeeds + dry.ties + dry.outspedBy).first { it.id == id }.speed
        val bascWet = (wet.outspeeds + wet.ties + wet.outspedBy).first { it.id == id }.speed
        assertEquals(bascDry * 2, bascWet)
        assertEquals(listOf(id), wet.outspedBy.map { it.id }) // now faster than 150
        assertEquals(listOf("incineroar"), wet.outspeeds.map { it.id })
        assertEquals(2, wet.total)
        assertEquals(dry, metaSpeedIn(150, Weather.SUN, true, data, rain)) // no Chlorophyll user: unchanged
    }

    @Test fun electricTerrainDoublesMetaSurgeSurfers() {
        val raichu = data.species.first { fieldRush(it, Weather.NONE, electric = true) }
        val f = usageFile(doubles = format(mon(raichu.id, 1, 0.3, abilities = listOf(Share("surgesurfer", 0.9))), mon("incineroar", 2, 0.2)))
        fun all(m: MetaSpeedShare) = m.outspeeds + m.ties + m.outspedBy
        val plain = metaSpeedIn(150, Weather.NONE, data, f.doubles)!!
        val lit = metaSpeedIn(150, Weather.NONE, data, f.doubles, electric = true)!!
        assertEquals(all(plain).first { it.id != "incineroar" }.speed * 2, all(lit).first { it.id != "incineroar" }.speed)
        assertEquals(all(plain).first { it.id == "incineroar" }.speed, all(lit).first { it.id == "incineroar" }.speed)
        // The pinned one counts it too: twice as fast, so it passes more.
        val pin = SpeedInputs(pin = PinConfig(raichu.id))
        assertEquals(1.0, buildSpeedState(data, pin.copy(electric = true), usage = usage.asBestPair()).meta!!.share, 1e-9)
    }

    @Test fun newGameDataKeepsWhatThePlayerSet() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val games = MutableStateFlow(data)
            val vm = SpeedViewModel(data, work = kotlinx.coroutines.Dispatchers.Unconfined, games = games)
            vm.onPin("garchomp"); vm.onWeather(Weather.RAIN)
            val faster = data.copy(species = data.species.map { if (it.id == "garchomp") it.copy(baseStats = it.baseStats.copy(spe = 150)) else it })
            val before = vm.state.value.pinnedValue
            games.value = faster
            assertTrue(vm.state.value.pinnedValue > before)
            assertEquals(Weather.RAIN, vm.state.value.inputs.weather)
            // A pin the new data no longer has is let go; the rest stays.
            games.value = data.copy(species = data.species.filter { it.id != "garchomp" })
            assertNull(vm.state.value.inputs.pin)
            assertEquals(Weather.RAIN, vm.state.value.inputs.weather)
        } finally {
            releaseMain()
        }
    }

    @Test fun modeSwitchClearsTheChips() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val vm = SpeedViewModel(data, work = kotlinx.coroutines.Dispatchers.Unconfined)
            vm.onPin("garchomp")
            vm.onPinMods(SpeedMods(scarf = true))
            vm.onTeamMode(true)
            assertEquals(SpeedMods(), vm.state.value.inputs.pin!!.mods)
            assertEquals("garchomp", vm.state.value.inputs.pin!!.speciesId)
        } finally {
            releaseMain()
        }
    }

    @Test fun aTeamMembersBuildChangesStatByStatAndClearKeepsThePokemon() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val vm = SpeedViewModel(data, work = kotlinx.coroutines.Dispatchers.Unconfined)
            vm.onPinAs(PinConfig("garchomp", 32, natureOf = Nature.JOLLY, spread = Stats(2, 32, 0, 0, 0, 32)))
            vm.onPinSp(10)
            val pin = vm.state.value.inputs.pin!!
            assertEquals(listOf(10, 32), listOf(StatKind.SPE, StatKind.ATK).map(pin::spFor)) // only the ranked stat moved
            vm.onPinNature(Nature.ADAMANT)
            assertEquals(SpeedNature.PLUS, vm.state.value.inputs.pin!!.natureFor(StatKind.ATK))
            vm.onEveryone(SpeedMods(paralyzed = true)); vm.onElectric(true); vm.onWeather(Weather.RAIN); vm.onTailwind(true); vm.onTrickRoom(true)
            vm.onPinMods(SpeedMods(scarf = true))
            vm.onClearModifiers()
            assertEquals("None", modifierSummary(vm.state.value.inputs))
            assertEquals("the pin's own stay", pin.copy(natureOf = Nature.ADAMANT, mods = SpeedMods(scarf = true)), vm.state.value.inputs.pin)
        } finally {
            releaseMain()
        }
    }
}
