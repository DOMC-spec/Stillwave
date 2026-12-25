package io.domc.stillwave;

import android.content.Context;
import android.content.SharedPreferences;

/** Owned by the service main looper. No wall clock and no active interval persisted across process death. */
final class DeviceListening {
    private final SharedPreferences store;
    final ListeningLedger ledger;
    private long savedAt,observedAt;
    private String previous;
    DeviceListening(Context app){
        store=app.getSharedPreferences("listening_totals_v1",Context.MODE_PRIVATE);
        ledger=new ListeningLedger(store.getAll());
    }
    void enabled(boolean on,long now){previous=null;ledger.setEnabled(on,now);persist(now);}
    void clear(long now){previous=null;ledger.reset(now);persist(now);}
    void sample(String scene,long now,MixerEngine engine){
        if(!ledger.enabled())return;
        long pcm=engine.pollScoreMillis(now);
        // A running recording already covers this interval. Otherwise credit observed PCM,
        // capped by elapsed time. Merely requesting a score or holding stale PCM earns zero.
        if(previous!=null&&!ledger.running())ledger.creditScore(previous,Math.min(pcm,Math.max(0,now-observedAt)));
        boolean recording=engine.hasRecordingOutput(),ended=!recording&&ledger.running();
        if(recording)ledger.rendered(scene,now);else ledger.silence(now);
        previous=scene;observedAt=now;
        if(ended||now-savedAt>=30000)persist(now);
    }
    void silence(long now){
        if(previous==null&&!ledger.running())return;
        previous=null;ledger.silence(now);persist(now);
    }
    private void persist(long now){
        savedAt=now;SharedPreferences.Editor edit=store.edit().clear().putBoolean("enabled",ledger.enabled());
        for(String key:ListeningLedger.KEYS){long t=ledger.millis(key,now);if(t>0)edit.putLong(key,t);}
        edit.apply();
    }
}
