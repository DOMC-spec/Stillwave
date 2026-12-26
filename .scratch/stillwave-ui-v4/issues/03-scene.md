# SW-UX03: Компактная Сцена A и навигация

**What to build:** Главный экран выглядит как A, запускает только явный Play и открывает коллекцию, Авто, сценарии и погружение.

**Blocked by:** SW-UX02.

**Status:** verified locally (host tests and app/instrumentation builds passed; device execution pending)

- [x] WaveArt, 5 сцен, выбор, состояние и bookmark; нет 01/05, лишних badges, дублирующего transport.
- [x] Целиком кликабельные строки действий, действующие guards wake/disconnect и favorite preferences.
- [x] Причина Авто и активный сигнал/таймер только когда актуальны; читаемость узкой/крупной раскладки, переходы и Back.

**Evidence:** integration ecbf4e0; scene_v4 2/2, home_surface 4/4, transport 20 assertions, mixer/step PASS; native APK compile/signature/alignment PASS; merged UiProbe compiled not executed. Disconnected favorite explicitly unavailable; native layout/accessibility pending device.
