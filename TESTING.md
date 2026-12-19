# Testing

## Host tests (exist and pass) [Certain]
```bash
bash scripts/test.sh                     # compileall + unittest (68 tests as of 0.3.0)
ruff check --select E9,F dreamos tests host   # lint
bash scripts/validate-profiles.sh        # templates must be rejected; real profiles must pass
shellcheck scripts/*.sh guest/build.sh host/build.sh   # in CI
shellcheck --shell=sh guest/module/customize.sh          # in CI
bash scripts/compile-android.sh          # needs ANDROID_HOME (platform 35, build-tools 36.0.0); in CI
```
Coverage: VMOS+ reference checks (tests/test_vmos_plus.py), Magisk installer guard (tests/test_guest_module.py), dashboard/build consistency (tests/test_dashboard.py), profile validation (tests/test_profile.py), bundle build/verify and tamper/traversal rejection (tests/test_bundle.py), CLI (tests/test_cli.py), SHA-256 checksum files (tests/test_checksum.py), host diagnostics (tests/test_envcheck.py).

`compile-android.sh` only proves the Java sources compile and dex against android.jar and that each guest manifest links. It does not sign, package, install or run anything.

## Tests that do NOT exist [Certain]
- No AOSP/Lineage compile test, no image build, no emulator or device boot test, no instrumentation tests, no VMOS/vPhone import test.
- **No VMOS Pro import test**: no repacked ROM has ever been imported into VMOS Pro; whether Linux-made repacks import is unknown (community reports say non-phone zipping caused failures).
- `collect-device-info.sh` has never been run against a real phone.
- No 0.3.0 device test: VMOS+ guest boot, Standard/Rooted installs, Magisk per-app root, Play downloads and the host dashboard are untested on hardware.
