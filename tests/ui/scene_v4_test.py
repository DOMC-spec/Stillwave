"""Source wiring gate only; UiProbe additionally checks the native accessible row geometry."""
from pathlib import Path
import unittest
A=(Path(__file__).resolve().parents[2]/'app/src/main/java/io/domc/stillwave/MainActivity.java').read_text()
HOME=A[A.index('private void scenePage()'):A.index('private LinearLayout adaptiveRow()')]

class SceneV4(unittest.TestCase):
    def test_compact_scene_hierarchy(self):
        # Approved A: illustration and bookmark, choices, then four full-width destinations.
        order=['new WaveArt(this)','this::toggleFavorite','sceneColumns()','"Погружение"','"Моя коллекция"','"Авто"','"Сценарии"']
        self.assertEqual(sorted(HOME.index(label) for label in order),[HOME.index(label) for label in order])
        for obsolete in ['01  /  05','ЗВУКОВЫЕ СЦЕНЫ','transport(body)','badge=']:
            self.assertNotIn(obsolete,HOME)
    def test_scene_shortcuts_use_the_same_clickable_row(self):
        for label in ['Погружение','Моя коллекция','Авто','Сценарии']:
            self.assertRegex(HOME,r'new SceneEntry\([^\n]*"'+label+'"')
        self.assertIn('service.selectScene(IDS[n])',HOME)
        self.assertNotIn('service.play()',HOME)

if __name__=='__main__': unittest.main()
