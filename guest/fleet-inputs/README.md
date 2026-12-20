# Pinned fleet inputs for CI guest builds

`guest/build.sh` embeds the fleet APKs listed in `guest/fleet.sha256`. Five of them
are public GitHub release downloads. These two are not, so the exact pinned bytes
are stored here for the CI guest artifact build (`.github/workflows/guest-artifacts.yml`):

| File | Source | Why it is stored here |
| --- | --- | --- |
| `ShizukuV.apk` | [ShizukuV](https://github.com/Victorious93/ShizukuV) master commit 755abe45, GitHub Actions artifact 16640329423 (`shizukuv-debug-apk`) | Actions artifacts need a signed-in token to download and expire (this one on 2027-03-12). |
| `VictorRoot.apk` | VictorRoot 0.2.0-debug, GitHub Actions artifact 17326692952 of the private VictorRoot repository | That repository is private, so CI cannot download it without a secret token. |

Both files are checked against `guest/fleet.sha256` by `scripts/fetch-guest-fleet.sh`
before every build. They are Victorious fleet test builds, not VMOS+ files.
They are inputs only: nothing here is installed by itself.
