package io.domc.stillwave;
import android.content.Context;import android.graphics.Canvas;import android.animation.ValueAnimator;import android.os.SystemClock;
/** Observe the posted Android callbacks, not private view or clock properties. */
public final class ImmersionProbe {
  static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
  static final Canvas canvas=new Canvas();
  static void frame(ImmersionView v,boolean running){
    for(int k=0;k<8;k++){SystemClock.time+=9;v.onDraw(canvas);}
    check(v.posted.size()==(running?1:0),"queued frame count "+v.posted.size()+" wanted "+running);
  }
  static void cancel(ImmersionView v,Runnable stale){check(v.posted.isEmpty(),"queued animation not removed");int n=v.invalidations;stale.run();check(v.invalidations==n&&v.posted.isEmpty(),"old callback animates after closure");}
  public static void main(String[] args){
    Context c=new Context();PlaybackService.State s=new PlaybackService.State();
    ImmersionView portrait=new ImmersionView(c);portrait.setSignalSource(()->new AudioVisualSignal.Frame(.3f,.2f,.15f,.4f));portrait.setPlayback(s);frame(portrait,false);portrait.onAttachedToWindow();frame(portrait,true);
    Runnable old=portrait.posted.get(0);portrait.onDetachedFromWindow();cancel(portrait,old);
    ImmersionView landscape=new ImmersionView(c);landscape.setSignalSource(()->new AudioVisualSignal.Frame(.3f,.2f,.15f,.4f));landscape.w=400;landscape.h=200;landscape.setActive(false);landscape.setPlayback(s);landscape.onAttachedToWindow();frame(landscape,false);
    landscape.setActive(true);frame(landscape,true);
    for(int i=0;i<50;i++){
      old=landscape.posted.get(0);
      switch(i%7){
        case 0:landscape.shown=false;landscape.onVisibilityAggregated(false);break;
        case 1:landscape.window=8;landscape.onWindowVisibilityChanged(8);break;
        case 2:landscape.setActive(false);break;
        case 3:s.playing=false;landscape.setPlayback(s);break;
        case 4:s.loading=true;landscape.setPlayback(s);break;
        case 5:s.masterVolume=0;landscape.setPlayback(s);break;
        default:ValueAnimator.enabled=false;landscape.setPlayback(s);break;
      }
      cancel(landscape,old);frame(landscape,false);
      s.playing=true;s.loading=false;s.masterVolume=1;ValueAnimator.enabled=true;landscape.shown=true;landscape.window=0;
      landscape.onVisibilityAggregated(true);landscape.onWindowVisibilityChanged(0);landscape.setActive(true);landscape.setPlayback(s);landscape.setNightMode(i%2==0);frame(landscape,true);
    }
    old=landscape.posted.get(0);landscape.onDetachedFromWindow();cancel(landscape,old);
    System.out.println("PASS: actual ImmersionView callback cancellation on detach, replacement at rotated dimensions, activity/ancestor/window hiding, pause/loading, mute, reduced motion; no duplicate queued frames. Android lifecycle simulated.");
  }
}
