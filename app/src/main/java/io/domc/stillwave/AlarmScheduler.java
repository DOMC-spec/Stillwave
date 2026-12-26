package io.domc.stillwave;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import java.time.ZoneId;
import java.util.UUID;

/** One authorized morning. The optional prelude and final are independent OS alarms,
 * not Handler timers. Never schedules anything at boot or on permission changes. */
public final class AlarmScheduler {
    // Keep the v1 final action, URI, request code, store and defaults: pre-update alarms still work.
    static final String FIRE="io.domc.stillwave.WAKE_ALARM", DAWN="io.domc.stillwave.DAWN_ALARM";
    static final String ID="wake_ticket", STAGE="wake_stage", AT="at";
    private static final String STORE="wake_alarm_v1", TOKEN="token", BOOT="boot", PRE="dawn";
    private static final int FLAGS=PendingIntent.FLAG_IMMUTABLE;
    private static String justScheduled;
    private static long scheduledElapsed;
    // A receiver -> service delivery is not authority to start later. It must also obtain
    // this single-use, in-process grant. Killing the process loses the grant, not the final OS alarm.
    private static String dispatch,phase,active;
    private static final String ISSUE="final_issue", UNCONFIRMED="Запуск звука не подтверждён.";
    private static boolean activeFinal;
    private static long dispatchAt;
    private static int dispatchBoot;
    private AlarmScheduler(){}
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(STORE,Context.MODE_PRIVATE);}
    private static AlarmManager manager(Context c){return (AlarmManager)c.getSystemService(Context.ALARM_SERVICE);}
    private static int boot(Context c){return Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,-1);}
    public static boolean canSchedule(Context c){
        try {
            AlarmManager a=manager(c);
            return a!=null&&(Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms());
        } catch(SecurityException unavailable){return false;}
    }
    public static boolean requestPermission(Activity a){
        if(Build.VERSION.SDK_INT<31||canSchedule(a))return true;
        try{a.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+a.getPackageName())));return true;}
        catch(RuntimeException unavailable){return false;}
    }
    private static PendingIntent operation(Context c,String token,boolean dawn,int flags){
        Intent i=new Intent(c,WakeAlarmReceiver.class).setAction(dawn?DAWN:FIRE)
            .setData(new Uri.Builder().scheme("stillwave").authority("wake").appendPath(token).build());
        return PendingIntent.getBroadcast(c,dawn?3:1,i,FLAGS|flags);
    }
    private static void drop(Context c,String token,boolean dawn){
        if(token==null)return;
        PendingIntent p=operation(c,token,dawn,PendingIntent.FLAG_NO_CREATE);
        if(p!=null){
            try{manager(c).cancel(p);}catch(SecurityException revoked){/* authorization is already invalid */}
            finally{p.cancel();}
        }
    }
    private static void dropBoth(Context c,String id){drop(c,id,true);drop(c,id,false);}
    static String finalIssue(Context c){return prefs(c).getString(ISSUE,"");}
    /** UI-only identity for an actionable registration. Same-time replacements have new IDs. */
    static synchronized String planIdentity(Context c){
        return nextAt(c)>0?prefs(c).getString(TOKEN,null):null;
    }
    static synchronized boolean hasDawn(Context c){return prefs(c).getInt(PRE,0)!=0;}
    static synchronized String nightId(Context c,long at){
        SharedPreferences p=prefs(c);
        return at-AlarmTime.LEAD>System.currentTimeMillis()&&p.getInt(PRE,0)==1&&at==nextAt(c)?p.getString(TOKEN,null):null;
    }
    static synchronized boolean nightCurrent(Context c,String id){
        return id!=null&&id.equals(prefs(c).getString(TOKEN,null));
    }
    public static synchronized long nextAt(Context c){
        SharedPreferences p=prefs(c);String token=p.getString(TOKEN,null);
        if(token==null)return 0;
        long at=p.getLong(AT,0),now=System.currentTimeMillis();
        if(!canSchedule(c)||p.getInt(BOOT,-1)<0||p.getInt(BOOT,-1)!=boot(c)||at<=0||now-at>AlarmTime.LEAD){
            cancel(c);return 0;
        }
        // Android can already be delivering the one-shot. Leave its token alone until expiry.
        if(at<=now)return 0;
        if(operation(c,token,false,PendingIntent.FLAG_NO_CREATE)==null){cancel(c);return 0;}
        if(token.equals(justScheduled)&&SystemClock.elapsedRealtime()-scheduledElapsed<2000L)return at;
        AlarmManager.AlarmClockInfo earliest=manager(c).getNextAlarmClock();
        if(!AlarmTime.registrationMayExist(at,earliest==null?0:earliest.getTriggerTime())){
            if(at>System.currentTimeMillis())cancel(c);
            return 0;
        }
        return at;
    }
    static synchronized boolean scheduleAt(Context c,AlarmTime.Preview preview,String scene,float gain,float music){
        return scheduleAt(c,preview,scene,gain,music,false);
    }
    static synchronized boolean scheduleAt(Context c,AlarmTime.Preview preview,String scene,float gain,float music,boolean dawn){
        return schedule(c,preview,scene,gain,music,dawn,false,null);
    }
    /** The editor must not silently replace a different registration or omit its reviewed Dawn. */
    static synchronized boolean scheduleReviewedAt(Context c,AlarmTime.Preview preview,String scene,float gain,float music,boolean dawn,String priorId){
        return schedule(c,preview,scene,gain,music,dawn,true,priorId);
    }
    private static boolean schedule(Context c,AlarmTime.Preview preview,String scene,float gain,float music,boolean dawn,boolean reviewed,String priorId){
        if(reviewed&&!AlarmEditorReview.samePlan(priorId,planIdentity(c)))return false;
        if(!("focus".equals(scene)||"relax".equals(scene)||"sleep".equals(scene)||"nature".equals(scene))
                ||!(gain>0f&&gain<=1f)||!MixProfile.valid(music))return false;
        int boot=boot(c);
        if(boot<0||preview==null||!preview.confirmable(System.currentTimeMillis(),ZoneId.systemDefault())||!canSchedule(c))return false;
        SharedPreferences p=prefs(c);String prior=p.getString(TOKEN,null),token=UUID.randomUUID().toString();
        Intent show=new Intent(c,MainActivity.class).setAction(Intent.ACTION_MAIN)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        long at=preview.at;
        try{
            PendingIntent ui=PendingIntent.getActivity(c,2,show,FLAGS|PendingIntent.FLAG_UPDATE_CURRENT);
            if(!preview.confirmable(System.currentTimeMillis(),ZoneId.systemDefault()))return false;
            manager(c).setAlarmClock(new AlarmManager.AlarmClockInfo(at,ui),operation(c,token,false,0));
            boolean pre=AlarmEditorReview.dawnScheduled(at,System.currentTimeMillis(),dawn);
            if(reviewed&&dawn&&!pre){dropBoth(c,token);return false;}
            if(pre)manager(c).setAlarmClock(new AlarmManager.AlarmClockInfo(at-AlarmTime.LEAD,ui),operation(c,token,true,0));
            if(!p.edit().clear().putString(TOKEN,token).putLong(AT,at).putInt(BOOT,boot).putInt(PRE,pre?1:0)
                    .putString("scene",scene).putFloat("gain",gain).putFloat("music",music).commit()){
                dropBoth(c,token);cancel(c);dropBoth(c,prior);return false;
            }
            dispatch=active=null;dropBoth(c,prior);justScheduled=token;scheduledElapsed=SystemClock.elapsedRealtime();return true;
        }catch(RuntimeException refused){
            dropBoth(c,token);if(!canSchedule(c))cancel(c);return false;
        }
    }
    public static synchronized void cancel(Context c){
        SharedPreferences p=prefs(c);String old=p.getString(TOKEN,null);
        dispatch=active=justScheduled=null;
        p.edit().clear().commit();dropBoth(c,old);
    }
    // A transport pause/stop after the receiver has fired also revokes a queued service start.
    // Ordinary playback pause before the alarm fires never disarms a separate user's clock.
    static synchronized void dismissDelivery(Context c,String id){
        String pending=prefs(c).getString(TOKEN,null);
        // A queued Dawn is not yet a running Dawn. Revoke its dispatch grant
        // without touching the independent main registration. Only the exact
        // active prelude may dismiss both stages.
        if(pending!=null&&pending.equals(id)&&current(id)&&!activeFinal){cancel(c);return;}
        if(dispatch!=null&&"final".equals(phase))prefs(c).edit().clear().commit();
        dispatch=null;active=null;
    }
    static synchronized void interruptPrelude(String activePrelude){
        if("dawn".equals(phase))dispatch=null;
        if(activePrelude!=null&&activePrelude.equals(active))active=null;
    }
    static synchronized boolean current(String id){return id!=null&&id.equals(active);}
    static synchronized Intent consume(Context c,Intent intent){
        if(intent==null)return null;
        boolean pre=DAWN.equals(intent.getAction());
        if(!pre&&!FIRE.equals(intent.getAction()))return null;
        Uri u=intent.getData();
        if(u==null||!"stillwave".equals(u.getScheme())||!"wake".equals(u.getAuthority()))return null;
        SharedPreferences p=prefs(c);String saved=p.getString(TOKEN,null);
        if(saved==null||!saved.equals(u.getLastPathSegment()))return null;
        long at=p.getLong(AT,0),now=System.currentTimeMillis();int boot=boot(c);
        if(boot<0||boot!=p.getInt(BOOT,-1)||!canSchedule(c)||at<=0||now-at>AlarmTime.LEAD){cancel(c);return null;}
        if(pre){
            // A delayed or forged early prelude never consumes/disables the chosen-time event.
            if(p.getInt(PRE,0)!=1||!AlarmTime.dawnEligible(at,now))return null;
            boolean marked=p.edit().putInt(PRE,2).commit();drop(c,saved,true);if(!marked)return null;
        }else if(!AlarmTime.eligible(saved,saved,at,now))return null;
        String scene=p.getString("scene","nature");float gain=p.getFloat("gain",.55f),music=p.getFloat("music",0);
        if(!pre){
            // Removing replay authority and saving a passive receipt must be atomic. If Android
            // kills the process between receiver and service, the next launch can explain the gap.
            boolean erased=p.edit().clear().putString(ISSUE,UNCONFIRMED).commit();dropBoth(c,saved);dispatch=null;
            if(!erased)return null;
        }
        dispatch=saved;dispatchAt=at;dispatchBoot=boot;phase=pre?"dawn":"final";
        return new Intent(c,PlaybackService.class).setAction(PlaybackService.ACTION_WAKE)
            .putExtra(ID,saved).putExtra(AT,at).putExtra(STAGE,phase)
            .putExtra(PlaybackService.EXTRA_WAKE_SCENE,scene).putExtra(PlaybackService.EXTRA_WAKE_GAIN,gain)
            .putExtra(PlaybackService.EXTRA_WAKE_MUSIC,music);
    }
    static synchronized void dispatchFailed(Context c,Intent i){
        if(i==null||dispatch==null||!dispatch.equals(i.getStringExtra(ID))||!phase.equals(i.getStringExtra(STAGE)))return;
        if("final".equals(phase))prefs(c).edit().putString(ISSUE,"Android не разрешил фоновое воспроизведение.").commit();
        dispatch=null;
    }
    static synchronized void finalResult(Context c,String token,String issue){
        // A late failure from a superseded morning cannot touch a new registration.
        if(!activeFinal||!current(token)||prefs(c).getString(TOKEN,null)!=null)return;
        if(issue.isEmpty())prefs(c).edit().clear().commit();else prefs(c).edit().putString(ISSUE,issue).commit();
    }
    static synchronized boolean take(Context c,Intent i){
        String id=i.getStringExtra(ID);
        if(id==null||!id.equals(dispatch)||!phase.equals(i.getStringExtra(STAGE))||i.getLongExtra(AT,0)!=dispatchAt)return false;
        dispatch=null;
        long now=System.currentTimeMillis();
        if(!canSchedule(c)||boot(c)!=dispatchBoot||!("dawn".equals(phase)?AlarmTime.dawnEligible(dispatchAt,now):
                AlarmTime.eligible(id,id,dispatchAt,now)))return false;
        active=id;activeFinal="final".equals(phase);return true;
    }
}
