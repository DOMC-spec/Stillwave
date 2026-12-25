package io.domc.stillwave;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Bridges AlarmManager's onReceive-only CPU lease to ongoing playback, never past 30s. */
final class WakeStartLease {
    static final String EXTRA="io.domc.stillwave.WAKE_LEASE";
    private static final long TIMEOUT=30_000L;
    private static final Map<String,PowerManager.WakeLock> active=new HashMap<>();
    private WakeStartLease(){}
    static synchronized String acquire(Context context){
        String id=UUID.randomUUID().toString();
        PowerManager power=context.getSystemService(PowerManager.class);
        if(power==null)return null;
        PowerManager.WakeLock lock;
        try{
            lock=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Stillwave:AlarmStart");
            lock.setReferenceCounted(false);lock.acquire(TIMEOUT);
        }catch(RuntimeException unavailable){return null;} // still allow the authorized service start
        active.put(id,lock);
        new Handler(Looper.getMainLooper()).postDelayed(()->release(id),TIMEOUT);
        return id;
    }
    static synchronized void release(String id){
        if(id==null)return;
        PowerManager.WakeLock lock=active.remove(id);
        if(lock!=null)try{if(lock.isHeld())lock.release();}
        catch(RuntimeException timedOut){ /* OS timeout may already have released it. */ }
    }
}
