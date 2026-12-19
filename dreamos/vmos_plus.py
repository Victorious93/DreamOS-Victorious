"""Offline identification of the inspected VMOS+ Android 15 reference pair."""
from pathlib import Path

from .checksum import sha256_file

# Keep each hash tied to the exact artifact inspected. See docs/VMOS_PLUS.md.
APK = (22756805, '48a4ae00d772f7673c77164d7702f46914a54f873272aad3756c0adeae9364ff')
ROM = (857353983, '1707e3e9bcf9a2441405ec66890f8aa8608b7e83bb4233cd6823a04ad070e4dc')


MAGISK = (11674991, 'af03cdc09be6375b6df3cc095a3a41d869e1f1973968b1edb9f4ee8433002d24')


def check_pair(apk: str | Path, rom: str | Path, magisk: str | Path | None = None) -> dict:
    """Match known bytes, never execute, extract or import the inputs."""
    errors = []
    inputs = [('APK', Path(apk), APK), ('ROM', Path(rom), ROM)]
    if magisk is not None:
        inputs.append(('Magisk plugin', Path(magisk), MAGISK))
    for label, path, (size, digest) in inputs:
        if not path.is_file() or path.is_symlink():
            errors.append(f'{label} requires a regular file')
        elif path.stat().st_size != size:
            errors.append(f'{label} size differs from the reference ({size} bytes)')
        elif sha256_file(path) != digest:
            errors.append(f'{label} SHA-256 differs from the reference')
    result = {'reference_match': not errors, 'errors': errors, 'boot_tested': False}
    if not errors:
        result.update(client='com.vmos.plus 1.2.3.3', android_api=35,
                      rom_version=20030, abi='arm64-v8a', engine='KERNEL',
                      sdk_version=30064, min_engine_version=30037,
                      plugin_protocol=3, magisk_preinstalled=False,
                      checked_magisk_version='30.7' if magisk is not None else None)
    return result
