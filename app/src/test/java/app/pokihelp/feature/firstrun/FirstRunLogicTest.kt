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

    @Test fun updateIsUpgrade() {
        assertEquals(false, isUpgrade(1000, 2000))
        assertEquals(false, isUpgrade(1000, 1000))
        assertEquals(false, isUpgrade(1000, 1000 + 59_999))
        assertEquals(true, isUpgrade(1000, 1000 + 60_001))
    }
}
