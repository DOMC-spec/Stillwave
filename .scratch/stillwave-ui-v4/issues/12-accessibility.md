# SW-UX12: Системная доступность и интеграция

**What to build:** Весь интерфейс читаем и управляем при различных размерах, масштабах текста и жизненном цикле.

**Blocked by:** SW-UX02, SW-UX03, SW-UX04, SW-UX05, SW-UX06, SW-UX07, SW-UX08, SW-UX09, SW-UX10, SW-UX11.

**Status:** ready-for-agent

- [ ] 320/360/393/412/600+dp, font 100/130/200%, portrait/landscape, insets/IME, крупный текст и scroll/focus без clipping.
- [ ] 48dp controls/52dp SeekBar, selected/disabled/error не только цветом, контраст 4.5:1 текст / 3:1 только значимые нетекстовые компоненты.
- [ ] Back маршрутов, rotation/drafts, service disconnect/rebind, быстрые переходы и active drag/permissions, API26 и 31+, fallback/dynamic; честно разграничить host и Android.
- [ ] Никаких изменений системных настроек/разрешений, playback, лицензий, package и старого release.
