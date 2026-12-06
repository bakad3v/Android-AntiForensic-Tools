package com.android.aftools.di

import com.sonozaki.entities.ButtonSettings
import com.sonozaki.data.files.entities.FilesList
import com.sonozaki.data.logs.entities.LogList
import com.sonozaki.data.profiles.entities.IntList
import com.sonozaki.data.settings.entities.BruteforceSettingsV1
import com.sonozaki.data.settings.entities.ButtonSettingsV1
import com.sonozaki.entities.NotificationSettings
import com.sonozaki.data.settings.entities.PermissionsV1
import com.sonozaki.data.settings.entities.SettingsV1
import com.sonozaki.data.settings.entities.UsbSettingsV1
import com.sonozaki.encrypteddatastore.BaseSerializer
import com.sonozaki.entities.BruteforceSettings
import com.sonozaki.entities.DeviceProtectionSettings
import com.sonozaki.entities.LogsData
import com.sonozaki.entities.PasswordLengthTriggerSettings
import com.sonozaki.entities.Permissions
import com.sonozaki.entities.Settings
import com.sonozaki.entities.UsbSettings
import com.sonozaki.password.entities.PasswordStatus
import com.sonozaki.password.entities.PasswordStatusV1
import com.sonozaki.resources.IO_DISPATCHER
import com.sonozaki.root.entities.RootDomain
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
class SerializersModule {
    @Provides
    @Singleton
    fun bindSettingsBaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<Settings>(ioDispatcher, Settings.serializer(), Settings())

    @Provides
    @Singleton
    fun bindSettingsV1BaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<SettingsV1>(ioDispatcher, SettingsV1.serializer(), SettingsV1())

    @Provides
    @Singleton
    fun bindBruteforceBaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<BruteforceSettings>(ioDispatcher, BruteforceSettings.serializer(),
            BruteforceSettings())

    @Provides
    @Singleton
    fun bindButtonBaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<ButtonSettings>(ioDispatcher, ButtonSettings.serializer(),
            ButtonSettings())

    @Provides
    @Singleton
    fun providePasswordLengthTriggerSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer(ioDispatcher, PasswordLengthTriggerSettings.serializer(), PasswordLengthTriggerSettings())

    @Provides
    @Singleton
    fun bindFilesListBaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher): BaseSerializer<FilesList> =
        BaseSerializer<FilesList>(ioDispatcher, FilesList.serializer(),
            FilesList())

    @Provides
    @Singleton
    fun bindLogsDataBaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<LogsData>(ioDispatcher, LogsData.serializer(),
            LogsData())

    @Provides
    @Singleton
    fun bindLogListBaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<LogList>(ioDispatcher, LogList.serializer(),
            LogList())

    @Provides
    @Singleton
    fun bindPasswordStatusBaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<PasswordStatus>(ioDispatcher, PasswordStatus.serializer(),
            PasswordStatus())

    @Provides
    @Singleton
    fun bindPasswordStatusV1BaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<PasswordStatusV1>(ioDispatcher, PasswordStatusV1.serializer(),
            PasswordStatusV1())

    @Provides
    @Singleton
    fun bindPermissionsBaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<Permissions>(ioDispatcher, Permissions.serializer(),
            Permissions())

    @Provides
    @Singleton
    fun bindDeviceProtectionSettingsBaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<DeviceProtectionSettings>(ioDispatcher, DeviceProtectionSettings.serializer(),
            DeviceProtectionSettings())

    @Provides
    @Singleton
    fun bindProfilesBaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<IntList>(ioDispatcher, IntList.serializer(),
            IntList())

    @Provides
    @Singleton
    fun bindRootBaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<RootDomain>(ioDispatcher, RootDomain.serializer(),
            RootDomain())

    @Provides
    @Singleton
    fun bindUSBBaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<UsbSettings>(ioDispatcher, UsbSettings.serializer(),
            UsbSettings.DO_NOTHING)

    @Provides
    @Singleton
    fun bindUSBV1BaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<UsbSettingsV1>(ioDispatcher, UsbSettingsV1.serializer(),
            UsbSettingsV1())

    @Provides
    @Singleton
    fun bindButtonSettingsV1BaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<ButtonSettingsV1>(ioDispatcher, ButtonSettingsV1.serializer(),
            ButtonSettingsV1())

    @Provides
    @Singleton
    fun bindBruteforceSettingsV1BaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<BruteforceSettingsV1>(ioDispatcher, BruteforceSettingsV1.serializer(),
            BruteforceSettingsV1())

    @Provides
    @Singleton
    fun bindPermissionsV1BaseSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher) =
        BaseSerializer<PermissionsV1>(ioDispatcher, PermissionsV1.serializer(),
            PermissionsV1())

    @Provides
    @Singleton
    fun provideNotificationSettingsSerializer(@Named(IO_DISPATCHER) ioDispatcher: CoroutineDispatcher): BaseSerializer<NotificationSettings> {
        return BaseSerializer(ioDispatcher, NotificationSettings.serializer(),
            NotificationSettings.DISABLED)
    }
}
