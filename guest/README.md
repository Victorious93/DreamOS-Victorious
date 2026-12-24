# DreamOS Home 0.5.0

Standard and Rooted use two independent VMOS+ Android 15 ARM64 virtual machines with the [same reference image](../docs/VMOS_PLUS.md). The guest packages below customize a running VM. They are not ROM images or recovery installers.

## Set up two guests

1. Create two fresh guests from build 20030 using New VM → Local. Keep the .7z intact. Name them DreamOS Standard and DreamOS Rooted. Do not clone an already rooted guest to create Standard.
2. Start each guest once and shut it down. In VM settings → Plugins enable Google Services in both. Keep Magisk off for Standard. Enable Magisk only in Rooted. Wait for downloads, save and restart.
3. Install DreamOS-Standard-0.5.0.apk as an ordinary app inside Standard. It contains no root commands. It does not remove root from an existing guest.
4. Inside Rooted, open Magisk → Modules → Install from storage, select DreamOS-Rooted-0.5.0-Magisk.zip and restart. The module requires Magisk 30.7 or higher and VMOS+ guest markers. Never install on a physical device.
5. In each VM open DreamOS, sign in through Google Play and try installing and opening a free app. The launcher checks package availability only. A positive result does not establish certification or successful downloads. Get Aurora and Get F-Droid open their F-Droid pages in the guest browser until installed.
6. In Rooted only, tap Check root and optionally grant temporary access to run id -u. Long press an app and choose Open Magisk. On the Superuser tab disable the matching app and restart it. Deny a new request if it has no entry. Magisk controls access. Denial does not conceal root or instantly close existing shells.
7. After testing, open Default apps to make DreamOS the home screen and your Victorious apps the other defaults (see below). VMOS may enforce its own home. Back up each working VM separately before adding personal accounts or data.

## Fleet packages

Use Fleet Manager to save an included APK, then open that file inside the VM. Installs and privileged access are optional. Both editions include ShizukuV, VictorFiles, VictorGPS, VictorSMS and Victorious Keyboard test builds. The two new APKs add about 142 MB to each edition. Victorious Browser and VictorLaunch are release links. VictorGPS works only after you choose it in Developer options → Select mock location app; the mock location then applies to every app in that guest. Rooted adds VictorSuite ARM64 and the optional VictorRoot 0.2.0 diagnostics dashboard. Magisk manages superuser grants. VictorSuite uses com.termux and may conflict with an existing Termux install. DroidCommand AI and Victorious Mesh are release links. Standard also links to VictorSuite. DreamOS makes no claim about the identity or latest version of external installations. ShizukuV requires compatible clients and separate authorization. No boot service is enabled.

## Default apps

Default apps on the DreamOS home screen lists each Android default and the Victorious app meant to hold it. It shows whether that app is installed, whether it is the default now, and what holds the default otherwise.

| Default | Your app | Package | Build DreamOS includes |
| --- | --- | --- | --- |
| Home screen | DreamOS Home | this edition | itself |
| Browser | Victorious Browser | com.victorious.browser | none yet: the repository has no release or CI artifact, so it is a release link |
| SMS | VictorSMS | com.victorious.sms | v0.4.0 arm64-v8a debug release, pinned |
| Phone | VictorSMS | com.victorious.sms | same APK |
| Keyboard | Victorious Keyboard | com.victorious.keyboard.debug (com.victorious.keyboard is used if installed) | v0.1.0-debug-40ff9765, pinned |
| Mock location | VictorGPS | com.victorious.gps | v0.1.0-debug, pinned |
| Files | VictorFiles | ai.victorious.filemanager.debug | v0.1.2, pinned. Android has no default file manager setting; choose Always when Android asks which app opens a file |

VictorLaunch (com.victorious.launch) is listed in Fleet Manager as an optional release link. DreamOS stays the home screen unless you choose VictorLaunch yourself. Camera, gallery, music, contacts, email, calendar, clock and assistant keep the guest's stock apps: no Victorious app declares those roles yet.

- Tap a missing app to open its Fleet Manager entry and save the included APK.
- Standard never changes a default itself. Each row opens the matching Android screen: the role request for DreamOS as home, Default apps for browser, SMS and phone, the keyboard list and picker for the keyboard, and Developer options for mock location.
- Rooted adds Set my default apps with root. It lists only defaults whose app is installed and not yet set, with mock location unticked. After you confirm and Magisk approves, one su call runs `cmd role add-role-holder`, `ime enable` / `ime set` or `appops set … android:mock_location allow` for the ticked rows, using package names from DreamOS constants or Android's package manager only. The list then shows what Android reports as set.
- SMS and Phone show Not offered by this guest when the VM has no telephony. Mock location applies to every app in the guest while VictorGPS runs, and apps can detect it.

## Offline updates

Open Fleet Manager to compare each included app against the installed package in this guest. The build checks the pinned APK SHA-256, package name and Android 15 signature before recording the signer digest and Android version code in the guest. The debug signing keys are for testing. A certificate match alone does not authenticate an app publisher.

- Save APK is offered for a package Android does not report as installed. Android still controls installation.
- Save update requires the same current signing certificate and a higher bundled version code. Open the saved file inside the VM to review the update.
- If a signer differs or cannot be read, use App info and the original installation source. Rotated signing keys are treated conservatively. No uninstall or automatic replacement is performed.
- Same version and Newer installed suppress updates. Version names are for display only. A disabled or suspended app may require attention in Android settings.

