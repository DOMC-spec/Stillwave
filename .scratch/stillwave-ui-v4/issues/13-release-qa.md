# SW-UX13: Независимая финальная приёмка

**What to build:** Проверенный кандидат для установки с документированными доказательствами и точными оставшимися рисками.

**Blocked by:** SW-UX12.

**Status:** local build, independent review and isolated Android verified; physical Pixel 8 QA pending (beta prerelease candidate)

- [x] 34/34 прежних host slices, новые targeted tests, независимые Standards + Spec и отдельный adversarial UX/Device QA, исправить подтверждённые дефекты.
- [x] Native build, target/min SDK, package, signer и version, APK hash/size; signed update в изолированном Android emulator с данными если доступно; реальные скриншоты отдельно от HTML.
- [ ] Отдельно physical Pixel 8, audio/Focus loop, notifications/lockscreen/headset, alarms, TalkBack/battery/DND/rotation; непроведённое не считать PASS, #1–#12 не закрывать автоматически.
- [x] Отчёт commit/test commands/limits, никакой публикации/изменения старых тегов или подключения настоящих будильников на телефоне владельца.

**Preliminary evidence:** e10d767 changes only version metadata, documentation and DEX ZIP storage (no audio files, manifest, permissions, package or release updates). Agent comparison verified every uncompressed ZIP entry equal before/after compression, same signing certificate, 16K alignment; preliminary size 5,072,965 bytes vs 5,285,957 bytes. Final candidate must be rebuilt from review-fixed revision and reverified; no published release or claim of final readiness.

**Review correction evidence:** 02c8e3f merged; queued Dawn dismissal now revokes dispatch without disarming future independent signal, confirmed active Dawn can still cancel; clear session and night background reject stale revision/token; post-arm night page/restoration and immersion focus corrected. Independent timer presentation, AlarmTime/token and review (7+10), 23 playback cases, v15 receiver/service/7 boundary races plus playback-boundaries and native APK signature/alignment passed. Independent reviewer recheck, full exact gate and emulator/physical checks pending.

**Final local evidence:** exact app pin `8a1f56ef7abdb368df22a80afdcaf54b70f0a17b`; 40/40 host suites + 4/4 source checks, 5/5 independent home source checks, independent Standards and Spec findings resolved. Native APK v2/v3, 16 KiB alignment, package/version/cert and raw identity verified; five probes compiled, **none executed**. APK SHA/size and explicit remaining limitations: `docs/TEST-REPORT-1.7.0.md`. At this local checkpoint emulator/device QA had not yet been performed; see subsequent native acceptance evidence below. No release/push in this checkpoint.

**Native acceptance:** exact unchanged candidate, Android 36.1 disposable Pixel 8 AVD, 1.6.2→1.7.0 update via install -r preserved firstInstallTime and Focus favorite. Timer 82 and Alarm 23 assertions PASS; three revised instrumentation-only probes (commit `60e9b8e1669742fd96008061e1e970ab51c90ec9`) PASS; all 5 finished `-1`. Seven genuine pink screenshots hash-verified. System UI ANR once recovered, no app crash; balance axis label wrap is minor polish. Physical acceptance checkbox remains open. See `docs/TEST-REPORT-1.7.0.md`.
