package com.bakasoft.setupwizard.domain.usecases

import com.sonozaki.superuser.superuser.SuperUser
import com.sonozaki.superuser.superuser.SuperUserManager
import javax.inject.Inject

class SetupMagiskAutomaticallyUseCase internal constructor(
    private val getSuperUser: suspend () -> SuperUser
) {
    @Inject constructor(superUserManager: SuperUserManager) : this(superUserManager::getSuperUser)

    suspend operator fun invoke() {
        val superUser = getSuperUser()
        superUser.changeMagiskLogsStatus(false)
        superUser.changeMagiskNotificationsStatus(false)
        superUser.deleteMagiskLogs()
    }
}
