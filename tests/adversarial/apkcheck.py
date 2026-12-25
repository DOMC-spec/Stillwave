from pathlib import Path
import numpy as np,zipfile,subprocess,re,hashlib,sys,json,os
apk=Path(sys.argv[1]);bt=os.getenv('STILLWAVE_BT',os.path.join(os.getenv('ANDROID_HOME','/tmp/stillwave-android/sdk'),'build-tools','35.0.0'))+'/'
def run(*a,**kw):return subprocess.check_output(list(a),**kw)
mani=run(bt+'aapt','dump','badging',apk).decode()
assert "name='io.domc.stillwave.beta' versionCode='2' versionName='1.1.0'" in mani
perms=set(re.findall(r"^uses-permission: name='([^']+)'",mani,re.M));assert perms=={'android.permission.'+s for s in ['FOREGROUND_SERVICE','FOREGROUND_SERVICE_MEDIA_PLAYBACK','SCHEDULE_EXACT_ALARM','WAKE_LOCK']}
assert "launchable-activity: name='io.domc.stillwave.MainActivity'" in mani
tree=run(bt+'aapt','dump','xmltree',apk,'AndroidManifest.xml').decode()
with zipfile.ZipFile(apk) as z:
  dex=Path(__file__).parent/'testclasses.dex';dex.write_bytes(z.read('classes.dex'));classes=run(bt+'dexdump',dex).decode('utf-8','replace')
  for name in ['MainActivity','PlaybackService','WakeAlarmReceiver']:
    assert f'"io.domc.stillwave.{name}"' in tree and f"'Lio/domc/stillwave/{name};'" in classes
  oggs=[f for f in z.infolist() if f.filename.endswith('.ogg')];assert len(oggs)==8
  sumch=np.zeros(2,dtype=np.float64)
  for f in oggs:
    assert f.compress_type==zipfile.ZIP_STORED
    data=z.read(f);stream=json.loads(run('ffprobe','-v','error','-show_entries','stream=channels,sample_rate,codec_name','-of','json','-i','pipe:0',input=data))['streams'];assert len(stream)==1
    s=stream[0];ch=int(s['channels']); assert ch in (1,2)
    pcm=np.frombuffer(run('ffmpeg','-hide_banner','-loglevel','error','-i','pipe:0','-f','f32le','-',input=data),dtype='<f4').reshape(-1,ch);peak=np.abs(pcm).max(axis=0);assert np.all(np.isfinite(pcm)) and np.all(peak>0)
    sumch+=peak
    print(f.filename,s['sample_rate'],len(pcm),peak,flush=True)
  root=Path(sys.argv[2]) if len(sys.argv)>2 else Path(__file__).resolve().parents[2]; gaintext=(root/'app/src/main/java/io/domc/stillwave/MixProfile.java').read_text(); gain=float(re.search(r'TRACK_GAIN\s*=\s*([.\d]+)f',gaintext)[1]); print('Independent channel bounds, no phase assumptions:',sumch*gain);assert np.all(sumch*gain<.946)
print('PASS: offline manifest allowlist + actual APK components backed by DEX + eight stored & decoded Ogg resources; APK SHA-256:',hashlib.sha256(apk.read_bytes()).hexdigest())
