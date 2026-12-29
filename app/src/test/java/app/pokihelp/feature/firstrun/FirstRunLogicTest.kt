package app.pokihelp.feature.firstrun

import org.junit.Assert.assertEquals
import org.junit.Test
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BlocksStore
import app.pokihelp.core.data.CollectionStore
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
    @Test fun freshInstallStartsAtFormat() = assertEquals(FirstRunStep.FORMAT, firstRunStep(false, false, false))

    /** Order: format, then the view choice, then the pictures offer. */
    @Test fun formatAnsweredAsksTheViewNext() = assertEquals(FirstRunStep.VIEW, firstRunStep(true, false, false))

    @Test fun viewAnsweredOfferPendingStartsAtOffer() = assertEquals(FirstRunStep.PICTURES, firstRunStep(true, true, false))

    @Test fun allAnsweredIsDone() = assertEquals(FirstRunStep.DONE, firstRunStep(true, true, true))

    /** A user who finished first run before this step existed (no view key) is never asked again. */
    @Test fun finishedBeforeTheViewStepExistedIsDone() = assertEquals(FirstRunStep.DONE, firstRunStep(true, false, true))

    @Test fun stepOrderIsFormatViewPicturesDone() =
        assertEquals(listOf(FirstRunStep.FORMAT, FirstRunStep.VIEW, FirstRunStep.PICTURES, FirstRunStep.DONE), FirstRunStep.entries.toList())

    /** Shortcuts wait under the overlay (and while the flags load); the conflated channel keeps them. */
    @Test fun externalNavWaitsForFirstRun() {
        assertEquals(false, shouldHandleExternalNav(null))
        assertEquals(false, shouldHandleExternalNav(FirstRunStep.FORMAT))
        assertEquals(false, shouldHandleExternalNav(FirstRunStep.VIEW))
        assertEquals(false, shouldHandleExternalNav(FirstRunStep.PICTURES))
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
        assertEquals(FirstRunStep.VIEW, stepBefore(FirstRunStep.PICTURES))
        assertEquals(FirstRunStep.VIEW, stepAfter(FirstRunStep.FORMAT, stored = FirstRunStep.PICTURES))
        assertEquals(null, stepAfter(FirstRunStep.VIEW, stored = FirstRunStep.PICTURES))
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
