# Original offline sound beds

These two instrumental beds were composed specifically for Stillwave. Neither uses recorded samples, music downloads, recognizable third-party melodies, vocals or an external soundtrack. Their source scores and DSP are in `tools/render_music.py`; they are not derived from the app's six CC0 nature/noise recordings.

- **Тихие окна / sleep_music**: low, warm sustained voices and slowly shifting upper intervals. No beat, percussive attack or marked endpoint.
- **За окном светает / wake_music**: a more open, higher-pitched sound field. Upper voices gradually emerge and recede; the alarm's separate playback envelope controls its rise in level.

Each asset is stereo Ogg Vorbis at 44.1 kHz, exactly 96 seconds. They add 711,314 bytes before APK overhead and play entirely offline. They are loops, not an infinite live composition. This is a listening preference, not a medical intervention or a guarantee of waking successfully.

**Rebuild/verify**: run `python3 tools/render_music.py OUTPUT_DIRECTORY` with FFmpeg (libvorbis) and NumPy. It synthesizes the two original scores, encodes them, then checks the decoded files for sample count, nonzero RMS, a conservative peak bound, low wrap discontinuity and a gentle second-by-second envelope. It writes the two OGG files and a music-only JSON manifest with SHA-256 and measurements. Encoder/library versions may change binary hashes. See `docs/music/music-manifest.json` for the packaged version. Signal checks do not prove gapless playback on every Android device.

## Optional 1.2 originals

The two 1.1 recordings above remain available. 1.2 also includes **Тёплый фарфор** (64 s) and **Сад после дождя** (48 s), independently composed and synthesized in `tools/render_expansion.py`. The first interleaves generous, overlapping low bow strokes. The second places articulated, mellow, plucked pairs and replies above a changing bass. Each has a different score, envelope and timbre. No input audio or MIDI. These two **recorded**, finite loops are separate from the live generative soundtracks; see [expansion provenance and decoded checks](../AUDIO-LICENSES.md#12-six-original-textures--two-original-scores).
