package app.pokihelp.core.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Review focus 1: a forged or damaged APK (hash, cert, package, version) never reaches PackageInstaller. */
class UpdateVerifyTest {
    private val hash = "a".repeat(64)
    private val ours = setOf("c0ffee")

    private fun verify(
        apkSha: String = hash,
        expected: String? = hash,
        apkCerts: Set<String> = ours,
        ownCerts: Set<String> = ours,
        pkg: String? = "app.pokihelp",
        apkCode: Long = 1800,
        current: Long = 1700,
    ) = verifyUpdate(apkSha, expected, apkCerts, ownCerts, pkg, apkCode, current)

    @Test fun allGoodGivesNull() {
        assertNull(verify())
        assertNull(verify(expected = hash.uppercase())) // hex case doesn't matter
    }

    @Test fun hashMismatch() {
        assertEquals(UpdateFailure.HashMismatch, verify(apkSha = "b".repeat(64)))
        assertEquals(UpdateFailure.HashMismatch, verify(expected = "")) // a blank stated hash never matches
    }

    @Test fun noStatedHashIsRefused() {
        assertEquals(UpdateFailure.NoChecksum, verify(expected = null))
    }

    @Test fun certMismatch() {
        assertEquals(UpdateFailure.CertMismatch, verify(apkCerts = setOf("bad")))
        assertEquals(UpdateFailure.CertMismatch, verify(apkCerts = ours + "extra")) // another signer added
        assertEquals(UpdateFailure.CertMismatch, verify(apkCerts = emptySet()))
        assertEquals(UpdateFailure.CertMismatch, verify(apkCerts = emptySet(), ownCerts = emptySet())) // nothing to compare is not a match
    }

    @Test fun packageMismatch() {
        assertEquals(UpdateFailure.PackageMismatch, verify(pkg = "app.pokihelp.evil"))
        assertEquals(UpdateFailure.PackageMismatch, verify(pkg = null))
    }

    @Test fun sameOrLowerVersionCode() {
        assertEquals(UpdateFailure.NotNewer, verify(apkCode = 1700))
        assertEquals(UpdateFailure.NotNewer, verify(apkCode = 1699))
    }

    @Test fun theHashIsCheckedFirst() {
        assertEquals(UpdateFailure.HashMismatch, verify(apkSha = "b".repeat(64), apkCerts = setOf("bad"), pkg = "x", apkCode = 1))
    }

    @Test fun verifyFailuresAllSayNotGenuine() {
        for (f in listOf(UpdateFailure.HashMismatch, UpdateFailure.CertMismatch, UpdateFailure.PackageMismatch, UpdateFailure.NotNewer)) {
            assertEquals("This download isn't a genuine Wardeko update", f.message)
        }
    }
}
