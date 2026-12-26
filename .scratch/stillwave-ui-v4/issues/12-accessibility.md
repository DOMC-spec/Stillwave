# SW-UX12: Системная доступность и интеграция

**What to build:** Весь интерфейс читаем и управляем при различных размерах, масштабах текста и жизненном цикле.

**Blocked by:** SW-UX02, SW-UX03, SW-UX04, SW-UX05, SW-UX06, SW-UX07, SW-UX08, SW-UX09, SW-UX10, SW-UX11.

**Status:** verified locally (40 host suites, app and five probes built; native device execution and independent release review pending)

- [x] 320/360/393/412/600+dp, font 100/130/200%, portrait/landscape, insets/IME, крупный текст и scroll/focus без clipping.
- [x] 48dp controls/52dp SeekBar, selected/disabled/error не только цветом, контраст 4.5:1 текст / 3:1 только значимые нетекстовые компоненты.
- [x] Back маршрутов, rotation/drafts, service disconnect/rebind, быстрые переходы и active drag/permissions, API26 и 31+, fallback/dynamic; честно разграничить host и Android.
- [x] Никаких изменений системных настроек/разрешений, playback, лицензий, package и старого release.

**Evidence:** integration d9a58a2; pinned summary confirms 40/40 host suites passed; native app and all five instrumentation APKs compiled (agent evidence), not executed. Retains 14 route cases, original test assertions except obsolete collapsed-precision expectation replaced by approved always-visible exact controls; no audio, permissions, package or release changes. Native layout/rotation/TalkBack/real audio remain untested. Independent review follow-up owned by UX13 (including queued Dawn edge); no claim of release readiness.
