# SW-UX08: Таймеры и семь сценариев

**What to build:** Быстро видеть текущую сессию и настроить сон, Pomodoro либо сценарий, не затрагивая отдельный будильник.

**Blocked by:** SW-UX02.

**Status:** verified locally (host tests and app/instrumentation builds passed; device execution pending)

- [x] Будильник близко к началу, compact list rows clickable, timer/status/phase без лишних badges, H:MM:SS для долгого.
- [x] Sleep 5–120 и Pomo work1–120/rest1–60 — установка без autoplay; Pomo Focus сохраняет overrides. Сценарии 1–120 запускаются явно; все 7 defaults сохранены.
- [x] Таймеры/сценарий mutually exclusive, alarm независим; scenario отменяет ночной фон; pause/stop/complete, wake guards.
- [x] Черновики редакторов/Back/rotation; действие отмены только при существующем таймере.

**Evidence:** integration af2e2e3; timer presentation PASS; 23 playback cases PASS; alarm 13 cases PASS; transport 20 assertions PASS; home 4/4 and scene 2/2; native APK compile/signature/alignment PASS; UiProbe and TimerUiProbe compiled, not executed. Native draft/Back/rotation verification pending.
