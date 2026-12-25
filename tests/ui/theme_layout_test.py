"""Static resource & production wiring checks; not a substitute for on-device rendering."""
from pathlib import Path
import re, unittest, xml.etree.ElementTree as ET

ROOT=Path(__file__).resolve().parents[2]
MAIN=ROOT/'app/src/main'
NS='{http://schemas.android.com/apk/res/android}'
A=(MAIN/'java/io/domc/stillwave/MainActivity.java').read_text()
def colors(v):
    return {x.get('name'):x.text for x in ET.parse(MAIN/f'res/{v}/palette.xml').getroot().findall('color')}

class StillwaveUITest(unittest.TestCase):
    def test_caption_geometry_in_both_groups(self):
        layout=ET.parse(MAIN/'res/layout/selector_caption.xml').getroot()
        self.assertEqual('TextView',layout.tag)
        for k,v in [('layout_width','match_parent'),('layout_height','wrap_content'),('gravity','center'),('textAlignment','center')]:
            self.assertEqual(v,layout.get(NS+k),k)
        self.assertNotEqual('true',layout.get(NS+'singleLine'))
        self.assertIn('R.layout.selector_caption',A)
        self.assertRegex(A,r'caption\(p,\s*ns\[i\]')
        self.assertRegex(A,r'caption\(p,\s*NAMES\[i\]')
        self.assertIn('sceneColumns(',A)

    def test_android12_uses_system_roles_only(self):
        early,late=colors('values'),colors('values-v31')
        self.assertEqual(set(early),set(late))
        for k,v in early.items():
            self.assertRegex(v,r'^#[0-9A-Fa-f]{6}$')
            self.assertRegex(late[k],r'^@android:color/system_(neutral[12]|accent[123])_[0-9]+$')
        self.assertEqual(late['sw_primary'],'@android:color/system_accent1_200')
        self.assertNotEqual(late['sw_secondary'],late['sw_primary'])
        self.assertNotIn('0xffffbaa7',A.lower())
        for role in ['sw_background','sw_primary','sw_secondary','sw_on_surface','sw_muted','sw_on_accent']:
            self.assertIn(role,late)
    def test_resonance_uses_current_theme_and_recreates_for_every_role(self):
        palette=colors('values-v31')
        resume=A[A.index('private int paletteSignature()'):A.index('private LinearLayout col()')]
        opening=A[A.index('private void showImmersion()'):A.index('private void immersionOptions(')]
        roles=[r for r in palette if r.startswith('sw_res_')]
        self.assertEqual(len(roles),7)
        for role in roles:
            self.assertIn('R.color.'+role,resume)
            self.assertIn('R.color.'+role,opening)
    def test_slider_explicitly_measures_accessible_touch_area(self):
        slider=(MAIN/'java/io/domc/stillwave/MaterialSlider.java').read_text()
        self.assertIn('setMinimumHeight(Math.round(52*density))',slider)
        self.assertIn('protected synchronized void onMeasure(',slider)
        self.assertIn('Math.max(getMeasuredHeight(),getSuggestedMinimumHeight())',slider)
        self.assertIn('resolveSizeAndState(height,heightSpec,0)',slider)

    def test_native_widgets_use_same_palette(self):
        xml=(MAIN/'res/values/ui.xml').read_text()
        for item,role in [('windowBackground','sw_background'),('colorAccent','sw_primary'),('colorControlActivated','sw_primary')]:
            self.assertIn(f'name="android:{item}">@color/{role}</item>',xml)
        self.assertIn('android:alertDialogTheme',xml)
        self.assertIn('android:timePickerDialogTheme',xml)
    def test_dark_fallback_text_contrast(self):
        res=colors('values')
        def lum(c):
            v=[int(c[i:i+2],16)/255 for i in [1,3,5]]
            v=[x/12.92 if x<=.04045 else ((x+.055)/1.055)**2.4 for x in v]
            return sum(x*y for x,y in zip(v,(.2126,.7152,.0722)))
        def ratio(a,b):
            hi,lo=sorted([lum(res[a]),lum(res[b])],reverse=True);return (hi+.05)/(lo+.05)
        for foreground,background in [('sw_muted','sw_surface'),('sw_on_surface','sw_background'),('sw_on_accent','sw_primary'),('sw_on_accent','sw_secondary'),('sw_secondary','sw_selected_surface')]:
            self.assertGreaterEqual(ratio(foreground,background),4.5,(foreground,background))

if __name__=='__main__': unittest.main()
