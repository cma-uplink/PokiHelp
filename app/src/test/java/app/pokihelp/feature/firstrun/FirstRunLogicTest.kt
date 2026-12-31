package app.pokihelp.feature.firstrun

import org.junit.Assert.assertEquals
import org.junit.Test
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BlocksStore
import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.FirstRunAnswers
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.StoreFile
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.feature.backup.DamageCheck
import app.pokihelp.feature.backup.DamagedPart
import app.pokihelp.feature.ranked.SeasonStore
import app.pokihelp.tempPrefsFile
import app.pokihelp.tempPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File

class FirstRunLogicTest {
    private val all = FirstRunAnswers(format = true, pick = true, look = true, view = true, extras = true, team = true, done = true)

    @Test fun eachAnswerOpensTheNextQuestion() {
        var a = FirstRunAnswers()
        assertEquals(FirstRunStep.FORMAT, firstRunStep(a))
        a = a.copy(format = true); assertEquals(FirstRunStep.PICK, firstRunStep(a))
        a = a.copy(pick = true, team = true); assertEquals(FirstRunStep.LOOK, firstRunStep(a))
        a = a.copy(look = true); assertEquals(FirstRunStep.VIEW, firstRunStep(a))
        a = a.copy(view = true); assertEquals(FirstRunStep.EXTRAS, firstRunStep(a))
        a = a.copy(extras = true); assertEquals(FirstRunStep.TEAM, firstRunStep(a))
        assertEquals("without a Pokémon there is no team to wait for", FirstRunStep.DONE, firstRunStep(a.copy(team = false)))
        assertEquals(all, a.copy(done = true))
        assertEquals(FirstRunStep.DONE, firstRunStep(all))
        assertEquals(5, FIRST_RUN_QUESTIONS)
    }

    /** A user who finished first run before the newer questions existed is never asked again. */
    @Test fun finishedBeforeTheNewQuestionsIsDone() = assertEquals(FirstRunStep.DONE, firstRunStep(FirstRunAnswers(format = true, done = true)))

    /** Shortcuts wait under the overlay (and while the flags load); the conflated channel keeps them. */
    @Test fun externalNavWaitsForFirstRun() {
        assertEquals(false, shouldHandleExternalNav(null))
        assertEquals(false, shouldHandleExternalNav(FirstRunStep.FORMAT))
        assertEquals(false, shouldHandleExternalNav(FirstRunStep.VIEW))
        assertEquals(false, shouldHandleExternalNav(FirstRunStep.TEAM))
        assertEquals(true, shouldHandleExternalNav(FirstRunStep.DONE))
    }

    /** The settings of a phone whose settings file is damaged, and the check that finds it. */
    private fun damagedSettings(): Pair<Preferences, DamageCheck> {
        val file = tempPrefsFile().apply { writeBytes(ByteArray(40) { 9 }) }
        val prefs = Preferences(tempPrefsStore(file), StoreFile(file, File(file.path + ".aside")))
        fun memory() = MemoryPrefsStore()
        return prefs to DamageCheck(TeamsStore(memory()), MatchLogStore(memory()), CollectionStore(memory()), SeasonStore(memory()), BlocksStore(memory()), prefs)
    }

    /** A settings file that can't be read asks nothing: no answer could be saved, so the questions would come back at every start. */
    @Test fun aDamagedSettingsFileIsNoFirstRun() = runBlocking {
        val (prefs, damage) = damagedSettings()
        assertEquals(FirstRunStep.DONE, firstRunSteps(prefs).first())
        assertEquals("the pop-up has its reason", listOf(DamagedPart.Settings), damage.find())
        // After Start fresh nothing is known about the user, so the questions come once more.
        assertEquals(emptyList<DamagedPart>(), damage.startFresh(damage.find()))
        assertEquals(FirstRunStep.FORMAT, firstRunSteps(prefs).first())
    }

    /** A restore puts the settings back, so nothing is asked again. */
    @Test fun aRestoreOverDamagedSettingsAsksNothing() = runBlocking {
        val (prefs, damage) = damagedSettings()
        assertEquals(emptyList<DamagedPart>(), damage.startFresh(damage.find(), refill = true))
        assertEquals(false, prefs.unreadable.first())
        assertEquals(FirstRunStep.DONE, firstRunSteps(prefs).first())
        assertEquals(true, prefs.tourSeen.first())
    }

    /** Back shows the question before; answering it goes on to the next one, and to the stored step once that is reached. */
    @Test fun backGoesOneQuestionBack() {
        assertEquals(null, stepBefore(FirstRunStep.FORMAT))
        assertEquals(FirstRunStep.EXTRAS, stepBefore(FirstRunStep.TEAM))
        assertEquals(FirstRunStep.PICK, stepAfter(FirstRunStep.FORMAT, stored = FirstRunStep.TEAM))
        assertEquals(null, stepAfter(FirstRunStep.EXTRAS, stored = FirstRunStep.TEAM))
        assertEquals(null, stepAfter(FirstRunStep.FORMAT, stored = FirstRunStep.FORMAT)) // not stored yet: the flags move it on
    }

    /** The sample rows come from the app's data; ranks and places only, and nothing is made up while the ranks load. */
    @Test fun samplesAreRealAndNeverInvented() {
        assertEquals(emptyList<DetailSample>(), detailSamples(null, null, null))
        val data = app.pokihelp.TestData.data()
        // The small test data has one of the two samples; the other is left out, not made up.
        val bare = detailSamples(data, null, null)
        assertEquals(listOf("Garchomp"), bare.map { it.name })
        assertEquals(listOf(108, 130, 95, 80, 85, 102), bare[0].stats)
        assertEquals(listOf(null), bare.map { it.rank })
        assertEquals(listOf(null), bare.map { it.item })
    }

    @Test fun updateIsUpgrade() {
        assertEquals(false, isUpgrade(1000, 2000))
        assertEquals(false, isUpgrade(1000, 1000))
        assertEquals(false, isUpgrade(1000, 1000 + 59_999))
        assertEquals(true, isUpgrade(1000, 1000 + 60_001))
    }
}
