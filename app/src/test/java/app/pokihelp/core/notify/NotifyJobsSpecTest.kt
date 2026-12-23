package app.pokihelp.core.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotifyJobsSpecTest {
    @Test fun periodIsTwelveHoursWithFourHoursFlex() {
        assertEquals(12 * 60 * 60 * 1000L, NotifyJobs.PERIOD_MS)
        assertEquals(4 * 60 * 60 * 1000L, NotifyJobs.FLEX_MS)
        assertTrue(NotifyJobs.FLEX_MS <= NotifyJobs.PERIOD_MS)
        assertTrue(NotifyJobs.PERIOD_MS >= 15 * 60 * 1000L && NotifyJobs.FLEX_MS >= 5 * 60 * 1000L) // JobScheduler's minimums
        assertEquals(-7100, NotifyJobs.JOB_ID)
    }

    @Test fun syncSchedulesKeepsOrCancels() {
        assertEquals(SyncAction.SCHEDULE, syncAction(wanted = true, pendingMatches = false))
        assertEquals(SyncAction.KEEP, syncAction(wanted = true, pendingMatches = true))
        assertEquals(SyncAction.CANCEL, syncAction(wanted = false, pendingMatches = true))
        assertEquals(SyncAction.CANCEL, syncAction(wanted = false, pendingMatches = false))
    }

    @Test fun jobIdsStayClearOfNotificationIds() {
        assertTrue(NotifyKind.entries.none { it.notificationId == NotifyJobs.JOB_ID })
    }
}
