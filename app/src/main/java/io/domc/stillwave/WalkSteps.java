package io.domc.stillwave;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Handler;
import android.os.SystemClock;

/** Main-looper, optional step detector; a registration lives only for one active Walk. */
final class WalkSteps {
    private final Context context;
    private final Handler main;
    private final SensorManager sensors;
    private final Cadence cadence=new Cadence();
    private Sensor detector;
    private SensorEventListener listener;
    private boolean probed,rejected;

    WalkSteps(Context context,Handler main){
        this.context=context;this.main=main;sensors=context.getSystemService(SensorManager.class);
    }
    private boolean permitted(){
        return Build.VERSION.SDK_INT<29 || context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)
                ==PackageManager.PERMISSION_GRANTED;
    }
    boolean available(){
        if(sensors==null||!permitted()||rejected)return false;
        // A metadata query after permission is allowed; it does not subscribe or collect any steps.
        if(!probed){
            try{detector=sensors.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR);probed=true;}
            catch(SecurityException denied){return false;}
        }
        return detector!=null;
    }
    void stop(){
        SensorEventListener old=listener;listener=null;rejected=false;cadence.clear();
        if(old!=null)try{sensors.unregisterListener(old);}catch(SecurityException revoked){/* no access */}
    }
    void configure(boolean wanted,long now){
        if(!wanted||!permitted()){if(listener!=null||rejected)stop();return;}
        if(listener!=null||!available())return;
        final long since=now;
        listener=new SensorEventListener(){
            @Override public void onAccuracyChanged(Sensor s,int value){}
            @Override public void onSensorChanged(SensorEvent event){
                if(listener!=this)return; // late delivery from a stopped registration
                if(!permitted()){stop();return;}
                if(event.sensor!=detector||event.values.length==0||event.values[0]!=1f)return;
                long ms=event.timestamp/1_000_000L,at=SystemClock.elapsedRealtime();
                if(ms>=since&&ms<=at&&at-ms<=2_200)cadence.step(ms);
            }
        };
        try{
            if(sensors.registerListener(listener,detector,SensorManager.SENSOR_DELAY_NORMAL,main))return;
        }catch(SecurityException denied){/* revoked between availability check and registration */}
        listener=null;rejected=true; // retry only after a new transport/opt-in session, not every tick
    }
    boolean walking(long now){return listener!=null&&cadence.walking(now);}
    float tempo(long now,float manual){return listener==null?manual:cadence.update(now,manual);}
}
