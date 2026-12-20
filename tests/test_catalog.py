from pathlib import Path
import tempfile
import unittest

from guest.catalog import catalog


class CatalogTests(unittest.TestCase):
    def test_rejects_missing_apps(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp)
            with self.assertRaisesRegex(ValueError, "Unexpected fleet inputs"):
                catalog(folder, folder, "rooted")

    def test_rejects_changed_bytes_before_running_tools(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp)
            for name in ("ShizukuV", "VictorFiles", "VictorGPS", "VictorSMS", "VictoriousKeyboard"):
                (folder / (name + ".apk")).write_bytes(b"not a pinned file")
            with self.assertRaisesRegex(ValueError, "does not match"):
                catalog(folder, folder, "standard")
            self.assertFalse((folder / "catalog.txt").exists())

    def test_rejects_extra_rooted_tool_in_standard(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp)
            for name in ("ShizukuV", "VictorFiles", "VictorGPS", "VictorRoot"):
                (folder / (name + ".apk")).touch()
            with self.assertRaisesRegex(ValueError, "Unexpected fleet inputs"):
                catalog(folder, folder, "standard")
