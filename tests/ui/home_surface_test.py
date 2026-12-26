"""Source-level accessibility/placement gates, complementary to the device instrumentation."""
from pathlib import Path
import unittest
BASE=Path(__file__).resolve().parents[2]/'app/src/main/java/io/domc/stillwave'
A=(BASE/'MainActivity.java').read_text()
def method(name):
    i=A.index('void '+name+'('); j=A.index('\n    }',i); return A[i:j]
class SimpleLaunch(unittest.TestCase):
    def test_one_tap_without_advanced_faders(self):
        home=method('scenePage'); shell=method('build')
        self.assertIn('transport(root)',shell)
        self.assertLess(shell.index('transport(root)'),shell.index('add(root,nav)'))
        for page in ['scenePage','mixerPage','timersPage']: self.assertNotIn('transport(',method(page))
        for advanced in ['addMixerView()', 'addActivityProfile()', 'addSleepProfile()']: self.assertNotIn(advanced,home)
        studio=method('mixerPage')
        for entry in ['addActivityProfile()', 'addSleepProfile()', 'addMixerView()']: self.assertIn(entry,studio)
    def test_discoverable_collection_and_favorite_talkback(self):
        home=method('scenePage')
        for name in ['Моя коллекция','Погружение','toggleFavorite']: self.assertIn(name,home)
        self.assertIn('Убрать из избранного: ',A); self.assertIn('В избранное: ',A)
        self.assertIn('setSelected(favorite)',A)
    def test_no_sensor_permissions_from_launch(self):
        for name in ['onCreate','scenePage','timersPage','showSettings']:
            self.assertNotIn('requestPermissions(',method(name))
    def test_no_home_font_shrinking_or_two_line_crop(self):
        home=method('scenePage')
        for methodName in ['setSingleLine','setMaxLines','setEllipsize']: self.assertNotIn(methodName,home)
    def test_route_invoker_cannot_outlive_origin(self):
        page=method('showPage')
        for guard in ['belongsToOrigin(origin,routeInvoker)', 'routeInvoker.isAttachedToWindow()', 'routeInvoker.isShown()', 'focusedTarget(origin)']:
            self.assertIn(guard,page)
        self.assertIn('offerNight(candidate.at,closedEditor)',method('buildAlarmEditor'))
        offer=method('offerNight')
        self.assertIn('closedEditor.returnFocus',offer)
        self.assertIn('closedEditor.returnAccessibility',offer)
if __name__=='__main__': unittest.main()
