#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Android SDK path required}" "${DREAMOS_KEYSTORE:?Keystore path required}" "${DREAMOS_PASSWORD:?Signing password required}"
sdk="$ANDROID_HOME/platforms/android-35/android.jar"
bt="$ANDROID_HOME/build-tools/${BUILD_TOOLS:-36.0.0}"
tmp=$(mktemp -d)
work=$tmp
: "${FLEET_APKS:?Set FLEET_APKS to the directory of verified APKs}"
trap 'rm -rf "$work"' EXIT
for edition in standard rooted; do
tmp="$work/$edition"
mkdir -p "$tmp/classes" "$tmp/dex" ../build
"$bt/aapt2" compile --dir res -o "$tmp/res.zip"
if [[ $edition = standard ]]; then
    sed -e 's/dev[.]victorious[.]dreamos[.]home[.]shizukuv/dev.victorious.dreamos.standard.shizukuv/' -e '/com.victorious.victorroot/d' -e 's/package="dev.victorious.dreamos.home"/package="dev.victorious.dreamos.standard"/' -e '/com.topjohnwu.magisk/d' -e 's/label="DreamOS"/label="DreamOS Standard"/' AndroidManifest.xml > "$tmp/AndroidManifest.xml"
else
    sed 's/label="DreamOS"/label="DreamOS Rooted"/' AndroidManifest.xml > "$tmp/AndroidManifest.xml"
fi
mkdir -p "$tmp/assets/dreamos"
for app in ShizukuV VictorFiles VictorGPS VictorSMS VictoriousKeyboard VictorSuite VictorRoot; do
    if [[ ( $app == VictorSuite || $app == VictorRoot ) && $edition == standard ]]; then continue; fi
    cp "$FLEET_APKS/$app.apk" "$tmp/assets/dreamos/"
done
python3 catalog.py "$tmp/assets/dreamos" "$bt" "$edition"
"$bt/aapt2" link -A "$tmp/assets" -0 apk --manifest "$tmp/AndroidManifest.xml" -I "$sdk" -o "$tmp/app.apk" "$tmp/res.zip"
javac -encoding UTF-8 --release 11 -classpath "$sdk" -d "$tmp/classes" Home.java Fleet.java FleetPolicy.java BridgePolicy.java BridgeProvider.java BinderContainer.java Defaults.java SelfCheck.java PinStore.java PinBackup.java SetupChecklist.java AppFilter.java ../shared/Export.java ../shared/ControlCenter.java ../shared/Theme.java ../shared/BugReport.java "$edition/Edition.java"
jar cf "$tmp/app.jar" -C "$tmp/classes" .
"$bt/d8" --lib "$sdk" --min-api 35 --output "$tmp/dex" "$tmp/app.jar"
jar uf "$tmp/app.apk" -C "$tmp/dex" classes.dex
"$bt/zipalign" -f 4 "$tmp/app.apk" "$tmp/aligned.apk"
cp -R module "$tmp/package"
apk="$tmp/package/system/app/DreamOSHome/DreamOSHome.apk"
mkdir -p "$(dirname "$apk")"
"$bt/apksigner" sign --ks "$DREAMOS_KEYSTORE" --ks-key-alias dreamos --ks-pass env:DREAMOS_PASSWORD --v4-signing-enabled false --out "$apk" "$tmp/aligned.apk"
"$bt/apksigner" verify --verbose "$apk"
"$bt/zipalign" -c 4 "$apk"
"$bt/aapt2" dump badging "$apk" > "$tmp/badging"
grep -F "launchable-activity: name='dev.victorious.dreamos.home.Home'" "$tmp/badging"
if [[ $edition = standard ]]; then
    cp "$apk" ../build/DreamOS-Standard-0.5.0.apk
    continue
fi
python3 - "$tmp/package" <<'PY'
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import sys
root = Path(sys.argv[1])
out = Path('../build/DreamOS-Rooted-0.5.0-Magisk.zip')
with ZipFile(out, 'w', compression=ZIP_DEFLATED) as package:
    for file in sorted(root.rglob('*')):
        if file.is_file():
            package.write(file, file.relative_to(root))
with ZipFile(out) as package:
    assert package.testzip() is None
    assert set(package.namelist()) == {'customize.sh', 'module.prop',
        'system/etc/dreamos/edition.conf', 'system/app/DreamOSHome/DreamOSHome.apk'}
print(out.resolve())
PY
done
python3 - <<'PY'
from io import BytesIO
from zipfile import ZipFile

with ZipFile('../build/DreamOS-Rooted-0.5.0-Magisk.zip') as module:
    rooted = BytesIO(module.read('system/app/DreamOSHome/DreamOSHome.apk'))
for package, privileged in [('../build/DreamOS-Standard-0.5.0.apk', False), (rooted, True)]:
    with ZipFile(package) as apk:
        dex = b''.join(apk.read(n) for n in apk.namelist() if n.endswith('.dex'))
        for marker in (b'com.topjohnwu.magisk', b'/system/bin/id -u', b'Ljava/lang/ProcessBuilder;'):
            if (marker in dex) != privileged:
                raise SystemExit(f'Unexpected root implementation for {package}: {marker}')
        for marker in (b'com.android.vending', b'com.google.android.gms', b'com.google.android.gsf',
                       b'com.aurora.store', b'org.fdroid.fdroid'):
            if marker not in dex:
                raise SystemExit(f'Missing store integration: {marker}')
PY
