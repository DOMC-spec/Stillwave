package io.domc.stillwave;
import android.view.*;import android.view.accessibility.*;import android.widget.*;import java.util.*;
/** User-facing controls (tree and progress callbacks) with the same host Android stand-ins. */
public final class FourWayProbe{
  static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
  static final class State implements BalanceMixerView.Listener{
    long revision; int calls;boolean swapOnNoise;float[] levels={0,0,0,0};final BalanceMixerView v=new BalanceMixerView(new android.content.Context(),this);
    void show(){v.showLevels(levels[0],levels[1],levels[2],levels[3],revision);}
    public boolean isCurrent(long r){return r==revision;}
    public void noise(float white,float ocean){calls++;if(swapOnNoise){revision++;levels=new float[]{0,.10f,.40f,.21f};swapOnNoise=false;}else{levels[0]=white;levels[1]=ocean;}show();}
    public void music(float volume){calls++;levels[2]=volume;show();}
    public void layer(int ch,float x){calls++;levels[ch]=x;show();}
  }
  static void find(View v,List<SeekBar> sliders,List<View> pads){
    if(v.getVisibility()!=View.VISIBLE)return;
    if(v instanceof SeekBar)sliders.add((SeekBar)v);
    if(v.getContentDescription()!=null&&v.getContentDescription().startsWith("Поле баланса"))pads.add(v);
    if(v instanceof LinearLayout)for(View c:((LinearLayout)v).kids)find(c,sliders,pads);
  }
  public static void main(String[] args){
    State state=new State();state.show();List<SeekBar> sl=new ArrayList<>();List<View> pads=new ArrayList<>();find(state.v,sl,pads);
    check(pads.size()==1,"missing accessible balance field");View pad=pads.get(0);
    pad.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK,null);pads.clear();sl.clear();find(state.v,sl,pads);
    check(sl.size()==4&&state.calls==0,"opening made a write / missing exact channels");
    Random r=new Random(5305771);int stale=0,edited=0;
    for(int i=0;i<2048;i++){
      state.revision++;for(int q=0;q<4;q++)state.levels[q]=r.nextInt(101)/100f;
      state.show();int ch=r.nextInt(4);SeekBar b=sl.get(ch);b.simStart();
      boolean staleInput=r.nextBoolean();int next=r.nextInt(101),before=state.calls;
      if(staleInput){state.revision++;if(r.nextBoolean())state.show();stale++;}else edited++;
      float[] original=state.levels.clone();b.simUser(next);b.simStop();state.show();
      for(int q=0;q<4;q++)check(state.levels[q]==(q==ch&&!staleInput?next/100f:original[q]),"cross-channel or stale edit "+i+"/"+q);
      if(staleInput)check(state.calls==before,"stale pointer emitted a write");
    }
    state.revision++;state.levels=new float[]{1,0,0,0};state.show();state.swapOnNoise=true;
    pad.onTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN,276,24));
    check(Arrays.equals(state.levels,new float[]{0,.10f,.40f,.21f}),"second axis from old gesture corrupted replacement scene");
    pad.onTouchEvent(new MotionEvent(MotionEvent.ACTION_MOVE,25,275));
    pad.onTouchEvent(new MotionEvent(MotionEvent.ACTION_UP,25,275));
    check(Arrays.equals(state.levels,new float[]{0,.10f,.40f,.21f}),"unfinished gesture survived replacement");
    System.out.println("PASS: "+edited+" single-channel writes + "+stale+" stale drags on four sliders; reentrant whole-mix replacement between X and Y; framework widgets simulated.");
  }
}
