# SW-UX04: Подробный микшер

**What to build:** Найти и отрегулировать любой из 18 источников, переключать виды и фильтры без изменения аудио кроме явно изменённого фейдера.

**Blocked by:** SW-UX02.

**Status:** verified locally (host tests and native app/instrumentation builds passed; device execution pending)

- [x] 18 независимых значений в 5 группах, Все/Включённые, category headings по смыслу, отсутствие лишних заголовков.
- [x] Вид Подробный / Баланс переключается непосредственно в микшере, синхронизирован с Settings preference.
- [x] Настоящий zero/100/<1%, отсутствующий файл и disconnect unknown/disabled; фильтр не меняет уровни.
- [x] Активный ряд удерживается при drag до release, scroll/focus не прыгает, доступ к пустому all-state.

**Evidence:** integration fbd2137; MixerSectionsTest + StepOptInTest PASS, home_surface_test.py 4\/4, Android APK compile\/signature\/alignment PASS; UiProbe instrumentation compiled, not executed. No PlaybackService or audio change. Native drag, focus and accessibility still require device verification.
