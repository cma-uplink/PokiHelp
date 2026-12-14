package app.pokihelp.core.designsystem.components

import app.pokihelp.core.domain.damage.VerdictKind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KoVerdictFeedbackTest {
    @Test fun firesWhenTheVerdictBecomesAGuaranteedKo() {
        assertTrue(koBecameSure(VerdictKind.CHANCE, VerdictKind.GUARANTEED))
        assertTrue(koBecameSure(VerdictKind.SURVIVES, VerdictKind.OHKO))
    }

    @Test fun silentOnTheFirstVerdictAndBetweenSureKos() {
        assertFalse(koBecameSure(null, VerdictKind.OHKO))
        assertFalse(koBecameSure(VerdictKind.GUARANTEED, VerdictKind.OHKO))
        assertFalse(koBecameSure(VerdictKind.OHKO, VerdictKind.OHKO))
    }

    @Test fun silentWhenTheKoIsLost() {
        assertFalse(koBecameSure(VerdictKind.OHKO, VerdictKind.CHANCE))
        assertFalse(koBecameSure(VerdictKind.CHANCE, VerdictKind.SURVIVES))
    }
}
