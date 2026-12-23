package app.pokihelp.feature.firstrun

import org.junit.Assert.assertEquals
import org.junit.Test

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

    /** Shortcuts and replay links wait under the overlay (and while the flags load); the conflated channel keeps them. */
    @Test fun externalNavWaitsForFirstRun() {
        assertEquals(false, shouldHandleExternalNav(null))
        assertEquals(false, shouldHandleExternalNav(FirstRunStep.FORMAT))
        assertEquals(false, shouldHandleExternalNav(FirstRunStep.VIEW))
        assertEquals(false, shouldHandleExternalNav(FirstRunStep.PICTURES))
        assertEquals(true, shouldHandleExternalNav(FirstRunStep.DONE))
    }

    /** No count while the data loads, never "0 pictures"; the size joins only once measured. */
    @Test fun offerLineHidesUntilThereIsACount() {
        assertEquals(null, picturesOfferLine(null, null))
        assertEquals(null, picturesOfferLine(0, 25))
        assertEquals("1236 pictures", picturesOfferLine(1236, null))
        assertEquals("1236 pictures · about 25 MB", picturesOfferLine(1236, 25))
        assertEquals("1485 pictures · about 18 MB", picturesOfferLine(1485, OFFLINE_PICTURES_APPROX_MB)) // measured full pass
    }

    @Test fun updateIsUpgrade() {
        assertEquals(false, isUpgrade(1000, 2000))
        assertEquals(false, isUpgrade(1000, 1000))
        assertEquals(false, isUpgrade(1000, 1000 + 59_999))
        assertEquals(true, isUpgrade(1000, 1000 + 60_001))
    }
}
