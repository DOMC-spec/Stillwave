"""Static presentation contract supplement to the native SettingsUiProbe."""
from pathlib import Path
import unittest
BASE=Path(__file__).resolve().parents[2]/'app/src/main/java/io/domc/stillwave'
A=(BASE/'MainActivity.java').read_text()
class SettingsV4(unittest.TestCase):
    def test_routes_restore(self):
        for route in ['settings','stats','about','credits']:
            self.assertIn('case "'+route+'"',A)
            self.assertIn('showPage("'+route+'"',A)
    def test_master_uses_guarded_request(self):
        self.assertIn('requestMasterVolume(progress,',A)
        self.assertIn('Громкость Stillwave · —',A)
if __name__=='__main__': unittest.main()
