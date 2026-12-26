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
   boolean wake=false;float[] gains={.2f,.2f,.2f,.1f};int edits=0;
   long revision=1;final BalanceMixerView v=new BalanceMixerView(new Context(),this);
   State(){refresh();}
   public boolean isCurrent(long r){return revision==r;}
   void refresh(){v.showLevels(gains[0],gains[1],gains[2],gains[3],revision);}
   public void noise(float a,float b){edits++;gains[0]=a;gains[1]=b;refresh();}
   public void music(float m){edits++;float top=Math.max(gains[2],gains[3]);if(top>0){gains[2]=(gains[2]/top)*m;gains[3]=(gains[3]/top)*m;}else gains[wake?3:2]=m;refresh();}
   public void layer(int i,float l){edits++;gains[i]=l;refresh();}
 }
 static List<View> visible(View v){List<View> r=new ArrayList<>();if(v.getVisibility()==View.VISIBLE){r.add(v);if(v instanceof LinearLayout)for(View c:((LinearLayout)v).kids)r.addAll(visible(c));}return r;}
 static View pad(State s){for(View v:visible(s.v))if(v.getContentDescription()!=null&&v.getContentDescription().startsWith("Поле баланса"))return v;throw new AssertionError("Accessible pad missing");}
 static List<SeekBar> sliders(State s){List<SeekBar> result=new ArrayList<>();for(View v:visible(s.v))if(v instanceof SeekBar)result.add((SeekBar)v);return result;}
 static void read(State s,String name,String value){for(View v:visible(s.v))if(v instanceof TextView){String t=((TextView)v).getText().replace('\n',' ');if(t.equals(name+" "+value))return;}throw new AssertionError("Missing readback: "+name+" "+value);}
 static void evt(View pad,int a,float x,float y){pad.onTouchEvent(new MotionEvent(a,x,y));}
 static void exact(){
    State s=new State();s.gains=new float[]{.15f,.35f,.48f,.19f};s.refresh();
    for(int i=0;i<100;i++)s.refresh();ck(s.edits==0,"refresh mutated");
    read(s,"Белый шум","15%");read(s,"Океан","35%");read(s,"Музыка сцены","48%");read(s,"Музыка пробуждения","19%");
    ck(sliders(s).size()==4,"precision controls not visible in explicitly opened exact balance");ck(pad(s).performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK,null),"A11y jump to exact controls");
    List<SeekBar> sliders=sliders(s);ck(sliders.size()==4&&s.edits==0,"four controls without write");
    String[] names={"Белый шум","Океан","Музыка сцены · генератор","Музыка пробуждения · генератор"};
    int[] start={15,35,48,19};
    for(int i=0;i<4;i++){SeekBar b=sliders.get(i);ck(b.getContentDescription().contains(names[i]),"accessible layer name");ck(b.getProgress()==start[i],"wrong initial progress");
       float[] old=s.gains.clone();b.simStart();b.simUser(0);b.simStop();ck(s.gains[i]==0,"0 is mute");for(int j=0;j<4;j++)if(j!=i)ck(s.gains[j]==old[j],"precision slider changed another layer");}
    ck(s.edits==4,"duplicate endpoint writes");
    s.gains=new float[]{.001f,.999f,0f,1f};s.refresh();read(s,"Белый шум","<1%");read(s,"Океан",">99%");
    System.out.println("PASS: four edge labels, four per-layer precision sliders, read-only reveal/refresh and truthful near-endpoint values");
 }
 static void testing(boolean race,boolean refreshFirst){
   State s=new State();View pad=pad(s);
   if(race){
     evt(pad,MotionEvent.ACTION_DOWN,150f,225.6f);ck(s.edits==0,"unchanged down wrote levels");
     s.wake=true;s.revision++;s.gains=new float[]{0f,.68f,0f,.01f};if(refreshFirst)s.refresh();
     evt(pad,MotionEvent.ACTION_MOVE,150,210);evt(pad,MotionEvent.ACTION_UP,150,208);
     ck(s.gains[3]==.01f,"old sleep gesture changed newly triggered wake signal");
     return;
   }
   ck(!pad.onTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN,-1,125))&&s.edits==0,"outside-touch leak");
   evt(pad,MotionEvent.ACTION_DOWN,150,225.6f);ck(s.edits==0,"stationary down mutated independent levels");evt(pad,MotionEvent.ACTION_MOVE,150,100);float before=s.gains[2];
   ck(s.gains[0]==.20f&&s.gains[1]==.20f&&before>.60f&&s.gains[3]==before*.5f,"vertical only / proportions");
   read(s,"Музыка пробуждения",Math.round(s.gains[3]*100)+"%");
   evt(pad,MotionEvent.ACTION_CANCEL,0,0);evt(pad,MotionEvent.ACTION_MOVE,220,220);evt(pad,MotionEvent.ACTION_UP,220,220);ck(s.gains[2]==before&&s.gains[0]==.20f,"canceled pointer still moved setting");
   evt(pad,MotionEvent.ACTION_DOWN,276,24);evt(pad,MotionEvent.ACTION_UP,276,24);ck(s.gains[0]==0&&s.gains[1]==1&&s.gains[2]==1&&s.gains[3]==.5f,"reentrant rendering lost component of edit");
   ck(!pad.onKeyDown(KeyEvent.KEYCODE_DPAD_UP,new KeyEvent()),"focus trapped on upper boundary"); int n=s.edits;ck(pad.onKeyDown(KeyEvent.KEYCODE_ENTER,new KeyEvent())&&s.edits==n,"opening focus mutated");
   System.out.println("PASS: protected gestures, independent axes, readback during drag, cancellation and keyboard focus");
 }
 static void redraw(){
   State s=new State();s.gains[0]=.03f;s.gains[1]=.04f;s.refresh();View pad=pad(s);int before=pad.invalidations;
   s.gains[0]=.03f*.9f;s.gains[1]=.04f*1.05f;s.refresh();ck(pad.invalidations>before,"pad ratio changed despite same labels");ck(s.edits==0,"redraw mutated");
 }
 static void axisRace(boolean refreshFirst){
   State s=new State();pad(s).performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK,null);
   SeekBar y=sliders(s).get(3);y.simStart();y.simUser(40);ck(s.gains[3]==.4f,"ordinary exact slider edit failed");
   s.wake=true;s.revision++;s.gains=new float[]{0,.68f,0,.01f};if(refreshFirst)s.refresh();
   y.simUser(99);y.simUser(100);y.simStop();ck(s.gains[3]==.01f,"stale exact gesture changed new music");
   s.refresh();y.simUser(50);ck(s.gains[3]==.5f,"new keyboard/accessibility edit refused");
   y.simStart();s.v.setEditingEnabled(false);s.refresh();s.v.setEditingEnabled(true);y.simUser(0);y.simStop();ck(s.gains[3]==.5f,"disconnect/reconnect accepted stale gesture");
 }
 public static void main(String[] args){if(args.length==0){exact();testing(false,false);}else if(args[0].equals("race")){testing(true,true);testing(true,false);axisRace(true);axisRace(false);}else if(args[0].equals("redraw"))redraw();else prefs();}
}
