from pathlib import Path
import unittest
from dreamos.vmos_plus import ROM

ROOT = Path(__file__).resolve().parents[1]


class DashboardTests(unittest.TestCase):
    def test_rom_reference(self):
        source = (ROOT / 'host/RomCheck.java').read_text()
        self.assertIn(ROM[1], source)
        self.assertIn(str(ROM[0]) + 'L', source)

    def test_exports_match_build(self):
        source = (ROOT / 'host/Dashboard.java').read_text()
        build = (ROOT / 'guest/build.sh').read_text()
        for name in ('DreamOS-Standard-0.5.0.apk', 'DreamOS-Rooted-0.5.0-Magisk.zip'):
            self.assertIn(name, source)
            self.assertIn(name, build)
            self.assertIn(name, (ROOT / 'host/package_host.py').read_text())

    def test_fleet_pins(self):
        lines = (ROOT / 'guest/fleet.sha256').read_text().splitlines()
        self.assertEqual(len(lines), 7)
        self.assertEqual({line.split()[1] for line in lines},
                         {'VictorRoot.apk', 'VictorSuite.apk', 'VictorFiles.apk', 'VictorGPS.apk', 'ShizukuV.apk',
                          'VictorSMS.apk', 'VictoriousKeyboard.apk'})
        for line in lines:
            self.assertRegex(line, r'^[a-f0-9]{64}  [A-Za-z]+\.apk$')
