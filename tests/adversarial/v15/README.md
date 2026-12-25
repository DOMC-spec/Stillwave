# Independent 1.5 integration checks

`tests/adversarial/v15/run.sh [checkout]` builds the **actual** scheduler, receiver,
startup lease, playback service, mixer and Android score adapter against test
implementations of Android framework APIs. No product files are rewritten. The
main Activity is not launched; the fake Android OS delivers only the intents that
production code issued. The JVM clock/decoder and OS alarm registrations do not
prove physical playback or scheduling. The baseline `UpgradeProbe` runs against
1.4 and 1.5. Run `InteractionsProbe` on integrated 1.5.

| Risk | Observable contract |
|---|---|
| Update replays media or resets a user setting | Binding/OS null restart with 1.4 preferences queues no start. Existing mute/master, shared audio, Deep/Classic, BPM and old 6/8/18 layer mix survive. |
| Automation silently starts the player, alarm or overwrites a custom mix | Arming overnight auto and a nap has zero listening time, sound or queued playback. Manual mix wins even while the scenario is underway. |
| Stats, phase or remaining time grow on inactive screens | Count from actual prepared playback, not from explicit Play request; pause freezes, repeated reads do not accumulate; cold downtime adds nothing. No implied medical or step statistics. |
| Accidental early/late wake | The exact chosen-time operation is separate from the optional T−5 min one. Exercise early, out-of-order, duplicate, stale and revoked deliveries; old alarms without a music key remain nature-only. |
| A dismissed prelude wakes the user again | Cancel in the receiver→service gap, pause a running prelude, stop after final and replay previously issued service/broadcast deliveries: no restart. |
| A fresh process loses the independent final or resumes by itself | Simulate service recreation after the prelude; cold bind stays silent, preserved final receiver ticket can start once. |
| Focus/Wake through an explicitly muted app | Confirm sink data/volume and setting; do not infer loudness or say this tests Android system volume. |
| Binary cannot update an old installation | Compare APK package name and both signer certificate SHA256s, require version code increased, verify CRC/zipalign, manifest component exposure/permissions, and check 16 Ogg byte identities before delivery. This is compatibility evidence, not an actual Android update. |
| Unsupported subjective claims | Host PCM can verify A/techno and B/Walk/lo-fi, transitions, bounds, and mute. Listen to both on headphones on the target device before calling a mix pleasant. |
| Immersion distracts or remains active when covered | Renderer host checks: distinct styles, meter response vs silence, accessibility/reduced motion and lifecycle. Pixel-only follow-up: compare both aesthetics in fullscreen; Back, rotation, screen off/on, touch/volume independence, brightness, battery. |

**Real-device checks still required:** install directly over 1.4 on Pixel 8 (do not
uninstall), verify a pre-existing named mix, try both mixer layouts/18 layers and
both art styles, accessibility/font scale, steps and light permission/sensor
fallback, route loss, an exact daytime test alarm with screen locked including
DND/Doze and cancel. Keep Android Clock for essential alarms until verified.

For the full gate on a pinned revision (Git history, JDK 17+, Python + NumPy,
ffmpeg/ffprobe), run `python3 tests/adversarial/v15/regression.py HEAD /tmp/stillwave-qa 4`.
Every suite gets its own disposable checkout. Per-suite stdout/exit status and a
machine-readable summary stay in the requested output directory. With Android
SDK 35, also compare both release binaries via
`ANDROID_HOME=/path/to/sdk python3 tests/adversarial/v15/apk-upgrade.py old.apk new.apk`.
