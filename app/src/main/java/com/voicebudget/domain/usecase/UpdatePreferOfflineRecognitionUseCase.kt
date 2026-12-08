package com.voicebudget.domain.usecase

import com.voicebudget.domain.repository.SettingsRepository
import javax.inject.Inject

class UpdatePreferOfflineRecognitionUseCase @Inject constructor(
    private val repository: SettingsRepository,
) {
    suspend operator fun invoke(enabled: Boolean) = repository.setPreferOfflineRecognition(enabled)
}
