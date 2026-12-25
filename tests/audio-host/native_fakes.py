"""Small, controllable Android boundary for the actual mixer adapter, not an audio-device test."""
from pathlib import Path
import sys
out=Path(sys.argv[1])
def source(pkg,name,body):
    dest=out/(pkg.replace('.','/')+'/'+name+'.java')
    dest.parent.mkdir(parents=True,exist_ok=True)
    dest.write_text('package '+pkg+'; public class '+name+' {'+body+'}')
source('android.content','Context','public android.content.res.Resources getResources(){return new android.content.res.Resources();} public String getPackageName(){return "test";}')
source('android.content.res','Resources','public int getIdentifier(String s,String k,String p){return s.hashCode()|1;} public AssetFileDescriptor openRawResourceFd(int id){return new AssetFileDescriptor();}')
p=out/'android/content/res/AssetFileDescriptor.java'
p.write_text('package android.content.res; public class AssetFileDescriptor implements java.io.Closeable {public java.io.FileDescriptor getFileDescriptor(){return null;}public long getStartOffset(){return 0;}public long getLength(){return 100;}public void close(){}}')
source('android.os','SystemClock','public static long time;public static long elapsedRealtime(){return time;}')
source('android.os','Looper','public static Looper getMainLooper(){return null;}')
source('android.os','Handler','''public Handler(Looper l){}static java.util.Set<Runnable> timers=new java.util.LinkedHashSet<>();
public void post(Runnable r){r.run();}public void postDelayed(Runnable r,long ms){timers.add(r);}
public void removeCallbacks(Runnable r){timers.remove(r);}public static void timeouts(){for(Runnable r:new java.util.ArrayList<>(timers))r.run();}''')
source('android.media','AudioAttributes','''public static final int USAGE_MEDIA=1,CONTENT_TYPE_MOVIE=3;public static class Builder{
public Builder setUsage(int i){return this;}public Builder setContentType(int i){return this;}public AudioAttributes build(){return new AudioAttributes();}}''')
source('android.media','MediaPlayer','''public static final int SEEK_CLOSEST=3;
public static final java.util.List<MediaPlayer> all=new java.util.ArrayList<>();public MediaPlayer(){all.add(this);}
public boolean playing,released,loop;public int pos,requested=-1; public interface OnSeekCompleteListener{void onSeekComplete(MediaPlayer mp);} public OnSeekCompleteListener seekListener;public void setOnSeekCompleteListener(OnSeekCompleteListener l){seekListener=l;} public void finishSeek(){pos=requested;if(seekListener!=null)seekListener.onSeekComplete(this);}public float volume;
public interface Prepared {void ready(MediaPlayer mp);} public interface Fault {boolean error(MediaPlayer mp,int w,int x);}
public Prepared pending;public Fault fault;public void setOnPreparedListener(Prepared p){pending=p;}public void setOnErrorListener(Fault f){fault=f;}
public void setAudioAttributes(AudioAttributes a){}public void setDataSource(java.io.FileDescriptor f,long a,long n){}public void prepareAsync(){}
public void seekTo(long t,int mode){requested=(int)t;}public int getCurrentPosition(){return pos;}public void setLooping(boolean b){loop=b;}
public void setVolume(float l,float r){volume=l;}public void start(){playing=true;}public void release(){playing=false;released=true;}''')
f=out/'io/domc/stillwave/AndroidScoreOutput.java';f.parent.mkdir(parents=True,exist_ok=True)
f.write_text('''package io.domc.stillwave; final class AndroidScoreOutput implements MusicStream.Sink {
// Backpressured by default. Signal tests can permit a finite burst of native writes.
static volatile int budget;static int opens;AndroidScoreOutput(){opens++;}
static volatile java.util.concurrent.CountDownLatch drained;
public void start(){}public void pause(){}public void close(){}public void gain(float v){}
public int write(short[] p,int o,int n){if(budget>0){budget--;return n;}
if(drained!=null)drained.countDown();return 0;}}''')
