"""Build only OS stand-ins: test runs the real service, mix/gain, renderer and AudioTrack adapter."""
import sys, shutil, runpy
from pathlib import Path
src=Path(sys.argv[1])
shutil.copy(Path(__file__).resolve().parents[1]/'servicestubs.py',src/'servicestubs.py')
fixture=runpy.run_path(str(src/'servicestubs.py'));stub=fixture['stub']; pkg=src/'servicestubs'
(pkg/'io/domc/stillwave/MixerEngine.java').unlink()
ctx=pkg/'android/content/Context.java'
ctx.write_text(ctx.read_text().replace('public final android.media.AudioManager audio', 'public String getPackageName(){return "io.domc.stillwave.beta";} public android.content.res.Resources getResources(){return new android.content.res.Resources();} public final android.media.AudioManager audio'))
stub('android.content.res.Resources', '''public int getIdentifier(String key,String t,String p){return Math.max(1,key.hashCode() & Integer.MAX_VALUE);}public AssetFileDescriptor openRawResourceFd(int id){return new AssetFileDescriptor();}''')
stub('android.content.res.AssetFileDescriptor implements java.io.Closeable','public java.io.FileDescriptor getFileDescriptor(){return new java.io.FileDescriptor();}public long getStartOffset(){return 0;}public long getLength(){return 999;}public void close(){}')
stub('android.os.Process','public static final int THREAD_PRIORITY_AUDIO=-16;public static void setThreadPriority(int p){}')
stub('android.os.Handler', '''public Handler(Looper l){} private static final java.util.LinkedHashMap<Runnable,Long> pending=new java.util.LinkedHashMap<>(); public boolean post(Runnable r){return postDelayed(r,0);} public boolean postDelayed(Runnable r,long t){synchronized(pending){pending.put(r,SystemClock.time+t);}return true;} public void removeCallbacks(Runnable r){synchronized(pending){pending.remove(r);}} public static void drain(){for(int i=0;i<1000;i++){Runnable r=null;synchronized(pending){long earliest=Long.MAX_VALUE;for(java.util.Map.Entry<Runnable,Long> e:pending.entrySet())if(e.getValue()<=SystemClock.time&&e.getValue()<earliest){r=e.getKey();earliest=e.getValue();}if(r==null)return;pending.remove(r);}r.run();}throw new AssertionError("unbounded work on service looper");}''')
stub('android.media.AudioAttributes','public static final int USAGE_MEDIA=1,CONTENT_TYPE_MOVIE=3;public static class Builder{public Builder setUsage(int i){return this;}public Builder setContentType(int i){return this;}public AudioAttributes build(){return new AudioAttributes();}}')
stub('android.media.AudioFormat','public static final int CHANNEL_OUT_STEREO=12,ENCODING_PCM_16BIT=2;public static class Builder{public Builder setEncoding(int i){return this;}public Builder setSampleRate(int i){return this;}public Builder setChannelMask(int i){return this;}public AudioFormat build(){return new AudioFormat();}}')
stub('android.media.MediaPlayer','''public static final java.util.List<MediaPlayer> unprepared=new java.util.ArrayList<>();public static boolean audibleWhileReleased=false;
public static final int SEEK_CLOSEST=3;public interface OnSeekCompleteListener{void onSeekComplete(MediaPlayer mp);} private OnSeekCompleteListener listener;
public void setOnSeekCompleteListener(OnSeekCompleteListener l){listener=l;} private int pos;private long since;public void seekTo(long t,int mode){pos=(int)t;since=android.os.SystemClock.elapsedRealtime();OnSeekCompleteListener l=listener;if(l!=null)new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{if(!released&&l==listener)l.onSeekComplete(this);});}public int getCurrentPosition(){if(released)throw new IllegalStateException();return pos+(started?(int)(android.os.SystemClock.elapsedRealtime()-since):0);} public boolean started=false,released=false; public void setAudioAttributes(AudioAttributes a){} public interface OnPreparedListener{void onPrepared(MediaPlayer p);} public interface OnErrorListener{boolean onError(MediaPlayer p,int what,int extra);}
public OnPreparedListener prepared;public void setOnPreparedListener(OnPreparedListener f){prepared=f;}public void setOnErrorListener(OnErrorListener f){}
public float volume;public void setLooping(boolean b){} public void setVolume(float l,float r){if(released)throw new IllegalStateException();volume=l;} public void start(){if(released)throw new IllegalStateException();if(!started)since=android.os.SystemClock.elapsedRealtime();started=true;}public void pause(){pos=getCurrentPosition();started=false;}public void release(){started=false;released=true;}
public void setDataSource(java.io.FileDescriptor fd,long start,long size){}public void prepareAsync(){unprepared.add(this);}public static void finish(){for(MediaPlayer m:new java.util.ArrayList<>(unprepared)){unprepared.remove(m);if(!m.released&&m.prepared!=null)m.prepared.onPrepared(m);}}''')
stub('android.media.AudioTrack','''
public static final int MODE_STREAM=1,STATE_INITIALIZED=1,WRITE_NON_BLOCKING=1,SUCCESS=0;
public static final java.util.List<AudioTrack> tracks=new java.util.concurrent.CopyOnWriteArrayList<>();
public static int getMinBufferSize(int rate,int ch,int enc){return 6144;}
public static class Builder{int bytes;public Builder setAudioAttributes(AudioAttributes a){return this;}public Builder setAudioFormat(AudioFormat f){return this;}public Builder setTransferMode(int m){return this;}public Builder setBufferSizeInBytes(int b){bytes=b;return this;}public AudioTrack build(){if(bytes<6144)throw new IllegalStateException("undersized");AudioTrack a=new AudioTrack();tracks.add(a);return a;}}
public int getState(){return STATE_INITIALIZED;}public volatile boolean playing,released,writeAfterMute;public volatile int writes,frames,mode=1;public volatile float volume;
public void play(){if(released)throw new IllegalStateException();playing=true;}public void pause(){playing=false;}
public int setVolume(float v){if(released||!Float.isFinite(v)||v<0||v>1)return -3;volume=v;return SUCCESS;}public void release(){playing=false;released=true;}
public int write(short[] pcm,int off,int n,int blocking){if(released||!playing||volume<=0)writeAfterMute=true;if(blocking!=WRITE_NON_BLOCKING)throw new AssertionError("blocking Android write");writes++;if(mode<0)return mode;if(mode==0)return 0;int accepted=Math.min(n,1000);frames+=accepted/2;return accepted;}
''')

import subprocess
subprocess.run([sys.executable,str(Path(__file__).resolve().parents[1]/"servicealarm_framework.py"),str(pkg)],check=True)
