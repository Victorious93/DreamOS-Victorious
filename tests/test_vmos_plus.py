import hashlib
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from dreamos import vmos_plus


class PairTest(unittest.TestCase):
    def test_exact_match_and_corruption(self):
        with tempfile.TemporaryDirectory() as tmp:
            apk, rom = Path(tmp)/'client.apk', Path(tmp)/'image.7z'
            apk.write_bytes(b'apk')
            rom.write_bytes(b'rom')
            with patch.multiple(vmos_plus, APK=(3, hashlib.sha256(b'apk').hexdigest()),
                                ROM=(3, hashlib.sha256(b'rom').hexdigest())):
                result = vmos_plus.check_pair(apk, rom)
                self.assertTrue(result['reference_match'])
                self.assertFalse(result['boot_tested'])
                self.assertFalse(vmos_plus.check_pair(rom, apk)['reference_match'])
                rom.write_bytes(b'bad')
                self.assertNotIn('android_api', vmos_plus.check_pair(apk, rom))
                rom.write_bytes(b'')
                self.assertFalse(vmos_plus.check_pair(apk, rom)['reference_match'])
                rom.unlink()
                rom.symlink_to(apk)
                self.assertIn('regular file', vmos_plus.check_pair(apk, rom)['errors'][0])

    def test_optional_plugin(self):
        with tempfile.TemporaryDirectory() as tmp:
            file = Path(tmp)/'sample'
            file.write_bytes(b'x')
            pin = (1, hashlib.sha256(b'x').hexdigest())
            with patch.multiple(vmos_plus, APK=pin, ROM=pin, MAGISK=pin):
                self.assertIsNone(vmos_plus.check_pair(file, file)['checked_magisk_version'])
                self.assertEqual(vmos_plus.check_pair(file, file, file)['checked_magisk_version'], '30.7')
                self.assertFalse(vmos_plus.check_pair(file, file, file.parent/'missing')['reference_match'])

    def test_edition_policy(self):
        with tempfile.TemporaryDirectory() as tmp:
            file = Path(tmp) / 'sample'
            file.write_bytes(b'x')
            pin = (1, hashlib.sha256(b'x').hexdigest())
            with patch.multiple(vmos_plus, APK=pin, ROM=pin, MAGISK=pin, GOOGLE=pin):
                for edition, magisk in [('standard', None), ('rooted', file)]:
                    valid = vmos_plus.check_pair(file, file, magisk, file, edition)
                    self.assertTrue(valid['reference_match'])
                    self.assertFalse(valid['play_download_tested'])
                    self.assertFalse(vmos_plus.check_pair(file, file, magisk, None, edition)['reference_match'])
                    other = None if magisk else file
                    self.assertFalse(vmos_plus.check_pair(file, file, other, file, edition)['reference_match'])
