package io.domc.stillwave;

import java.util.Map;

/** Device-local aggregates only: no timestamps, session history, steps, light values or account. */
final class ListeningLedger {
    static final String[] KEYS={"focus","relax","sleep","nature","walk","wake"};
    private static final long LIMIT=100L*366*24*60*60*1000;
    private final long[] totals=new long[KEYS.length];
    private boolean enabled;
    private int active=-1;
    private long since;
    ListeningLedger(Map<String,?> saved){
        enabled=Boolean.TRUE.equals(saved.get("enabled"));
        for(int i=0;i<KEYS.length;i++){
            Object v=saved.get(KEYS[i]);
            if(v instanceof Long && (Long)v>=0 && (Long)v<=LIMIT)totals[i]=(Long)v;
        }
    }
    boolean running(){return active>=0;}
    boolean enabled(){return enabled;}
    void setEnabled(boolean on,long now){
        if(!on)silence(now);
        enabled=on;
    }
    void reset(long now){java.util.Arrays.fill(totals,0);since=now;}
    private int index(String scene){for(int i=0;i<KEYS.length;i++)if(KEYS[i].equals(scene))return i;return -1;}
    long millis(String scene,long now){
        int i=index(scene);if(i<0)return 0;
        long elapsed=active==i && now>=since?Math.min(LIMIT,now-since):0;
        return Math.min(LIMIT,totals[i]+elapsed);
    }
    void silence(long now){
        if(active>=0)totals[active]=millis(KEYS[active],now);
        active=-1;
    }
    void creditScore(String scene,long ms){
        int i=index(scene);
        if(enabled&&i>=0&&ms>0)totals[i]=Math.min(LIMIT,totals[i]+Math.min(ms,LIMIT));
    }
    void rendered(String scene,long now){
        int i=index(scene);
        if(!enabled||i==active)return;
        silence(now);active=i;since=now;
    }
}
