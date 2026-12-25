package io.domc.stillwave;
import android.graphics.Canvas;import android.os.SystemClock;import android.animation.ValueAnimator;import android.content.Context;import java.util.*;
final class LiveView{
 static final Canvas canvas=new Canvas();static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
 static long draw(ImmersionView v){v.onDraw(canvas);return canvas.h;}
 static void cadence(int display,boolean landscape){
  ImmersionView v=new ImmersionView(new Context());v.setSignalSource(()->new AudioVisualSignal.Frame(.3f,.2f,.15f,.4f));PlaybackService.State s=new PlaybackService.State();v.w=landscape?830:393;v.h=landscape?393:830;SystemClock.time=0;v.setPlayback(s);draw(v);ok(v.posted.isEmpty(),"cold view animating");v.onAttachedToWindow();draw(v);int draws=0,lastPaint=v.invalidations;long nextVSync=0,h=canvas.h;Set<Long> seen=new HashSet<>();
  for(int ms=0;ms<=10000;ms++){SystemClock.time=ms;if(!v.posted.isEmpty()&&v.due<=ms){Runnable r=v.posted.remove(0);r.run();}if(ms*1000>=nextVSync){nextVSync+=Math.round(1000000.0/display);if(v.invalidations>lastPaint){lastPaint=v.invalidations;draw(v);draws++;seen.add(canvas.h);}}ok(v.posted.size()<=1,"duplicate scheduled callback");}
  double fps=draws/10.;System.out.println("simulated display "+display+"Hz, "+(landscape?"landscape":"portrait")+", distinct geometric states="+seen.size()+"/"+draws+", cadence="+fps+" fps; not device performance");ok(fps>=23.5&&fps<=30.3&&seen.size()>draws*.98,"cadence/geometry not moving");
  for(int i=0;i<64;i++){ok(v.posted.size()==1,"expected a single active callback");Runnable stale=v.posted.get(0);int branch=i%8;
   switch(branch){case 0:s.playing=false;v.setPlayback(s);break;case 1:s.loading=true;v.setPlayback(s);break;case 2:s.masterVolume=0;v.setPlayback(s);break;case 3:s.levels[6]=0;v.setPlayback(s);break;case 4:v.setActive(false);break;case 5:v.shown=false;v.onVisibilityAggregated(false);break;case 6:v.window=8;v.onWindowVisibilityChanged(8);break;case 7:ValueAnimator.enabled=false;v.setPlayback(s);break;}
   ok(v.posted.isEmpty(),"queue leftover on suspend type "+branch);int inv=v.invalidations;long staticInk=draw(v);for(int j=0;j<4;j++){SystemClock.time+=61234;stale.run();ok(draw(v)==staticInk,"frozen art drifted");ok(v.posted.isEmpty()&&inv==v.invalidations,"stale frame called back after suspension");}
   s.playing=true;s.loading=false;s.masterVolume=1;s.levels[6]=.7f;ValueAnimator.enabled=true;v.shown=true;v.window=0;v.setActive(true);v.onVisibilityAggregated(true);v.onWindowVisibilityChanged(0);v.setPlayback(s);draw(v);
  }
  v.onDetachedFromWindow();draw(v);ok(v.posted.isEmpty(),"detached view kept animating");
 }
 public static void main(String[] args){for(int hz:new int[]{60,90,120})for(boolean landscape:new boolean[]{false,true})cadence(hz,landscape);System.out.println("PASS: real View and Canvas geometry generation with Android time/visibility/queue simulated; 384 suspension/resume sequences plus detach.");}
}
