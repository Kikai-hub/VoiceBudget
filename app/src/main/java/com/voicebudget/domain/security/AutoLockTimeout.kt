package com.voicebudget.domain.security

/** How long the app may stay in the background before the PIN is asked again. */
enum class AutoLockTimeout(val millis: Long) {
    IMMEDIATELY(0L),
    SECONDS_30(30_000L),
    MINUTE_1(60_000L),
    MINUTES_5(5 * 60_000L),
    ;

    companion object {
        /** Matches the hard-coded grace period of versions before 2.0. */
        val DEFAULT = SECONDS_30

        fun fromName(name: String?): AutoLockTimeout = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
