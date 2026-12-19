# DreamOS Home 0.2.0

Standard and Rooted use two independent VMOS+ Android 15 ARM64 virtual machines with the [same reference image](../docs/VMOS_PLUS.md). The guest packages below customize a running VM. They are not ROM images or recovery installers.

## Set up two guests

1. Create two fresh guests from build 20030 using New VM → Local. Keep the .7z intact. Name them DreamOS Standard and DreamOS Rooted. Do not clone an already rooted guest to create Standard.
2. Start each guest once and shut it down. In VM settings → Plugins enable Google Services in both. Keep Magisk off for Standard. Enable Magisk only in Rooted. Wait for downloads, save and restart.
3. Install DreamOS-Standard-0.2.0.apk as an ordinary app inside Standard. It contains no root commands. It does not remove root from an existing guest.
4. Inside Rooted, open Magisk → Modules → Install from storage, select DreamOS-Rooted-0.2.0-Magisk.zip and restart. The module requires Magisk 30.7 or higher and VMOS+ guest markers. Never install on a physical device.
5. In each VM open DreamOS, sign in through Google Play and try installing and opening a free app. The launcher checks package availability only. A positive result does not establish certification or successful downloads. Get Aurora and Get F-Droid open their F-Droid pages in the guest browser until installed.
6. In Rooted only, tap Check root and optionally grant temporary access to run id -u. Long press an app and choose Open Magisk. On the Superuser tab disable the matching app and restart it. Deny a new request if it has no entry. Magisk controls access. Denial does not conceal root or instantly close existing shells.
7. After testing, use Home app to choose a default. VMOS may enforce its own home. Back up each working VM separately before adding personal accounts or data.

## Rollback

In Standard, select the original home app and uninstall DreamOS Standard. In Rooted, select the original home app and remove the DreamOS module in Magisk, then restart the guest. For a boot failure disable Magisk from VMOS+ while the guest is off. Restore a backup if needed.

## Local test build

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
