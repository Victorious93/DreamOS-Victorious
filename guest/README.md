# DreamOS Home 0.1.0

A removable guest home screen for VMOS+ Android 15 ARM64 build 20030. This module leaves the VMOS+ installer, base image and current launcher in place. It contains one signed, non-privileged Android app and an edition marker. It has no network permissions, boot service or automatic root command.

## Install inside a test guest

1. Follow the [reference pair instructions](../docs/VMOS_PLUS.md) to start Android 15, enable the VMOS+ Magisk plugin and restart. Back up an existing guest before proceeding.
2. Transfer the intact DreamOS-Guest-0.1.0-Magisk.zip into the guest Downloads folder. Use Magisk inside the virtual machine. Never flash this package in recovery or install it on a physical device.
3. Choose Modules → Install from storage and select the ZIP. Restart the guest. If Magisk rejects the guest checks, keep the existing launcher and record the message.
4. Open DreamOS from the existing launcher. Test search and opening an application. Long press a result for App info.
5. Optionally tap Check root. The app requests only the fixed command `su -c "/system/bin/id -u"`. Approve temporarily. A successful check displays UID 0. Revoke the grant in Magisk when done.
6. Home app opens Android's default launcher selector. Keep the original home until the guest has passed a restart. VMOS may enforce its own home component.

## Rollback

Switch Home app back to the original launcher, remove DreamOS in Magisk → Modules and restart the guest. For a boot failure, use the VMOS+ plugin controls to disable Magisk while powered off. Restore a backup if needed.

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

The output is build/DreamOS-Guest-0.1.0-Magisk.zip. A differently signed build may require removal of the previous test module and a guest restart first.

## Validation scope

Host tests simulate the installer variables and marker files. Separate launcher testing on a non-root Android 17 emulator exercises the UI and denied-root response. Actual module mounting, VMOS+ startup, default home persistence and successful root access need a guest test.
