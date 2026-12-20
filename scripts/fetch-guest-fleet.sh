#!/usr/bin/env bash
# Collect the pinned fleet APKs that guest/build.sh embeds, into one folder,
# and check every file against guest/fleet.sha256.
#
# Usage: bash scripts/fetch-guest-fleet.sh <output-dir>
#
# Five inputs are public release downloads. ShizukuV and VictorRoot come from
# guest/fleet-inputs/ because CI cannot download them without a token.
# No VMOS+ files are downloaded. A download is skipped when a matching file
# already exists in <output-dir>.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
out=${1:?Usage: fetch-guest-fleet.sh <output-dir>}
mkdir -p "$out"
out=$(cd "$out" && pwd)

pinned() {
    awk -v name="$1" '$2 == name { print $1 }' guest/fleet.sha256
}
matches() {
    [[ -f $1 ]] && [[ $(sha256sum "$1" | cut -d' ' -f1) == "$2" ]]
}

fetch() {
    local name=$1 url=$2 pin
    pin=$(pinned "$name")
    if matches "$out/$name" "$pin"; then
        echo "$name: already present and pinned"
        return
    fi
    echo "$name: downloading $url"
    curl -fsSL --retry 3 --retry-delay 5 -o "$out/$name.part" "$url"
    mv "$out/$name.part" "$out/$name"
}

fetch VictorFiles.apk https://github.com/Victorious93/VictorFiles/releases/download/v0.1.2/app-debug.apk
fetch VictorGPS.apk https://github.com/Victorious93/victorgps/releases/download/v0.1.0-debug/app-debug.apk
fetch VictorSMS.apk https://github.com/Victorious93/victorsms/releases/download/v0.4.0/app-standard-arm64-v8a-debug.apk
fetch VictoriousKeyboard.apk https://github.com/Victorious93/Victorious-Keyboard/releases/download/v0.1.0-debug-40ff9765/app-debug.apk
fetch VictorSuite.apk https://github.com/Victorious93/VictorSuite/releases/download/v0.118.3.65/termux-app_apt-android-7-release_arm64-v8a.apk

for name in ShizukuV.apk VictorRoot.apk; do
    cp "guest/fleet-inputs/$name" "$out/$name"
done

repo=$OLDPWD
cd "$out"
sha256sum -c "$repo/guest/fleet.sha256"
echo "All fleet inputs match guest/fleet.sha256"
