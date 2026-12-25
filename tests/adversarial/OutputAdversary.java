package io.domc.stillwave;
import java.util.*;
public class OutputAdversary{
 static final Random rng=new Random(993871);
 static void ck(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static void near(float v,double x,String msg){ck(Float.isFinite(v)&&Math.abs(v-x)<0.000002,msg+": "+v+" vs "+x);}
 static float rv(){int x=rng.nextInt(8);return x==0?0:x==1?1:x==2?Float.MIN_VALUE:rng.nextFloat();}
 static class Mem implements PlaybackOutput.Settings{boolean shared;float volume;int writes;public boolean sharedAudio(){return shared;}public float masterVolume(){return volume;}public void saveSharedAudio(boolean s){writes++;shared=s;}public void saveMasterVolume(float f){writes++;volume=f;}}
 static class Audio implements PlaybackOutput.FocusBackend{boolean grant;long held=0;int asks,releases;Set<Long> tokens=new HashSet<>();public boolean acquire(long t){ck(held==0,"double focus");ck(t!=0&&tokens.add(t),"reused token");asks++;if(grant)held=t;return grant;}public void abandon(long t){ck(held==t&&t!=0,"abandon unheld");held=0;releases++;}}
 static class Envelope{double from,to;long at,duration;double val(long t){return duration==0?to:from+(to-from)*Math.min(1,Math.max(0,(t-at)/(double)duration));}void set(double target,long n,long d){from=val(n);to=target;at=n;duration=d;}}
 static void test(){
  Mem s=new Mem();s.volume=1;Audio a=new Audio();PlaybackOutput p=new PlaybackOutput(s,a);Envelope model=new Envelope();model.to=1;boolean shared=false;float target=1;long n=0;boolean active=false;
  for(int i=0;i<100000;i++){n+=rng.nextInt(27);int event=rng.nextInt(12);a.grant=rng.nextBoolean();
   if(event<4){float v=rv();int f=a.asks;ck(p.setMasterVolume(v,n,active),"valid vol");ck(a.asks==f,"master affected focus");if(v!=target)model.set(v,n,active?160:0);target=v;}
   else if(event==4){boolean next=rng.nextBoolean();int asks=a.asks;boolean shouldAsk=!next&&next!=shared&&active&&a.held==0;boolean expect=!shouldAsk||a.grant;
    boolean ok=p.setSharedAudio(next,active);ck(ok==expect,"policy result");ck(a.asks-asks==(shouldAsk?1:0),"unexpected focus request");shared=next;if(!ok){active=false;p.releaseFocus();p.settleMaster(n);model.set(target,n,0);}ck(a.held==0||!next,"claimed in shared");}
   else if(event==5){int asks=a.asks;boolean need=!shared&&a.held==0;boolean ok=p.ensureFocus();ck(ok==(!need||a.grant),"start grant");ck(a.asks-asks==(need?1:0),"request count");active=ok;}
   else if(event==6||event==7){if(a.held!=0)ck(p.handlesFocusLoss(a.held),"ignored genuine loss");long lost=a.held;p.releaseFocus();p.settleMaster(n);model.set(target,n,0);active=false;ck(!p.handlesFocusLoss(lost),"stale loss accepted");}
   else if(event==8){float bad=new float[]{Float.NaN,Float.NEGATIVE_INFINITY,Float.POSITIVE_INFINITY,-1,1.1f}[rng.nextInt(5)];int writes=s.writes;ck(!p.setMasterVolume(bad,n,active)&&s.writes==writes,"persisted invalid master");}
   else if(event==9){long t=1+rng.nextInt(i+1);ck(p.handlesFocusLoss(t)==(!shared&&a.held!=0&&t==a.held),"stale token policy");}
   else if(event==10){p.releaseFocus();a=new Audio();p=new PlaybackOutput(s,a);active=false;model=new Envelope();model.to=target;ck(a.asks==0&&!p.handlesFocusLoss(0),"process recreation focus");}
   ck(p.sharedAudio()==shared&&s.shared==shared,"shared persistence");near(p.masterVolume(),target,"target");near(s.volume,target,"persisted");near(p.gainAt(n),model.val(n),"ramp reference");ck(p.gainAt(n)>=0&&p.gainAt(n)<=1,"master amplification");
  }
  System.out.println("PASS: 100000 serialized output events at seed 993871 vs independent double envelope/focus-lease model: toggles, denied grabs, old callbacks, mutes, process recreation and invalid levels.");
 }
 public static void main(String[] args){test();}
}
