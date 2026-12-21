"""Static and CLI checks for DreamOS Home filter chips and the all-in-one build preflight."""
import contextlib
import hashlib
import io
import json
import os
import re
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from dreamos import allinone, vmos_plus
from dreamos.__main__ import main

ROOT = Path(__file__).resolve().parents[1]


def read(path):
    return (ROOT / path).read_text(encoding='utf-8')


def fake_sdk(root: Path, tools=allinone.BUILD_TOOLS, platform=True) -> Path:
    sdk = root / 'sdk'
    bt = sdk / 'build-tools' / '36.0.0'
    bt.mkdir(parents=True)
    for t in tools:
        (bt / t).write_text('#!/bin/sh\n')
    if platform:
        (sdk / 'platforms' / 'android-35').mkdir(parents=True)
        (sdk / 'platforms' / 'android-35' / 'android.jar').write_bytes(b'jar')
    return sdk


ALL_JDK = lambda name: '/usr/bin/' + name


class AppFilterStaticTests(unittest.TestCase):
    def test_build_scripts_wire_app_filter(self):
        for script in ('guest/build.sh', 'scripts/compile-android.sh'):
            self.assertIn('AppFilter.java', read(script), script)
        self.assertIn('tests/AppFilterTest.java', read('scripts/compile-android.sh'))

    def test_app_filter_is_pure_java(self):
        self.assertNotIn('import android', read('guest/AppFilter.java'))

    def test_chips_and_empty_state_in_home(self):
        home = read('guest/Home.java')
        for needle in ('buildChips(body)', 'HorizontalScrollView', 'AppFilter.chipLabel',
                       'AppFilter.visible(chip', 'AppFilter.emptyMessage', 'AppFilter.countLine',
                       'neonCard(BG,dev.victorious.tools.Theme.LINE)'):
            self.assertIn(needle, home, needle)
        src = read('guest/AppFilter.java')
        self.assertIn('No pinned apps yet — long-press any app to pin', src)
        for name in ('"All"', '"Pinned"', '"Fleet"'):
            self.assertIn(name, src)

    def test_no_white_backgrounds(self):
        for path in ('guest/AppFilter.java', 'guest/Home.java'):
            text = read(path)
            for white in ('Color.WHITE', '0xffffffff', '0xFFFFFFFF', '#FFFFFF', '#ffffff'):
                self.assertNotIn(white, text, f'{white} in {path}')
        home = read('guest/Home.java')
        self.assertIn('strip.setBackgroundColor(BG)', home)

    def test_no_magisk_literal_in_shared_guest_sources(self):
        for path in ('guest/AppFilter.java', 'guest/PinStore.java', 'guest/SetupChecklist.java'):
            self.assertNotIn('magisk', read(path).lower(), path)
        self.assertNotIn('com.topjohnwu.magisk', read('guest/Home.java'))
        self.assertNotIn('magisk', read('guest/standard/Edition.java').lower())

    def test_fleet_packages_match_fleet_manager(self):
        fleet = set(re.findall(r'\{"[^"]+","([a-z0-9_.]+)"', read('guest/Fleet.java')))
        listed = set(re.findall(r'"([a-z0-9_.]+)"', read('guest/AppFilter.java').split('FLEET_PACKAGES={')[1].split('};')[0]))
        self.assertTrue(fleet)
        self.assertEqual(fleet, listed)


class AllInOnePreflightTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.sdk = fake_sdk(self.root)
        self.build = self.root / 'build'
        self.build.mkdir()
        (self.build / allinone.STANDARD_PACKAGE).write_bytes(b'standard')
        (self.build / allinone.ROOTED_PACKAGE).write_bytes(b'rooted')

    def tearDown(self):
        self.tmp.cleanup()

    def run_cli(self, *args):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = main(['vmos', 'check-allinone', *args])
        return code, out.getvalue(), err.getvalue()

    def pinned(self, name, data: bytes):
        path = self.root / name
        path.write_bytes(data)
        return path, (len(data), hashlib.sha256(data).hexdigest())

    def test_ready_fixture_without_inputs_warns_but_exits_zero(self):
        with mock.patch.dict(os.environ, {'ANDROID_HOME': str(self.sdk)}, clear=False):
            code, out, _ = self.run_cli('--build-dir', str(self.build), '--json')
        data = json.loads(out)
        self.assertEqual(code, 0)
        self.assertTrue(data['ready'])
        self.assertFalse(data['inputs_complete'])
        self.assertEqual(data['edition'], 'dual')
        self.assertEqual(data['warnings'], 2)
        self.assertTrue(data['read_only'])
        self.assertFalse(data['downloads'])

    def test_ready_fixture_with_verified_inputs(self):
        apk, apk_pin = self.pinned('base.apk', b'apk-bytes')
        rom, rom_pin = self.pinned('rom.7z', b'rom-bytes')
        with mock.patch.dict(os.environ, {'ANDROID_HOME': str(self.sdk)}, clear=False), \
                mock.patch.object(vmos_plus, 'APK', apk_pin), mock.patch.object(vmos_plus, 'ROM', rom_pin):
            code, out, _ = self.run_cli('--build-dir', str(self.build), '--vmos-base', str(apk), '--rom', str(rom))
        self.assertEqual(code, 0, out)
        self.assertIn('READY: tools and inputs look good', out)

    def test_mismatched_rom_fails(self):
        rom, rom_pin = self.pinned('rom.7z', b'rom-bytes')
        with mock.patch.dict(os.environ, {'ANDROID_HOME': str(self.sdk)}, clear=False), \
                mock.patch.object(vmos_plus, 'ROM', (rom_pin[0], '0' * 64)):
            code, out, _ = self.run_cli('--build-dir', str(self.build), '--rom', str(rom), '--json')
        data = json.loads(out)
        self.assertEqual(code, 1)
        self.assertFalse(data['ready'])
        rom_check = [c for c in data['checks'] if c['name'] == 'Android 15 ROM'][0]
        self.assertEqual(rom_check['status'], 'FAIL')
        self.assertIn('SHA-256', rom_check['detail'])

    def test_real_pinned_hashes_reject_synthetic_files(self):
        apk = self.root / 'fake.apk'
        apk.write_bytes(b'not the real apk')
        with mock.patch.dict(os.environ, {'ANDROID_HOME': str(self.sdk)}, clear=False):
            code, out, _ = self.run_cli('--build-dir', str(self.build), '--vmos-base', str(apk), '--json')
        self.assertEqual(code, 1)
        self.assertIn('size', out)

    def test_missing_sdk_and_packages_fail_with_fixes(self):
        empty = self.root / 'empty-build'
        empty.mkdir()
        with mock.patch.dict(os.environ, {'ANDROID_HOME': str(self.root / 'nope')}, clear=False):
            code, out, _ = self.run_cli('--build-dir', str(empty), '--json')
        data = json.loads(out)
        self.assertEqual(code, 1)
        failed = {c['name'] for c in data['checks'] if c['status'] == 'FAIL'}
        self.assertIn('ANDROID_HOME', failed)
        self.assertIn(f'guest package {allinone.STANDARD_PACKAGE}', failed)
        self.assertIn(f'guest package {allinone.ROOTED_PACKAGE}', failed)

    def test_missing_build_tool_and_platform_fail(self):
        sdk = fake_sdk(self.root / 'partial', tools=('aapt2', 'd8', 'zipalign'), platform=False)
        report = allinone.preflight(android_home=str(sdk), build_dir=str(self.build), env={}, which=ALL_JDK)
        failed = {c['name'] for c in report['checks'] if c['status'] == 'FAIL'}
        self.assertIn('android-35 platform', failed)
        self.assertIn('build-tools 36.0.0', failed)
        detail = [c['detail'] for c in report['checks'] if c['name'] == 'build-tools 36.0.0'][0]
        self.assertIn('apksigner', detail)

    def test_missing_jdk_tools_fail(self):
        report = allinone.preflight(android_home=str(self.sdk), build_dir=str(self.build), env={},
                                    which=lambda name: None if name == 'keytool' else '/x/' + name)
        self.assertFalse(report['ready'])
        self.assertIn('keytool', {c['name'] for c in report['checks'] if c['status'] == 'FAIL'})

    def test_unset_android_home_fails(self):
        report = allinone.preflight(build_dir=str(self.build), env={}, which=ALL_JDK)
        self.assertIn('ANDROID_HOME', {c['name'] for c in report['checks'] if c['status'] == 'FAIL'})

    def test_edition_selects_guest_packages(self):
        (self.build / allinone.ROOTED_PACKAGE).unlink()
        base = ['--build-dir', str(self.build), '--json']
        with mock.patch.dict(os.environ, {'ANDROID_HOME': str(self.sdk)}, clear=False):
            self.assertEqual(self.run_cli(*base, '--edition', 'standard')[0], 0)
            self.assertEqual(self.run_cli(*base, '--edition', 'rooted')[0], 1)
            self.assertEqual(self.run_cli(*base, '--edition', 'dual')[0], 1)
            code, out, _ = self.run_cli(*base, '--edition', 'STANDARD')
            self.assertEqual(code, 0)
            self.assertEqual(json.loads(out)['edition'], 'standard')

    def test_invalid_edition_exits_one(self):
        code, out, _ = self.run_cli('--edition', 'lite', '--json')
        self.assertEqual(code, 1)
        self.assertIn('Unsupported edition', json.loads(out)['error'])
        code, _, err = self.run_cli('--edition', 'lite')
        self.assertEqual(code, 1)
        self.assertIn('Unsupported edition', err)

    def test_read_only_and_no_secret_output(self):
        ks = self.root / 'host.p12'
        ks.write_bytes(b'k')
        before = sorted(p.name for p in self.root.rglob('*'))
        secret = 'do-not-print-this-password'
        env = {'ANDROID_HOME': str(self.sdk), 'HOST_KEYSTORE': str(ks), 'HOST_PASSWORD': secret}
        with mock.patch.dict(os.environ, env, clear=False):
            code, out, _ = self.run_cli('--build-dir', str(self.build), '--json')
            _, text, _ = self.run_cli('--build-dir', str(self.build))
        self.assertEqual(code, 0)
        self.assertNotIn(secret, out + text)
        self.assertIn('signing key', out)
        self.assertEqual(before, sorted(p.name for p in self.root.rglob('*')))

    def test_module_has_no_download_or_write_calls(self):
        src = read('dreamos/allinone.py')
        for bad in ('urllib', 'requests', 'http.client', 'subprocess', 'write_text', 'write_bytes', 'unlink', 'mkdir'):
            self.assertNotIn(bad, src, bad)


if __name__ == '__main__':
    unittest.main()
