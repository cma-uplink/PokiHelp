package app.pokihelp.feature.firstrun

import org.junit.Assert.assertEquals
import org.junit.Test

class FirstRunLogicTest {
    @Test fun freshInstallStartsAtFormat() = assertEquals(FirstRunStep.FORMAT, firstRunStep(false, false))

    @Test fun formatAnsweredOfferPendingStartsAtOffer() = assertEquals(FirstRunStep.PICTURES, firstRunStep(true, false))

    @Test fun bothAnsweredIsDone() = assertEquals(FirstRunStep.DONE, firstRunStep(true, true))

    /** Shortcuts and replay links wait under the overlay (and while the flags load); the conflated channel keeps them. */
    @Test fun externalNavWaitsForFirstRun() {
        assertEquals(false, shouldHandleExternalNav(null))
        assertEquals(false, shouldHandleExternalNav(FirstRunStep.FORMAT))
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
