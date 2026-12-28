package app.pokihelp.feature.teams.brainui

import androidx.lifecycle.viewModelScope
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Step by step's "Play it as": the anchor takes the role's set, the build starts again from it, and each anchor keeps its choice. */
@OptIn(ExperimentalCoroutinesApi::class)
class GuidedRoleTest {
    private lateinit var vm: GuidedBuildViewModel

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() { vm.viewModelScope.cancel(); Thread.sleep(50); releaseMain() }

    private suspend fun ready() = withTimeout(20_000) { vm.ui.first { !it.loading && it.team[0].speciesId != null } }

    @Test fun theRoleSetsTheAnchorAndIsRememberedPerAnchor() = runBlocking {
        vm = GuidedBuildViewModel(flowOf(MetaBrainFixture.brain), TeamsStore(MemoryPrefsStore()), "kingambit")
        assertTrue("swordsdance" !in ready().team[0].moves)
        vm.next()
        vm.setRole(AnchorRole.SWEEP)
        val ui = ready()
        assertEquals(GuidedStep.ANCHOR, ui.step)
        assertTrue("swordsdance" in ui.team[0].moves)
        assertNull(ui.roleWarning)
        vm.setRole(AnchorRole.SUPPORT)
        assertEquals("Kingambit has no support moves", ready().roleWarning)
        vm.setAnchor("pelipper")
        assertEquals(AnchorRole.AUTO, ready().role)
        vm.setAnchor("kingambit")
        assertEquals(AnchorRole.SUPPORT, ready().role)
    }
}
