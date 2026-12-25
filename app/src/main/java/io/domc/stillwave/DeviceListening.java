package io.domc.stillwave;

import android.content.Context;
import android.content.SharedPreferences;

/** Owned by the service main looper. No wall clock and no active interval persisted across process death. */
final class DeviceListening {
    private final SharedPreferences store;
    final ListeningLedger ledger;
    private long savedAt;
    DeviceListening(Context app){
        store=app.getSharedPreferences("listening_totals_v1",Context.MODE_PRIVATE);
        ledger=new ListeningLedger(store.getAll());
    }
    void enabled(boolean on,long now){ledger.setEnabled(on,now);persist(now);}
    void clear(long now){ledger.reset(now);persist(now);}
    void render(String scene,long now){
        if(!ledger.enabled())return;
        ledger.rendered(scene,now);
        if(now-savedAt>=30000)persist(now);
    }
    void silence(long now){
        if(!ledger.running())return;
        ledger.silence(now);persist(now);
    }
    private void persist(long now){
        savedAt=now;SharedPreferences.Editor edit=store.edit().clear().putBoolean("enabled",ledger.enabled());
        for(String key:ListeningLedger.KEYS){long t=ledger.millis(key,now);if(t>0)edit.putLong(key,t);}
        edit.apply();
    }
}
