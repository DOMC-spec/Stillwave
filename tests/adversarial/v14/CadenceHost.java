package io.domc.stillwave;

/** Millisecond clock, timestamps from the same monotonic domain as Android SensorEvent. */
public final class CadenceHost {
    private static void ok(boolean v,String m){if(!v)throw new AssertionError(m);}
    public static void main(String[] args){
        Cadence c=new Cadence(); long now=29000;float bpm=c.update(now,90f);
        ok(bpm==90f&&!c.walking(now),"no activity before steps");
        for(int i=0;i<32;i++){
            now+=500;c.step(now);c.step(now);c.step(now-75);
            float next=c.update(now,90f);
            ok(next>=bpm&&next-bpm<5,"surge/duplicate or reordered step");
            bpm=next;
        }
        ok(c.walking(now)&&bpm>117&&bpm<=120,"expected a steady 120 steps/min: "+bpm);
        for(int i=0;i<22;i++){
            now+=500;float next=c.update(now,90f);ok(Math.abs(next-bpm)<5,"stale tempo jumped");bpm=next;
        }
        ok(!c.walking(now)&&bpm<92&&bpm>=90,"stale estimate should return to manual");
        c.clear();now+=5000;c.step(now);c.step(now+20);c.step(now+40);
        ok(!c.walking(now+50)&&c.update(now+50,70)==70,"bounce or stale cadence after reset");
        System.out.println("PASS: step cadence, monotonic filtering, bounded smoothing and stale manual fallback");
    }
}
