# DreamOS Single-App Dual-ROM Architecture

DreamOS can be packaged as **one standalone Android APK** that bundles the VMOS+ 1.2.3.3 runtime, the verified Android 15 ARM64 base ROM (`vmos-api35-arm64-user-20030.7z`, 857,353,983 bytes), and your **Non-Rooted (Standard)** and/or **Rooted (Magisk)** DreamOS guest packages.

## Why VMOS+ 1.2.3.3 Was Chosen Over Open-Source Engines

Target host: **unrooted Android 16 ARM64 phone** (e.g., Moto G Play 2026 / MediaTek Dimensity 6300) running full Android 15 GUI ROMs with both Non-Rooted and Rooted (Magisk) editions.

| Engine | Full Android 15 ROM? | Magisk Rooted Edition? | Works Sideloaded on Unrooted Android 16? | Verdict |
| --- | --- | --- | --- | --- |
| **Twoyi** (open source) | No — Android 8.1 container only [Certain] | No modern Magisk 30.x [Certain] | Outdated upstream [Certain] | Not suitable |
| **BlackBox / VirtualApp** (open source) | No — app-level sandbox/cloner, not a full OS ROM [Certain] | No real Magisk/system partition [Certain] | App cloning only [Certain] | Not suitable |
| **Android Virtualization Framework (AVF / `crosvm`)** | Designed for Microdroid/Linux VMs, not sideloaded full Android 15 GUI ROMs [Likely] | No sideloaded Magisk ROM workflow [Likely] | `MANAGE_VIRTUAL_MACHINE` is privileged/system-only, unavailable to normal sideloaded APKs [Certain] | Blocked by Android permissions |
| **QEMU / user-space `crosvm` without KVM** | Software TCG emulation only [Certain] | Impractically slow without KVM/GPU passthrough [Certain] | No `/dev/kvm` access on unrooted Android [Certain] | Too slow for daily use |
| **VMOS+ 1.2.3.3 (`com.vmos.plus`)** | Yes — verified Android 15 build 20030 ARM64 ROM [Certain] | Yes — verified Magisk 30.7 + Google Services plugins [Certain] | Yes — already integrated with `host/package_host.py` [Certain] | **Selected** |

## Built-In ROM & Edition Modes

`host/build.sh` and `host/package_host.py` support two optional environment variables:

- `DREAMOS_EDITION`: `dual` (default — includes both Non-Rooted and Rooted), `standard` (Non-Rooted only), or `rooted` (Rooted Magisk only).
- `DREAMOS_ROM`: path to the verified `vmos-api35-arm64-user-20030.7z` (857,353,983 bytes, SHA-256 `1707e3e9bcf9a2441405ec66890f8aa8608b7e83bb4233cd6823a04ad070e4dc`).

When `DREAMOS_ROM` is set:
- The ROM is verified by size and SHA-256 before packing.
- It is stored **once, uncompressed (`ZIP_STORED`)** at `assets/dreamos/rom/dreamos-android15.7z` so `dual` mode shares the single 857 MB base ROM instead of doubling APK size (~1.1 GB total).
- `assets/dreamos/bundle.properties` is written so the DreamOS Boot Hub automatically enables **Built-In ROM Ready** mode and one-tap **Save Built-In ROM** extraction.

## One-Command Local Builds

First build the guest packages (`guest/build.sh`), then run one of the commands below with your local verified `VMOS_BASE`, `DREAMOS_ROM`, and signing key (never commit VMOS+ APKs, ROMs, or keystores to git):

### 1. Dual-ROM All-in-One (~1.1 GB, Non-Rooted + Rooted)

```bash
ANDROID_HOME=/path/to/android-sdk \
VMOS_BASE=/path/to/vmos-plus-1.2.3.3.apk \
DREAMOS_ROM=/path/to/vmos-api35-arm64-user-20030.7z \
DREAMOS_EDITION=dual \
HOST_KEYSTORE=/path/to/dreamos-host.p12 \
HOST_PASSWORD="your-keystore-password" \
bash host/build.sh
# Output: build/DreamOS-DualROM-0.5.0-AllInOne.apk
```

### 2. Non-Rooted (Standard) All-in-One

```bash
ANDROID_HOME=/path/to/android-sdk \
VMOS_BASE=/path/to/vmos-plus-1.2.3.3.apk \
DREAMOS_ROM=/path/to/vmos-api35-arm64-user-20030.7z \
DREAMOS_EDITION=standard \
HOST_KEYSTORE=/path/to/dreamos-host.p12 \
HOST_PASSWORD="your-keystore-password" \
bash host/build.sh
# Output: build/DreamOS-Standard-0.5.0-AllInOne.apk
```

### 3. Rooted (Magisk) All-in-One

```bash
ANDROID_HOME=/path/to/android-sdk \
VMOS_BASE=/path/to/vmos-plus-1.2.3.3.apk \
DREAMOS_ROM=/path/to/vmos-api35-arm64-user-20030.7z \
DREAMOS_EDITION=rooted \
HOST_KEYSTORE=/path/to/dreamos-host.p12 \
HOST_PASSWORD="your-keystore-password" \
bash host/build.sh
# Output: build/DreamOS-Rooted-0.5.0-AllInOne.apk
```

Omit `DREAMOS_ROM` to build the lightweight host APK (`build/DreamOS-VMOS-0.5.0-test.apk`).

## First-Time Import Limitation (Honest Note)

VMOS+ 1.2.3.3 is closed-source, so DreamOS does not rewrite VMOS+ internal bytecode or bypass its VM database. On first setup, tap **Save Built-In ROM** once to save `dreamos-android15.7z` to local storage, then pick it once in VMOS+ (**New VM → Local**) for each ROM you want (Non-Rooted and/or Rooted). After that one-time import, both ROMs boot right inside the same DreamOS app with zero external downloads.

## Pre-Flight Check

The Boot Hub has a **Run Pre-Flight Check** card under Diagnostics & ROM Tools. It is read-only and checks the phone (Android 8.0+, ARM64, memory, free storage), this app's engine package, the bundled DreamOS editions and, in all-in-one builds, the built-in ROM's size and SHA-256. Use **Copy report** to share the result. Host-tested and CI-built only; not yet tested on a phone.

## Host Build Preflight (CLI)

Before building, check that this computer has the tools and inputs (read-only, no downloads):

```bash
python3 -m dreamos vmos check-allinone \
  --vmos-base /path/to/vmos-plus-1.2.3.3.apk \
  --rom /path/to/vmos-api35-arm64-user-20030.7z \
  --edition dual --build-dir build
```

It checks Python, the JDK tools (`javac`, `jar`, `keytool`), `ANDROID_HOME` (Android 35 platform and build-tools `aapt2`, `d8`, `zipalign`, `apksigner`), the optional VMOS+ APK and Android 15 ROM against their pinned sizes and SHA-256, and the guest packages for `--edition dual|standard|rooted`. Add `--json` for machine-readable output. Exit code `0` means ready, `1` means something required is missing or mismatched (or the edition is invalid). Inputs that are not passed are reported as warnings.
