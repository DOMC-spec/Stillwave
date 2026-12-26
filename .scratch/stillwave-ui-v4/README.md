# Stillwave UI V4 — локальный граф реализации

Спецификация: [UI-V4-SPEC.md](../../docs/UI-V4-SPEC.md). План согласован владельцем 26.12.2026. Только локальные файлы; прежние #1–#12 в GitHub не изменять. Каждая задача — вертикальный срез; status ready-for-agent становится in-progress, затем implemented / verified с commit и доказательствами, отдельно указывать непрошедшую физическую приёмку.

| ID | Задача | Blocked by |
|---|---|---|
| SW-UX01 | [Фиксация макета и карта состояний](issues/01-spec.md) | — |
| SW-UX02 | [Общий shell, transport, подключение и ошибки](issues/02-shell.md) | SW-UX01 |
| SW-UX03 | [Компактная Сцена A и навигация](issues/03-scene.md) | SW-UX02 |
| SW-UX04 | [Подробный микшер](issues/04-detail-mixer.md) | SW-UX02 |
| SW-UX05 | [Контекстный и точный Баланс, профили](issues/05-balance.md) | SW-UX04 |
| SW-UX06 | [Авто и адаптация по времени суток](issues/06-auto.md) | SW-UX03, SW-UX05 |
| SW-UX07 | [Коллекция, сохранение, управление](issues/07-collection.md) | SW-UX03, SW-UX04 |
| SW-UX08 | [Таймеры и семь сценариев](issues/08-timers.md) | SW-UX02 |
| SW-UX09 | [Будильник и Рассвет: безопасный редактор](issues/09-alarm.md) | SW-UX02, SW-UX08 |
| SW-UX10 | [Настройки, статистика, About/Credits](issues/10-settings.md) | SW-UX04, SW-UX07 |
| SW-UX11 | [Погружение и Орбиты](issues/11-immersion.md) | SW-UX03 |
| SW-UX12 | [Системная доступность и интеграция](issues/12-accessibility.md) | SW-UX02, SW-UX03, SW-UX04, SW-UX05, SW-UX06, SW-UX07, SW-UX08, SW-UX09, SW-UX10, SW-UX11 |
| SW-UX13 | [Независимая финальная приёмка](issues/13-release-qa.md) | SW-UX12 |
