# Audio provenance and loop verification

Six existing non-musical CC0 sources. Four are field recordings; white and brown noise are existing studio noise assets. These six contain no music or Endel assets. Two separate original instrumental loops are packaged alongside them. No remote playback. All six source pages identify the file with a CC0 dedication. [CC0 1.0 deed](https://creativecommons.org/publicdomain/zero/1.0/).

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
