package com.voicebudget.domain.security

/** Monotonic milliseconds since boot; unaffected by the user changing the wall clock. */
fun interface ElapsedClock {
    fun elapsedRealtime(): Long
}
