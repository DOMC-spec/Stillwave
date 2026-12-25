# Runtime UI regression / Android API 26+

Optional real-entry-point instrumentation for an **isolated test install**, no AndroidX/JUnit dependencies.
Build the target APK and this probe with the **same test signing key**. Default target package
`io.domc.stillwave`; pass a different application ID for a side-by-side testing build.

```sh
tests/ui-device/build.sh io.domc.stillwave /tmp/Stillwave-ui-probe.apk
adb install /tmp/Stillwave-ui-probe.apk
adb shell am instrument -w -r io.domc.stillwave.uicheck/io.domc.stillwave.test.UiProbe
```

Requires SDK 35 (`ANDROID_HOME`), JDK and explicit `STILLWAVE_DEBUG_KEYSTORE`. The app must already be
installed on the selected emulator. A successful run returns **PASS** plus Instrumentation code -1.
The probe actually launches the app, checks all seven text line centroids relative to icon/button bounds
and truncation, compares public system colors when available, opens the list mixer, checks the native
range's accessibility and verifies that the rendered thumb is a narrow vertical handle. It presses
neither Play nor a scheduled alarm and does not change system settings. For accessibility coverage,
run again on an isolated emulator with increased font scale and two dissimilar system color palettes.
The presence or compilation of this probe alone is not evidence that these device tests passed.
