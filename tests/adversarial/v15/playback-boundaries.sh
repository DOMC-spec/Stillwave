#!/usr/bin/env bash
# Independently exercise service + scheduler + receiver + mixer, faking Android APIs only.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd); root=$(cd "$here/../../.." && pwd)
pkg=$root/app/src/main/java/io/domc/stillwave
w=$(mktemp -d); trap 'rm -rf -- "$w"' EXIT
python3 "$here/framework.py" "$root" "$w"
python3 - "$w/servicestubs" <<'PY'
from pathlib import Path
import sys
src=Path(sys.argv[1])
p=src/'android/app/Service.java';p.write_text(p.read_text().replace('public void startForeground(int id,Notification n){}','public boolean promoteAllowed=true;public void startForeground(int id,Notification n){if(!promoteAllowed)throw new SecurityException();}').replace('public void startForeground(int id,Notification n,int t){}','public void startForeground(int id,Notification n,int t){startForeground(id,n);}'))
p=src/'android/media/AudioTrack.java';p.write_text(p.read_text().replace('public int getState(){','public static volatile int initialMode=1;public int getState(){').replace('frames,mode=1','frames,mode=initialMode'))
p=src/'android/content/Context.java';s=p.read_text()
p.write_text(s.replace('public void registerReceiver(BroadcastReceiver r,IntentFilter f){}','public BroadcastReceiver route;public void registerReceiver(BroadcastReceiver r,IntentFilter f){route=r;}').replace('public void registerReceiver(BroadcastReceiver r,IntentFilter f,int b){}','public void registerReceiver(BroadcastReceiver r,IntentFilter f,int b){route=r;}'))
PY
mapfile -d '' -t stubs < <(find "$w/servicestubs" -name '*.java' -print0)
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -sourcepath "$root/app/src/main/java" -d "$w/classes" "${stubs[@]}" "$pkg"/{PlaybackService,AlarmScheduler,WakeAlarmReceiver,WakeStartLease}.java "$here"/{UpgradeProbe,InteractionsProbe,PlaybackBoundaryProbe}.java
java -ea -cp "$w/classes" io.domc.stillwave.PlaybackBoundaryProbe