## Rollback

In Standard, select the original home app and uninstall DreamOS Standard. In Rooted, select the original home app and remove the DreamOS module in Magisk, then restart the guest. For a boot failure disable Magisk from VMOS+ while the guest is off. Restore a backup if needed.

## Local test build

Set FLEET_APKS to the absolute path of an input folder. Supply these exact APKs under the filenames listed in fleet.sha256. The script checks Android 15 signatures and file hashes.

* ShizukuV.apk from [ShizukuV](https://github.com/Victorious93/ShizukuV) master commit 755abe45, GitHub Actions debug artifact 16640329423. The release artifact was unsigned. CI artifacts can expire.
* VictorFiles.apk from [VictorFiles v0.1.2](https://github.com/Victorious93/VictorFiles/releases/tag/v0.1.2), app-debug.apk (manifest version 0.1.1-debug).
* VictorGPS.apk from [VictorGPS v0.1.0-debug](https://github.com/Victorious93/victorgps/releases/tag/v0.1.0-debug), app-debug.apk (com.victorious.gps 0.1.0, debug-signed pre-release). Newer main builds exist only as expiring CI artifacts.
* VictorRoot.apk from the locally supplied VictorRoot-0.2.0-debug.apk (com.victorious.victorroot, version code 2). Use the exact pinned artifact for this test build.
* VictorSMS.apk from [VictorSMS v0.4.0](https://github.com/Victorious93/victorsms/releases/tag/v0.4.0), app-standard-arm64-v8a-debug.apk (com.victorious.sms 0.4.0, debug-signed). Same SHA-256 as fleet-manifest.
* VictoriousKeyboard.apk from [Victorious Keyboard v0.1.0-debug-40ff9765](https://github.com/Victorious93/Victorious-Keyboard/releases/tag/v0.1.0-debug-40ff9765), app-debug.apk (com.victorious.keyboard.debug 0.1.0-debug+40ff976, debug-signed pre-release). Same SHA-256 as fleet-manifest.
* VictorSuite.apk from [VictorSuite v0.118.3.65](https://github.com/Victorious93/VictorSuite/releases/tag/v0.118.3.65), arm64-v8a release.

Use a Linux host with JDK 17 or 21, Python 3.10+, Android SDK platform 35 and build tools 36.0.0. Set ANDROID_HOME. Keep the test key outside the repository. Reuse it for subsequent builds.

```bash
export DREAMOS_KEYSTORE="$HOME/.dreamos-test.p12"
read -rsp 'Test key password: ' DREAMOS_PASSWORD
export DREAMOS_PASSWORD
if [ ! -f "$DREAMOS_KEYSTORE" ]; then
  keytool -genkeypair -keystore "$DREAMOS_KEYSTORE" -storepass:env DREAMOS_PASSWORD -alias dreamos -dname "CN=DreamOS Guest Test" -keyalg RSA -keysize 3072 -validity 3650
fi
bash guest/build.sh
unset DREAMOS_PASSWORD
bash scripts/test.sh
```

Outputs are in build/. Keep signing keys private. A differently signed test build may require uninstalling the previous edition first.

## Validation scope

Host tests simulate module installer checks. Android 15 APK signatures, the absence of root logic in Standard and the reference plugin files were checked offline. End-to-end VM boots, Magisk enforcement and Play downloads still require device verification.

## Control Center

Open Control Center for the launcher process CPU and proportional memory (PSS), Android-reported RAM and available storage. The guest may report virtual resource values. The report excludes package lists and device identifiers. Copy report places the current sample on the clipboard.

## Move pinned apps between guests

In DreamOS Home, hold an app and choose **Pin to Top**. Open **Pinned apps → Back up** and save the layout in Downloads. Wait for verification, then copy the .pins file outside the guest before replacing a VM. In either edition, choose **Pinned apps → Restore**, review the package names and select **Replace pins**. Cancel preserves your existing layout. Missing apps remain hidden until installed.

The layout contains up to 48 ordered package names in plain text with a binary SHA-256 checksum for corruption detection. Keep it private. It contains no installed apps, app data, system settings, service permissions or Magisk grants. Use a separate VM backup to preserve those.

## ShizukuV connection status

In either guest, open Fleet Manager and select ShizukuV. The list refreshes the connection indicator while displayed. Bug Test records a snapshot. The bundled APK must be installed in the guest and started separately. A missing connection can also mean Binder delivery has not happened yet. Reopen Fleet Manager after installing, updating or enabling the manager.

The receiver follows [ShizukuV's Binder delivery protocol](https://github.com/Victorious93/ShizukuV/blob/8c8261a518d0b9578d81a1ae32c8081b51031a39/server/src/main/java/rikka/shizuku/server/ShizukuService.java). Each guest package has its own provider authority. DreamOS accepts the sendBinder method from shell or root through a permission-protected provider, checks the service descriptor and ping, then watches for Binder death. The UI also checks the manager against the bundled signer. No client permissions are requested and no commands are issued. A connected indicator does not prove root availability or access for any other app.

Device validation still needed on Android 15 ARM64. Check the initial missing state, install the bundled manager, start its service, verify the connected state, stop the service and check that the indicator clears. Restart it and repeat in the other edition. Confirm that no access prompt or grant appears for DreamOS Home.
