# SW-UX07: Коллекция, сохранение, управление

**What to build:** Сохранить текущие базовые уровни и сцену, ясно различить запуск и загрузку, управлять сохранёнными записями без вложенных форм.

**Blocked by:** SW-UX03, SW-UX04.

**Status:** verified locally (host tests and app/instrumentation builds passed; device execution pending)

- [x] Favorite и saved mix доступны через общий экран; empty/corrupt, name trim/48, duplicate overwrite confirm с draft.
- [x] «Слушать» — apply + play; «Загрузить без запуска» сохраняет pause/loading/playing в рамках существующей логики. Сохранение base levels + scene только.
- [x] Delete подтверждается, cancel не мутирует; существующие preferences, corrupt handling и no rename/history. Back возвращает источник.

**Evidence:** integration a3138ae; MixCollection, saved mix migration/roundtrip/validation, FavoriteScenes, ListeningLedger, home 4/4 and service listening boundaries PASS; native APK compile/signature/alignment PASS; CollectionUiProbe compiled, not executed. Native Back/rotation and collection interactions pending device. No service or audio changes.
