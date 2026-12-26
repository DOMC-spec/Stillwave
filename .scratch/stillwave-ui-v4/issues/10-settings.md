# SW-UX10: Настройки, статистика, About/Credits

**What to build:** Самостоятельные настройки и страницы, реальная локальная статистика и доступ к атрибуции.

**Blocked by:** SW-UX04, SW-UX07.

**Status:** verified locally (host tests and app/instrumentation builds passed; device execution pending)

- [x] Тот же mixer preference, master unknown при disconnect/rebind, shared audio прежнее поведение; 0% warning и dawn confirmation contract (совместимость UX09), no stale gesture.
- [x] Статистика voluntary/default off, counts from real ledger, off сохраняет данные; очистка одним подтверждением не трогает миксы.
- [x] About/Credits сохраняют реальные лицензии, Back/scroll/draft, никаких nested dialogs, demo/новых разрешений/облака.

**Evidence:** integration 8042604; Settings 2/2, FavoriteScenes, ListeningLedger, home 4/4, service listening and scheduler review 10 PASS; native APK compile/signature/alignment PASS; SettingsUiProbe compiled, not executed. Native accessibility/gestures/reconnect and Dawn confirmation pending device. Uses shared UX09 requestMasterVolume guard; no engine, credits, manifest, or system audio changes.
