#!/usr/bin/env bash
# Compile-only check of the DreamOS Java sources (guest editions + host dashboard).
# Runs javac and d8 against android.jar and links each guest manifest with aapt2.
# It never signs, never embeds fleet APKs, never touches a VMOS+ APK and writes
# nothing outside a temporary directory. Release/test packaging stays in
# guest/build.sh and host/build.sh, which need local keys and pinned inputs.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK root}"
sdk="$ANDROID_HOME/platforms/android-${ANDROID_PLATFORM:-35}/android.jar"
bt="$ANDROID_HOME/build-tools/${BUILD_TOOLS:-36.0.0}"
for tool in "$sdk" "$bt/aapt2" "$bt/d8"; do
    [[ -e $tool ]] || { echo "Missing $tool" >&2; exit 2; }
done
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

"$bt/aapt2" compile --dir guest/res -o "$work/res.zip"
for edition in standard rooted; do
    out="$work/$edition"
    mkdir -p "$out/classes" "$out/dex"
    # Same manifest transformation as guest/build.sh.
    if [[ $edition = standard ]]; then
        sed -e 's/dev[.]victorious[.]dreamos[.]home[.]shizukuv/dev.victorious.dreamos.standard.shizukuv/' -e '/com.victorious.victorroot/d' -e 's/package="dev.victorious.dreamos.home"/package="dev.victorious.dreamos.standard"/' \
            -e '/com.topjohnwu.magisk/d' -e 's/label="DreamOS"/label="DreamOS Standard"/' \
            guest/AndroidManifest.xml > "$out/AndroidManifest.xml"
        if grep -q 'com.topjohnwu.magisk' "$out/AndroidManifest.xml"; then
            echo "Standard manifest still references Magisk" >&2
            exit 1
        fi
    else
        sed 's/label="DreamOS"/label="DreamOS Rooted"/' guest/AndroidManifest.xml > "$out/AndroidManifest.xml"
    fi
    "$bt/aapt2" link --manifest "$out/AndroidManifest.xml" -I "$sdk" -o "$out/unsigned.apk" "$work/res.zip"
    "$bt/aapt2" dump xmltree "$out/unsigned.apk" --file AndroidManifest.xml > "$out/manifest.txt"
    authority=dev.victorious.dreamos.home.shizukuv
    if [[ $edition == standard ]]; then authority=dev.victorious.dreamos.standard.shizukuv; fi
    grep -Fq "$authority" "$out/manifest.txt"
    grep -Fq "android.permission.INTERACT_ACROSS_USERS_FULL" "$out/manifest.txt"
    javac -encoding UTF-8 --release 11 -Xlint:-options -classpath "$sdk" -d "$out/classes" \
        guest/Home.java guest/Fleet.java guest/FleetPolicy.java guest/BridgePolicy.java guest/BridgeProvider.java guest/BinderContainer.java guest/Defaults.java guest/SelfCheck.java guest/PinStore.java guest/PinBackup.java guest/SetupChecklist.java guest/AppFilter.java shared/Export.java shared/ControlCenter.java shared/Theme.java shared/BugReport.java "guest/$edition/Edition.java"
    jar cf "$out/app.jar" -C "$out/classes" .
    "$bt/d8" --lib "$sdk" --min-api 35 --output "$out/dex" "$out/app.jar"
    [[ -s $out/dex/classes.dex ]]
    echo "guest/$edition: manifest linked, Java compiled, DEX built"
done

host="$work/host"
mkdir -p "$host/classes" "$host/dex"
javac -encoding UTF-8 --release 11 -Xlint:-options -cp "$sdk" -d "$host/classes" host/BundleConfig.java host/Dashboard.java host/RomDownload.java host/RomCheck.java host/PreFlight.java host/HostSelfCheck.java shared/Export.java shared/ControlCenter.java shared/Theme.java shared/BugReport.java
jar cf "$host/ui.jar" -C "$host/classes" .
"$bt/d8" --min-api 26 --lib "$sdk" --output "$host/dex" "$host/ui.jar"
[[ -s $host/dex/classes.dex ]]
echo "host: Java compiled, DEX built"

javac --release 11 -cp "$host/classes" -d "$host/classes" tests/RomCheckTest.java tests/RomDownloadTest.java
java -cp "$host/classes" dev.victorious.dreamos.host.RomCheckTest
java -cp "$host/classes" dev.victorious.dreamos.host.RomDownloadTest

javac --release 11 -cp "$work/standard/classes" -d "$work/standard/classes" tests/FleetPolicyTest.java tests/BridgePolicyTest.java
java -cp "$work/standard/classes" dev.victorious.dreamos.home.FleetPolicyTest
java -cp "$work/standard/classes" dev.victorious.dreamos.home.BridgePolicyTest

javac --release 11 -cp "$host/classes" -d "$host/classes" tests/BugReportTest.java
java -cp "$host/classes" dev.victorious.tools.BugReportTest

javac --release 11 -cp "$host/classes" -d "$host/classes" tests/BundleConfigTest.java
java -cp "$host/classes" dev.victorious.dreamos.host.BundleConfigTest

javac --release 11 -cp "$host/classes" -d "$host/classes" tests/PreFlightTest.java
java -cp "$host/classes" dev.victorious.dreamos.host.PreFlightTest

javac --release 11 -cp "$work/standard/classes" -d "$work/standard/classes" tests/PinStoreTest.java tests/PinBackupTest.java tests/SetupChecklistTest.java
java -cp "$work/standard/classes" dev.victorious.dreamos.home.PinStoreTest
java -cp "$work/standard/classes" dev.victorious.dreamos.home.PinBackupTest
java -cp "$work/standard/classes" dev.victorious.dreamos.home.SetupChecklistTest

javac --release 11 -cp "$work/standard/classes" -d "$work/standard/classes" tests/AppFilterTest.java
java -cp "$work/standard/classes" dev.victorious.dreamos.home.AppFilterTest
