"""Compare the finished host to the reference and inspect its nested packages."""
import hashlib
import io
import os
from pathlib import Path
from zipfile import ZipFile

from package_host import BASE_HASH, DASH, MAIN, patch


def digest(data):
    return hashlib.sha256(data).hexdigest()


def validate():
    root = Path(__file__).resolve().parents[1]
    build = root / 'build'
    pins = {name: expected for expected, name in
            (line.split() for line in (root / 'guest/fleet.sha256').read_text().splitlines())}
    base = Path(os.environ['VMOS_BASE'])
    assert digest(base.read_bytes()) == BASE_HASH
    with ZipFile(base) as original, ZipFile(build / 'DreamOS-VMOS-0.5.0-test.apk') as host:
        assert host.testzip() is None
        assert len(host.namelist()) == len(set(host.namelist()))
        for name in original.namelist():
            if name == 'AndroidManifest.xml':
                assert patch(original.read(name)) == host.read(name)
            elif not (name.startswith('META-INF/') and name.endswith(('.RSA','.SF','.DSA','.EC','MANIFEST.MF'))):
                assert original.read(name) == host.read(name), name
        assert DASH.replace('.', '/').encode() in host.read('classes2.dex')
        assert MAIN.encode() in host.read('classes2.dex')
        assert MAIN.replace('.', '/').encode() in host.read('classes.dex')
        for rooted, filename in [(False, 'DreamOS-Standard-0.5.0.apk'),
                                 (True, 'DreamOS-Rooted-0.5.0-Magisk.zip')]:
            data = host.read('assets/dreamos/'+filename)
            assert data == (build/filename).read_bytes()
            if rooted:
                with ZipFile(io.BytesIO(data)) as module:
                    assert module.testzip() is None
                    data = module.read('system/app/DreamOSHome/DreamOSHome.apk')
            with ZipFile(io.BytesIO(data)) as guest:
                assert guest.testzip() is None
                assert (b'com.topjohnwu.magisk' in guest.read('classes.dex')) == rooted
                for file, sha in pins.items():
                    key = 'assets/dreamos/'+file
                    if not rooted and file in ('VictorSuite.apk', 'VictorRoot.apk'):
                        assert key not in guest.namelist()
                    else:
                        assert digest(guest.read(key)) == sha
            print('Verified', filename)
        print('Verified original payload and dashboard', len(original.namelist()), 'base entries')


if __name__ == '__main__':
    validate()
