package io.domc.stillwave;

/** App-local output settings and exclusive-focus ownership, called serially on the service looper. */
final class PlaybackOutput {
    interface Settings {
        boolean sharedAudio();
        float masterVolume();
        void saveSharedAudio(boolean enabled);
        void saveMasterVolume(float volume);
    }
    interface FocusBackend {
        boolean acquire(long token);
        void abandon(long token);
    }

    private static final long MASTER_RAMP_MS=160;
    private final Settings settings;
    private final FocusBackend focus;
    private final GainRamp master=new GainRamp(1);
    private boolean shared;
    private float level;
    private long serial,held;

    PlaybackOutput(Settings settings,FocusBackend focus){
        this.settings=settings;this.focus=focus;
        shared=settings.sharedAudio();
        float stored=settings.masterVolume();level=valid(stored)?stored:1;
        master.toLayer(0,level,0,0);
    }
    private static boolean valid(float v){return v>=0&&v<=1;}
    boolean sharedAudio(){return shared;}
    float masterVolume(){return level;}
    float gainAt(long n){return master.at(n)[0];}
    boolean moving(long n){return master.moving(n);}
    boolean setMasterVolume(float value,long n,boolean playing){
        if(!valid(value))return false;
        if(value!=level){
            level=value;settings.saveMasterVolume(value);
            master.toLayer(0,value,n,playing?MASTER_RAMP_MS:0);
        }
        return true;
    }
    /** A transport pause/stop already silences the output; the next start should use the current setting. */
    void settleMaster(long n){master.toLayer(0,level,n,0);}

    /**
     * Enabling shared mode releases any exclusive claim but does not touch transport. Disabling while
     * actively playing/preparing requests fresh focus; false means the caller must pause. An idle
     * toggle never requests focus. Settings are persisted even if the new focus request is denied.
     */
    boolean setSharedAudio(boolean enabled,boolean ongoing){
        if(shared==enabled)return true;
        shared=enabled;settings.saveSharedAudio(enabled);
        if(enabled){releaseFocus();return true;}
        return !ongoing||ensureFocus();
    }
    boolean ensureFocus(){
        if(shared||held!=0)return true;
        long request=++serial;
        if(!focus.acquire(request))return false;
        held=request;return true;
    }
    /** Ignore queued losses for an abandoned request, also after subsequently reacquiring. */
    boolean handlesFocusLoss(long token){return !shared&&held!=0&&token==held;}
    void releaseFocus(){
        long old=held;held=0;
        if(old!=0)focus.abandon(old);
    }
}
