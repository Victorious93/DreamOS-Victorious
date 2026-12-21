"""Read-only host preflight for building the DreamOS all-in-one APK.

Checks that this machine has the tools and inputs needed by host/build.sh to
pack DreamOS-DualROM-0.5.0-AllInOne.apk (or the Standard / Rooted variants).
It never downloads, builds, signs, writes files or prints secrets.
"""
from __future__ import annotations

import hashlib
import os
import shutil
import sys
from pathlib import Path

from . import vmos_plus

EDITIONS = ("dual", "standard", "rooted")
STANDARD_PACKAGE = "DreamOS-Standard-0.5.0.apk"
ROOTED_PACKAGE = "DreamOS-Rooted-0.5.0-Magisk.zip"
BUILD_TOOLS = ("aapt2", "d8", "zipalign", "apksigner")
JDK_TOOLS = ("javac", "jar", "keytool")
MIN_PYTHON = (3, 9)
DEFAULT_BUILD_TOOLS = "36.0.0"
# Variable names only; their values are never put in the report or printed.
SIGNING_VARS = ("HOST_KEYSTORE", "HOST_PASSWORD")


def _sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def normalize_edition(edition: str | None) -> str:
    value = (edition or "dual").strip().lower()
    if value not in EDITIONS:
        raise ValueError(f"Unsupported edition {edition!r}; expected one of {', '.join(EDITIONS)}")
    return value


def packages_for(edition: str) -> tuple[str, ...]:
    if edition == "standard":
        return (STANDARD_PACKAGE,)
    if edition == "rooted":
        return (ROOTED_PACKAGE,)
    return (STANDARD_PACKAGE, ROOTED_PACKAGE)


class _Report:
    def __init__(self) -> None:
        self.checks: list[dict] = []

    def add(self, name: str, status: str, detail: str, fix: str = "") -> None:
        item = {"name": name, "status": status, "detail": detail}
        if fix and status != "OK":
            item["fix"] = fix
        self.checks.append(item)


def _check_input(rep: _Report, label: str, path: str | None, pinned: tuple[int, str], flag: str) -> None:
    size, digest = pinned
    if not path:
        rep.add(label, "WARN", f"not provided ({flag}); needed to build", f"pass {flag} /path/to/file")
        return
    p = Path(path)
    if p.is_symlink() or not p.is_file():
        rep.add(label, "FAIL", f"{flag} is not a regular file: {p}", f"point {flag} at the verified file")
        return
    actual = p.stat().st_size
    if actual != size:
        rep.add(label, "FAIL", f"size {actual} bytes differs from the pinned {size} bytes")
        return
    if _sha256(p) != digest:
        rep.add(label, "FAIL", "SHA-256 differs from the pinned reference")
        return
    rep.add(label, "OK", f"matches pinned size ({size} bytes) and SHA-256")


def preflight(android_home: str | None = None, build_tools: str | None = None,
              vmos_base: str | None = None, rom: str | None = None,
              edition: str | None = None, build_dir: str | None = None,
              env: dict | None = None, which=shutil.which) -> dict:
    env = os.environ if env is None else env
    mode = normalize_edition(edition)
    rep = _Report()

    py = sys.version_info[:3]
    if py >= MIN_PYTHON:
        rep.add("python3", "OK", f"Python {'.'.join(map(str, py))}")
    else:
        rep.add("python3", "FAIL", f"Python {'.'.join(map(str, py))} is too old",
                f"use Python {MIN_PYTHON[0]}.{MIN_PYTHON[1]} or newer")

    for tool in JDK_TOOLS:
        found = which(tool)
        if found:
            rep.add(tool, "OK", found)
        else:
            rep.add(tool, "FAIL", f"{tool} not found on PATH", "install a JDK 17 (javac, jar and keytool)")

    sdk = android_home or env.get("ANDROID_HOME") or ""
    bt_version = build_tools or env.get("BUILD_TOOLS") or DEFAULT_BUILD_TOOLS
    if not sdk:
        rep.add("ANDROID_HOME", "FAIL", "ANDROID_HOME is not set", "export ANDROID_HOME=/path/to/android-sdk")
    elif not Path(sdk).is_dir():
        rep.add("ANDROID_HOME", "FAIL", f"ANDROID_HOME is not a directory: {sdk}", "point ANDROID_HOME at the SDK root")
    else:
        rep.add("ANDROID_HOME", "OK", sdk)
        jar = Path(sdk) / "platforms" / "android-35" / "android.jar"
        if jar.is_file():
            rep.add("android-35 platform", "OK", str(jar))
        else:
            rep.add("android-35 platform", "FAIL", f"missing {jar}", "install platforms;android-35 with sdkmanager")
        bt = Path(sdk) / "build-tools" / bt_version
        missing = [t for t in BUILD_TOOLS if not (bt / t).is_file()]
        if not missing:
            rep.add(f"build-tools {bt_version}", "OK", ", ".join(BUILD_TOOLS) + " present")
        else:
            rep.add(f"build-tools {bt_version}", "FAIL", f"missing in {bt}: {', '.join(missing)}",
                    f"install build-tools;{bt_version} or set BUILD_TOOLS to an installed version")

    _check_input(rep, "VMOS+ base APK", vmos_base, vmos_plus.APK, "--vmos-base")
    _check_input(rep, "Android 15 ROM", rom, vmos_plus.ROM, "--rom")

    bdir = Path(build_dir) if build_dir else Path("build")
    for pkg in packages_for(mode):
        f = bdir / pkg
        if f.is_file() and not f.is_symlink() and f.stat().st_size > 0:
            rep.add(f"guest package {pkg}", "OK", f"{f} ({f.stat().st_size} bytes)")
        else:
            rep.add(f"guest package {pkg}", "FAIL", f"missing {f}", "build the guest packages first: bash guest/build.sh")

    present = [v for v in SIGNING_VARS if env.get(v)]
    if len(present) == len(SIGNING_VARS):
        ks = Path(env["HOST_KEYSTORE"])
        if ks.is_file():
            rep.add("signing key", "OK", "HOST_KEYSTORE and HOST_PASSWORD are set; keystore file exists")
        else:
            rep.add("signing key", "WARN", "HOST_KEYSTORE is set but the file does not exist")
    else:
        rep.add("signing key", "INFO", "HOST_KEYSTORE / HOST_PASSWORD not set (needed only when building)")

    failed = [c for c in rep.checks if c["status"] == "FAIL"]
    warned = [c for c in rep.checks if c["status"] == "WARN"]
    return {
        "edition": mode,
        "ready": not failed,
        "inputs_complete": not failed and not warned,
        "failed": len(failed),
        "warnings": len(warned),
        "checks": rep.checks,
        "read_only": True,
        "downloads": False,
        "boot_tested": False,
    }


def format_text(report: dict) -> str:
    lines = [f"DreamOS all-in-one build preflight (edition: {report['edition']})"]
    for c in report["checks"]:
        lines.append(f"[{c['status']}] {c['name']}: {c['detail']}")
        if "fix" in c:
            lines.append(f"       fix: {c['fix']}")
    if not report["ready"]:
        lines.append(f"NOT READY: {report['failed']} check(s) failed")
    elif not report["inputs_complete"]:
        lines.append("READY (tools OK): pass --vmos-base and --rom to also verify the VMOS+ APK and Android 15 ROM")
    else:
        lines.append("READY: tools and inputs look good for host/build.sh")
    lines.append("Read-only check: nothing was downloaded, built or signed.")
    return "\n".join(lines)
