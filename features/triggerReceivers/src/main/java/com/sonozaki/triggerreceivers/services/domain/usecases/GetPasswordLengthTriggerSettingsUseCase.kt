package com.sonozaki.triggerreceivers.services.domain.usecases

import com.sonozaki.triggerreceivers.services.domain.repository.ReceiversRepository
import javax.inject.Inject

class GetPasswordLengthTriggerSettingsUseCase @Inject constructor(private val repository: ReceiversRepository) {
    operator fun invoke() = repository.getPasswordLengthTriggerSettings()
}
