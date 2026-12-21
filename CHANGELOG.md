# Changelog

## [Unreleased]
### Added
- DreamOS Home **quick-filter chips** (`guest/AppFilter.java`, `guest/Home.java`), both editions: a horizontal dark-neon chip row right under the search box with **All (N)**, **Pinned (N)** and **Fleet (N)**. Counts follow the current search text. The active chip is filled cyan `#00E5FF` (**Pinned**: magenta `#FF2BD6`); inactive chips use the `#0B0F1A` background with a neon outline. Chips combine with search, keep pinned-first ordering, and show a dark-neon empty state such as "No pinned apps yet — long-press any app to pin". Pressing Home resets the filter to All. `AppFilter` is pure Java and covered by `tests/AppFilterTest.java`.
- Host CLI **all-in-one build preflight** (`dreamos/allinone.py`, `python3 -m dreamos vmos check-allinone`): a read-only check that this computer can build `DreamOS-DualROM-0.5.0-AllInOne.apk`. It checks Python, `javac`/`jar`/`keytool`, `ANDROID_HOME` with `platforms/android-35/android.jar` and build-tools `aapt2`, `d8`, `zipalign`, `apksigner`, optional `--vmos-base` and `--rom` against the pinned VMOS+ sizes and SHA-256, the guest packages for `--edition dual|standard|rooted` in `--build-dir`, and whether the signing variables are set (values never printed). Supports `--json`; exit `0` when ready, `1` when something required is missing or mismatched or the edition is invalid. No downloads, no writes.
- Checks in `tests/test_app_filter_and_allinone_cli.py` for the preflight CLI (ready and missing fixtures, `--json`, edition selection and validation, read-only, no secret output) and for the filter chips (build wiring, pure Java, dark theme, no Magisk literal, Fleet package list matches Fleet Manager).
- DreamOS Home **Pinned apps** (`guest/PinStore.java`, `guest/Home.java`), both editions: hold any app to open a dark-neon menu with **Open**, **Pin to Top** / **Unpin**, **Move up** / **Move to top** / **Move down** for pinned apps, and **App info** (Rooted also keeps **Root access help**, which opens the existing Magisk access dialog). Pinned apps appear first in a magenta **★ PINNED** section, followed by **ALL APPS**, keep their order in SharedPreferences, and are filtered by the existing search together with all apps. The app count line shows how many apps are pinned. Pinned apps that are uninstalled are skipped, never shown as broken rows. `PinStore` is pure Java and covered by `tests/PinStoreTest.java`.
- DreamOS Home **Setup Checklist** card (`guest/SetupChecklist.java`, `guest/Home.java`), both editions: a compact dark-neon card under Fleet Manager that reads live guest state (read-only, never runs `su`) for four steps: DreamOS Home set as default launcher (tap opens Default apps), Google Play / Store ready (tap opens Google Play or a dark App stores dialog with the Google Play setup steps), Core Fleet apps installed (shows `X/Y installed`; 5 core apps on Standard, 7 on Rooted; tap opens Fleet Manager), and Run Bug Test (tap runs Bug Test). Shows `N/4 ready` with a `▰▰▱▱` progress bar, collapses automatically once all four are ready, and has **Collapse**/**Expand** and **Hide** (then **Show Setup Checklist**) controls that are remembered. `SetupChecklist` is pure Java and covered by `tests/SetupChecklistTest.java`.
- Static checks in `tests/test_pins_checklist.py` (build-script wiring, pure-Java helpers, pin menu, checklist card, dark dialogs, no white backgrounds, read-only checklist, no Magisk package string in shared or Standard sources).
- Host **Pre-Flight Check** (host/HostSelfCheck.java, host/PreFlight.java, host/Dashboard.java): a read-only **Run Pre-Flight Check** card under Diagnostics & ROM Tools on the Dual-ROM Boot Hub. It reports Android version/API (VMOS+ needs Android 8.0+), ARM64 ABI support, memory, free internal storage against the space to save the built-in ROM and the recommended space to import it (dual builds plan for two VMs, at least 2.5 GiB), this app's com.vmos.plus package and version, whether the VMOS+ engine screen resolves, the bundled Non-Rooted/Rooted packages, and, when built in, the embedded Android 15 ROM's size and SHA-256 (checked on a background thread with progress). Results use OK/WARN/FAIL/INFO badges with **Copy report** and **Run again**. Host-tested and CI-built only; not yet tested on a phone.
- Fleet Manager status pills: each fleet app shows an **INSTALLED**, **UPDATE**, **MISSING**, **OTHER SIGNER**, **OPTIONAL** or **UNKNOWN** pill (plus **DISABLED** when disabled), and a summary line such as "5 installed · 1 update · 2 missing" at the top of the list.
- DreamOS Home app search now shows a result count ("12 apps" or "3 of 12 apps match ...") under the existing search bar.
- DreamOS Home **Bug Test / Self-Check** (`guest/SelfCheck.java`, `shared/BugReport.java`): a read-only on-device check opened from the **Bug Test** button on DreamOS Home or from **Control Center → Bug Test**. It reports the edition (Standard or Rooted), Android version and API, CPU ABIs, VMOS build markers, memory and storage, Google Play/Services, Aurora and F-Droid, Default apps state and Fleet app install/signer state. On Rooted it also reports whether the Magisk app and an `su` binary are present, without running `su`. **Copy bug report** copies a plain-text report. Status badges: OK, WARN, FAIL, INFO. Host-tested and CI-built only; not yet tested on a phone or inside VMOS+.
- Shared dark neon dialog theme (`shared/Theme.java`): `#0B0F1A` background, cyan `#00E5FF` titles and buttons, magenta `#FF2BD6` accents.

### Changed
- DreamOS Home and the host dashboard now use the dark neon fleet palette, with outlined neon cards, header status pills (edition, Android version and API) and ripple buttons.

### Fixed
- Every dialog in DreamOS Home, Fleet Manager, Default apps, the Rooted panel, Control Center and the host dashboard now uses the dark dialog theme with the DreamOS background.
- `Home.open` and the host dashboard document pickers now also catch `SecurityException` and other runtime failures instead of crashing.
- `isPackageSuspended` failures no longer break the store buttons.
- The app list skips entries with no activity info or label.
- Control Center handles a missing clipboard service, memory service or storage stats, and an empty ABI list.
- The host dashboard now applies system-bar insets on Android 8-10 hosts.
- CI guest artifacts (`.github/workflows/guest-artifacts.yml`, `scripts/fetch-guest-fleet.sh`): builds DreamOS Home 0.5.0 guest packages with `guest/build.sh` and uploads `DreamOS-Standard-0.5.0.apk`, `DreamOS-Rooted-0.5.0-Magisk.zip`, `SHA256SUMS.txt` and `BUILD-INFO.txt` as the `dreamos-home-0.5.0-guest` Actions artifact. The five public fleet inputs are downloaded from their releases; the pinned ShizukuV and VictorRoot inputs are stored in `guest/fleet-inputs/` because CI cannot download them without a token. All seven are checked against `guest/fleet.sha256`. Signing uses an ephemeral CI test key created per run and never committed. Guest packages only, no VMOS+ files. CI-built only; not tested on a physical phone or inside a VMOS+ guest.
- Default apps (guest/Defaults.java) in both editions: shows which Victorious app should hold home, browser, SMS, phone, keyboard and mock location, what holds each now, and opens Android's own screens to change it. Rooted adds a confirmed, Magisk-approved root step (cmd role / ime / appops) for the ticked defaults. VictorSMS v0.4.0 (arm64) and Victorious Keyboard v0.1.0-debug are now included and SHA-256 pinned; Victorious Browser has no build to include yet. Compile-checked in CI and covered by host tests (tests/test_defaults.py). Untested inside a VMOS+ guest.
- DreamOS 0.5.0 test builds add offline Fleet Manager version and signer comparisons, 12 update policy checks, and an optional VictorRoot diagnostic APK in Rooted.
- DreamOS 0.4.0 test builds add a host and guest Control Center, ROM progress and cancellation, file-specific errors and single-image ZIP recovery for verified build 20030.
- VictorGPS (com.victorious.gps, v0.1.0-debug pre-release APK, SHA-256 pinned in guest/fleet.sha256) as an included fleet app in both guest editions, for mock-location app testing. It needs no root and works only after it is chosen as the mock location app in the guest's Developer options. Untested inside a VMOS+ guest.

## 0.3.0 — VMOS+ Android 15 guest tooling (PR #4, merged 2026-12-19)
### Added
- `python3 -m dreamos vmos check-plus` (dreamos/vmos_plus.py): offline size + SHA-256 check of the VMOS+ global 1.2.3.3 APK, the Android 15 ARM64 build 20030 7z, and optional Google Services / Magisk plugin files. See docs/VMOS_PLUS.md.
- guest/: DreamOS Home launcher in two editions, Standard (APK, no root code) and Rooted (guest-only Magisk module), with user-initiated export of pinned fleet APKs (guest/fleet.sha256). Built locally by guest/build.sh with a private test key.
- host/: setup dashboard added as a new launcher activity to a locally re-signed VMOS+ test build (host/build.sh, host/package_host.py, host/verify.py).
- Tests: tests/test_vmos_plus.py, tests/test_guest_module.py, tests/test_dashboard.py (68 tests total).
### Not verified
- No device test yet: VM boot, guest installs, Magisk per-app root, Play downloads, fleet APK interoperability and the dashboard on a real ARM64 host are all untested. See guest/README.md and host/README.md.

### CI additions (help/ci-android-compile)
- `scripts/compile-android.sh` and `.github/workflows/android-compile.yml`: compile-only check of guest (both editions) and host Java with javac + d8, and aapt2 manifest link for each guest edition. No signing, no fleet APKs, no VMOS+ binaries.
- Lint workflow now also runs ruff on host/ and ShellCheck on guest/build.sh, host/build.sh and guest/module/customize.sh.

## [Unreleased] — 0.2.0-dev (2026-10-17)
### Added (VMOS Pro V1, branch feature/vmos-pro-v1)
- `python3 -m dreamos vmos check|list|diff|apply` (dreamos/vmos.py): VMOS Pro ROM zip layout/naming check incl. one nested zip (nested 7z detected, not unpacked), SHA-256 inventory, ROM/dir diff, overlay apply + deterministic repack preserving entry order, compression, timestamps, Unix modes, setuid bits and symlinks.
- Overlay format `overlays/<name>/overlay.json` (build.prop set/remove, files under system/app|priv-app|media|fonts|etc/dreamos); blocks security props (ro.secure, ro.debuggable, ro.adb.secure, ...), root/hook binaries, setuid modes, unsafe paths. Example: overlays/example/.
- Profile validator: API 22/25 accepted only for virtual profiles with virtualization_targets == ["vmos"]; VMOS profiles must be ARM. Physical rules unchanged (28-99).
- tests/test_vmos.py and VMOS profile tests (59 tests total), synthetic fake ROMs only.
- `python3 -m dreamos env [--path P] [--strict]`: read-only host diagnostics compared against AOSP build needs (dreamos/envcheck.py) and `scripts/env-diagnostics.sh`.
- `python3 -m dreamos sha256 create|verify`: sha256sum-format artifact verification with traversal/duplicate rejection (dreamos/checksum.py).
- `scripts/validate-profiles.sh`: validates all profiles, asserts templates stay rejected.
- `.github/workflows/lint-test.yml`: ruff, shellcheck, unit tests on Python 3.10/3.12.
- Tests: tests/test_checksum.py, tests/test_envcheck.py (15 new; 43 total).
- Docs: GROK.md, BUILD.md, DEVICE_SUPPORT.md, SECURITY.md, TESTING.md, RELEASES.md, CHANGELOG.md; status update in docs/ROADMAP.md.
### Unchanged
- All original Phase 1 code, tests and docs kept as-is (only `dreamos/__main__.py` gained two subcommands).

## 0.1.0 — Phase 1 foundation (from DreamOS-Victorious-Phase1.zip)
- Profile validator, deterministic non-flashable source bundle + SHA-256 manifest verifier, read-only ADB collector, AOSP `common.mk`, 28 unit tests, CI.
