# SW-UX11: Погружение и Орбиты

**What to build:** Три доступных стиля с утверждённым рисунком Орбиты вместо старого Print, естественной реакцией и безопасным выходом.

**Blocked by:** SW-UX03.

**Status:** ready-for-agent

- [ ] Резонанс 11 форм, geometry/anchors/radii/physics и Cloth unchanged; существующие tests остаются.
- [ ] Орбиты: 12 групп дуг и дисков из exact coordinates V4, Material You/fallback inks, без сетки, линия скруглена, все внутри safe bounds portrait/landscape.
- [ ] Использовать существующий AudioVisualSignal + motion lifecycle, никаких fake meters/clock loops в тишине/паузе/0 master/reduced motion/behind modal.
- [ ] Жесты active Print/Cloth, reset только Resonance, Night dim artwork only; View/Exit/back/rotation безопасны, нет новых audio side effects; ни одного прототипного переключателя.
