package com.sonozaki.triggerreceivers.services.domain.usecases

import com.sonozaki.triggerreceivers.services.domain.repository.ReceiversRepository
import javax.inject.Inject

class CheckDuressPasswordUseCase @Inject constructor(private val repository: ReceiversRepository) {
  suspend operator fun invoke(password: CharArray): Boolean = repository.checkDuressPassword(password)
}
