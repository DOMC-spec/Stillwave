# Runtime UI regression / Android API 26+

Optional real-entry-point instrumentation for an **isolated test install**, no AndroidX/JUnit dependencies.
Build the target APK and this probe with the **same test signing key**. Default target package
`io.domc.stillwave.beta`; pass a different application ID for a side-by-side testing build.

```sh
tests/ui-device/build.sh io.domc.stillwave.beta /tmp/Stillwave-ui-probe.apk
adb install /tmp/Stillwave-ui-probe.apk
adb shell am instrument -w -r io.domc.stillwave.uicheck/io.domc.stillwave.test.UiProbe
```

Requires SDK 35 (`ANDROID_HOME`), JDK and explicit `STILLWAVE_DEBUG_KEYSTORE`. Start from a fresh isolated install, in Focus with default levels and the detailed mixer. The app must already be
installed on the selected emulator. A successful run returns **PASS** plus Instrumentation code -1.
The probe launches the app and checks all eight caption centroids, the system palette and the rendered M3 thumb.
It enters/exits Immersion, checks the fresh-install Resonance choice, accessible reset, both legacy choices and night control and the 18 separate detailed ranges across five collapsible sections, including both live
generators and both legacy recordings. It verifies active-only filtering never changes gains; in Focus/Walk it changes tempo, style and rhythm through native controls and checks round trips do not leak settings between scenes. It does not opt in to physical sensors. Through the public Settings screen it temporarily selects the XY
view, verifies a square >96dp and both native axes of the scene-specific XY control, changes and restores both axes independently without playing, then opens the retained four-track editor and verifies four measured, untruncated labels on four sides and four accessible
48dp+ precision ranges with unchanged values; then it restores the detailed view. In Sleep it changes the profile through the native radio controls, checks the mixer reflects the choice without starting playback, and restores the original profile and Focus scene. It neither plays audio
nor sets an alarm or changes system settings. For accessibility coverage,
run again on an isolated emulator with increased font scale and two dissimilar system color palettes.
The presence or compilation of this probe alone is not evidence that these device tests passed.

For the isolated compact Timers + seven-scenario acceptance probe, use the same
build script with a third argument:
```sh
bash tests/ui-device/build.sh io.domc.stillwave.beta /tmp/TimerUiProbe.apk TimerUiProbe
adb install /tmp/TimerUiProbe.apk
adb shell am instrument -w io.domc.stillwave.uicheck/io.domc.stillwave.test.TimerUiProbe
```
Run on a disposable device with a fresh Stillwave install, paused and without an
alarm scheduled. This probe changes timer preferences and clears the transient
session. It does not start audio or alter alarm state.

UX09: choose `AlarmUiProbe` as the third build argument. Run only on a fresh isolated install; checks consolidated editor, signal preview, slider bounds, denied-permission behavior and discard of unconfirmed drafts. The probe never registers an OS alarm.

UX10: choose `SettingsUiProbe` as the third build argument. Run only on a fresh isolated install; seeds synthetic persisted listening aggregates and one mix, verifies default-disabled opt-in, toggling without data loss, one-confirmation clear preserving the mix, and Settings → About → Credits and Back.
