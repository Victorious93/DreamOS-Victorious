"""Static checks for the DreamOS dark neon theme and the in-app Bug Test.

The Android code is compiled by scripts/compile-android.sh. These tests keep every dialog on
the shared dark Theme helper, keep white/light backgrounds out of the UI sources, and keep
the Bug Test read-only (no su) and wired into both build scripts.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
UI_JAVA = ['guest/Home.java', 'guest/Fleet.java', 'guest/Defaults.java', 'guest/SelfCheck.java',
           'guest/rooted/Edition.java', 'guest/standard/Edition.java', 'shared/ControlCenter.java',
           'shared/Export.java', 'shared/Theme.java', 'host/Dashboard.java']


def read(path):
    return (ROOT / path).read_text(encoding='utf-8')


class ThemeTests(unittest.TestCase):
    def test_palette(self):
        theme = read('shared/Theme.java')
        for color in ('BG=0xff0b0f1a', 'CYAN=0xff00e5ff', 'MAGENTA=0xffff2bd6'):
            self.assertIn(color.lower(), theme.lower())

    def test_dialogs_use_dark_theme(self):
        self.assertIn('Theme_Material_Dialog_Alert)', read('shared/Theme.java'))
        for path in UI_JAVA:
            if path == 'shared/Theme.java':
                continue
            self.assertNotIn('new AlertDialog.Builder(', read(path), path)
            self.assertNotIn('new android.app.AlertDialog.Builder(', read(path), path)

    def test_every_dialog_builder_is_shown_through_theme(self):
        for path in UI_JAVA:
            src = read(path)
            builders = src.count('Theme.dialog(')
            if path == 'shared/Theme.java' or builders == 0:
                continue
            shown = src.count('Theme.show(')
            self.assertGreaterEqual(shown, builders, path)

    def test_no_white_backgrounds(self):
        white = re.compile(r'(background|Background)\w*\s*[=(:][^;\n]*?(#fff(fff)?\b|0xffffffff|Color\.WHITE|@android:color/white|@color/white)', re.I)
        files = [ROOT / p for p in UI_JAVA] + list((ROOT / 'guest/res').rglob('*.xml')) + [ROOT / 'guest/AndroidManifest.xml']
        for f in files:
            for n, line in enumerate(f.read_text(encoding='utf-8').splitlines(), 1):
                self.assertIsNone(white.search(line), f'{f.relative_to(ROOT)}:{n}: {line.strip()}')

    def test_no_light_platform_theme(self):
        for path in ('guest/AndroidManifest.xml', 'host/Dashboard.java'):
            self.assertNotRegex(read(path), r'Theme[._]Material[._]Light|Theme[._]Light|Theme[._]Holo[._]Light')

    def test_guest_background_is_neon_dark(self):
        self.assertIn('BG=dev.victorious.tools.Theme.BG', read('guest/Home.java'))
        self.assertIn('BG=dev.victorious.tools.Theme.BG', read('host/Dashboard.java'))


class BugTestTests(unittest.TestCase):
    def test_bug_test_never_runs_su(self):
        src = read('guest/SelfCheck.java')
        self.assertNotIn('ProcessBuilder', src)
        self.assertNotIn('"su"', src)
        self.assertNotIn('Runtime.getRuntime', src)

    def test_bug_test_reachable(self):
        self.assertIn('SelfCheck.show(this)', read('guest/Home.java'))
        self.assertIn('"Bug Test"', read('guest/Home.java'))
        self.assertIn('showBugTest', read('shared/ControlCenter.java'))
        self.assertIn('public void showBugTest()', read('guest/Home.java'))

    def test_copy_bug_report(self):
        self.assertIn('"Copy bug report"', read('guest/SelfCheck.java'))
        self.assertIn('r.text()', read('guest/SelfCheck.java'))

    def test_clipboard_null_safe(self):
        self.assertIn('clip==null', read('guest/SelfCheck.java'))
        self.assertIn('clipboard==null', read('shared/ControlCenter.java'))

    def test_rooted_only_root_section(self):
        src = read('guest/SelfCheck.java')
        self.assertIn('if("ROOTED".equals(Edition.NAME)){', src)
        self.assertIn('Standard edition has no root features', src)

    def test_build_scripts_compile_new_sources(self):
        for path in ('guest/build.sh', 'scripts/compile-android.sh'):
            for src in ('SelfCheck.java', 'shared/Theme.java', 'shared/BugReport.java'):
                self.assertIn(src, read(path), f'{path} missing {src}')
        for src in ('shared/Theme.java', 'shared/BugReport.java'):
            self.assertIn(src, read('host/build.sh'))

    def test_standard_dex_rule_magisk_string_not_literal(self):
        self.assertNotIn('com.topjohnwu.magisk', read('guest/SelfCheck.java'))


if __name__ == '__main__':
    unittest.main()
