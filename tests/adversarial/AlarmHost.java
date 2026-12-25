package io.domc.stillwave;
import android.content.*;import java.time.*;import java.util.*;import java.util.concurrent.*;
public class AlarmHost {
 static void ck(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static AlarmTime.Preview inFuture(){ZonedDateTime t=ZonedDateTime.now().plusMinutes(25);return AlarmTime.preview(System.currentTimeMillis(),ZoneId.systemDefault(),t.getHour(),t.getMinute());}
 static void verify() throws Exception{
  Context c=new Context();Random rng=new Random(212);ExecutorService threads=Executors.newFixedThreadPool(4);
  try{for(int j=0;j<800;j++){
   AlarmTime.Preview plan=inFuture();ck(AlarmScheduler.scheduleAt(c,plan,"sleep",.6f,.87f),"initial");Intent old=c.am.last.i;
   float m=j%4==0?0:j%4==1?1:rng.nextFloat();ck(AlarmScheduler.scheduleAt(c,plan,"nature",.43f,m),"replace");Intent live=c.am.last.i;
   ck(AlarmScheduler.consume(c,old)==null,"stale replaced token played");ck(AlarmScheduler.nextAt(c)==plan.at,"stale token erased new");
   ck(!AlarmScheduler.scheduleAt(c,plan,"sleep",Float.NaN,m),"invalid gain");ck(!AlarmScheduler.scheduleAt(c,plan,"sleep",.3f,Float.NaN),"invalid music");
   if(j%8==4){AlarmScheduler.cancel(c);ck(AlarmScheduler.consume(c,live)==null,"cancel");continue;}
   if(j%8==5){c.am.exact=false;ck(AlarmScheduler.nextAt(c)==0&&AlarmScheduler.consume(c,live)==null,"revoked");c.am.exact=true;continue;}
   if(j%8==6){android.provider.Settings.Global.boot++;ck(AlarmScheduler.nextAt(c)==0&&AlarmScheduler.consume(c,live)==null,"boot");continue;}
   if(j%8==7){c.p.data.put("at",System.currentTimeMillis()-301000);ck(AlarmScheduler.consume(c,live)==null,"expired");continue;}
   if(j%8==0){c.p.data.remove("music");m=0;} // six-layer legacy alarm lacked this key.
   c.p.data.put("at",System.currentTimeMillis()-10);ck(AlarmScheduler.nextAt(c)==0,"already due displayed as future");
   CountDownLatch start=new CountDownLatch(1);List<Future<Intent>> fs=new ArrayList<>();for(int k=0;k<4;k++)fs.add(threads.submit(()->{start.await();return AlarmScheduler.consume(c,live);}));start.countDown();
   int played=0;for(Future<Intent> f:fs){Intent wake=f.get();if(wake!=null){played++;ck((float)wake.extras.get("music")==m&&"nature".equals(wake.extras.get("scene"))&&(float)wake.extras.get("gain")==.43f,"wrong snapshot");}}
   ck(played==1,"alarm duplicated or lost: "+played);
  }}finally{threads.shutdownNow();}
  System.out.println("PASS: actual synchronized scheduler with in-memory AlarmManager/PendingIntent/preferences; 800 replacement, cancelled/expired, revoked, boot, legacy and 4-way delivery race cases");
 }
 public static void main(String[] args)throws Exception{verify();}
}
