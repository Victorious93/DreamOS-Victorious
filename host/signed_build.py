"""Local dual-edition builds with persistent, owner-controlled signing identities."""
import argparse
import getpass
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
from zipfile import ZipFile, BadZipFile

ROOT = Path(__file__).resolve().parents[1]
KEYS = {"host": ("dreamoshost", "HOST_PASSWORD"), "guest": ("dreamos", "DREAMOS_PASSWORD")}
PACKAGES = {"host": "com.vmos.plus", "standard": "dev.victorious.dreamos.standard",
            "rooted": "dev.victorious.dreamos.home"}


def identities(folder, create=False):
    if folder.is_relative_to(ROOT):
        raise ValueError("Keep signing keys outside the checkout")
    if create:
        folder.mkdir(mode=0o700, parents=True, exist_ok=False)
    if folder.stat().st_mode & 0o077 or folder.stat().st_uid != os.getuid():
        raise ValueError("Signing directory must be private and owned by the current user")
    pins = {}
    for role, (alias, variable) in KEYS.items():
        path = folder / (role + ".p12")
        if not os.environ.get(variable):
            password = getpass.getpass(role + " keystore password: ")
            if create and (len(password) < 16 or password != getpass.getpass("Repeat password: ")):
                raise ValueError("Use matching passwords of at least 16 characters")
            os.environ[variable] = password
        args = ["-keystore", str(path), "-storetype", "PKCS12", "-alias", alias,
                "-storepass:env", variable]
        if create:
            if len(os.environ[variable]) < 16:
                raise ValueError("Use at least 16 characters")
            subprocess.run(["keytool", "-genkeypair", *args, "-keyalg", "RSA", "-keysize", "3072",
                            "-validity", "10000", "-dname", "CN=DreamOS " + role], check=True)
        if path.is_symlink() or not path.is_file():
            raise ValueError("Missing or linked signing file: " + str(path))
        cert = subprocess.check_output(["keytool", "-exportcert", *args])
        pins[role] = hashlib.sha256(cert).hexdigest()
    receipt = folder / "certificates.json"
    if create:
        receipt.write_text(json.dumps(pins, indent=2) + "\n")
    elif pins != json.loads(receipt.read_text()):
        raise ValueError("Signing identities changed. Restore the original key directory.")
    return pins


def check(role, package, signers, pins):
    if package != PACKAGES[role]:
        raise ValueError(role + " application ID mismatch")
    if signers != [pins["host" if role == "host" else "guest"]]:
        raise ValueError(role + " signer mismatch. Keep existing app and VM data intact.")


def inspect(apk, role, pins, tools):
    output = subprocess.check_output([tools / "apksigner", "verify", "--print-certs", apk], text=True)
    signers = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([a-f0-9]{64})$", output, re.M)
    info = subprocess.check_output([tools / "aapt2", "dump", "badging", apk], text=True)
    match = re.search(r"^package: name='([^']+)' versionCode='(\d+)'", info, re.M)
    if not match:
        raise ValueError("Cannot identify " + role)
    check(role, match[1], signers, pins)
    return int(match[2])


def unpack(source, pattern, target):
    with ZipFile(source) as archive:
        entries = [entry for entry in archive.infolist() if re.fullmatch(pattern, entry.filename)]
        if len(entries) != 1 or entries[0].file_size > 512 * 1024**2:
            raise ValueError("Expected one bounded guest payload for " + pattern)
        with archive.open(entries[0]) as stream, target.open("xb") as out:
            shutil.copyfileobj(stream, out, 1024**2)


def audit(apk, pins, tools):
    versions = {"host": inspect(apk, "host", pins, tools)}
    with tempfile.TemporaryDirectory() as tmp:
        base = Path(tmp)
        unpack(apk, r"assets/dreamos/DreamOS-Standard-[^/]+\.apk", base / "standard.apk")
        unpack(apk, r"assets/dreamos/DreamOS-Rooted-[^/]+-Magisk\.zip", base / "module.zip")
        unpack(base / "module.zip", r"system/app/DreamOSHome/DreamOSHome\.apk", base / "rooted.apk")
        for role in ("standard", "rooted"):
            versions[role] = inspect(base / (role + ".apk"), role, pins, tools)
    print("Verified package IDs, signers and version codes", versions)
    return versions


def compare(previous, current):
    for role, version in previous.items():
        if current[role] < version:
            raise ValueError(role + " version downgrade refused")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["init", "check", "build"])
    parser.add_argument("directory", type=Path)
    parser.add_argument("--previous", type=Path)
    parser.add_argument("--first", action="store_true")
    parser.add_argument("--out", type=Path)
    args = parser.parse_args()
    os.umask(0o077)
    folder = args.directory.resolve()
    if args.action == "init":
        pins = identities(folder, True)
        print("Back up the private directory and store passwords separately.", pins)
        return
    if args.action == "check" and not args.previous:
        parser.error("check requires --previous APK")
    if args.action == "build" and (not args.out or bool(args.previous) == args.first):
        parser.error("build requires --out and exactly one of --first or --previous APK")
    pins = identities(folder)
    tools = Path(os.environ["ANDROID_HOME"]).resolve() / "build-tools" / os.getenv("BUILD_TOOLS", "36.0.0")
    previous = audit(args.previous, pins, tools) if args.previous else {}
    if args.action == "check":
        return
    dest = args.out.resolve()
    if dest.exists() or dest.suffix != ".apk":
        raise ValueError("Choose an unused .apk output path")
    dest.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=dest.parent) as tmp:
        candidate = Path(tmp) / "candidate.apk"
        env = dict(os.environ, DREAMOS_EDITION="dual", HOST_OUT=str(candidate),
                   HOST_KEYSTORE=str(folder / "host.p12"), DREAMOS_KEYSTORE=str(folder / "guest.p12"))
        for script in ("guest/build.sh", "host/build.sh"):
            subprocess.run(["bash", script], cwd=ROOT, env=env, check=True)
        compare(previous, audit(candidate, pins, tools))
        os.link(candidate, dest)
        print("Verified dual APK", dest)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, BadZipFile, subprocess.CalledProcessError, KeyError) as exc:
        raise SystemExit(str(exc)) from exc
