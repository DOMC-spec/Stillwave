# SW-UX06: Авто и адаптация по времени суток

**What to build:** Раздельно настраивать автоматический выбор сцены и дневную подстройку громкостей текущей сцены.

**Blocked by:** SW-UX03, SW-UX05.

**Status:** ready-for-agent

- [ ] Авто — полноценная форма с draft, times HH:mm distinct, sensor states, Save/Back/rotation; без микрофона/GPS.
- [ ] Daypart остаётся настройкой микшера; ясное отличие + причина Auto, ручная сцена отключает Auto, ручные уровни сохраняются.
- [ ] Нет autoplay, сброса manual уровней, установки alarm; текущий таймер/wake подавляет Авто. Permission denial/reconnect не коммитит неуместную команду.
