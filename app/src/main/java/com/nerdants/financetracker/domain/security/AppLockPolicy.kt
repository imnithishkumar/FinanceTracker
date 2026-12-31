// app/src/main/java/com/nerdants/financetracker/domain/security/AppLockPolicy.kt   (NEW, pure Kotlin)
package com.nerdants.financetracker.domain.security

object AppLockPolicy {
    /** "Lock after" choices in seconds: immediately, 30 seconds, 5 minutes. */
    val GRACE_OPTIONS = listOf(0, 30, 300)

    /**
     * Decides whether the lock screen must be shown when the app comes to the foreground.
     * - lock is off: never
     * - fresh process / first launch: always locked
     * - back from the background: locked once it was away at least [graceSeconds]
     * - clock moved backwards (negative elapsed time): locked, because the time can no longer be trusted
     */
    fun shouldLock(enabled: Boolean, coldStart: Boolean, backgroundedAtMs: Long?, nowMs: Long, graceSeconds: Int): Boolean {
        if (!enabled) return false
        if (coldStart) return true
        if (backgroundedAtMs == null) return false
        val elapsed = nowMs - backgroundedAtMs
        return elapsed < 0 || elapsed >= graceSeconds * 1000L
    }
}
