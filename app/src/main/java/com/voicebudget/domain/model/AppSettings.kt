package com.voicebudget.domain.model

data class AppSettings(
    val currency: Currency = Currency.RUB,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val recognitionLanguageTag: String = "ru-RU",
    /** Ask the recognizer to stay on-device (no audio sent to a server); needs an offline speech pack. */
    val preferOfflineRecognition: Boolean = false,
)
