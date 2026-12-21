# DreamOS guest setup dashboard

This local test build adds a new launcher activity to the VMOS+ global Android app. The original VM screens, plugin installation, engine and backup workflows stay in the original activity. The dashboard displays host storage, opens the VM manager, checks a selected ROM by size and SHA-256 and exports the two [guest packages](../guest/README.md) via the system file picker. It does not auto-install packages or grant permissions.

## Installation limits

The output keeps the package ID com.vmos.plus and uses a local test certificate. It cannot be installed over an official build or alongside it in the same Android installation. Use a spare ARM64 test device without an existing VMOS+ installation. Keep any existing VMOS+ installation and guest data intact. Official updates and functions depending on vendor signatures may fail. Do not use personal accounts on an unverified test build.

For an All-in-One build, choose Save Built-In ROM and save to local Downloads. Wait for the saved file to pass verification. DreamOS reopens both built-in and recovered exports after closing the output stream and checks the raw 7z signature, byte count and SHA-256 against Android 15 build 20030. If the document provider cannot reopen the file, use Check file before importing it. If the file fails verification, discard the incomplete export and retry.

For a lightweight build, use Get ROM, keep the original 7z file and choose Check file. Google Services and Magisk remain separate plugin downloads in both builds. Open VMOS+ and choose New VM → Local to select the same file. After first boot follow Setup for the selected edition. Save the guest APK or module into Downloads and transfer it into the guest. The ZIP is a guest Magisk module, never a ROM or host installer.

## Build locally

Build the guest packages first. Set ANDROID_HOME to the SDK root. Supply the [original global VMOS+ 1.2.3.3 APK](https://docs.vmos.app/en/releases/history) as an absolute path. The packager accepts only the SHA-256 pinned in package_host.py. Run with Python 3.10+ with assertions enabled. Keep host and guest keys separate and outside the repository.

```bash
export VMOS_BASE="$HOME/Downloads/vmos-plus-app-1.2.3.3-123311-global.apk"
export HOST_KEYSTORE="$HOME/.dreamos-host-test.p12"
read -rsp 'Host test keystore password: ' HOST_PASSWORD
export HOST_PASSWORD
if [ ! -f "$HOST_KEYSTORE" ]; then
  keytool -genkeypair -keystore "$HOST_KEYSTORE" -storepass:env HOST_PASSWORD -alias dreamoshost -dname "CN=DreamOS Host Local Test" -keyalg RSA -keysize 3072 -validity 3650
fi
bash host/build.sh
unset HOST_PASSWORD
```

The script compiles the new DEX, copies the original files, moves the launcher filter, embeds both guest packages, aligns and signs the APK. It checks the launcher, original payload and nested package hashes. No VMOS+ binaries or private keys are stored here.

## Device checks still required

1. On an empty ARM64 test host verify the dashboard and navigation into VMOS+. Return with Back and verify the file picker. Confirm the correct ROM passes and a partial download fails.
2. Export the two packages. Compare SHA-256 with the matching local outputs. Cancel a second export and confirm the dashboard stays usable.
3. Test guest imports, first boot, restart, Play downloads, recovery and local backups independently. Confirm Standard lacks root and Rooted grants and denies access per app in Magisk.
4. Verify each fleet APK opens inside the guest. Check ShizukuV separately with compatible clients. For VictorGPS, select it as the mock location app in the guest and confirm a guest map app shows the chosen point. No claim of Binder interoperability follows from successful installation.
5. In each guest open Default apps. In Standard, set each row through the Android screen it opens and confirm the row then reads default. In Rooted, run Set my default apps with root, approve in Magisk and confirm a web link opens Victorious Browser (once installed), the keyboard switches to Victorious Keyboard, and SMS/Phone either switch to VictorSMS or read Not offered by this guest.

## 0.4.0 ROM recovery

Check file streams the selected content and compares it to VMOS+ Android 15 build 20030. A direct match can be imported in the original VM manager. A mismatch means the file differs from this specific release. Other valid images can also fail this check.

A ZIP containing just the pinned 7z (optionally inside a folder) can be recovered. The checker reads only the first regular entry, caps output at the expected ROM size and checks the SHA-256 before offering Save recovered .7z. It never writes archive paths or modifies the source. Keep about 2 GiB available for the temporary file and saved copy, plus space for the VM itself. A cache copy is discarded after export, when another check starts or when the dashboard closes. If a save fails, remove the incomplete copy and repeat. Keep the dashboard open while saving.

The Control Center shows process CPU relative to one core, proportional memory (PSS), Android system RAM and data storage. Process figures cover the dashboard process only. Copy report uses the device clipboard and does not include file paths or account information.

To run the full file test from the repository root with JDK 17+, set ROM_PATH to the original Android 15 build 20030 archive. Allow 2 GiB of temporary storage.

```bash
mkdir -p build/check
javac --release 11 -d build/check host/RomCheck.java tests/RomCheckTest.java
java -cp build/check dev.victorious.dreamos.host.RomCheckTest "$ROM_PATH"
```

## Single-App Dual-ROM All-in-One builds

To bundle the verified Android 15 ROM directly inside the host APK (`DREAMOS_ROM=...`) or build a focused single-edition APK (`DREAMOS_EDITION=dual|standard|rooted`), see [docs/ALL_IN_ONE_APP.md](../docs/ALL_IN_ONE_APP.md).
