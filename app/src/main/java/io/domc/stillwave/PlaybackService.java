package io.domc.stillwave;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.session.*;
import android.os.*;

import java.io.IOException;
import java.time.LocalTime;

/** Single owner of the media session, timers and gains; bound local clients call on the main looper. */
public final class PlaybackService extends Service {
    public static final String[] KEYS=MixProfile.KEYS.clone();
    public static final String ACTION_WAKE="io.domc.stillwave.WAKE";
    public static final String EXTRA_WAKE_SCENE="wake_scene",EXTRA_WAKE_GAIN="wake_gain",EXTRA_WAKE_MUSIC="wake_music_gain",EXTRA_WAKE_LEVELS="wake_levels";
    private static final String PLAY="io.domc.stillwave.PLAY",RESUME="io.domc.stillwave.RESUME",
        PAUSE="io.domc.stillwave.PAUSE",STOP="io.domc.stillwave.STOP",CHANNEL="stillwave_playback";
    private static final int NOTICE=8;
    private static final long SCENE_MS=4000,SLIDER_MS=160;
    private static final String FOCUS_ERROR="Звук сейчас занят другим приложением.";
    private static final String AUDIO_SETTINGS="playback_audio_v1",SHARED_AUDIO="shared_audio",MASTER_VOLUME="master_volume",DEEP_SLEEP="deep_sleep";
    private final MixProfile profile=new MixProfile();
    private final SessionTimer timer=new SessionTimer(),wakeTimer=new SessionTimer();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final LocalBinder binder=new LocalBinder();
    private final Runnable tick=this::tick;
    private MixerEngine engine;
    private MediaSession media;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private PlaybackOutput output;
    private NotificationManager notices;
    private PowerManager.WakeLock cpu;
    private static final float DEFAULT_BPM=108f;
    private SharedPreferences prefs;
    private float focusRhythm,walkRhythm,walkBpm,effectiveBpm;
    private boolean focusLofi,walkLofi,walkSync;
    private WalkSteps steps;
    private AmbientLight light;
    private final ScenarioTimeline scenario=new ScenarioTimeline();
    private boolean smartAuto,autoMovement,autoLight,nightHold;
    private int bedtimeMinute=1380,wakeMinute=420,evaluatedMinute=-1;
    private long motionUntil=-1;
    private AutoGuide.Choice choice;
    private String autoReason="Авто выключен. Сцену выбираешь ты.";
    private long programLaneNext;
    private float sentProgramMusic;
    private boolean focusRhythmPinned,walkRhythmPinned;
    private float sentRhythm=Float.NaN,sentBpm=Float.NaN;
    private boolean sentLofi;
    private boolean deepSleep=true;
    private boolean playing,loading,engaged,foreground,waking;
    private float wakeTarget=.55f,wakeFloor;
    private String wakeToken,nightToken;
    private long nightWallEnd;
    private boolean dawning;
    private final PlayGate gate=new PlayGate();
    private long resumedAt, mixRevision, sessionRevision;
    private int lastPart=-1;
    private final Runnable loadTimeout=()->{if(loading)fail("Не удалось подготовить записи вовремя.");};
    private String lastPhase="off",error="";
    private String startupLease;
    private final BroadcastReceiver unplug=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(i.getAction()))interruptOutput();
        }
    };
    public final class LocalBinder extends Binder { public PlaybackService getService(){return PlaybackService.this;} }
    public static final class State {
        public final String scene,phase,error,autoReason,scenarioPhase;
        public final ScenarioPlan scenario;
        public final long scenarioRemainingMs;
        public final boolean smartAuto,autoLight,autoMovement,autoLightAvailable;
        public final int bedtimeMinute,wakeMinute;
        public final boolean playing,loading,engaged,adaptive,pomodoro,waking,dawning,night,nightSettling,sharedAudio,deepSleep;
        public final float masterVolume,rhythm,walkBpm,effectiveBpm;
        public final boolean lofi,walkSync,stepAvailable,walking;
        public final float[] levels,baseLevels;
        public final long sleepRemainingMs,phaseRemainingMs,wakeRemainingMs,mixRevision,sessionRevision;
        public final int workMinutes,breakMinutes;
        State(PlaybackService s,long n){
            scenario=s.scenario.plan();scenarioPhase=s.scenario.phase(n);scenarioRemainingMs=s.scenario.remaining(n);
            smartAuto=s.smartAuto;autoLight=s.autoLight;autoMovement=s.autoMovement;autoLightAvailable=s.light.available();
            bedtimeMinute=s.bedtimeMinute;wakeMinute=s.wakeMinute;autoReason=s.autoReason;
            scene=s.profile.scene; phase=s.timer.phase(n);error=s.error;playing=s.playing;loading=s.loading||s.gate.pending();engaged=s.engaged;
            adaptive=s.profile.adaptive;pomodoro=s.timer.isPomodoro();levels=s.profile.levels(hour());baseLevels=s.profile.baseLevels();
            sleepRemainingMs=s.timer.sleepLeft(n);phaseRemainingMs=s.timer.phaseLeft(n);
            workMinutes=s.timer.workMinutes();breakMinutes=s.timer.breakMinutes();
            night=s.nightToken!=null;nightSettling=night&&s.timer.nightSettling(n);
            waking=s.waking;dawning=s.dawning;mixRevision=s.mixRevision;sessionRevision=s.sessionRevision;wakeRemainingMs=Math.max(0,s.wakeTimer.sleepLeft(n)-(dawning?SessionTimer.DAWN_TAIL:0));
            rhythm=s.rhythm();lofi=s.lofi();walkBpm=s.walkBpm;effectiveBpm=s.effectiveBpm;
            walkSync=s.walkSync;stepAvailable=s.steps.available();walking=stepAvailable&&s.steps.walking(n);
            deepSleep=s.deepSleep;sharedAudio=s.output.sharedAudio();masterVolume=s.output.masterVolume();
        }
    }
    private DeviceListening listening;
    boolean listeningStatsEnabled(){return listening.ledger.enabled();}
    long listeningMillis(String scene){return listening.ledger.millis(scene,now());}
    void setListeningStats(boolean enabled){listening.enabled(enabled,now());if(enabled&&playing)wakeTick();}
    void clearListeningStats(){listening.clear(now());}
    public State snapshot(){
        long n=now();
        if(!playing&&!loading&&!gate.pending()&&autoActive()&&localMinute()!=evaluatedMinute)evaluateAuto(n);
        return new State(this,n);
    }
    private static long now(){return SystemClock.elapsedRealtime();}
    private static int hour(){return LocalTime.now().getHour();}
    @Override public IBinder onBind(Intent intent){return binder;}
    @Override public void onCreate(){
        super.onCreate();
        listening=new DeviceListening(this);
        engine=new MixerEngine(this,key->fail("Не удалось воспроизвести слой: "+key),this::wakeTick);
        audio=getSystemService(AudioManager.class);notices=getSystemService(NotificationManager.class);
        cpu=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Stillwave:Playback");
        cpu.setReferenceCounted(false);
        steps=new WalkSteps(this,main);light=new AmbientLight(this,main);
        prefs=getSharedPreferences(AUDIO_SETTINGS,MODE_PRIVATE);
        focusRhythm=readNumber("focus_rhythm",0,0,1);walkRhythm=readNumber("walk_rhythm",.75f,0,1);
        focusLofi=readFlag("focus_lofi");walkLofi=readFlag("walk_lofi");
        walkBpm=readNumber("walk_bpm",DEFAULT_BPM,55,160);walkSync=readFlag("walk_sync");
        focusRhythmPinned=prefs.contains("focus_rhythm");walkRhythmPinned=prefs.contains("walk_rhythm");
        smartAuto=readFlag("smart_auto");autoMovement=readFlag("auto_movement");autoLight=readFlag("auto_light");
        try{
            int bed=prefs.getInt("auto_bed",1380),wake=prefs.getInt("auto_wake",420);
            if(AutoGuide.validSchedule(bed,wake)){bedtimeMinute=bed;wakeMinute=wake;}
        }catch(ClassCastException bad){/* keep 23:00–07:00 */}
        evaluateAuto(now());soundScene();
        try{deepSleep=prefs.getBoolean(DEEP_SLEEP,true);}catch(ClassCastException bad){deepSleep=true;}
        engine.deepSleep(deepSleep);
        output=new PlaybackOutput(new PlaybackOutput.Settings(){
            @Override public boolean sharedAudio(){
                try{return prefs.getBoolean(SHARED_AUDIO,false);}catch(ClassCastException e){return false;}
            }
            @Override public float masterVolume(){
                try{return prefs.getFloat(MASTER_VOLUME,1);}catch(ClassCastException e){return 1;}
            }
            @Override public void saveSharedAudio(boolean value){prefs.edit().putBoolean(SHARED_AUDIO,value).apply();}
            @Override public void saveMasterVolume(float value){prefs.edit().putFloat(MASTER_VOLUME,value).apply();}
        },new PlaybackOutput.FocusBackend(){
            @Override public boolean acquire(long token){return requestFocus(token);}
            @Override public void abandon(long token){abandonFocus();}
        });
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Воспроизведение",NotificationManager.IMPORTANCE_LOW);
        channel.setSound(null,null);channel.enableVibration(false);notices.createNotificationChannel(channel);
        media=new MediaSession(this,"Stillwave");
        media.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        media.setPlaybackToLocal(MixerEngine.ATTRIBUTES);
        media.setSessionActivity(openApp());
        media.setCallback(new MediaSession.Callback(){
            @Override public void onPlay(){if(engaged)play();}
            @Override public void onPause(){pause();}
            @Override public void onStop(){stopPlayback();}
            @Override public void onCustomAction(String action,Bundle extras){if(STOP.equals(action))stopPlayback();}
        },main);
        updateMedia();
        IntentFilter filter=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(unplug,filter,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(unplug,filter);
    }
    private boolean requestFocus(long token){
        AudioFocusRequest request=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(MixerEngine.ATTRIBUTES).setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(change->{
                if(change<0&&change!=AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK&&output.handlesFocusLoss(token)&&(playing||loading))interruptOutput();
                // Shared mode skips audio focus; stale callbacks and GAIN never restart transport.
            },main).build();
        if(audio.requestAudioFocus(request)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED)return false;
        focus=request;return true;
    }
    private void abandonFocus(){
        AudioFocusRequest old=focus;focus=null;
        if(old!=null)audio.abandonAudioFocusRequest(old);
    }
    public void setSharedAudio(boolean enabled){
        if(enabled==output.sharedAudio())return;
        boolean granted;
        try{granted=output.setSharedAudio(enabled,playing||loading);}
        catch(RuntimeException e){granted=false;}
        if(!granted){interruptOutput();error=FOCUS_ERROR;}
        else if(FOCUS_ERROR.equals(error))error="";
        publish();
    }
    public void setMasterVolume(float value){
        if(output.setMasterVolume(value,now(),playing)){
            if(value==0&&waking)stopPlayback();
            else wakeTick();
        }
    }
    /** Timbre preference, independent of fader levels, named mixes and transport. */
    public void setDeepSleep(boolean enabled){
        if(enabled==deepSleep)return;
        deepSleep=enabled;getSharedPreferences(AUDIO_SETTINGS,MODE_PRIVATE).edit().putBoolean(DEEP_SLEEP,enabled).apply();
        engine.deepSleep(enabled&&!waking);
    }
    private float readNumber(String key,float fallback,float min,float max){
        try{float v=prefs.getFloat(key,fallback);return v>=min&&v<=max?v:fallback;}
        catch(ClassCastException bad){return fallback;}
    }
    private boolean readFlag(String key){
        try{return prefs.getBoolean(key,false);}catch(ClassCastException bad){return false;}
    }
    private boolean inWalk(){return !waking&&"walk".equals(profile.scene);}
    private boolean inFocus(){return !waking&&"focus".equals(profile.scene);}
    private float rhythm(){
        if(!inFocus()&&!inWalk())return 0;
        if(inFocus()?focusRhythmPinned:walkRhythmPinned)return inWalk()?walkRhythm:focusRhythm;
        if(scenario.plan()!=null)return Math.round(100*scenario.plan().rhythm*scenario.scorePresence(now()))/100f;
        if(autoActive()&&choice!=null)return choice.rhythm;
        return inWalk()?walkRhythm:focusRhythm;
    }
    private boolean lofi(){return inWalk()?walkLofi:inFocus()&&focusLofi;}
    public void setRhythm(float value){
        if(!MixProfile.valid(value)||(!inWalk()&&!inFocus()))return;
        if(value==rhythm()&&(inWalk()?walkRhythmPinned:focusRhythmPinned))return;
        if(inWalk()){walkRhythm=value;walkRhythmPinned=true;}else{focusRhythm=value;focusRhythmPinned=true;}
        prefs.edit().putFloat(inWalk()?"walk_rhythm":"focus_rhythm",value).apply();activity();
    }
    public void setLofi(boolean value){
        if((!inWalk()&&!inFocus())||value==lofi())return;
        if(inWalk())walkLofi=value;else focusLofi=value;
        prefs.edit().putBoolean(inWalk()?"walk_lofi":"focus_lofi",value).apply();activity();
    }
    public void setWalkBpm(float value){
        if(!inWalk()||!(value>=55f&&value<=160f)||value==walkBpm)return;
        walkBpm=value;prefs.edit().putFloat("walk_bpm",value).apply();activity();
    }
    public void setWalkSync(boolean enabled){
        if(enabled&&(!inWalk()||!steps.available()))return;
        if(walkSync==enabled)return;
        walkSync=enabled;prefs.edit().putBoolean("walk_sync",enabled).apply();activity();
    }
    private void activity(){
        long n=now();
        boolean sensorsAllowed=playing&&autoActive()&&daytimeSensors();
        steps.configure(playing&&inWalk()&&walkSync||sensorsAllowed&&autoMovement,n);
        light.configure(sensorsAllowed&&autoLight);
        effectiveBpm=inWalk()?steps.tempo(n,walkBpm):DEFAULT_BPM;
        float r=rhythm();boolean l=lofi();
        if(r!=sentRhythm||l!=sentLofi||effectiveBpm!=sentBpm){
            engine.activity(r,l,effectiveBpm);sentRhythm=r;sentLofi=l;sentBpm=effectiveBpm;
        }
    }
    private void soundScene(){
        // Manual scene edits during an alarm must not activate Walk's generator path.
        engine.scene(waking&&"walk".equals(profile.scene)?"nature":profile.scene);
        // MixerEngine maintains its own scene-specific requests; equal numbers in a
        // different scene do not prove that the correct request was dispatched.
        sentRhythm=Float.NaN;activity();
    }
    public AudioVisualSignal.Frame visualSignal(){
        return playing?engine.visualSignal(now()):AudioVisualSignal.SILENT;
    }
    public void selectScene(String id){
        boolean same=profile.scene.equals(id);
        if(!same&&!profile.select(id,true))return;
        boolean manual=leaveGuidance();
        if(same&&!manual)return;
        if(same&&manual)profile.usePreset(id,false);
        mixRevision++;error="";retarget(SCENE_MS);publish();
    }
    public void applyMix(String scene,float[] levels){
        if(!profile.apply(scene,levels)){error="Не удалось загрузить микс: неверные уровни.";return;}
        leaveGuidance();mixRevision++;error="";retarget(SCENE_MS);publish();
    }
    public void setLevel(int index,float level01){
        if(profile.set(index,level01)){
            error="";if(index==MixProfile.SLEEP_MUSIC)sentProgramMusic=level01;
            engine.layer(index,level01,now(),playing?SLIDER_MS:0);wakeTick();
        }
    }
    public void setNoiseBalance(float white,float ocean){
        if(!MixProfile.valid(white)||!MixProfile.valid(ocean))return;
        int h=hour();float[] before=profile.levels(h);
        profile.set(MixProfile.WHITE_NOISE,white);profile.set(MixProfile.OCEAN,ocean);
        applyLayerEdits(before,h);
    }
    public void setMusicBalance(float level){
        int h=hour();float[] before=profile.levels(h);
        if(profile.setMusicBalance(level,waking,h))applyLayerEdits(before,h);
    }
    /** Scene-aware XY: edit both axes as a single main-looper action, never starts transport. */
    public void setContextBalance(float x,float y){
        if(waking||!MixProfile.valid(x)||!MixProfile.valid(y))return;
        int h=hour();float[] before=profile.levels(h);
        boolean active=inWalk()||inFocus();
        boolean envChanged=!active&&profile.setEnvironmentBalance(x,h);
        boolean musicChanged=MixProfile.axisChanged(before[MixProfile.SLEEP_MUSIC],y);
        if(musicChanged)profile.set(MixProfile.SLEEP_MUSIC,y);
        if(active&&MixProfile.axisChanged(rhythm(),x))setRhythm(x);
        if(!envChanged&&!musicChanged)return;
        applyLayerEdits(before,h);
    }
    private void applyLayerEdits(float[] before,int h){
        long n=now();float[] after=profile.levels(h);int music=MixProfile.SLEEP_MUSIC;
        if(scenario.plan()!=null){
            // Edits compare with the last audible program target, not its unscaled fader.
            before[music]=sentProgramMusic;
            if(!profile.manual(music))after[music]=sentProgramMusic;
            sentProgramMusic=after[music];
        }
        error="";engine.editLayers(before,after,n,playing?SLIDER_MS:0);wakeTick();
    }
    public void setAdaptive(boolean enabled){
        if(profile.adaptive==enabled)return;
        profile.adaptive=enabled;retarget(SCENE_MS);
    }
    // Master gain is separate: even if the user pins the melody, the overall
    // session still fades out. Automatic stem motion never writes to saved faders.
    private float programMusic(int h,long n){
        int i=MixProfile.SLEEP_MUSIC;
        return profile.level(i,h)*(profile.manual(i)?1:scenario.scorePresence(n));
    }
    private float[] renderTargets(int h,long n,long rampMs){
        float[] v=profile.levels(h);
        if(scenario.plan()!=null){
            v[MixProfile.SLEEP_MUSIC]=sentProgramMusic=programMusic(h,n);
            programLaneNext=n+Math.max(800,rampMs);
        }
        return v;
    }
    private void advanceProgramLane(int h,long n){
        if(scenario.plan()==null||profile.manual(MixProfile.SLEEP_MUSIC)||n<programLaneNext)return;
        programLaneNext=n+800;float next=programMusic(h,n);
        if(Math.abs(next-sentProgramMusic)>.0005f){
            engine.layer(MixProfile.SLEEP_MUSIC,next,n,800);sentProgramMusic=next;
        }
    }
    private void retarget(long duration){
        int h=hour();lastPart=MixProfile.daypart(h);
        long n=now(),ramp=playing?duration:0;
        soundScene();engine.mix(renderTargets(h,n,ramp),n,ramp);wakeTick();
    }
    private static int localMinute(){LocalTime t=LocalTime.now();return 60*t.getHour()+t.getMinute();}
    private boolean autoActive(){return smartAuto&&!waking&&!timer.armed()&&scenario.plan()==null;}
    private boolean daytimeSensors(){
        return choice!=null&&choice!=AutoGuide.Choice.SLEEP&&choice!=AutoGuide.Choice.NIGHT_HOLD&&choice!=AutoGuide.Choice.WIND_DOWN;
    }
    /** Update the decision, not transport. Only the caller applies changed audio targets. */
    private boolean evaluateAuto(long n){
        if(!autoActive()){
            choice=null;nightHold=false;motionUntil=-1;
            autoReason=!smartAuto?"Авто выключен. Сцену выбираешь ты.":waking?"Авто на паузе: звучит будильник.":
                scenario.plan()!=null?"Авто на паузе: идёт сценарий.":"Авто на паузе: установлен таймер сессии.";
            return false;
        }
        if(playing&&autoMovement&&steps.walking(n))motionUntil=n+28_000;
        boolean moving=playing&&autoMovement&&steps.available()&&n<motionUntil;
        evaluatedMinute=localMinute();
        AutoGuide.Choice next=AutoGuide.choose(evaluatedMinute,bedtimeMinute,wakeMinute,
                playing&&autoLight&&light.dim(n),moving,nightHold);
        if(playing&&next==AutoGuide.Choice.SLEEP)nightHold=true;
        boolean changed=!next.scene.equals(profile.scene);
        choice=next;autoReason=next.reason;
        if(autoMovement&&!steps.available()&&daytimeSensors())autoReason+=" Датчик шагов недоступен.";
        if(autoLight&&!light.available()&&daytimeSensors())autoReason+=" Датчик света недоступен.";
        if(changed){profile.select(next.scene,false);mixRevision++;}
        return changed;
    }
    private void refreshGuidance(){evaluateAuto(now());retarget(SCENE_MS);publish();}
    public void setSmartAuto(boolean enabled){
        if(smartAuto==enabled)return;
        smartAuto=enabled;nightHold=false;motionUntil=-1;
        prefs.edit().putBoolean("smart_auto",enabled).apply();refreshGuidance();
    }
    public void setAutoSchedule(int bedtime,int wake){
        if(!AutoGuide.validSchedule(bedtime,wake)||(bedtime==bedtimeMinute&&wake==wakeMinute))return;
        bedtimeMinute=bedtime;wakeMinute=wake;nightHold=false;
        prefs.edit().putInt("auto_bed",bedtime).putInt("auto_wake",wake).apply();refreshGuidance();
    }
    public void setAutoLight(boolean enabled){
        if(autoLight==enabled)return;
        autoLight=enabled;prefs.edit().putBoolean("auto_light",enabled).apply();refreshGuidance();
    }
    public boolean setAutoMovement(boolean enabled){
        if(enabled&&!steps.available())return false;
        if(enabled!=autoMovement){
            autoMovement=enabled;motionUntil=-1;prefs.edit().putBoolean("auto_movement",enabled).apply();refreshGuidance();
        }
        return true;
    }
    private boolean leaveGuidance(){
        if(!smartAuto&&scenario.plan()==null)return false;
        if(scenario.plan()!=null)sessionRevision++;
        scenario.cancel(now(),playing);
        if(smartAuto){smartAuto=false;prefs.edit().putBoolean("smart_auto",false).apply();}
        evaluateAuto(now());return true;
    }
    public void setScenario(ScenarioPlan plan,int minutes){
        if(waking||plan==null||minutes<1||minutes>120)return;
        nightToken=null;sessionRevision++;
        long n=now();timer.clear(n);lastPhase="off";scenario.start(plan,minutes,n,playing);
        profile.arrangement(plan.scene,plan.mix());mixRevision++;refreshGuidance();
    }
    public void cancelScenario(){
        if(scenario.plan()==null)return;
        sessionRevision++;scenario.cancel(now(),playing);profile.usePreset(profile.scene,false);mixRevision++;refreshGuidance();
    }
    private void cancelScenarioForWake(){
        scenario.reset();choice=null;nightHold=false;motionUntil=-1;light.stop();steps.stop();
    }
    private void replaceScenarioWithTimer(long n){
        if(scenario.plan()==null)return;
        scenario.cancel(n,playing);profile.usePreset(profile.scene,false);mixRevision++;
    }
    public void setSleepTimer(int minutes){
        if(waking)return;
        nightToken=null;sessionRevision++;
        long n=now();replaceScenarioWithTimer(n);timer.sleep(minutes,n);lastPhase="off";refreshGuidance();
    }
    /** Called only by the explicit post-arm "Включить Сон" button. Arming alone is silent. */
    public boolean startNightUntilDawn(long at){
        return startNightUntilDawn(at,AlarmScheduler.nightId(this,at));
    }
    boolean startNightUntilDawn(long at,String expectedId){
        String id=AlarmScheduler.nightId(this,at);
        if(!AlarmEditorReview.samePlan(expectedId,id))return false;
        if(id==null||waking||output.masterVolume()==0f)return false;
        selectScene("sleep");sessionRevision++;nightToken=id;nightWallEnd=at-SessionTimer.DAWN_LEAD;
        timer.untilDawn(nightWallEnd-System.currentTimeMillis(),now());lastPhase="off";
        play();wakeTick();return true;
    }
    public void setPomodoro(int workMinutes,int breakMinutes){
        if(waking)return;
        nightToken=null;sessionRevision++;
        long n=now();replaceScenarioWithTimer(n);timer.pomodoro(workMinutes,breakMinutes,n);lastPhase=timer.phase(n);
        if(timer.isPomodoro()){if(!"focus".equals(profile.scene))mixRevision++;profile.select("focus",false);}
        refreshGuidance();
    }
    public void clearTimers(){
        if(waking)return;
        nightToken=null;sessionRevision++;
        long n=now();replaceScenarioWithTimer(n);timer.clear(n);lastPhase="off";refreshGuidance();
    }
    /** Clear only the same session shown to the user, including same-kind replacements. */
    public boolean clearSessionTimer(long expectedRevision){
        if(expectedRevision!=sessionRevision||waking)return false;
        if(nightToken!=null)pause();
        else if(scenario.plan()!=null)cancelScenario();
        else if(timer.armed()&&!timer.expired(now()))clearTimers();
        else return false;
        return true;
    }
    /** User or active media-session play; the service is promoted *before* requesting Android 15 audio focus. */
    public void play(){
        if(playing||loading)return;
        long request=gate.request();if(request==0)return;
        try{
            startForegroundService(new Intent(this,PlaybackService.class).setAction(PLAY)
                .putExtra("request",request));
        }catch(IllegalStateException|SecurityException e){gate.failed(request);fail("Android не разрешил фоновое воспроизведение.");}
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        String action=intent==null?null:intent.getAction();
        if(PLAY.equals(action)||RESUME.equals(action)||ACTION_WAKE.equals(action)){
            // Every get/startForegroundService delivery gets an immediate foreground response, even if stale.
            boolean accepted=PLAY.equals(action)&&gate.deliver(intent.getLongExtra("request",-1));
            try{
                promote();
                if(ACTION_WAKE.equals(action)){
                    String incoming=intent.getStringExtra(WakeStartLease.EXTRA);
                    if(!AlarmScheduler.take(this,intent)){
                        WakeStartLease.release(incoming);settleStalePlay(startId);
                    }else{
                        if(startupLease!=null&&!startupLease.equals(incoming))releaseStartupLease();
                        startupLease=incoming;beginWake(intent,startId);
                    }
                }
                else if(accepted)beginPlaying();
                else if(RESUME.equals(action)&&engaged)beginPlaying();
                else settleStalePlay(startId);
            }catch(RuntimeException e){
                if(ACTION_WAKE.equals(action)){AlarmScheduler.dispatchFailed(this,intent);WakeStartLease.release(intent.getStringExtra(WakeStartLease.EXTRA));}
                fail("Android не разрешил начать воспроизведение.");
            }
        }else if(PAUSE.equals(action))pause();
        else if(STOP.equals(action))stopPlayback();
        else if(!engaged)stopSelfResult(startId);
        return START_NOT_STICKY;
    }
    private void beginWake(Intent i,int startId){
        String id=i.getStringExtra(AlarmScheduler.ID);
        boolean pre="dawn".equals(i.getStringExtra(AlarmScheduler.STAGE));
        if(output.masterVolume()==0f){
            // Muting after arming cannot leave a hidden playing session which sounds on unmute.
            if(!pre)AlarmScheduler.finalResult(this,id,"Общая громкость Stillwave была на нуле.");
            releaseStartupLease();if(waking)finishPlayback();else settleStalePlay(startId);
            return;
        }
        if(!pre&&dawning&&id.equals(wakeToken)&&(playing||loading)){
            // The chosen-time Android broadcast is the authority for this transition. Do
            // not reopen an audible stream, duplicate audio focus, or start a second score.
            long n=now();wakeFloor=playing?SessionTimer.dawnGain(wakeTimer.sleepLeft(n),wakeTarget):0;
            dawning=false;wakeTimer.stop();wakeTimer.sleep(10,n);
            if(playing){wakeTimer.resume(n);releaseStartupLease();wakeTick();AlarmScheduler.finalResult(this,id,"");}
            publish();return;
        }
        String name=i.getStringExtra(EXTRA_WAKE_SCENE);
        if(name==null)name="nature";
        float goal=i.getFloatExtra(EXTRA_WAKE_GAIN,.55f);
        float[] custom=i.getFloatArrayExtra(EXTRA_WAKE_LEVELS);
        MixProfile candidate=new MixProfile();
        float music=i.getFloatExtra(EXTRA_WAKE_MUSIC,0f);
        boolean valid=candidate.useWake(name,custom,music);
        if(!valid||!(goal>0 && goal<=1)||!engine.audible(candidate.levels(hour()))){
            if(!pre)AlarmScheduler.finalResult(this,id,"В выбранном миксе нет доступного звука.");
            if(!playing&&!loading)fail("Будильник: в выбранном миксе нет доступного звука.");
            else if(playing)releaseStartupLease();
            return;
        }
        gate.invalidate();cancelScenarioForWake();
        if(loading){engine.release();loading=false;main.removeCallbacks(loadTimeout);}
        if(playing){listening.silence(now());engine.pause();playing=false;main.removeCallbacks(tick);output.settleMaster(now());}
        mixRevision++;profile.useWake(name,custom,music);
        nightToken=null;sessionRevision++;timer.stop();wakeTimer.stop();wakeToken=id;dawning=pre;wakeFloor=0;
        if(pre)wakeTimer.dawn(i.getLongExtra(AlarmScheduler.AT,0)-System.currentTimeMillis(),now());
        else wakeTimer.sleep(10,now());
        waking=true;wakeTarget=goal;lastPhase="off";activity();
        beginPlaying();
    }
    private void beginPlaying(){
        if(playing||loading){publish();return;}
        evaluateAuto(now());
        if(!engine.hasAssets()){fail("В сборке нет звуковых записей.");return;}
        float[] targets=renderTargets(hour(),now(),0);boolean requested=false;
        for(float t:targets)if(t>0){requested=true;break;}
        if(requested&&!engine.audible(targets)){fail("В этом миксе нет доступных записей.");return;}
        try{
            if(!output.ensureFocus()){fail(FOCUS_ERROR);return;}
            loading=true;engaged=true;error="";media.setActive(true);publish();
            main.removeCallbacks(loadTimeout);main.postDelayed(loadTimeout,15000);
            engine.open(targets,this::readyToPlay);
        }catch(IOException|RuntimeException e){fail("Не удалось открыть встроенные звуки.");}
    }
    private void readyToPlay(){
        if(!loading)return;
        if(nightExpired()||(waking&&(!AlarmScheduler.current(wakeToken)||output.masterVolume()==0f||wakeTimer.expired(now())))){
            finishPlayback();return;
        }
        main.removeCallbacks(loadTimeout);loading=false;
        try{
            long n=now();reconcilePhase(n);
            int h=hour();float[] targets=renderTargets(h,n,0);
            resumedAt=n;lastPart=MixProfile.daypart(h);
            engine.deepSleep(deepSleep&&!waking);soundScene();engine.mix(targets,n,0);playing=true;
            if(!cpu.isHeld())cpu.acquire();
            releaseStartupLease(); // transfer CPU ownership without an uncovered interval
            timer.resume(n);scenario.resume(n);if(waking)wakeTimer.resume(n);
            publish();tick();
            if(playing&&waking&&!dawning)AlarmScheduler.finalResult(this,wakeToken,"");
        }catch(RuntimeException e){fail("Не удалось начать воспроизведение.");}
    }
    /** Route/focus safety silences now. It cannot revoke the user's independent clock. */
    private void interruptOutput(){
        AlarmScheduler.interruptPrelude(dawning?wakeToken:null);
        if(dawning||nightToken!=null){finishPlayback();return;}
        pauseCurrent();
    }
    public void pause(){
        // An already-consumed final has no later stage. Preserve legacy explicit Resume,
        // but never restore it at process start or on focus gain. A prelude does have a
        // later stage: pausing that prelude dismisses the entire morning.
        if(!(waking&&!dawning&&AlarmScheduler.current(wakeToken))){
            AlarmScheduler.dismissDelivery(this,wakeToken);
            if(waking||nightToken!=null){finishPlayback();return;}
        }else AlarmScheduler.finalResult(this,wakeToken,"");
        pauseCurrent();
    }
    private void pauseCurrent(){
        gate.invalidate();
        if(!playing&&!loading)return;
        if(loading){loading=false;engine.release();main.removeCallbacks(loadTimeout);}
        long n=now();playing=false;scenario.pause(n);timer.pause(n);wakeTimer.pause(n);reconcilePhase(n);
        main.removeCallbacks(tick);engine.pause();releaseSystem();publish();
        stopForeground(STOP_FOREGROUND_DETACH);foreground=false;
    }
    public void stopPlayback(){
        if(waking&&!dawning)AlarmScheduler.finalResult(this,wakeToken,"");
        AlarmScheduler.dismissDelivery(this,wakeToken);finishPlayback();
    }
    // Internal expiry or audio preparation failure is not a user dismissal of the independent final alarm.
    private void finishPlayback(){
        wakeToken=nightToken=null;sessionRevision++;dawning=false;wakeFloor=0;
        gate.invalidate();main.removeCallbacks(tick);
        main.removeCallbacks(loadTimeout);loading=false;playing=false;engaged=false;waking=false;lastPhase="off";error="";
        engine.release();timer.stop();wakeTimer.stop();
        if(scenario.plan()!=null)profile.usePreset(profile.scene,false);
        scenario.reset();profile.clearManual();mixRevision++;releaseSystem();evaluateAuto(now());
        media.setActive(false);updateMedia();
        stopForeground(STOP_FOREGROUND_REMOVE);foreground=false;notices.cancel(NOTICE);if(!gate.inFlight())stopSelf();
    }
    private void settleStalePlay(int startId){
        if(gate.inFlight())return; // newer requested FGS is about to be delivered
        if(playing||loading){publish();return;}
        if(engaged){publish();stopForeground(STOP_FOREGROUND_DETACH);foreground=false;}
        else {stopForeground(STOP_FOREGROUND_REMOVE);foreground=false;stopSelfResult(startId);}
    }
    private void releaseSystem(){
        steps.stop();light.stop();motionUntil=-1;nightHold=false;evaluatedMinute=-1;effectiveBpm=inWalk()?walkBpm:DEFAULT_BPM;
        releaseStartupLease();
        if(cpu.isHeld())cpu.release();
        listening.silence(now());
        output.settleMaster(now());output.releaseFocus();
    }
    private void releaseStartupLease(){WakeStartLease.release(startupLease);startupLease=null;}
    private void fail(String message){
        if(waking&&!dawning)AlarmScheduler.finalResult(this,wakeToken,message);
        finishPlayback();error=message;
    }
    private void wakeTick(){if(playing){main.removeCallbacks(tick);main.post(tick);}}
    private boolean reconcilePhase(long n){
        String next=timer.sceneIfPhaseChanged(lastPhase,n);
        lastPhase=timer.phase(n);
        if(next==null)return false;
        if(!next.equals(profile.scene))mixRevision++;profile.select(next,false);return true;
    }
    private boolean nightExpired(){
        return nightToken!=null&&(System.currentTimeMillis()>=nightWallEnd||!AlarmScheduler.nightCurrent(this,nightToken)||timer.expired(now()));
    }
    private void tick(){
        main.removeCallbacks(tick);if(!playing)return;
        long n=now();
        if(scenario.expired(n)||nightExpired()||timer.expired(n)||(waking&&(!AlarmScheduler.current(wakeToken)||wakeTimer.expired(n)))){finishPlayback();return;}
        int h=hour();int part=MixProfile.daypart(h);
        boolean phaseChange=reconcilePhase(n);
        boolean autoChange=evaluateAuto(n);
        if(phaseChange || autoChange || (part!=lastPart&&profile.adaptive)){
            soundScene();engine.mix(renderTargets(h,n,SCENE_MS),n,SCENE_MS);publish();
        }
        lastPart=part;activity();advanceProgramLane(h,n);
        float attack=Math.min(1f,(n-resumedAt)/200f);
        long wakeLeft=wakeTimer.sleepLeft(n);
        float wakeGain=dawning?SessionTimer.dawnGain(wakeLeft,wakeTarget):
            waking?SessionTimer.continuedWakeGain(wakeLeft,wakeTarget,wakeFloor):1;
        try{engine.render(n,output.gainAt(n)*attack*timer.sleepGain(n)*(nightToken==null?1:timer.nightGain(n))*wakeGain*scenario.gain(n));}
        catch(IllegalStateException e){fail("Воспроизведение прервано. Нажмите Play для повтора.");return;}
        // Never start from a button tap, buffering or a successful-but-muted render.
        if(listening.ledger.enabled())listening.sample(waking?"wake":profile.scene,n,engine);
        long sleep=timer.sleepLeft(n);
        long delay=engine.moving(n)||output.moving(n)||attack<1||(sleep>0 && sleep<=4000)
            ||(waking&&(wakeLeft>540000 || wakeLeft<=4000))?35:1000;
        if(sleep>0)delay=Math.min(delay,sleep>4000?sleep-4000:sleep);
        if(waking)delay=Math.min(delay,wakeLeft>4000?wakeLeft-4000:wakeLeft);
        if(timer.isPomodoro())delay=Math.min(delay,timer.phaseLeft(n));
        main.postDelayed(tick,Math.max(1,Math.min(delay,scenario.nextTick(n))));
    }
    private PendingIntent openApp(){
        Intent i=new Intent(this,MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(this,40,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private PendingIntent command(String action,int request){
        Intent i=new Intent(this,PlaybackService.class).setAction(action);
        int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        return RESUME.equals(action)?PendingIntent.getForegroundService(this,request,i,flags)
            :PendingIntent.getService(this,request,i,flags);
    }
    private String title(){
        if(dawning)return "Рассвет до будильника";
        if(waking)return "Мягкое пробуждение";
        if(scenario.plan()!=null)return scenario.plan().label;
        switch(profile.scene){case "focus":return "Фокус";case "relax":return "Отдых";
            case "sleep":return "Сон";case "nature":return "Природа";case "walk":return "Прогулка";default:return profile.scene;}
    }
    private Notification notification(){
        Notification.Builder b=new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(title()).setContentText("Stillwave")
            .setVisibility(Notification.VISIBILITY_PUBLIC).setOnlyAlertOnce(true).setShowWhen(false)
            .setOngoing(playing||loading).setContentIntent(openApp()).setDeleteIntent(command(STOP,43))
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setStyle(new Notification.MediaStyle().setMediaSession(media.getSessionToken()).setShowActionsInCompactView(0,1));
        boolean active=playing||loading;
        b.addAction(active?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,
            active?"Пауза":"Продолжить",command(active?PAUSE:RESUME,active?41:42));
        b.addAction(android.R.drawable.ic_menu_close_clear_cancel,"Стоп",command(STOP,43));
        if(Build.VERSION.SDK_INT>=31)b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }
    private void updateMedia(){
        long actions=PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_STOP;
        PlaybackState.Builder b=new PlaybackState.Builder().setActions(actions)
            .setState(playing?PlaybackState.STATE_PLAYING:loading?PlaybackState.STATE_BUFFERING:engaged?PlaybackState.STATE_PAUSED:PlaybackState.STATE_STOPPED,
                PlaybackState.PLAYBACK_POSITION_UNKNOWN,playing?1f:0f);
        // Android 13+ derives controls from the playback state, not Notification.Builder actions.
        if(engaged)b.addCustomAction(STOP,"Стоп",android.R.drawable.ic_menu_close_clear_cancel);
        media.setPlaybackState(b.build());media.setMetadata(new MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE,title()).putString(MediaMetadata.METADATA_KEY_ARTIST,"Stillwave").build());
    }
    private void promote(){
        Notification n=notification();
        if(Build.VERSION.SDK_INT>=29)startForeground(NOTICE,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(NOTICE,n);
        foreground=true;
    }
    private void publish(){updateMedia();if(foreground||engaged)notices.notify(NOTICE,notification());}
    @Override public void onDestroy(){
        playing=false;loading=false;main.removeCallbacks(loadTimeout);main.removeCallbacks(tick);unregisterReceiver(unplug);engine.release();releaseSystem();
        media.release();stopForeground(STOP_FOREGROUND_REMOVE);notices.cancel(NOTICE);super.onDestroy();
    }
}
