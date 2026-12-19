#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Android SDK path required}" "${DREAMOS_KEYSTORE:?Keystore path required}" "${DREAMOS_PASSWORD:?Signing password required}"
sdk="$ANDROID_HOME/platforms/android-35/android.jar"
bt="$ANDROID_HOME/build-tools/${BUILD_TOOLS:-36.0.0}"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/classes" "$tmp/dex" ../build
"$bt/aapt2" compile --dir res -o "$tmp/res.zip"
"$bt/aapt2" link --manifest AndroidManifest.xml -I "$sdk" -o "$tmp/app.apk" "$tmp/res.zip"
javac -encoding UTF-8 --release 11 -classpath "$sdk" -d "$tmp/classes" Home.java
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
python3 - "$tmp/package" <<'PY'
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import sys
root = Path(sys.argv[1])
out = Path('../build/DreamOS-Guest-0.1.0-Magisk.zip')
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
