# SW-UX09: Будильник и Рассвет: безопасный редактор

**What to build:** Настроить или отменить настоящий план пробуждения с точной датой/временем и явными предупреждениями.

**Blocked by:** SW-UX02, SW-UX08.

**Status:** ready-for-agent

- [ ] HH:mm → реальная ближайшая дата, четыре сцены без Walk, gain20–80/music0–100; T−5 optional, short horizon, смена TZ/времени — повторное подтверждение.
- [ ] Permission deny/revoke/return, disconnected/0%/error — честное состояние; выдача permission не устанавливает alarm; draft сохраняется, scheduler success только после подтверждения.
- [ ] Ночной фон отдельным действием; отдельная отмена Pause/Stop в активном Dawn (подтверждение, stale guard) отменяет основной сигнал, cancel не меняет plan; ordinary night pause сохраняет alarm.
- [ ] Master 0% dawn подтверждается также в Settings (shared guard с UX10); normal/final/system interruption прежние контракты. Никакого изменения system volume/DND, Clock fallback и reboot caveat.
