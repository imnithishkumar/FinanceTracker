// app/src/test/java/com/nerdants/financetracker/domain/security/AppLockPolicyTest.kt   (NEW)
package com.nerdants.financetracker.domain.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockPolicyTest {
    @Test fun neverLocksWhenDisabled() {
        assertFalse(AppLockPolicy.shouldLock(false, true, null, 1_000, 0))
        assertFalse(AppLockPolicy.shouldLock(false, false, 0, 10_000_000, 0))
    }

    @Test fun coldStartAlwaysLocks() {
        assertTrue(AppLockPolicy.shouldLock(true, true, null, 1_000, 300))
    }

    @Test fun staysOpenInsideTheGracePeriod() {
        assertFalse(AppLockPolicy.shouldLock(true, false, 100_000, 120_000, 30))     // 20 s away, 30 s grace
        assertTrue(AppLockPolicy.shouldLock(true, false, 100_000, 130_000, 30))      // exactly 30 s: locks
        assertTrue(AppLockPolicy.shouldLock(true, false, 100_000, 100_000, 0))       // "immediately" locks even at 0 ms
    }

    @Test fun neverBackgroundedMeansNothingToLock() {
        assertFalse(AppLockPolicy.shouldLock(true, false, null, 5_000, 30))
    }

    @Test fun clockGoingBackwardsLocks() {
        assertTrue(AppLockPolicy.shouldLock(true, false, 200_000, 100_000, 300))
    }

    @Test fun optionsAreOrdered() {
        assertTrue(AppLockPolicy.GRACE_OPTIONS == AppLockPolicy.GRACE_OPTIONS.sorted())
    }
}
