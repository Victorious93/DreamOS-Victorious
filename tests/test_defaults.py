"""Static checks for guest/Defaults.java (default-app setup).

The Java code itself is compiled by scripts/compile-android.sh in CI. These tests keep the
package names it relies on consistent with the manifest, the fleet bundle and the
Standard edition's no-root rule.
"""
from pathlib import Path
import re
import unittest

from guest.catalog import PACKAGES

ROOT = Path(__file__).resolve().parents[1]
DEFAULTS = (ROOT / 'guest/Defaults.java').read_text()
MANIFEST = (ROOT / 'guest/AndroidManifest.xml').read_text()


def constants():
    block = re.search(r'static final String (BROWSER=.*?);', DEFAULTS, re.S)[1]
    return dict(re.findall(r'(\w+)="([^"]+)"', block))


class DefaultsTests(unittest.TestCase):
    def test_every_default_app_is_visible(self):
        for name, package in constants().items():
            self.assertIn(f'<package android:name="{package}"/>', MANIFEST, name)

    def test_browser_and_keyboard_queries(self):
        self.assertIn('<action android:name="android.view.InputMethod"/>', MANIFEST)
        self.assertRegex(MANIFEST, r'android.intent.category.BROWSABLE"/>\s*<data android:scheme="https"/>')

    def test_bundled_defaults_match_catalog(self):
        apps = constants()
        for name, package in (('VictorSMS', apps['SMS']), ('VictoriousKeyboard', apps['KEYBOARD_DEBUG']),
                              ('VictorFiles', apps['FILES']), ('VictorGPS', apps['GPS'])):
            self.assertEqual(PACKAGES[name], package)
        fleet = (ROOT / 'guest/Fleet.java').read_text()
        for name in ('VictorSMS', 'VictoriousKeyboard'):
            self.assertIn(f'app[0].equals("{name}")', fleet)
        build = (ROOT / 'guest/build.sh').read_text()
        self.assertIn('VictorSMS VictoriousKeyboard', build)

    def test_standard_stays_root_free(self):
        for marker in ('ProcessBuilder', 'Runtime.getRuntime', '"su"', 'topjohnwu'):
            self.assertNotIn(marker, DEFAULTS)
        self.assertNotIn('rootCommand', (ROOT / 'guest/standard/Edition.java').read_text())

    def test_root_commands_take_no_free_text(self):
        # Every command is built from constants or package-manager values checked by regex.
        self.assertIn('want.matches("[A-Za-z0-9._]+")', DEFAULTS)
        self.assertIn('id.matches("[A-Za-z0-9._/]+")', DEFAULTS)
        for command in ('cmd role add-role-holder', 'ime enable', 'ime set', 'appops set'):
            self.assertIn(command, DEFAULTS)

    def test_both_editions_compile_defaults(self):
        for script in ('guest/build.sh', 'scripts/compile-android.sh'):
            self.assertIn('Defaults.java', (ROOT / script).read_text())


if __name__ == '__main__':
    unittest.main()
