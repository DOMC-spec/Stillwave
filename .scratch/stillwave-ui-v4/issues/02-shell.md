# SW-UX02: Общий shell, transport, подключение и ошибки

**What to build:** Единый каркас трёх вкладок с постоянно доступным плеером над навигацией, дочерними страницами и честным состоянием сервиса.

**Blocked by:** SW-UX01.

**Status:** verified locally (expanded host and native builds; physical device checks pending)

- [x] Один native transport на всех 3 вкладках; одинаковое действие/состояние, отмена подготовки, пауза, остановка; navigation не запускает звук.
- [x] Общая навигационная точка входа для route/back/title; originating scroll/focus/draft при back/recreation; доступ к существующим функциям.
- [x] Loading/disconnected/error/unknown/disabled из snapshot, без фиктивной сцены, громкости или таймера; retry явный; reconnect не применяет старый жест.
- [x] Плеер и action row читаемы с коротким/длинным статусом, ошибки рядом; safe insets, scroll, 48dp.

**Evidence:** integration 78bddc4, final probe 82e1b4b; TransportPresentationTest 20 assertions PASS; home_surface 4/4; MixerSections and StepOptIn PASS; native APK compile/signature/alignment PASS; fixed transport device probe compiled, not executed.
