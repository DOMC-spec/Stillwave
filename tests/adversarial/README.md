# Stillwave: independent host regression probes

Version 1.1 was independently verified on source d43db3b; the following host probes were extended for the 1.2 catalogue. Run these scripts from this directory; the default project directory is the repository root, and an absolute project path may be passed as the first argument. Run in a writable directory; compiled test classes and generated framework stand-ins stay in this directory.

    ./run.sh /absolute/path/to/Stillwave
    ./uicheck.sh /absolute/path/to/Stillwave
    ./alarmcheck.sh /absolute/path/to/Stillwave
    ./outcheck.sh /absolute/path/to/Stillwave
    ./svccheck.sh /absolute/path/to/Stillwave
    ANDROID_HOME=/absolute/path/to/android-sdk python apkcheck.py /absolute/path/to/app.apk /absolute/path/to/Stillwave

Needs Bash, Python 3 and JDK 17+; packaged audio/component verification also requires FFmpeg/FFprobe, NumPy and Android Build Tools 35.0.0. No Android device, ADB, server, private keys or network required.

- Randomized seed 104391: 100,000 contiguous operations on 18 faders, preset changes, adaptive hours, wake masks, 160/4000ms interrupted ramps, isolation of single edits. 20,000 malformed version 1/2/3 presets. Fractional display regression: a 3% white, 4% ocean saved mix at night must report X=60%, not 67%.
- Actual balance widget logic, backed by in-memory widget stand-ins: ensure the marker redraws at 17:00 even when percent labels stay the same; interrupt both exact-axis slider and XY pad gestures on a wake transition; repeat with and without refresh before the stale pointer callback. Escape endpoints with keyboard, access axes, ignore outside and cancelled pointers. Check persistent preference, safe fallback without mutating corrupted saved value.
- Actual alarm scheduler: 800 independent schedules followed by replacement and duplicate dispatches, including a four-way delivery race, revocation, expired registrations, changed boot count, and six-layer legacy alarm. Android's system scheduling methods are simulated; this is not an OS delivery measurement.
- Randomized seed 993871: 100,000 modeled events for focus ownership, shared audio, stale callbacks, denial, silence and an interrupted master envelope, checked against an independent double-precision reference.
- Actual playback service: controlled fake system clock, OS audio focus and native decoder backend; verify service promotion request delivery, mute across wake, shared focus behavior, master × wake attenuation, canceled loading, headphone disconnect, pause/resume and process recreation. This does not constitute on-device audio, focus or energy validation.
- Final APK checks: binary manifest/package/permissions; declared components present in Dex; decode all 16 stored Ogg files directly. Add a conservative .12 ceiling for each of the two live scores before applying the fixed layer gain. The per-channel sum-of-peaks bound is independent of phase. This is not a measurement of Android hardware output or other apps' combined output.
