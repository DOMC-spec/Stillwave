package io.domc.stillwave;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;
import java.util.function.Supplier;

final class ReactiveViewProbe{
    static final Canvas canvas=new Canvas();
    static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
    static final class Meter implements Supplier<AudioVisualSignal.Frame>{
        int reads;
        final AudioVisualSignal.Frame beat=new AudioVisualSignal.Frame(.27f,.62f,.22f,.8f);
        AudioVisualSignal.Frame now=AudioVisualSignal.SILENT;
        public AudioVisualSignal.Frame get(){reads++;return now;}
    }
    static long draw(ImmersionView v){v.onDraw(canvas);return canvas.h;}
    static long next(ImmersionView v){
        SystemClock.time+=35;if(!v.posted.isEmpty())v.posted.remove(0).run();return draw(v);
    }
    static MotionEvent xy(int action,int id,float x,float y){return new MotionEvent(action,0,new int[]{id},new float[]{x},new float[]{y});}
    static void cancelDoesNotCommitDrag(){
        Meter m=new Meter();m.now=m.beat;PlaybackService.State s=new PlaybackService.State();
        ImmersionView a=new ImmersionView(new Context()),b=new ImmersionView(new Context());
        for(ImmersionView v:new ImmersionView[]{a,b}){v.setSignalSource(m);v.setPlayback(s);v.onAttachedToWindow();draw(v);}
        a.onTouchEvent(xy(0,7,30,30));a.onTouchEvent(xy(2,7,140,100));
        a.onTouchEvent(new MotionEvent(5,1,new int[]{7,91},new float[]{140,60},new float[]{100,60}));
        for(int i=0;i<8;i++){SystemClock.time+=35;ok(draw(a)==draw(b),"second pointer left a pan target");}
        a.onTouchEvent(xy(0,123,30,30));a.onTouchEvent(xy(2,123,140,100));a.onTouchEvent(xy(3,123,140,100));
        for(int i=0;i<8;i++){SystemClock.time+=35;ok(draw(a)==draw(b),"cancel left a pan target");}
        a.onTouchEvent(xy(0,123,30,30));a.onTouchEvent(xy(2,123,140,100));a.onTouchEvent(xy(1,123,140,100));
        SystemClock.time+=35;ok(draw(a)!=draw(b),"committed drag had no effect in the actual View");
        a.onDetachedFromWindow();b.onDetachedFromWindow();
    }
    public static void main(String[] args){
        cancelDoesNotCommitDrag();
        Meter m=new Meter();ImmersionView v=new ImmersionView(new Context());PlaybackService.State s=new PlaybackService.State();
        s.levels[3]=.4f;v.setSignalSource(m);v.setPlayback(s);draw(v);ok(m.reads==0,"invisible sampled meter");
        v.onAttachedToWindow();long held=draw(v);int inv=v.invalidations;
        for(int i=0;i<8;i++){SystemClock.time+=450;v.setPlayback(s);ok(draw(v)==held&&v.posted.isEmpty(),"silent geometry/queue");}
        ok(v.invalidations==inv,"silent snapshot requested repaint");
        m.now=m.beat;v.setPlayback(s);ok(v.invalidations>inv,"new audible snapshot didn't restart");draw(v);
        long prev=next(v);ok(next(v)!=prev&&v.posted.size()==1,"audible ink didn't move");
        held=draw(v);m.now=AudioVisualSignal.SILENT;ok(next(v)==held&&v.posted.isEmpty(),"last actual sounding frame not frozen");
        ok(!v.performClick()&&draw(v)==held,"silence gained a pulse");
        s.playing=false;v.setPlayback(s);m.now=m.beat;int reads=m.reads;SystemClock.time+=60000;
        ok(draw(v)==held&&m.reads==reads&&v.posted.isEmpty(),"pause polled/advanced");
        s.playing=true;s.masterVolume=0;v.setPlayback(s);ok(draw(v)==held&&m.reads==reads&&v.posted.isEmpty(),"explicit mute changed held picture");
        s.masterVolume=1;ValueAnimator.enabled=false;v.setPlayback(s);ok(!v.onTouchEvent(xy(0,8,90,90)),"reduced motion claimed gesture");
        ok(draw(v)==held&&m.reads==reads,"reduced motion advanced/polled");
        ValueAnimator.enabled=true;v.setPlayback(s);ok(draw(v)==held,"resume time caught up");
        v.onTouchEvent(xy(0,7,30,30));v.onTouchEvent(xy(2,7,140,100));
        // A second finger cancels this gesture; it cannot become a fresh tap when lifted.
        v.onTouchEvent(new MotionEvent(5,1,new int[]{7,91},new float[]{140,60},new float[]{100,60}));
        v.onTouchEvent(new MotionEvent(6,0,new int[]{7,91},new float[]{140,60},new float[]{100,60}));
        v.onTouchEvent(xy(1,91,60,60));ok(v.clicks==0,"pointer-up created tap");
        v.onTouchEvent(xy(0,8,10,10));v.onTouchEvent(xy(3,8,10,10));v.onTouchEvent(xy(1,8,10,10));ok(v.clicks==0,"cancel tapped");
        v.onTouchEvent(xy(0,8,10,10));v.onTouchEvent(xy(2,97,30,20));v.onTouchEvent(xy(1,97,30,20));ok(v.clicks==0,"invalid pointer tapped");
        v.onTouchEvent(xy(0,8,10,10));v.onTouchEvent(xy(2,8,100,100));v.onTouchEvent(xy(1,8,100,100));ok(v.clicks==0,"drag tapped");
        v.onTouchEvent(xy(0,33,145,50));v.onTouchEvent(xy(1,33,146,50));ok(v.clicks==1,"tap must call accessible click");
        held=draw(v);ok(v.performClick()&&draw(v)!=held,"accessible recenter/ripple must also work");
        v.onDetachedFromWindow();reads=m.reads;draw(v);ok(m.reads==reads&&v.posted.isEmpty(),"detached meter read");
        System.out.println("PASS: actual View/geometry with fake Android. No idle redraw/queue, reacquisition, exact freeze and bounded resume; reduced motion, synthetic pointer cancel/multitouch, tap/drag and accessible recenter.");
    }
}
