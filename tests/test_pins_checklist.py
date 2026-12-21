"""Static checks for DreamOS Home pinned apps and the Setup Checklist card."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def read(path):
    return (ROOT / path).read_text(encoding='utf-8')


class PinsChecklistTests(unittest.TestCase):
    def test_build_scripts_wire_new_sources(self):
        for script in ('guest/build.sh', 'scripts/compile-android.sh'):
            text = read(script)
            self.assertIn('PinStore.java', text, script)
            self.assertIn('SetupChecklist.java', text, script)
        compile_script = read('scripts/compile-android.sh')
        self.assertIn('tests/PinStoreTest.java', compile_script)
        self.assertIn('tests/SetupChecklistTest.java', compile_script)

    def test_helpers_are_pure_java(self):
        for path in ('guest/PinStore.java', 'guest/SetupChecklist.java'):
            self.assertNotIn('import android', read(path), path)

    def test_pin_menu_and_pinned_section(self):
        home = read('guest/Home.java')
        for needle in ('"Pin to Top"', '"Unpin"', '"Move up"', '"Move down"',
                       '"★  PINNED"', 'appMenu(title,ai.packageName)', 'pins.order(packages)',
                       'getSharedPreferences(PREFS,MODE_PRIVATE)', 'putString("pins",pins.encode())'):
            self.assertIn(needle, home, needle)
        # Rooted keeps its Magisk access help reachable from the shared menu.
        self.assertIn('edition.appMenu(this,title,id)', home)

    def test_checklist_card(self):
        home = read('guest/Home.java')
        for needle in ('"SETUP CHECKLIST"', 'SetupChecklist.progress(done)', 'SetupChecklist.bar(done)',
                       '"checklist_mode"', '"checklist_hidden"', '"Show Setup Checklist"',
                       'refreshChecklist();', 'defaults.show()', 'showStores()', 'fleet.show()'):
            self.assertIn(needle, home, needle)
        self.assertIn('setPref("bugtest_run","1")', home)
        self.assertIn('button(tools,"Bug Test",v->showBugTest());', home)

    def test_dialogs_dark_and_no_white(self):
        home = read('guest/Home.java')
        self.assertNotIn('new AlertDialog.Builder(', home)
        self.assertGreaterEqual(home.count('Theme.dialog(this)'), 2)
        for path in ('guest/Home.java', 'guest/PinStore.java', 'guest/SetupChecklist.java'):
            text = read(path).lower()
            for white in ('0xffffffff', 'color.white', '#ffffff', '#fff"'):
                self.assertNotIn(white, text, f'{white} in {path}')

    def test_checklist_is_read_only(self):
        for path in ('guest/SetupChecklist.java', 'guest/PinStore.java'):
            src = read(path)
            for bad in ('ProcessBuilder', 'Runtime.getRuntime', '"su"', 'startActivity'):
                self.assertNotIn(bad, src, f'{bad} in {path}')
        home = read('guest/Home.java')
        start = home.index('// ---- Setup Checklist')
        section = home[start:]
        for bad in ('ProcessBuilder', '"su"', 'setComponentEnabledSetting', 'RoleManager'):
            self.assertNotIn(bad, section, bad)

    def test_standard_has_no_magisk_package_strings(self):
        for path in ('guest/Home.java', 'guest/PinStore.java', 'guest/SetupChecklist.java',
                     'guest/standard/Edition.java'):
            self.assertNotIn('com.topjohnwu.magisk', read(path).lower(), path)


if __name__ == '__main__':
    unittest.main()
