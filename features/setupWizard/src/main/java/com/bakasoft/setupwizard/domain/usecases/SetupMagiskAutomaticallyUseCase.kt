package com.bakasoft.setupwizard.domain.usecases

import com.sonozaki.superuser.superuser.SuperUserManager
import javax.inject.Inject

class SetupMagiskAutomaticallyUseCase @Inject constructor(
    private val superUserManager: SuperUserManager
) {
    suspend operator fun invoke(isRoot: Boolean) {
        if (isRoot) {
            try {
                superUserManager.getSuperUser().changeMagiskLogsStatus(false)
                superUserManager.getSuperUser().changeMagiskNotificationsStatus(false)
                superUserManager.getSuperUser().deleteMagiskLogs()
            } catch (e: Exception) {
            }
        }
    }
}