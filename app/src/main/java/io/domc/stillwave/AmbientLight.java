package io.domc.stillwave;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.SystemClock;

/** Optional on-change photometer. Keep two threshold states and a timestamp in RAM;
 * a covered sensor cannot change the arrangement instantly. Never records a stream. */
final class AmbientLight {
    private final SensorManager sensors;
    private final Handler main;
    private Sensor light;
    private boolean probed,rejected,dim,pendingDim;
    private long since=-1;
    private SensorEventListener listener;
    AmbientLight(Context context,Handler main){sensors=context.getSystemService(SensorManager.class);this.main=main;}
    boolean available(){
        if(sensors==null||rejected)return false;
        if(!probed){
            try{light=sensors.getDefaultSensor(Sensor.TYPE_LIGHT);}catch(RuntimeException refused){light=null;}
            probed=true;
        }
        return light!=null;
    }
    void stop(){
        SensorEventListener old=listener;listener=null;since=-1;dim=pendingDim=rejected=false;
        if(old!=null)try{sensors.unregisterListener(old);}catch(RuntimeException ignored){/* no current listener */}
    }
    void configure(boolean wanted){
        if(!wanted){if(listener!=null||rejected)stop();return;}
        if(listener!=null||!available())return;
        listener=new SensorEventListener(){
            @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}
            @Override public void onSensorChanged(SensorEvent event){
                if(listener!=this||event.sensor!=light||event.values.length==0)return;
                float lux=event.values[0];if(!Float.isFinite(lux)||lux<0)return;
                long n=SystemClock.elapsedRealtime();
                boolean next=lux<=12||(lux<35&&pendingDim);
                if(next!=pendingDim||since<0){pendingDim=next;since=n;}
            }
        };
        try{if(sensors.registerListener(listener,light,SensorManager.SENSOR_DELAY_NORMAL,main))return;}
        catch(RuntimeException ignored){/* sensor may be disabled or disappear */}
        listener=null;rejected=true;
    }
    boolean dim(long now){
        if(listener!=null&&since>=0&&now-since>=18_000)dim=pendingDim;
        return listener!=null&&dim;
    }
}
