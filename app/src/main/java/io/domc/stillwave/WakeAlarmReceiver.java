package io.domc.stillwave;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;

/** No rescheduling, permission-change handling, or implicit receiver actions. */
public final class WakeAlarmReceiver extends BroadcastReceiver {
    private static final long STARTUP_LIMIT_MS=30_000L;
    private static PowerManager.WakeLock startupLock;

    /** Keep the CPU awake until the service owns its normal playback lock, at most 30 seconds. */
    private static synchronized void acquireStartupLock(Context context) {
        releaseStartupLock();
        PowerManager manager=context.getSystemService(PowerManager.class);
        if(manager==null)return;
        try {
            startupLock=manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Stillwave:WakeStartup");
            startupLock.setReferenceCounted(false);
            startupLock.acquire(STARTUP_LIMIT_MS);
        } catch(SecurityException unavailable) { releaseStartupLock(); }
    }

    static synchronized void releaseStartupLock() {
        PowerManager.WakeLock held=startupLock;
        startupLock=null;
        if(held!=null && held.isHeld()) {
            try { held.release(); }
            catch(RuntimeException timedOut) { /* Timeout may have already released the lock. */ }
        }
    }

    @Override public void onReceive(Context context, Intent intent) {
        Intent wake = AlarmScheduler.consume(context,intent);
        if (wake == null) return;
        acquireStartupLock(context);
        boolean dispatched=false;
        try {
            dispatched=context.startForegroundService(wake)!=null;
        } catch (IllegalStateException | SecurityException unavailable) {
            // System/permission did not allow foreground playback. Fail silent, do not replay later.
        } finally {
            if(!dispatched)releaseStartupLock();
        }
    }
}
