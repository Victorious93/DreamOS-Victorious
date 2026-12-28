#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?}" "${VMOS_BASE:?}" "${HOST_KEYSTORE:?}" "${HOST_PASSWORD:?}"
bt="$ANDROID_HOME/build-tools/${BUILD_TOOLS:-36.0.0}"
sdk="$ANDROID_HOME/platforms/android-35/android.jar"

edition="${DREAMOS_EDITION:-dual}"
case "$edition" in
    dual|standard|rooted) ;;
    *)
        echo "Unsupported DREAMOS_EDITION='$edition' (expected dual, standard, or rooted)" >&2
        exit 2
        ;;
esac

rom="${DREAMOS_ROM:-}"
if [[ -n "$rom" ]]; then
    case "$edition" in
        dual) default_out="../build/DreamOS-DualROM-0.5.0-AllInOne.apk" ;;
        standard) default_out="../build/DreamOS-Standard-0.5.0-AllInOne.apk" ;;
        rooted) default_out="../build/DreamOS-Rooted-0.5.0-AllInOne.apk" ;;
    esac
else
    case "$edition" in
        dual) default_out="../build/DreamOS-VMOS-0.5.0-test.apk" ;;
        standard) default_out="../build/DreamOS-VMOS-Standard-0.5.0-test.apk" ;;
        rooted) default_out="../build/DreamOS-VMOS-Rooted-0.5.0-test.apk" ;;
    esac
fi
out="${HOST_OUT:-$default_out}"
mkdir -p "$(dirname "$out")"

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir "$tmp/classes" "$tmp/dex"
"$bt/apksigner" verify "$VMOS_BASE"
javac --release 11 -encoding UTF-8 -cp "$sdk" -d "$tmp/classes" \
    BundleConfig.java Dashboard.java RomDownload.java RomCheck.java PreFlight.java HostSelfCheck.java \
    ../shared/Export.java ../shared/ControlCenter.java ../shared/Theme.java ../shared/BugReport.java
jar cf "$tmp/ui.jar" -C "$tmp/classes" .
"$bt/d8" --min-api 26 --lib "$sdk" --output "$tmp/dex" "$tmp/ui.jar"
DREAMOS_EDITION="$edition" DREAMOS_ROM="$rom" python3 package_host.py "$tmp/base.apk" "$tmp/dex/classes.dex"
"$bt/zipalign" -P 16 -f 4 "$tmp/base.apk" "$tmp/aligned.apk"
"$bt/apksigner" sign --ks "$HOST_KEYSTORE" --ks-key-alias dreamoshost --ks-pass env:HOST_PASSWORD --v4-signing-enabled false --out "$out" "$tmp/aligned.apk"
"$bt/apksigner" verify --verbose "$out"
"$bt/zipalign" -c -P 16 4 "$out"
"$bt/aapt2" dump badging "$out" > "$tmp/badging"
grep -F "launchable-activity: name='dev.victorious.dreamos.host.Dashboard'" "$tmp/badging"
python3 verify.py "$out"
