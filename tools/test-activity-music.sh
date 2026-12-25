#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
set -- -encoding UTF-8 -sourcepath app/src/main/java -d "$out" tests/io/domc/stillwave/ActivityMusicTest.java tests/io/domc/stillwave/HybridActivityTest.java
if command -v javac >/dev/null; then javac "$@"
else java -m jdk.compiler/com.sun.tools.javac.Main "$@"; fi
java -Xmx40m -ea -cp "$out" io.domc.stillwave.HybridActivityTest "${HYBRID_SOAK_SECONDS:-60}"
java -Xmx40m -ea -cp "$out" io.domc.stillwave.ActivityMusicTest "$out"
# Reconstruction check of actual interleaved stereo renders at 4x sample rate, both
# channels throughout. Decoder output streamed at bounded memory; no Python dependencies.
python3 - "$out" <<'PY'
import array, glob, os, subprocess, sys
files=sorted(glob.glob(os.path.join(sys.argv[1], "*.s16")))
assert len(files)==3,files
for path in files:
    with subprocess.Popen(["ffmpeg","-v","error","-nostdin","-f","s16le","-ar","24000",
                           "-ac","2","-i",path,"-af","aresample=96000","-f","f32le","-"],
                          stdout=subprocess.PIPE) as p:
        peak=0.
        while chunk:=p.stdout.read(262144):
            samples=array.array("f");samples.frombytes(chunk)
            if sys.byteorder!="little":samples.byteswap()
            peak=max(peak,abs(min(samples)),abs(max(samples)))
        assert p.wait()==0 and 0<peak<.12,(path,peak)
        print(os.path.basename(path),"4x reconstructed peak",round(peak,6),"FS")
PY
