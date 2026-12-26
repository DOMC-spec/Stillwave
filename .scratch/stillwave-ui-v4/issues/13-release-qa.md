# SW-UX13: Независимая финальная приёмка

**What to build:** Проверенный кандидат для установки с документированными доказательствами и точными оставшимися рисками.

**Blocked by:** SW-UX12.

**Status:** in progress (unpublished 1.7.0 code 10 metadata; independent review/corrections and final artifact verification pending)

- [ ] 34/34 прежних host slices, новые targeted tests, независимые Standards + Spec и отдельный adversarial UX/Device QA, исправить подтверждённые дефекты.
- [ ] Native build, target/min SDK, package, signer и version, APK hash/size; signed update в изолированном Android emulator с данными если доступно; реальные скриншоты отдельно от HTML.
- [ ] Отдельно physical Pixel 8, audio/Focus loop, notifications/lockscreen/headset, alarms, TalkBack/battery/DND/rotation; непроведённое не считать PASS, #1–#12 не закрывать автоматически.
- [ ] Отчёт commit/test commands/limits, никакой публикации/изменения старых тегов или подключения настоящих будильников на телефоне владельца.

**Preliminary evidence:** e10d767 changes only version metadata, documentation and DEX ZIP storage (no audio files, manifest, permissions, package or release updates). Agent comparison verified every uncompressed ZIP entry equal before/after compression, same signing certificate, 16K alignment; preliminary size 5,072,965 bytes vs 5,285,957 bytes. Final candidate must be rebuilt from review-fixed revision and reverified; no published release or claim of final readiness.

**Review correction evidence:** 02c8e3f merged; queued Dawn dismissal now revokes dispatch without disarming future independent signal, confirmed active Dawn can still cancel; clear session and night background reject stale revision/token; post-arm night page/restoration and immersion focus corrected. Independent timer presentation, AlarmTime/token and review (7+10), 23 playback cases, v15 receiver/service/7 boundary races plus playback-boundaries and native APK signature/alignment passed. Independent reviewer recheck, full exact gate and emulator/physical checks pending.
