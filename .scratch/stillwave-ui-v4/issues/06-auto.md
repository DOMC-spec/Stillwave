# SW-UX06: Авто и адаптация по времени суток

**What to build:** Раздельно настраивать автоматический выбор сцены и дневную подстройку громкостей текущей сцены.

**Blocked by:** SW-UX03, SW-UX05.

**Status:** verified locally (host tests and app build passed; native UI/sensor execution pending)

- [x] Авто — полноценная форма с draft, times HH:mm distinct, sensor states, Save/Back/rotation; без микрофона/GPS.
- [x] Daypart остаётся настройкой микшера; ясное отличие + причина Auto, ручная сцена отключает Auto, ручные уровни сохраняются.
- [x] Нет autoplay, сброса manual уровней, установки alarm; текущий таймер/wake подавляет Авто. Permission denial/reconnect не коммитит неуместную команду.

**Evidence:** integration 50358e1; AutoEditorDraft PASS; playback 23, MixerSections/StepOptIn and v15 receiver/service/7 Dawn races PASS; native APK compile/signature/alignment PASS. Auto permission result is draft-only and Save commits explicitly. Native HH:mm IME, permission/lifecycle and physical step/light sensors remain untested. No service/audio changes.
