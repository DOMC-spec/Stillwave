package io.domc.stillwave;
import android.content.*;import android.view.*;import android.view.accessibility.*;import android.widget.*;import java.util.*;
public class UiHost {
 static void ck(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static class Pref implements SharedPreferences{Map<String,Object> data;Pref(Map<String,Object> seed){data=seed;}
   public boolean getBoolean(String k,boolean b){return (boolean)data.getOrDefault(k,b);}public Editor edit(){return new E();}
   class E implements Editor {String k;boolean b;public Editor putBoolean(String key,boolean value){k=key;b=value;return this;}public void apply(){data.put(k,b);}}}
 static void prefs(){
   Map<String,Object> data=new HashMap<>();Pref p=new Pref(data);ck(!MixerPresentation.isPad(p),"default");for(int i=0;i<1000;i++){boolean b=i%2==0;MixerPresentation.setPad(p,b);ck(MixerPresentation.isPad(new Pref(data))==b,"reopen");}
   data.put("mixer_layout_v2","bad");ck(!MixerPresentation.isPad(new Pref(data)),"corrupt should default to detailed without write");
 }
 static final class State implements BalanceMixerView.Listener {
   boolean wake=false;float white=.20f,ocean=.20f,music=.20f;int edits=0;BalanceMixerView v;
   long revision=1;public boolean isCurrent(long viewRevision){return revision==viewRevision;} void refresh(){v.showLevels(white,ocean,wake?0:music,wake?music:0,revision);}
   public void noise(float a,float b){edits++;white=a;ocean=b;refresh();}
   public void music(float m){edits++;music=m;refresh();}
 }
 static void evt(View pad,int a,float x,float y){pad.onTouchEvent(new MotionEvent(a,x,y));}
 static void testing(boolean race,boolean refreshFirst){
   State s=new State();s.v=new BalanceMixerView(new Context(),s);s.refresh();View pad=s.v.kids.get(2);
   if(race){
     evt(pad,MotionEvent.ACTION_DOWN,150f,225.6f);ck(s.edits==0,"unchanged down wrote levels");
     s.wake=true;s.revision++;s.white=.0f;s.ocean=.68f;s.music=.01f;if(refreshFirst)s.refresh();
     evt(pad,MotionEvent.ACTION_MOVE,150,210);evt(pad,MotionEvent.ACTION_UP,150,208);
     ck(s.music==.01f,"old sleep gesture changed newly triggered wake signal from .01 to "+s.music);
     return;
   }
   for(int i=0;i<100;i++)s.refresh();ck(s.edits==0,"refresh mutated");
   ck(pad.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK,null),"A11y open");ck(s.v.kids.get(5).getVisibility()==View.VISIBLE,"Axes not visible");ck(s.edits==0,"disclosure changed mix");
   boolean mouse=pad.onTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN,-1,125));ck(!mouse&&s.edits==0,"outside-touch leak");
   evt(pad,MotionEvent.ACTION_DOWN,150,225.6f);ck(s.edits==0,"stationary down mutated independent levels");evt(pad,MotionEvent.ACTION_MOVE,150,100);float before=s.music;ck(s.white==.20f&&s.ocean==.20f&&before>.60,"vertical only");
   evt(pad,MotionEvent.ACTION_CANCEL,0,0);evt(pad,MotionEvent.ACTION_MOVE,220,220);evt(pad,MotionEvent.ACTION_UP,220,220);ck(s.music==before&&s.white==.20f,"canceled pointer still moved setting");
   evt(pad,MotionEvent.ACTION_DOWN,276,24);evt(pad,MotionEvent.ACTION_UP,276,24);ck(s.white==0&&s.ocean==1&&s.music==1,"reentrant rendering lost component of edit");
   ck(!pad.onKeyDown(KeyEvent.KEYCODE_DPAD_UP,new KeyEvent()),"focus trapped on upper boundary"); int n=s.edits;ck(pad.onKeyDown(KeyEvent.KEYCODE_ENTER,new KeyEvent())&&s.edits==n,"opening focus mutated");
   System.out.println("PASS: actual view with host Android widget stand-ins; read-only refresh, accessible expansion, out-of-bounds touch, independent vertical track, cancel, synchronous callbacks, endpoint/focus");
 }
 static void redraw(){
   State s=new State();s.v=new BalanceMixerView(new Context(),s);s.white=.03f;s.ocean=.04f;s.refresh();View pad=s.v.kids.get(2);
   int before=pad.invalidations;
   // Same integer labels, different X after real automatic daytime→evening multiplier.
   s.white=.03f*.9f;s.ocean=.04f*1.05f;s.refresh();ck(pad.invalidations>before,"X moved 57 → 61 with unchanged percentage labels, pad did not invalidate");ck(s.edits==0,"redraw mutated");
 }
 static void axisRace(boolean refreshFirst){
   State s=new State();s.v=new BalanceMixerView(new Context(),s);s.refresh();View pad=s.v.kids.get(2);pad.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK,null);
   SeekBar y=(SeekBar)((LinearLayout)s.v.kids.get(5)).kids.get(3);y.simStart();y.simUser(40);ck(s.music==.4f,"ordinary exact slider edit failed");
   s.wake=true;s.revision++;s.white=.0f;s.ocean=.68f;s.music=.01f;if(refreshFirst)s.refresh();
   y.simUser(99);y.simUser(100);y.simStop();ck(s.music==.01f,"stale exact-axis gesture changed new music");
   s.refresh();y.simUser(50);ck(s.music==.5f,"new keyboard/accessibility edit refused");
 }
 public static void main(String[] args){if(args.length==0)testing(false,false);else if(args[0].equals("race")){testing(true,true);testing(true,false);axisRace(true);axisRace(false);}else if(args[0].equals("redraw"))redraw();else prefs();}
}
