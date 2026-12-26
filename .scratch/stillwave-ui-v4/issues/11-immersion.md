# SW-UX11: Погружение и Орбиты

**What to build:** Три доступных стиля с утверждённым рисунком Орбиты вместо старого Print, естественной реакцией и безопасным выходом.

**Blocked by:** SW-UX03.

**Status:** verified locally (geometry, stubs and native build passed; native interaction pending)

- [x] Резонанс 11 форм, geometry/anchors/radii/physics и Cloth unchanged; существующие tests остаются.
- [x] Орбиты: 12 групп дуг и дисков из exact coordinates V4, Material You/fallback inks, без сетки, линия скруглена, все внутри safe bounds portrait/landscape.
- [x] Использовать существующий AudioVisualSignal + motion lifecycle, никаких fake meters/clock loops в тишине/паузе/0 master/reduced motion/behind modal.
- [x] Жесты active Print/Cloth, reset только Resonance, Night dim artwork only; View/Exit/back/rotation безопасны, нет новых audio side effects; ни одного прототипного переключателя.

**Evidence:** integration 2e52c4a; tools/test-immersion.sh, test-reactive-view.sh, test-resonance.sh PASS (including 8 viewports × 180 frames, gesture physics, no idle redraw, lifecycle, spectral response and bounded art); native APK compile/signature/alignment PASS. Device verification pending; Print hint copy still mentions fold; follow-up UX12.
