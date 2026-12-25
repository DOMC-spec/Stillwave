from pathlib import Path
import numpy as np,zipfile,subprocess,re,hashlib,sys,json,os,tempfile
apk=Path(sys.argv[1]);bt=os.getenv('STILLWAVE_BT',os.path.join(os.getenv('ANDROID_HOME','/tmp/stillwave-android/sdk'),'build-tools','35.0.0'))+'/'
def run(*a,**kw):return subprocess.check_output(list(a),**kw)
mani=run(bt+'aapt','dump','badging',apk).decode()
expected_code=sys.argv[3] if len(sys.argv)>3 else '8'
expected_name=sys.argv[4] if len(sys.argv)>4 else '1.6.1'
assert f"name='io.domc.stillwave.beta' versionCode='{expected_code}' versionName='{expected_name}'" in mani
perms=set(re.findall(r"^uses-permission: name='([^']+)'",mani,re.M));assert perms=={'android.permission.'+s for s in (['FOREGROUND_SERVICE','FOREGROUND_SERVICE_MEDIA_PLAYBACK','SCHEDULE_EXACT_ALARM','WAKE_LOCK']+(['ACTIVITY_RECOGNITION'] if int(expected_code)>=5 else []))}
assert "launchable-activity: name='io.domc.stillwave.MainActivity'" in mani
tree=run(bt+'aapt','dump','xmltree',apk,'AndroidManifest.xml').decode()
root=Path(sys.argv[2]) if len(sys.argv)>2 else Path(__file__).resolve().parents[2]
expected={e["output_sha256"] for e in json.loads((root/"docs/audio-manifest.json").read_text())}
for manifest in ["docs/music/music-manifest.json","docs/expansion-manifest.json"]:
  expected.update(e["sha256"] for e in json.loads((root/manifest).read_text()))
assert len(expected)==16
with zipfile.ZipFile(apk) as z:
  with tempfile.TemporaryDirectory(prefix='stillwave-apkcheck-') as tmp:
    dex=Path(tmp)/'testclasses.dex';dex.write_bytes(z.read('classes.dex'));classes=run(bt+'dexdump',dex).decode('utf-8','replace')
  for name in ['MainActivity','PlaybackService','WakeAlarmReceiver']:
    assert f'"io.domc.stillwave.{name}"' in tree and f"'Lio/domc/stillwave/{name};'" in classes
  oggs=[f for f in z.infolist() if f.filename.endswith('.ogg')];assert len(oggs)==16
  sumch=np.full(2,.24,dtype=np.float64)  # two original live sources, .12 each in EACH channel
  for f in oggs:
    assert f.compress_type==zipfile.ZIP_STORED
    data=z.read(f);expected.remove(hashlib.sha256(data).hexdigest())
    stream=json.loads(run('ffprobe','-v','error','-show_entries','stream=channels,sample_rate,codec_name','-of','json','-i','pipe:0',input=data))['streams'];assert len(stream)==1
    s=stream[0];ch=int(s['channels']); assert ch in (1,2) and s['codec_name']=='vorbis'
    pcm=np.frombuffer(run('ffmpeg','-hide_banner','-loglevel','error','-i','pipe:0','-f','f32le','-',input=data),dtype='<f4').reshape(-1,ch);peak=np.abs(pcm).max(axis=0);assert np.all(np.isfinite(pcm)) and np.all(peak>0)
    sumch+=peak
    print(f.filename,s['sample_rate'],len(pcm),peak,flush=True)
  assert not expected
  gaintext=(root/'app/src/main/java/io/domc/stillwave/MixProfile.java').read_text(); gain=float(re.search(r'TRACK_GAIN\s*=\s*([.\d]+)f',gaintext)[1]); print('Independent channel bounds, no phase assumptions:',sumch*gain);assert np.all(sumch*gain<.946)
print('PASS: offline manifest allowlist + actual APK components backed by DEX + sixteen stored & decoded Ogg resources plus live-source peak reservations; APK SHA-256:',hashlib.sha256(apk.read_bytes()).hexdigest())
