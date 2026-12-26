# SW-UX09: Будильник и Рассвет: безопасный редактор

**What to build:** Настроить или отменить настоящий план пробуждения с точной датой/временем и явными предупреждениями.

**Blocked by:** SW-UX02, SW-UX08.

**Status:** verified locally (host tests and app/instrumentation builds passed; device execution and UX10 wiring pending)

- [x] HH:mm → реальная ближайшая дата, четыре сцены без Walk, gain20–80/music0–100; T−5 optional, short horizon, смена TZ/времени — повторное подтверждение.
- [x] Permission deny/revoke/return, disconnected/0%/error — честное состояние; выдача permission не устанавливает alarm; draft сохраняется, scheduler success только после подтверждения.
- [x] Ночной фон отдельным действием; отдельная отмена Pause/Stop в активном Dawn (подтверждение, stale guard) отменяет основной сигнал, cancel не меняет plan; ordinary night pause сохраняет alarm.
- [x] Master 0% dawn подтверждается также в Settings (shared guard с UX10); normal/final/system interruption прежние контракты. Никакого изменения system volume/DND, Clock fallback и reboot caveat.

**Evidence:** integration 4993e8c; AlarmTime 12, token boundary, review helper 7, scheduler/review 10, playback 23 and v15 playback boundaries PASS; native APK compile/signature/alignment PASS; AlarmUiProbe compiled, not executed. Physical permissions, timing/rotation and Settings call-site required (UX10). Scheduler reviewed identity and lead guard preserve legacy registration path.
