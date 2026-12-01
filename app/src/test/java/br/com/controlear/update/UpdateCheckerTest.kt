package br.com.controlear.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @Test fun recognizesHigherPatchVersion() {
        assertTrue(UpdateChecker.isNewer("0.1.1", "0.1.0"))
    }

    @Test fun recognizesHigherMajorVersion() {
        assertTrue(UpdateChecker.isNewer("1.0.0", "0.9.9"))
    }

    @Test fun sameVersionIsNotNewer() {
        assertFalse(UpdateChecker.isNewer("v0.1.0", "0.1.0"))
    }

    @Test fun olderVersionIsNotNewer() {
        assertFalse(UpdateChecker.isNewer("0.0.9", "0.1.0"))
    }
}
