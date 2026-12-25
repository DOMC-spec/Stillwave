package io.domc.stillwave;
import android.content.*;
/** Exercise the two Android registrations, not an idealized state diagram. */
public class DawnAlarmHost {
 static void ok(boolean b,String why){if(!b)throw new AssertionError(why);}
 static Context c;
 static Intent early,main;
 static void arm(){c=new Context(); AlarmTime.Preview p=AlarmHost.inFuture();
   ok(AlarmScheduler.scheduleAt(c,p,"nature",.55f,.5f,true),"arm ritual");
   for(var e:c.am.times.entrySet()){
     if(e.getValue()==p.at)main=e.getKey().i;
     if(e.getValue()==p.at-300000)early=e.getKey().i;
   }
   ok(c.am.times.size()==2&&main!=null&&early!=null,"two distinct exact clocks");
 }
 static void at(long delta){c.p.data.put("at",System.currentTimeMillis()+delta);}
 static Intent deliver(Intent i){return AlarmScheduler.consume(c,i);}
 static void loseProcess()throws Exception{
    for(String f:new String[]{"dispatch","active","justScheduled"}){
        java.lang.reflect.Field field=AlarmScheduler.class.getDeclaredField(f);field.setAccessible(true);field.set(null,null);
    }
 }
 public static void main(String[] args)throws Exception{
  arm();ok(deliver(main)==null&&deliver(early)==null,"early broadcasts");
  at(250_000);Intent pre=deliver(early);ok(pre!=null&&deliver(early)==null,"single dawn");
  ok(c.am.times.size()==1&&AlarmScheduler.take(c,pre)&&!AlarmScheduler.take(c,pre),"pre ticket once + main still armed");
  at(-1);Intent finalWake=deliver(main);ok(finalWake!=null&&deliver(early)==null&&deliver(main)==null,"main independent once");
  ok(AlarmScheduler.take(c,finalWake)&&!AlarmScheduler.take(c,finalWake),"main service ticket once");
  arm();at(250000);pre=deliver(early);at(-1);finalWake=deliver(main);
  ok(!AlarmScheduler.take(c,pre)&&AlarmScheduler.take(c,finalWake),"inverted service queue");
  arm();at(-1);ok(deliver(early)==null&&deliver(main)!=null,"late dawn cannot interfere with final");
  arm();at(250000);pre=deliver(early);AlarmScheduler.cancel(c);
  ok(!AlarmScheduler.take(c,pre)&&deliver(main)==null&&c.am.times.isEmpty(),"cancel in dispatch gap");
  arm();at(250000);pre=deliver(early);ok(AlarmScheduler.take(c,pre),"pre play");
  AlarmScheduler.dismissDelivery(c,pre.getStringExtra(AlarmScheduler.ID));
  at(-1);ok(deliver(main)==null,"dismissing active dawn removed upcoming main");
  arm();at(250000);pre=deliver(early);Intent oldMain=main;
  ok(AlarmScheduler.scheduleAt(c,AlarmHost.inFuture(),"sleep",.55f,.5f,false),"replace queued");
  ok(!AlarmScheduler.take(c,pre)&&deliver(oldMain)==null&&c.am.times.size()==1,"replaced ticket and main");
  arm();at(250000);pre=deliver(early);c.am.exact=false;ok(!AlarmScheduler.take(c,pre),"permission revoked in dispatch gap");c.am.exact=true;
  arm();at(250000);pre=deliver(early);android.provider.Settings.Global.boot++;ok(!AlarmScheduler.take(c,pre)&&deliver(main)==null,"new boot");
  arm();at(250000);pre=deliver(early);loseProcess();
  ok(!AlarmScheduler.take(c,pre)&&deliver(early)==null,"no queued pre replay after process death");at(-1);ok(AlarmScheduler.take(c,deliver(main)),"process died but final still authorized");
  arm();at(250000);pre=deliver(early);AlarmScheduler.dispatchFailed(c,pre);ok(!AlarmScheduler.take(c,pre),"undispatched still authorized");at(-1);ok(AlarmScheduler.take(c,deliver(main)),"failed prelude disarmed final");
  arm();Intent beforeFail=main;c.am.failIn=2;
  ok(!AlarmScheduler.scheduleAt(c,AlarmHost.inFuture(),"relax",.4f,1,true)&&c.am.times.size()==2,"partial registration leaked or cancelled old");
  at(-1);ok(AlarmScheduler.take(c,deliver(beforeFail)),"quota failure erased previous morning");
  arm();at(-300001);ok(deliver(early)==null&&deliver(main)==null,"stale at both stages");
  arm();java.time.ZonedDateTime t=java.time.ZonedDateTime.now().plusMinutes(2);
  AlarmTime.Preview near=AlarmTime.preview(System.currentTimeMillis(),java.time.ZoneId.systemDefault(),t.getHour(),t.getMinute());
  ok(AlarmScheduler.scheduleAt(c,near,"nature",.5f,.5f,true)&&c.am.times.size()==1&&!AlarmScheduler.hasDawn(c),"no catch-up when armed inside five minutes");
  System.out.println("PASS: optional dawn/independent final; schedule, order, cancel, expiry, partial rollback, process loss, replay and permission boundaries.");
 }
}
