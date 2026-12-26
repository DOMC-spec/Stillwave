# SW-UX02: Общий shell, transport, подключение и ошибки

**What to build:** Единый каркас трёх вкладок с постоянно доступным плеером над навигацией, дочерними страницами и честным состоянием сервиса.

**Blocked by:** SW-UX01.

**Status:** implemented; native compile and targeted checks passed, expanded QA pending

- [ ] Один native transport на всех 3 вкладках; одинаковое действие/состояние, отмена подготовки, пауза, остановка; navigation не запускает звук.
- [ ] Общая навигационная точка входа для route/back/title; originating scroll/focus/draft при back/recreation; доступ к существующим функциям.
- [ ] Loading/disconnected/error/unknown/disabled из snapshot, без фиктивной сцены, громкости или таймера; retry явный; reconnect не применяет старый жест.
- [ ] Плеер и action row читаемы с коротким/длинным статусом, ошибки рядом; safe insets, scroll, 48dp.
