# Сборка Stillwave

Обычный Android-проект Java. Идентификатор приложения: `io.domc.stillwave`, версия `1.0.0` (1). Минимальная версия Android 8 (API 26), целевая Android 15 (API 35). В исходниках нет секретов или приватного ключа подписи. Для сборки не требуется сервер приложения.

## Android Studio / Windows

Откройте каталог, в котором лежит `settings.gradle`. Через SDK Manager установите Android SDK Platform 35 и Android SDK Build-Tools 35.0.0. Нужен JDK 17 или 21. Gradle wrapper 8.10.2 закреплён по SHA-256; используется Android Gradle Plugin 8.8.2. При первой сборке Gradle понадобится интернет. Из PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug
```

В Linux/macOS используйте `./gradlew :app:assembleDebug`. Результат Gradle: `app/build/outputs/apk/debug/app-debug.apk`.

## Проверенный независимый путь для Linux

Нужны JDK 17/21, стандартные `bash`, `python3`, `zip`, `keytool`, уже установленные Google Android SDK Platform 35 и Android SDK Build-Tools 35.0.0. Сам сценарий работает без сети, Gradle и Maven.

```bash
export ANDROID_HOME="$HOME/Android/Sdk" # замените на каталог установленного SDK
./scripts/build-debug.sh
```

Результат: `app/build/outputs/apk/debug/Stillwave-debug.apk`. Сценарий компилирует ресурсы (`aapt2`), Java и DEX (`javac`/`d8`), выравнивает APK (`zipalign`), подписывает (`apksigner`), проверяет подпись и выравнивание. Тестовый ключ создаётся один раз по пути `$HOME/.local/share/stillwave/debug.keystore`; для другого пути укажите `STILLWAVE_DEBUG_KEYSTORE`. Это **демоподпись**, не ключ Play Store/релиза. Сохраните свой ключ отдельно: обновить установленную сборку с сохранением данных можно только APK с той же подписью. Ключ Studio и ключ сборки из Linux-сценария по умолчанию различаются. Удаление прежней установки удаляет локальные настройки и миксы.

Установка по USB при включённой пользователем отладке: `adb install -r app/build/outputs/apk/debug/Stillwave-debug.apk`. Либо откройте APK через «Файлы» на Android и разрешите установку этому приложению, если система попросит. Это отдельное от разрешения на будильники действие.

Воспроизводимые исходные инструменты для SDK: [SDK Manager](https://developer.android.com/tools/sdkmanager), [Build Tools](https://developer.android.com/tools/releases/build-tools), [Gradle Wrapper](https://docs.gradle.org/8.10.2/userguide/gradle_wrapper.html). Никогда не распространяйте приватные ключи в ZIP исходников.

## Одноразовое пробуждение

Подтверждается конкретная дата и время. Если время успело пройти или сменился часовой пояс, приложение обновляет план, оставляет выбранные сцену/уровень и просит подтвердить ещё раз. После перезагрузки и принудительной остановки проверьте или установите будильник заново. Android позволяет приложению проверить разрешение, наличие своего PendingIntent и ближайший системный будильник, но при более раннем чужом будильнике наличие нашей регистрации нельзя доказать только по этому API. Настройки производителя, системная громкость, режим «Не беспокоить» и аудиомаршрут тоже могут повлиять на слышимость. Для важных пробуждений используйте штатные «Часы».
