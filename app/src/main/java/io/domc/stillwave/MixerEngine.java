package io.domc.stillwave;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;

import java.io.IOException;

/**
 * Thin transport adapter for bundled recordings. Owns no generators, downloads or synthesizers.
 * All methods are called on the service main looper. One native loop per real asset, one mixer state.
 */
final class MixerEngine {
    interface Failure { void failed(String key); }
    static final AudioAttributes ATTRIBUTES=new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build();
    private final Context context;
    private final MediaPlayer[] players=new MediaPlayer[MixProfile.KEYS.length];
    private final boolean[] started=new boolean[players.length];
    final boolean[] available=new boolean[players.length];
    private final int[] ids=new int[players.length];
    private final GainRamp ramp=new GainRamp(players.length);
    private final Failure failure;
    private int generation,pending;
    private boolean prepared;
    MixerEngine(Context context,Failure failure){
        this.context=context;this.failure=failure;
        for(int i=0;i<ids.length;i++){
            ids[i]=context.getResources().getIdentifier(MixProfile.KEYS[i],"raw",context.getPackageName());
            available[i]=ids[i]!=0;
        }
    }
    boolean hasAssets(){for(boolean b:available) if(b)return true;return false;}
    boolean audible(float[] levels){for(int i=0;i<levels.length;i++)if(available[i] && levels[i]>0)return true;return false;}
    void open(Runnable ready) throws IOException {
        if(prepared){ready.run();return;}
        final int request=++generation;
        pending=0;for(int id:ids)if(id!=0)pending++;
        if(pending==0)throw new IOException("No recordings");
        for(int i=0;i<players.length;i++){
            if(ids[i]==0)continue;
            MediaPlayer p=new MediaPlayer(); final int idx=i;
            players[i]=p;
            try(AssetFileDescriptor fd=context.getResources().openRawResourceFd(ids[i])){
                if(fd==null)throw new IOException(MixProfile.KEYS[i]+": compressed resource cannot be opened");
                p.setAudioAttributes(ATTRIBUTES);
                p.setOnErrorListener((mp,what,extra)->{
                    if(generation==request && players[idx]==mp)failure.failed(MixProfile.KEYS[idx]);return true;
                });
                p.setOnPreparedListener(mp->{
                    if(generation!=request || players[idx]!=mp)return;
                    try{mp.setLooping(true);mp.setVolume(0,0);}
                    catch(IllegalStateException unavailable){failure.failed(MixProfile.KEYS[idx]);return;}
                    if(--pending==0){prepared=true;ready.run();}
                });
                p.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
                p.prepareAsync();
            }catch(RuntimeException|IOException e){release();throw new IOException(MixProfile.KEYS[i],e);}
        }
    }
    void mix(float[] v,long now,long duration){ramp.to(v,now,duration);}
    void layer(int i,float v,long now,long duration){ramp.toLayer(i,v,now,duration);}
    boolean moving(long now){return ramp.moving(now);}
    void render(long now,float master){
        float[] raw=ramp.at(now);
        // A fixed gain calibrated to bundled source peaks keeps different faders truly independent.
        float gain=MixProfile.TRACK_GAIN*Math.min(1,Math.max(0,master));
        for(int i=0;i<players.length;i++){
            MediaPlayer p=players[i];if(p==null)continue;
            float v=raw[i]*gain;
            p.setVolume(v,v);
            if(raw[i]>0 && !started[i]){p.start();started[i]=true;}
            else if(raw[i]<=0 && started[i]){p.pause();started[i]=false;}
        }
    }
    void pause(){
        for(int i=0;i<players.length;i++)if(players[i]!=null && started[i]){
            try{players[i].setVolume(0,0);players[i].pause();}catch(IllegalStateException ignored){}
            started[i]=false;
        }
    }
    void release(){
        generation++;pending=0;prepared=false;
        for(int i=0;i<players.length;i++)if(players[i]!=null){
            try{players[i].setOnErrorListener(null);players[i].setOnPreparedListener(null);players[i].release();}finally{players[i]=null;started[i]=false;}
        }
    }
}
