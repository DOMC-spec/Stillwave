# Audio provenance and loop verification

Six existing non-musical CC0 sources. Four are field recordings; white and brown noise are existing studio noise assets. These six contain no music or Endel assets. Two separately recorded original instrumental loops shipped with them in 1.1; see below for the 1.2 additions. No remote playback. All six source pages identify the file with a CC0 dedication. [CC0 1.0 deed](https://creativecommons.org/publicdomain/zero/1.0/).

## Sources

- **rain**: Ylmir, *Rain (loopable), take 2*. [Source and license](https://opengameart.org/content/rain-loopable) · [Exact input file](https://raw.githubusercontent.com/BrenoBertucci/Terrarium/aadc04b5cba78c555f367887a6ecfddae8224f93/assets/audio/rain.ogg).
- **ocean**: Joseph Sardin, *Sea Waves (#0698); Atlantic coast of France*. [Source and license](https://bigsoundbank.com/sea-waves-s0698.html) · [Exact input file](https://bigsoundbank.com/UPLOAD/mp3/0698.mp3).
- **forest**: kvgarlic (Kevin Boucher); Blanket edit by Porrumentzio, *WoodThrushinMorningShawneeForestMay272012.wav*. [Source and license](https://freesound.org/people/kvgarlic/sounds/156826/) · [Exact input file](https://raw.githubusercontent.com/rafaelmardojai/blanket/88127f234de8471d5593dc482e2f2fddf1981045/data/resources/sounds/birds.ogg).
- **wind**: Félix Blume; Blanket edit by Porrumentzio, *Wind blowing in a field in Texas, USA*. [Source and license](https://freesound.org/people/felix.blume/sounds/217506/) · [Exact input file](https://raw.githubusercontent.com/rafaelmardojai/blanket/88127f234de8471d5593dc482e2f2fddf1981045/data/resources/sounds/wind.ogg).
- **white_noise**: Joseph Sardin, *White Noise (#1037); existing studio noise sample*. [Source and license](https://bigsoundbank.com/white-noise-s1037.html) · [Exact input file](https://bigsoundbank.com/UPLOAD/mp3/1037.mp3).
- **brown_noise**: George Dyer; Noisekun edit by Mateus Felipe, *01 Brown Noise.mp3; existing studio noise sample*. [Source and license](https://freesound.org/people/georgedyer/sounds/171552/) · [Exact input file](https://raw.githubusercontent.com/mateusfg7/Noisekun/7e2403ad3d90944d5ba92edd51c0e5d35c838f0b/.github/assets/sounds/brown-noise.ogg).

## Source file integrity and reproduction

Exact source byte URLs, required local filenames, input and packaged SHA-256 values, channel counts, and trim, level, crossfade and decoded seam measurements are recorded in [audio-manifest.json](audio-manifest.json). The white noise hash covers the **first 10,000,000 bytes** of the original MP3, which fully contain the 5–45 s segment used; save that prefix for hash verification. The other input hashes apply to the entire download. No audio fetch is needed to build or run the app.

For a fresh edit, download the six inputs into an empty folder using the URLs and filenames in the manifest. Run `python3 tools/prepare_audio.py INPUT_DIR OUTPUT_DIR` with FFmpeg (including libvorbis), ffprobe and NumPy installed. This writes only local OGGs and prints measurements; encoder library versions and randomized Ogg stream IDs can change hashes across renders. The manifest hashes are for the six shipped files.

Each edit rotates the existing recording around the crossfade: the middle is followed by a 1–2 s equal-power tail-to-head transition, preserving continuity as playback wraps. The script applies a single fixed gain per recording before exporting Vorbis quality 4 at 44.1 kHz. Checks decode each entire result, confirm sample count, nonzero signal, amplitude headroom and compare each channel’s seam step against its 99.9th percentile adjacent-sample step. This is a signal-level test, not a claim about playback latency on a particular Android device.

| Layer | Duration | Channels | Bytes | Decoded peak (dBFS) |
|---|---:|---:|---:|---:|
| rain | 23 s | 2 | 345,395 | -13.83 |
| ocean | 78 s | 2 | 1,062,389 | -10.75 |
| forest | 71 s | 2 | 1,100,808 | -8.24 |
| wind | 13.2 s | 2 | 178,942 | -12.01 |
| white_noise | 39 s | 1 | 365,418 | -19.00 |
| brown_noise | 28 s | 2 | 407,883 | -12.92 |

Total: 3,460,835 bytes.

The two original musical loops are not derived from these CC0 recordings or from Endel. For production method and signal measurements, see `docs/music/`.

## 1.2: six original textures + two original scores

No additional third-party audio or recordings were downloaded. The following eight additions were synthesized for Stillwave using only code, analytic oscillators and seeded pseudorandom noise in `tools/render_expansion.py`. These original project assets are **not** field recordings and are **not** identified as third-party CC0. There are no ingested samples, borrowed scores or external music-model outputs. Russian credits ship in `res/raw/sound_credits.txt`.

| Layer / recording | Length | Synthesis |
|---|---:|---|
| pink_noise / Розовый шум | 16 s | Aperiodic-seeming, even pink spectrum with soft bass/treble rolloff |
| storm / Дальняя гроза | 27 s | Two broad thunder swells in distant rain; no explosive onset |
| creek / Ручей | 18 s | Flow over stones with frequent little ascending bubbles |
| fireplace / Камин | 17 s | Low rushing flame with uneven clusters of dry ember crackles |
| night_forest / Ночной лес | 24 s | Separated insect patches at different heights over quiet leaves |
| window_rain / Дождь по стеклу | 18 s | Short pane resonances and steady muffled rain behind them |
| recorded_sleep / Тёплый фарфор | 64 s | Slow interlocking bowed voices, no beat or bell |
| recorded_relax / Сад после дождя | 48 s | Soft irregular plucks above a gently changing bass |

Mono Ogg Vorbis, 22.05 kHz. New files total **663,724 B (648.17 KiB)**. The original eight OGG files remain byte-for-byte unchanged. The 1.2 library exposes 18 layers: 16 OGG recordings and 2 live scores. The old sleep/wake recordings are separately selectable as «Тихие окна» and «За окном светает». The alarm’s live wake-music fader changes the live score only: if a custom wake snapshot explicitly selects a recorded composition, that recording remains audible even at 0% live wake music. Stock scenes and migrated 6/8-field snapshots do not opt into any recorded composition.

From the repository root, render to a scratch directory with `python3 tools/render_expansion.py OUT_DIR`. Test the working files with `python3 tools/check_expansion.py OUT_DIR OUT_REPORT.json`; with no arguments the checker verifies the checked-in assets and hashes. Requires Python, NumPy and FFmpeg/ffprobe with libvorbis; no network or samples. Encoder build differences can change hashes. [Expansion manifest](expansion-manifest.json) records exact files, decoded frame counts, channel peaks, RMS and boundary measurements. The seam test checks both endpoint jump and levels across 200 ms on either side. It is not a hardware gapless-playback measurement.

Run `python3 tools/check_packaged_audio.py` to decode the *entire* build catalogue. At the fixed .33 layer gain, even all 16 decoded sources (mono counted fully into L/R) and both live sources at .12 each cannot exceed **0.893372 L / 0.911890 R** digital peak under the decoded-peak model. The mixer does not ride active faders or change system volume. Compared with 1.1 the fixed gain is lower to reserve headroom for the larger library.
