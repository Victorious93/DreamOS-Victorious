"""Static checks for the host Pre-Flight Check and Fleet Manager status pills."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def read(path):
    return (ROOT / path).read_text(encoding='utf-8')


class PreFlightTests(unittest.TestCase):
    def test_button_and_dialog_wired(self):
        dash = read('host/Dashboard.java')
        self.assertIn('"Pre-Flight Check"', dash)
        self.assertIn('runPreFlight()', dash)
        self.assertIn('HostSelfCheck.verifyEmbeddedRom', dash)
        self.assertIn('HostSelfCheck.showResult', dash)
        ui = read('host/HostSelfCheck.java')
        self.assertIn('Theme.dialog(a)', ui)
        self.assertIn('Theme.show(dialog)', ui)
        self.assertIn('"Copy report"', ui)
        self.assertIn('"Run again"', ui)
        self.assertIn('clip == null', ui)

    def test_read_only(self):
        for path in ('host/HostSelfCheck.java', 'host/PreFlight.java'):
            src = read(path)
            for bad in ('ProcessBuilder', 'Runtime.getRuntime', 'openOutputStream',
                        'openFileOutput', 'delete(', 'startActivity', '"su"'):
                self.assertNotIn(bad, src, f'{path} contains {bad}')

    def test_checks_cover_phone_storage_engine_bundle(self):
        src = read('host/HostSelfCheck.java')
        for needle in ('Build.SUPPORTED_ABIS', 'Build.VERSION.SDK_INT', 'StatFs',
                       'getMemoryInfo', 'PreFlight.ENGINE_PACKAGE', 'romEmbedded',
                       'SHA-256', 'dreamos/DreamOS-Standard-0.5.0.apk',
                       'dreamos/DreamOS-Rooted-0.5.0-Magisk.zip'):
            self.assertIn(needle, src)

    def test_background_thread(self):
        dash = read('host/Dashboard.java')
        self.assertIn('"DreamPreFlight"', dash)

    def test_build_scripts_compile_new_sources(self):
        for path in ('host/build.sh', 'scripts/compile-android.sh'):
            for src in ('PreFlight.java', 'HostSelfCheck.java'):
                self.assertIn(src, read(path), f'{path} missing {src}')
        self.assertIn('tests/PreFlightTest.java', read('scripts/compile-android.sh'))

    def test_no_white_backgrounds(self):
        for path in ('host/HostSelfCheck.java', 'host/Dashboard.java', 'guest/Fleet.java', 'guest/Home.java'):
            src = read(path).lower()
            for white in ('0xffffffff', 'color.white', '#ffffff', '#fff"'):
                self.assertNotIn(white, src, f'{path} has {white}')


class FleetPillTests(unittest.TestCase):
    def test_pills_in_fleet_manager(self):
        src = read('guest/Fleet.java')
        self.assertIn('FleetPolicy.pill(s.state)', src)
        self.assertIn('Theme.pill(h,pillText', src)
        self.assertIn('FleetPolicy.summary(', src)

    def test_pill_labels(self):
        src = read('guest/FleetPolicy.java')
        for label in ('"MISSING"', '"UPDATE"', '"INSTALLED"', '"OTHER SIGNER"', '"OPTIONAL"'):
            self.assertIn(label, src)

    def test_search_count(self):
        src = read('guest/Home.java')
        self.assertIn('appCount', src)
        self.assertIn('"Search apps"', src)

    def test_standard_has_no_magisk_literal(self):
        for path in ('guest/Fleet.java', 'guest/FleetPolicy.java', 'guest/Home.java'):
            self.assertNotIn('com.topjohnwu.magisk', read(path))

    def test_fleet_dialogs_use_theme(self):
        src = read('guest/Fleet.java')
        self.assertNotIn('new AlertDialog.Builder', src)
        self.assertIn('Theme.dialog(h)', src)


if __name__ == '__main__':
    unittest.main()
