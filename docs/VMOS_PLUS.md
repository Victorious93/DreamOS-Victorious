# Android 15 guest on VMOS+

This is an external reference configuration for DreamOS development. The VMOS+ client and guest are upstream releases. Keep the original 7z intact. The older VMOS Pro ZIP overlay commands target a different format.

## Offline check

Use the [global VMOS+ 1.2.3.3 release](https://docs.vmos.app/en/releases/history) and [Android 15 ARM64 build 20030](https://github.com/vmos-dev/vmos-plus-roms/releases/tag/vmos-vmos-plus-file-47-1707e3e9bcf9).

```bash
python3 -m dreamos vmos check-plus \
  vmos-plus-app-1.2.3.3-123311-global.apk vmos-api35-arm64-user-20030.7z
```

Append `--magisk PATH` only to check a local copy of the VMOS+ Magisk plugin ZIP. The client normally downloads it. A mismatch means a different or incomplete file. The checker matches known bytes by size and SHA-256. It cannot authenticate a publisher or prove boot or root.

## Evidence and device test

The global APK uses com.vmos.plus, SDK engine 30064 and ARM64. The guestOSInfo record requires KERNEL 30037 or newer, ARM64 and Android API 35. The guest plugin profile declares protocol 3 and no preinstalled plugins. The client pins the digest of the Magisk 30.7 plugin, whose manifest requires protocol 3. The manager package, bootstrap and runtime hashes match its manifest.

1. On an ARM64 Android phone, open VMOS+ and choose New VM → Local. Select the intact 7z file. Verify that Android 15 boots to the desktop once.
2. Shut down the guest. Open VM settings → Plugins → Magisk, enable it, wait for installation and save. Restart the guest.
3. Open Magisk in the guest. From a trusted terminal inside the guest run `su -c id`, approve that terminal and check for `uid=0`. Revoke access in Superuser after testing.
4. If startup stalls, shut down the VM, disable the plugin and retry. See [VMOS+ plugin instructions](https://docs.vmos.app/zh/manual/plugins).

Record the device ABI, client version, system build, first boot, restart and root result separately. No host flashing or host root is required.

## Verify both editions offline

The VMOS+ Google Services plugin for API 35 contains Play Store 53.6.15, Play Services 26.41.62 and Google Services Framework 15. The values below are local filenames for copies of the unmodified files. The client downloads the plugins during setup. No Google or Magisk binaries are included here.

```bash
python3 -m dreamos vmos check-plus plus.apk android15.7z --edition standard --google google.7z
python3 -m dreamos vmos check-plus plus.apk android15.7z --edition rooted --google google.7z --magisk plugin.zip
```

These checks match reference files only. See [the two-guest setup](../guest/README.md) for device tests.
