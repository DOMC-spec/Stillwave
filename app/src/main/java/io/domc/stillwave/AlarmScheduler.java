package io.domc.stillwave;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import java.time.ZoneId;
import java.util.UUID;

/** Explicit one-shot user alarm; no boot receiver, recurring alarm or fallback autoplay. */
public final class AlarmScheduler {
    static final String FIRE = "io.domc.stillwave.WAKE_ALARM";
    private static final String STORE = "wake_alarm_v1", TOKEN = "token", AT = "at", BOOT = "boot";
    private static final int FLAGS = PendingIntent.FLAG_IMMUTABLE;
    private static String justScheduled;
    private static long scheduledElapsed;
    private AlarmScheduler() {}
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(STORE, Context.MODE_PRIVATE); }
    private static AlarmManager manager(Context c) { return (AlarmManager)c.getSystemService(Context.ALARM_SERVICE); }
    private static int boot(Context c) { return Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT,-1); }
    public static boolean canSchedule(Context c) {
        AlarmManager a = manager(c);
        return a != null && (Build.VERSION.SDK_INT < 31 || a.canScheduleExactAlarms());
    }
    public static boolean requestPermission(Activity a) {
        if (Build.VERSION.SDK_INT < 31 || canSchedule(a)) return true;
        try { a.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + a.getPackageName()))); return true; }
        catch (RuntimeException unavailable) { return false; }
    }
    private static PendingIntent operation(Context c, String token, int flags) {
        Intent i = new Intent(c, WakeAlarmReceiver.class).setAction(FIRE)
                .setData(new Uri.Builder().scheme("stillwave").authority("wake").appendPath(token).build());
        return PendingIntent.getBroadcast(c, 1, i, FLAGS | flags);
    }
    private static void drop(Context c,String token) {
        if (token == null) return;
        PendingIntent p = operation(c,token,PendingIntent.FLAG_NO_CREATE);
        if (p != null) { manager(c).cancel(p); p.cancel(); }
    }
    public static synchronized long nextAt(Context c) {
        SharedPreferences p = prefs(c); String token = p.getString(TOKEN,null);
        if (token == null) return 0;
        long at=p.getLong(AT,0), now=System.currentTimeMillis();
        if (!canSchedule(c) || p.getInt(BOOT,-1)!=boot(c) || at<=0 || now-at>5*60_000L
                || operation(c,token,PendingIntent.FLAG_NO_CREATE)==null) {
            cancel(c); return 0;
        }
        // The system stops reporting an alarm when it starts delivering it. Do not clear
        // the valid one-shot token here during the allowed late-delivery window.
        if (at<=now) return 0;
        // Do not race a just-accepted registration against a transient system clock summary.
        if (token.equals(justScheduled) && SystemClock.elapsedRealtime()-scheduledElapsed<2_000L) return at;
        AlarmManager.AlarmClockInfo earliest=manager(c).getNextAlarmClock();
        if (!AlarmTime.registrationMayExist(at,earliest==null?0:earliest.getTriggerTime())) {
            // Avoid canceling a delivery that became due while querying the system.
            if (at>System.currentTimeMillis()) cancel(c);
            return 0;
        }
        return at;
    }
    static synchronized boolean scheduleAt(Context c,AlarmTime.Preview preview,String scene,float gain,float music) {
        if (!("focus".equals(scene)||"relax".equals(scene)||"sleep".equals(scene)||"nature".equals(scene)) || !(gain>0f && gain<=1f) || !MixProfile.valid(music)) return false;
        if (preview==null || !preview.confirmable(System.currentTimeMillis(),ZoneId.systemDefault()) || !canSchedule(c)) return false;
        SharedPreferences p=prefs(c); String prior=p.getString(TOKEN,null), token=UUID.randomUUID().toString();
        long at=preview.at;
        Intent show=new Intent(c,MainActivity.class).setAction(Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent ui=PendingIntent.getActivity(c,2,show,FLAGS|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent fire=operation(c,token,PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            if (!preview.confirmable(System.currentTimeMillis(),ZoneId.systemDefault())) { fire.cancel(); return false; }
            manager(c).setAlarmClock(new AlarmManager.AlarmClockInfo(at,ui),fire);
            if (!p.edit().putString(TOKEN,token).putLong(AT,at).putInt(BOOT,boot(c)).putString("scene",scene).putFloat("gain",gain).putFloat("music",music).commit()) {
                drop(c,token); cancel(c); drop(c,prior); return false;
            }
            drop(c,prior); justScheduled=token; scheduledElapsed=SystemClock.elapsedRealtime(); return true;
        } catch (SecurityException e) { fire.cancel(); if (!canSchedule(c)) cancel(c); return false; }
    }
    public static synchronized void cancel(Context c) {
        SharedPreferences p=prefs(c); String old=p.getString(TOKEN,null);
        p.edit().clear().commit(); drop(c,old); justScheduled=null;
    }
    static synchronized Intent consume(Context c,Intent intent) {
        if (intent==null || !FIRE.equals(intent.getAction())) return null;
        Uri u=intent.getData(); if (u==null || !"stillwave".equals(u.getScheme()) || !"wake".equals(u.getAuthority())) return null;
        SharedPreferences p=prefs(c); String saved=p.getString(TOKEN,null), incoming=u.getLastPathSegment();
        boolean valid=canSchedule(c) && p.getInt(BOOT,-1)==boot(c)
                && AlarmTime.eligible(saved,incoming,p.getLong(AT,0),System.currentTimeMillis());
        if (saved==null || !saved.equals(incoming)) return null; // replaced/cancelled deliveries cannot disturb the new alarm
        String scene = p.getString("scene", "nature"); float gain = p.getFloat("gain", .55f);
        // Previously armed alarms have no music key: preserve their nature-only sound.
        float music = p.getFloat("music",0f);
        boolean erased=p.edit().clear().commit(); drop(c,saved); // consume before playback, also on stale delivery
        return valid && erased ? new Intent(c,PlaybackService.class).setAction(PlaybackService.ACTION_WAKE)
                .putExtra(PlaybackService.EXTRA_WAKE_SCENE,scene).putExtra(PlaybackService.EXTRA_WAKE_GAIN,gain)
                .putExtra(PlaybackService.EXTRA_WAKE_MUSIC,music) : null;
    }
}
