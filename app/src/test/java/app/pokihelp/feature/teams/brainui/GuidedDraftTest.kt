package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.brain.MetaBrainFixture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** A draft of the old Step by step is read once more, without what the game data no longer has. */
class GuidedDraftTest {
    private val data by lazy { MetaBrainFixture.brain.data }

    @Test fun whatTheDataNoLongerHasIsDropped() {
        val six = listOf(TeamSlot("garchomp", item = "goneitem", moves = listOf("earthquake", "gonemove", null, null)), TeamSlot("gonemon")) + List(4) { TeamSlot("pelipper") }
        val clean = GuidedDraft("garchomp", complete = true, step = GuidedStep.FILL, team = six).cleaned(data)!!
        assertNull(clean.team[0].item)
        assertEquals(listOf("earthquake", null, null, null), clean.team[0].moves)
        assertNull(clean.team[1].speciesId)
        assertFalse("a place is empty again", clean.complete)
        assertEquals(GuidedStep.FILL, clean.reached)
        assertNull(GuidedDraft("gonemon").cleaned(data))
        assertNull(decodeDraft("not json", data))
        assertNull(decodeDraft(null, data))
    }
}
