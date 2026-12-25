# Independent 1.2 regression probes

Run from the checkout being tested. If testing another checkout, pass its absolute path as the first argument. Temporary generated classes and Android substitutes are outside the checkout; no device, signing key or network is accessed.

    tests/adversarial/v12/transportcheck.sh
    tests/adversarial/v12/scorecheck.sh
    tests/adversarial/v12/fourwaycheck.sh
    tests/adversarial/v12/immersioncheck.sh
    python3 tests/adversarial/v12/resampled_peaks.py

- **Transport:** actual service, mixing engine, original synthesizer, transport writer and AndroidScoreOutput use controllable Android framework substitutes. Observe system calls, release and delivered service state: muted/paused writers, partial writes, sleep timer, 6/8-value historical alarm intents with missing or explicit wake level, malformed alarm inputs, 18-channel custom mixes, delayed or live ERROR_DEAD_OBJECT, temporary zero writes and prolonged backpressure. This is not device or acoustic evidence.
- **PCM:** examine three 12-minute realizations of the real outputs in a bounded 32 MiB JVM heap. Each second must carry power and a different PCM checksum. Check worst adjacent step, peak, stereo side energy and downmix-to-mono energy resilience, for the chosen seeds. Only aggregate values are printed; no samples retained. This is not a proof of infinite uniqueness or a listening test.
- **Four axes:** actual control with framework widget substitutes; 2048 independently seeded fresh/stale input sequences, mixed refresh ordering, unchanged neighbouring channels, mix-replacement callback between X and Y in a single event. Does not assess on-device hit areas, font or TalkBack.
- **Immersion:** observe real view frame-post/remove effects against fake context, time, canvas and transport snapshot; exercise 50 changing combinations of attachment, window/ancestor visibility, reduced motion, real transport flags and mute; recreate at landscape dimensions and deliver canceled callbacks. Does not test Android Activity rotation or its rendering pipeline.

- **Resampled levels:** FFmpeg decodes and resamples each of the 16 shipped recordings to 48 and 96 kHz. A conservative per-channel sum adds independently reserved native peaks for the two generators and the actual fixed mixer attenuation. This is not a measurement of hardware, equalization or a mathematical true-peak proof.

Also run the existing `tests/adversarial/{run,alarmcheck,outcheck,svccheck,uicheck}.sh` for preset fuzz, single-delivery alarm races, focus and legacy regression coverage. `tests/adversarial/apkcheck.py` checks the APK itself, including offline permissions, all sixteen packed Oggs and conservative L/R peak bounds with both live sources.
