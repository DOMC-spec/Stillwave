# SW-UX05: Контекстный и точный Баланс, профили

**What to build:** Два прежних вида управления со смысловыми осями, точными slider и сценоспецифичным тоном.

**Blocked by:** SW-UX04.

**Status:** verified locally (host tests and app/instrumentation builds passed; device execution pending)

- [x] Контекст: X ритм Focus/Walk или пропорция природы/шума, Y уровень генератора текущей сцены; записи/wake не затронуты.
- [x] Legacy XY и четыре независимых фейдера, X шум/океан, Y максимум двух генераторов с сохранением пропорции; wake только legacy.
- [x] Маленький экран/200% без усечения осей; keyboard, true 0/100, stale scene/revision/service drag отказ.
- [x] Прежние Focus/Walk A/B, Walk BPM 55–160/permission/deny/absent, Sleep deep/classic; тесты BalanceAxes / MixProfile остаются.

**Evidence:** integration 9184801; BalancePresentation, BalanceAxes, saved mix migration/roundtrip/validation, MixerSections and StepOptIn PASS; native APK compile/signature/alignment PASS; UiProbe compiled, not executed. Native 200% font, accessibility, interaction, and gestures pending device. No service, mix math or audio changes.
