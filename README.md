# Android AntiForensic Tools
[Readme на русском](./README_RU.md)

Follow me on [telegram](https://t.me/bakad3v) and [twitter](https://x.com/bakad3v) to keep up with updates.

## #Keep android open
You can read my statement on the upcoming sideloading ban and learn some ways to circumwent it [here](https://medium.com/@bakad3v/android-sideloading-matters-6d0e25684960).

## Translations

Translations are managed through [Weblate](https://hosted.weblate.org/projects/android-antiforensic-tools/).
You can help translate Android AntiForensic Tools into your language.

## Description

Android AntiForensic Tools is a free and open-source application designed to protect your personal data from a powerful adversary who may coerce you into unlocking your device. Its purpose is to irreversibly destroy sensitive data in dangerous situations, to perform the destruction without any visible indication to an observer, and to make evidence of the destruction more difficult (but not impossible!) for forensic experts to detect.

## Threat models
Discussions about this app have repeatedly raised misunderstandings about the threat models it can and cannot protect users from. This app cannot protect you from all possible threats and **may actually make you more vulnerable to some**. Before using it, consider which scenario is most realistic for you:
* Your adversary isn't going to hack your phone using technical means, either due to a lack of technical equipment or because they're in a hurry. They will use only pressure, threats and physical force to obtain your device password. Such an adversary could be a corrupt police officer trying to force your password out of you immediately upon arrest, a thief, or an abusive partner. In this case Android Antiforensic Tools is your go-to - it's designed for protecting against these types of threats.
* Your adversary could use Cellebrite's UFED or other technical means to hack your phone and is ready to do forensic research. Such an adversary could be a customs officer at the border or a member of the security services. The most reliable way to protect your device against such attacks is to use [GrapheneOS](https://grapheneos.org/). Unfortunately, Android AntiForensic Tools is not fully compatible with GrapheneOS unless the device is rooted. GrapheneOS can be rooted using [rooted-graphene](https://github.com/schnatterer/rooted-graphene), which allows users to retain a locked bootloader, Android Verified Boot, and many of GrapheneOS's security enhancements while gaining root access. Probably, it's better to use Android AntiForensic Tools with rooted GrapheneOS than with any other mobile OS. However, rooting is not recommended by the GrapheneOS developers, as it increases the attack surface, introduces additional trusted components, and potentially weakens some of the security protections provided by GrapheneOS. You should also understand that, although forensic experts may be unable to recover the destroyed data itself, they may still be able to determine that data was deliberately deleted. If this is a problem for you, you should not use Android AntiForensic Tools.
* You're worried about a hacker attack on your phone or the installation of spyware like Pegasus. Most likely, to face such a threat, you'd need to be targeted by a powerful adversary. Android AntiForensic Tools is not designed to protect against remote exploitation or spyware. Granting it elevated privileges may increase your device's attack surface.

## Features
I was inspired to create this app by [Wasted](https://github.com/x13a/Wasted), developed by x13a. It allows users to factory reset their devices when a duress password is entered (using the companion app [Duress](https://github.com/x13a/Duress)), a USB data connection is established while the device is locked, or other triggers are activated. Wasted is a significant step forward for anti-forensics on Android devices and can be useful in certain situations. However, it has several limitations:
- A factory reset is immediately noticeable to an adversary. This may provoke them and lead to unpredictable consequences for the user, as described in this [blog post](https://t.me/tvoijazz/1026) (in Russian).
- The application does not work in safe mode, where third-party applications are disabled.
- Outside a work profile, Wasted's data destruction mechanism relies on a full factory reset rather than selective data deletion.
- Wasted relies on the legacy Device Administration API, which has limitations on recent Android versions. Starting with Android 14, applications targeting API 34 or higher can no longer use [wipeData()](https://developer.android.com/reference/android/app/admin/DevicePolicyManager#wipeData(int)) to factory reset the device from the primary user. The replacement method, [wipeDevice()](https://developer.android.com/reference/android/app/admin/DevicePolicyManager#wipeDevice(int)), requires privileges beyond those of a regular device administrator.

Graphene OS, the secure operating system for mobile devices, also has a Duress password feature, designed to destroy user’s data when the duress password is entered. Unfortunately, it has the same problem as the Wasted app - device data wipe is obvious for the adversary and can provoke him. Despite multiple occasions when users were unable to use the Duress password feature under coercion, Graphene’s team is not going to implement suggested alternative designs for this feature. You can read my full opinion on this topic on the [Graphene OS forum](https://discuss.grapheneos.org/d/40668-duress-persecuted-as-destruction-of-evidence-in-us/105).

My app is designed to address these shortcomings. It supports factory resets on newer Android versions without root access through [Dhizuku](https://github.com/iamr0s/Dhizuku), an application that provides other apps with access to Device Owner privileges. Most importantly, Android AntiForensic Tools supports selective data destruction: instead of performing a full factory reset, the app can delete individual Android users or specific files while leaving the rest of the device functional. If configured properly, data deletion may occur without visible indications to an adversary.

The application also provides several additional features:

- **Safe mode restrictions.** Prevents booting into safe mode, where third-party applications, including Android AntiForensic Tools, would normally be disabled.
- **Logs disabling.** Disables system logs, so adversary can’t use logs to access the history of app actions on the device.
- **Automatic uninstallation.** Allows the application to uninstall itself once all configured data deletion operations are complete.
- **TRIM after data destruction.** Informs the storage device which blocks are no longer in use after data deletion, potentially reducing the likelihood of recovering deleted data.
- **Alternative package names.** The application is available under different package names, allowing users to avoid using a package identifier explicitly associated with Android AntiForensic Tools.

The application supports the following triggers:
- Entering a duress password.
- Reaching a specified password length.
- Pressing the power button several times in succession.
- Pressing the volume buttons several times in succession.
- Exceeding a configured number of consecutive failed lock screen authentication attempts.

## Limitations
* There are limits to the stealthiness of data deletion. After data is removed, traces often remain in logs, caches, statistics, and other system places. It is [nearly impossible](https://discuss.grapheneos.org/d/40668-duress-persecuted-as-destruction-of-evidence-in-us/78) to erase all such traces, and a determined adversary with full device access can detect them. The app includes some options to hide its presence, obscure traces of deleted data, and conceal the app’s role in data removal. Unfortunately, it's impossible to hide all traces of the data destruction.

* Another limitation of the app is that some of its advanced features require root privileges to function properly. Rooting your device, especially if it involves leaving the bootloader unlocked [can weaken](https://madaidans-insecurities.github.io/android.html) Android's security protections. Granting root privileges to additional applications also increases the attack surface and may make your device more vulnerable to certain types of attacks. As an alternative to rooting your device, you can use the app with [Dhizuku](https://github.com/iamr0s/Dhizuku) or [Shizuku](https://github.com/pixincreate/Shizuku/), although both approaches may introduce additional security risks. Some features may be unavailable or less reliable due to the limitations of these tools. 

**Compatibility warning**: The availability and reliability of features that rely on Dhizuku or Shizuku depend on their versions, the Android version, and the device configuration. Some features may not work before the first unlock after a reboot (BFU mode).
* Despite using many of the privileges available on Android, the application is still limited by the operating system itself. Security-focused operating systems such as GrapheneOS provide system-level protections against advanced adversaries that cannot be implemented by a third-party application. As mentioned earlier, this app is not going to work with Graphene OS properly without rooting, and rooting is not recommended by the Graphene OS developers, although it’s possible.
* USB-triggered data deletion should not be considered a reliable defense against advanced mobile forensic tools such as those provided by Cellebrite. There is no guarantee that the application will complete its operations before the device is compromised. I am working on the better solution for this problem.
* Some features make persistent changes to your device configuration, such as disabling system logging or restricting access to safe mode. These changes may be noticeable during a device examination.

## Installation

In the Releases section you can download four versions of the app. Two of them can be installed as regular APKs; two must be installed via ADB or using root or Shizuku. Those last two versions have TESTONLY in their name, but that doesn’t mean that those versions are only intended for tests - testOnly is just a system flag required to bypass some stupid Android system restrictions. If you enabled device admin rights and app self-destruction, please install the testOnly versions (instructions below); otherwise self-destruction will not work in BFU (before first unlock) mode. 

**TL;DR - it's recommended to install TESTONLY versions of this app.**

This app is disguised as other apps - [Island](https://github.com/oasisfeng/island) and [Shelter](https://gitea.angry.im/PeterCxy/Shelter). This app has nothing in common with those apps and use their package name, icon and name only for hiding apps traces. This is because even after uninstallation app's package name and maybe some other data will remain in some places of the system like packages.xml. It's needed to change apps package name so that after app uninstallation or self-destruction for an adversary examining the system it looks as if you uninstalled some other app from the device, not Android AntiForensic Tools. However, I can't guarantee that renaming the package will prevent traces of the application from being detected by an advanced adversary; further research is required to verify this. These apps were chosen for cloaking because they're open source, and you're unlikely to use both apps at the same time. If you have one of these installed on your device, install a version of Android AntiForensic Tools that masquerades as the other.

Ideally you should change the package name yourself before installing. When renaming, choose a package name used by an existing app that is not present on your device. A process for renaming the package will be described later.
### Apps versions
* AFTools_island_USUAL- a version of the app masquerading as the Island app. Can be installed without superuser rights.
* AFTools_shelter_USUAL - a version of the app masquerading as the Shelter app. Can be installed without superuser rights.
* AFTools_island_TESTONLY - a version of the app masquerading as the Island app. **Requires ADB, shizuku or root for installation!**
* AFTools_shelter_TESTONLY - a version of the app masquerading as the Shelter app. **Requires ADB, shizuku or root for installation!**"

If you want bruteforce detection to work, since v2.0.3. **you have to install the testOnly version**.
### Installation of testOnly apps
#### Easiest way (root or shizuku)
1. Install the USUAL app version
2. Grant it root or shizuku rights and **don't** give it admin rights
3. Select "App update center" in the menu
4. Select "install testonly version" option and click "install update"

#### Installation with root rights
1. Open the terminal on your Android device
2. Enter "su"
3. Enter the command "cat \<path to apk\> | pm install -t -S $(stat -c %s \<path to apk\>)". Sometimes you may need to enclose the path to the APK in quotes. Sometimes the simple command "pm install -t \<path to apk\>" may work.
4. If you install the new version of an app, enter the command "сat \<path to apk\> | pm install -t -r -S $(stat -c %s \<path to apk\>)".
5. After the update, restart the application accessibility service if it has stopped working
#### Installation via ADB
1. Download [SDK Platform tools](https://developer.android.com/tools/releases/platform-tools) on your PC
2. Unzip the archive
3. Download the version of the application that requires installation via ADB to your computer
4. On your mobile device, [unlock developer settings](https://developer.android.com/studio/debug/dev-options)
5. Open the developer settings and allow debugging via USB

![steps](img/Screenshot_20250603-233335_Settings.png)

6. Connect devices and allow USB debugging for your PC
7. Open the command prompt and enter the command \<path to platform-tools folder\>/adb[.exe] install -t \<path to apk file\>.

    ![steps](img/Screenshot_2025-06-03_23_36_26.png)
8. If you are installing a new version of an app, enter the command \<path to platform-tools folder\>/adb[.exe] install -t -r \<path to apk file\>.
9. After the update, restart the application accessibility service if it has stopped working
### Changing app's package name
#### Via Apktool
1. Install GUI client for apktool like [Apk editor studio](https://qwertycube.com/apk-editor-studio/download/). Install java if it's not installed.
2. Open the downloaded apk using client (File>Open APK)
![step2](img/Screenshot_2025-06-03_22_48_01.png)
3. Wait for the apk to decompile and click the large "open contents" button
![step3](img/Screenshot_2025-06-03_22_49_21.png)
4. The folder with app files will open. Edit file apktool.yml - find the option "renameManifestPackage" and change "null" to some package name
![step4](img/Screenshot_2025-06-03_22_49_26.png)
![srefer](img/Screenshot_2025-06-03_22_49_38.png)
5. Close and save the file. You can also change the app title and application icon using the corresponding buttons in Apk Editor Studio.
6. You can optionally create your own signature for the application. Open Tools > Key Manager, select the "Custom KeyStore" checkbox, and fill in all required fields.
7. Now you can repack the project. Just click the "save apk" button.
![step7](img/Screenshot_2025-06-03_22_50_16.png)
8. Install the apk you created. If you repacked the testOnly version, follow the instructions above for installing testOnly apps.
#### Via Android Studio
1. Install [Android Studio](https://developer.android.com/studio).
2. [Clone the project](https://www.geeksforgeeks.org/how-to-clone-android-project-from-github-in-android-studio/) to yourself from github.
3. Open the build.gradle file for the app module
4. Add product flavor "somename" with dimension "name" and set the applicationId to the desired package name.
![step4](img/Screenshot_2025-06-03_22_50_54.png)
5. Sync project
6. Select build variant starting with "somename".
![step6](img/Screenshot_2025-06-03_22_53_14.png)
7. Go to the Build>Build Bundles/APKs>Build APKS or Build>Generate Signed Bundle/APK menu and [create an apk file](https://code.tutsplus.com/how-to-generate-apk-and-signed-apk-files-in-android-studio--cms-37927t).

**It is recommended to test the application at least once, especially the speed of data deletion along with self-destruction.**

## App usage
You can find full description of apps settings and recommendations for app usage in [github wiki](https://github.com/bakad3v/Android-AntiForensic-Tools/wiki/Android-AntiForensic-Tools-wiki).

## Known issues

### App doesn't react on duress password
Lock screens on different Android devices may use different package names. The application can receive text only from a number of predefined packages listed in the file [TriggerReceiverService.kt](https://github.com/bakad3v/Android-AntiForensic-Tools/blob/master/features/triggerReceivers/src/main/java/com/sonozaki/triggerreceivers/services/TriggerReceiverService.kt) in the constant PACKAGE_NAMES_INTERCEPTED. You can check the package name of your lock screen: connect your device to ADB, open the lock screen, and enter the command "[path-to]/adb[.exe] exec-out uiautomator dump /dev/tty | grep "android.widget.EditText"". You will see some items like this: package="com.android.keyguard". If your package name is different from those listed in the accessibility service configuration, the app will not respond to the password. Please report this in GitHub issues, and I will add your package name to the accessibility service configuration in the next version.

Please report all other issues in [github issues](https://github.com/bakad3v/Android-AntiForensic-Tools/issues) section.

## Acknowledgements
x13a, developer of the Wasted

iamr0s, developer of the Dhizuku

BinTianqi, developer of the [Owndroid](https://github.com/BinTianqi/OwnDroid) - he wrote code to work with Dhizuku in his app.

## Donate
You can support me using crypto.

XMR: 88Z5fsVK6FP4oVNjo2BrHydAEa5Y1gTPi5d7BN68sjVDZ9dTn8wPb89WmUxrxf3T37bRGSR5dekkU9aQ7j8ErWcBJ2GZojC

LTC: ltc1qtfhun6yzt0qlpa9d6s8gr2yd70sg0kx755u3se

BTC: bc1qn9a9eyy2vgrz8yvhk0654d63dt56pxhpn6q4xl

USDT (TRC20), TRON: TUCrXnNRXgMccuvGF5cCrNuNJTg4uDvBbZ
