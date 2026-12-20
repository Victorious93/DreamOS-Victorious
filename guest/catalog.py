"""Write offline metadata from the exact APKs packaged in this edition."""
import hashlib
from pathlib import Path
import re
import subprocess
import sys

PACKAGES = {
    "VictorFiles": "ai.victorious.filemanager.debug",
    "VictorGPS": "com.victorious.gps",
    "ShizukuV": "com.victorious.shizukuv",
    "VictorSuite": "com.termux",
    "VictorRoot": "com.victorious.victorroot",
    "VictorSMS": "com.victorious.sms",
    "VictoriousKeyboard": "com.victorious.keyboard.debug",
}


def catalog(folder, tools, edition):
    pins = {name: digest for digest, name in
            (line.split() for line in Path(__file__).with_name("fleet.sha256").read_text().splitlines())}
    expected = set(PACKAGES)
    if edition == "standard":
        expected -= {"VictorSuite", "VictorRoot"}
    elif edition != "rooted":
        raise ValueError("Unknown edition")
    if {p.stem for p in folder.glob("*.apk")} != expected:
        raise ValueError("Unexpected fleet inputs")
    lines = []
    for name in sorted(expected):
        apk = folder / (name + ".apk")
        if hashlib.sha256(apk.read_bytes()).hexdigest() != pins[apk.name]:
            raise ValueError(f"{name} does not match fleet.sha256")
        info = subprocess.check_output([tools / "aapt2", "dump", "badging", apk], text=True)
        match = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", info, re.M)
        if not match or match[1] != PACKAGES[name] or "|" in match[3]:
            raise ValueError(f"Package mismatch for {name}")
        signatures = subprocess.check_output([tools / "apksigner", "verify", "--min-sdk-version",
                                               "35", "--max-sdk-version", "35", "--print-certs", apk], text=True)
        certs = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]{64})$", signatures, re.M)
        if len(certs) != 1:
            raise ValueError(f"{name} must have one current signer")
        lines.append("|".join([name, match[1], match[2], match[3], certs[0]]))
    (folder / "catalog.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")


if __name__ == "__main__":
    catalog(Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3])
