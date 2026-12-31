package com.bakasoft.setupwizard.domain.usecases

import com.bakasoft.setupwizard.domain.repository.SetupWizardRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class GetRootStateUseCase @Inject constructor(
    private val repository: SetupWizardRepository
){
    operator fun invoke(): Flow<Boolean> = repository.permissions.map { it.isRoot }
}