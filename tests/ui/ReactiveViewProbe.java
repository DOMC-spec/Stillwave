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
    static void dialogFocus(){
        Meter m=new Meter();m.now=m.beat;PlaybackService.State s=new PlaybackService.State();
        ImmersionView v=new ImmersionView(new Context());v.setSignalSource(m);v.setPlayback(s);v.onAttachedToWindow();
        draw(v);long held=next(v);ok(v.posted.size()==1,"playing before dialog");
        // Explicit suspension includes the gap before Android transfers focus to the dialog.
        v.setCovered(true);int reads=m.reads,inv=v.invalidations;
        ok(v.posted.isEmpty()&&draw(v)==held&&m.reads==reads,"queued draw before dialog gets window focus");
        v.onWindowFocusChanged(false);v.setCovered(false);
        ok(v.posted.isEmpty(),"dialog focus loss left the animation queued");
        for(int i=0;i<5;i++){
            SystemClock.time+=450;v.setPlayback(s);
            ok(draw(v)==held&&m.reads==reads&&v.invalidations==inv&&v.posted.isEmpty(),"art advanced behind a dialog");
        }
        // Dismissed in background, then a late service disconnect/rebind and a paused transport.
        v.setActive(false);v.onWindowFocusChanged(true);v.setPlayback(null);
        s.playing=false;v.setPlayback(s);v.setActive(true);SystemClock.time+=30000;
        ok(draw(v)==held&&v.posted.isEmpty()&&m.reads==reads,"dismiss/rebind restarted paused drawing");
        s.playing=true;v.setPlayback(s);
        ok(draw(v)==held&&v.posted.size()==1&&next(v)!=held,"visible playback must resume without catching up");
        v.onWindowFocusChanged(false);
        ok(v.posted.isEmpty(),"an unrelated overlay must cancel even without an explicit dialog gate");
        v.onDetachedFromWindow();
    }
    static void sameSignalDifferentStyle(){
        for(boolean print:new boolean[]{false,true})for(String id:new String[]{"focus","walk","sleep","relax","nature","dawn"}){
            Meter m=new Meter();m.now=m.beat;PlaybackService.State s=new PlaybackService.State();
            s.scene=id;s.waking="dawn".equals(id);
            ImmersionView a=new ImmersionView(new Context()),b=new ImmersionView(new Context());
            for(ImmersionView v:new ImmersionView[]{a,b}){
                s.lofi=v==b;
                v.setStyle(print?ImmersionStyle.PRINT:ImmersionStyle.CLOTH);v.setSignalSource(m);v.setPlayback(s);v.onAttachedToWindow();draw(v);
            }
            long one=0,two=0;
            for(int i=0;i<35;i++){SystemClock.time+=35;one=draw(a);two=draw(b);}
            boolean active="walk".equals(id)||"focus".equals(id);
            ok((one!=two)==active,id+" lo-fi geometry with identical envelope, print="+print);
            a.onDetachedFromWindow();b.onDetachedFromWindow();
        }
    }
    static void resonanceGesture(){
        Meter m=new Meter();ImmersionView v=new ImmersionView(new Context());PlaybackService.State s=new PlaybackService.State();
        v.w=540;v.h=960;v.setStyle(ImmersionStyle.RESONANCE);v.setSignalSource(m);v.setPlayback(s);v.onAttachedToWindow();
        s.playing=false;v.setPlayback(s);long base=draw(v);
        v.onTouchEvent(xy(0,7,168,247));SystemClock.time+=20;v.onTouchEvent(xy(2,7,195,530));
        long moved=draw(v);ok(moved!=base&&v.posted.isEmpty(),"direct placement on paused image");
        v.onTouchEvent(xy(1,7,195,530));
        ok(draw(v)!=base&&v.posted.size()==1,"release schedules spring independently of audio");
        int reads=m.reads;long last=moved;int frames=0;boolean changed=false;
        while(!v.posted.isEmpty()&&frames++<86){long f=next(v);changed|=f!=last;last=f;}
        ok(last==base&&changed&&v.posted.isEmpty()&&m.reads==reads&&frames<86,"finite visible recovery without polling paused audio");
        // Start another spring; far-apart empty taps must not reset it.
        v.onTouchEvent(xy(0,7,168,247));SystemClock.time+=20;v.onTouchEvent(xy(2,7,195,530));draw(v);
        v.onTouchEvent(xy(1,7,195,530));draw(v);
        for(int x:new int[]{15,510}){v.onTouchEvent(xy(0,3,x,875));v.onTouchEvent(xy(1,3,x,875));SystemClock.time+=50;}
        ok(draw(v)!=base,"far-apart taps must not reset recovering body");
        v.onTouchEvent(xy(0,3,510,875));v.onTouchEvent(xy(1,3,510,875));
        ok(draw(v)==base&&v.posted.isEmpty(),"double empty resets even when paused");
        ValueAnimator.enabled=false;
        v.onTouchEvent(xy(0,7,168,247));v.onTouchEvent(xy(2,7,420,810));
        ok(draw(v)!=base&&v.posted.isEmpty(),"reduced-motion direct drag");
        v.onTouchEvent(xy(1,7,420,810));ok(draw(v)==base&&v.posted.isEmpty(),"reduced-motion release immediate");
        v.onTouchEvent(xy(0,7,168,247));v.onTouchEvent(xy(2,7,420,810));draw(v);
        v.onTouchEvent(xy(3,7,420,810));ok(draw(v)==base&&v.posted.isEmpty(),"cancel in reduced motion");
        v.onTouchEvent(xy(0,7,168,247));v.onTouchEvent(xy(2,7,420,810));draw(v);
        v.setCovered(true);v.setCovered(false);ok(draw(v)==base,"dialog cancels drag");
        ValueAnimator.enabled=true;
        v.onTouchEvent(xy(0,7,168,247));v.onTouchEvent(xy(2,7,420,810));draw(v);
        v.onTouchEvent(xy(1,7,420,810));draw(v);ok(!v.posted.isEmpty(),"spring armed");
        v.setCovered(true);ok(v.posted.isEmpty(),"overlay cancels pending spring frame");
        v.setCovered(false);ok(draw(v)==base,"overlay restores pose");
        v.onTouchEvent(xy(0,7,168,247));SystemClock.time+=20;v.onTouchEvent(xy(2,7,420,810));draw(v);
        v.onTouchEvent(xy(1,7,420,810));draw(v);ok(!v.posted.isEmpty(),"spring armed before system motion preference");
        ValueAnimator.enabled=false;
        int inv=v.invalidations;
        ok(next(v)==base&&v.posted.isEmpty()&&v.invalidations>inv,"reduced motion stops spring and repaints true rest");
        ValueAnimator.enabled=true;
        s.playing=true;m.now=m.beat;v.setPlayback(s);draw(v);
        long held=next(v);ok(next(v)!=held&&v.posted.size()==1,"resonance uses existing running gate");
        s.playing=false;v.setPlayback(s);held=draw(v);reads=m.reads;SystemClock.time+=60000;
        ok(draw(v)==held&&v.posted.isEmpty()&&m.reads==reads,"resonance freeze without polling");
        v.onDetachedFromWindow();
    }
    static void resonanceSilentTap(){
        Meter m=new Meter();ImmersionView v=new ImmersionView(new Context());PlaybackService.State s=new PlaybackService.State();
        v.w=540;v.h=960;v.setStyle(ImmersionStyle.RESONANCE);v.setSignalSource(m);v.setPlayback(s);v.onAttachedToWindow();
        long still=draw(v);SystemClock.time+=500;
        v.onTouchEvent(xy(0,7,30,850));v.onTouchEvent(xy(1,7,30,850));
        ok(draw(v)==still&&v.posted.isEmpty(),"initial silence gained a dormant wave");
        SystemClock.time+=500;m.now=m.beat;v.setPlayback(s);still=draw(v);still=next(v);
        // The frame callback has not seen the silence yet; the user taps between two draws.
        m.now=AudioVisualSignal.SILENT;SystemClock.time+=500;
        v.onTouchEvent(xy(0,7,30,850));v.onTouchEvent(xy(1,7,30,850));
        ok(draw(v)==still&&v.posted.isEmpty(),"silence between frames created a phantom wave");
        v.onDetachedFromWindow();
    }
    static void resonanceBadInputAndInsets(){
        ImmersionView v=new ImmersionView(new Context());PlaybackService.State s=new PlaybackService.State();
        v.w=540;v.h=960;v.setStyle(ImmersionStyle.RESONANCE);s.playing=false;v.setPlayback(s);v.onAttachedToWindow();
        long base=draw(v);
        v.onTouchEvent(xy(0,7,168,247));v.onTouchEvent(xy(2,7,250,480));ok(draw(v)!=base,"valid drag before malformed input");
        v.onTouchEvent(xy(2,7,Float.NaN,480));v.onTouchEvent(xy(1,7,250,480));
        ok(draw(v)==base&&v.posted.isEmpty()&&v.clicks==0,"NaN move cancels captured gesture");
        v.onTouchEvent(xy(0,7,Float.POSITIVE_INFINITY,247));v.onTouchEvent(xy(1,7,30,850));
        ok(draw(v)==base&&v.posted.isEmpty()&&v.clicks==0,"infinite down cannot turn into background tap");
        for(boolean released:new boolean[]{false,true}){
            v.resonanceInsets(0,0,0,0);base=draw(v);
            v.onTouchEvent(xy(0,7,168,247));v.onTouchEvent(xy(2,7,250,480));long moved=draw(v);
            if(released){v.onTouchEvent(xy(1,7,250,480));moved=draw(v);ok(v.posted.size()==1,"spring armed");}
            int inv=v.invalidations;v.resonanceInsets(0,0,0,0);
            ok(v.invalidations==inv&&draw(v)==moved,"identical insets don't cancel or redraw gesture");
            v.resonanceInsets(0,440,0,440);ok(v.posted.isEmpty(),"changed insets disarm spring frame");
            long newBase=draw(v);v.onTouchEvent(xy(2,7,300,480));v.onTouchEvent(xy(1,7,300,480));
            ok(draw(v)==newBase&&v.posted.isEmpty()&&v.clicks==0,"stale pointer is ignored after changing insets");
        }
        v.onDetachedFromWindow();
    }
    static void resonanceRegrabWithoutDrag(){
        ImmersionView v=new ImmersionView(new Context());PlaybackService.State s=new PlaybackService.State();
        v.w=540;v.h=960;v.setStyle(ImmersionStyle.RESONANCE);s.playing=false;v.setPlayback(s);v.onAttachedToWindow();
        long base=draw(v),now;
        v.onTouchEvent(xy(0,7,168,247));SystemClock.time+=80;v.onTouchEvent(xy(2,7,200,565));draw(v);
        SystemClock.time+=300;v.onTouchEvent(xy(1,7,200,565));draw(v);long moving=next(v);
        ok(moving!=base&&!v.posted.isEmpty(),"first spring active");
        v.onTouchEvent(xy(0,8,200,565));draw(v);ok(v.posted.isEmpty(),"regrab freezes moving body");
        SystemClock.time+=150;v.onTouchEvent(xy(1,8,200,565));
        now=draw(v);ok(now!=base&&v.posted.size()==1,"regrab then stationary lift resumes spring rather than snapping");
        int i=0;while(!v.posted.isEmpty()&&i++<86)now=next(v);
        ok(now==base&&v.posted.isEmpty(),"second release settles");
        v.onTouchEvent(xy(0,9,168,247));v.onTouchEvent(xy(1,9,168,247));
        ok(draw(v)==base&&v.posted.isEmpty(),"ordinary resting body tap does not arm invisible spring");
        v.onDetachedFromWindow();
    }
    static void printSilentTap(){
        Meter m=new Meter();ImmersionView v=new ImmersionView(new Context());PlaybackService.State s=new PlaybackService.State();
        v.setStyle(ImmersionStyle.PRINT);v.setSignalSource(m);v.setPlayback(s);v.onAttachedToWindow();
        long still=draw(v);
        ok(!v.performClick()&&draw(v)==still&&v.posted.isEmpty(),"silent orbit gains no tap");
        m.now=m.beat;v.setPlayback(s);draw(v);long moving=next(v);
        // A silent meter between frames must not arm a future perturbation.
        m.now=AudioVisualSignal.SILENT;ok(!v.performClick()&&!v.onTouchEvent(xy(0,7,30,70)),"stale frame permits false orbit tap");
        ok(draw(v)==moving&&v.posted.isEmpty(),"silent orbit frozen");
        m.now=m.beat;v.setPlayback(s);draw(v);
        ok(v.performClick(),"real sounding orbit accepts accessible click");
        moving=next(v);ok(next(v)!=moving,"real meter + gesture moves orbit");
        s.playing=false;v.setPlayback(s);moving=draw(v);
        ok(draw(v)==moving&&v.posted.isEmpty(),"paused orbit frozen");
        v.onDetachedFromWindow();
    }
    public static void main(String[] args){printSilentTap();resonanceRegrabWithoutDrag();resonanceBadInputAndInsets();resonanceSilentTap();resonanceGesture();dialogFocus();sameSignalDifferentStyle();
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
        System.out.println("PASS: finite independently timed paused spring, double-tap reset, cancellation and reduced motion. Actual View/geometry with fake Android. Overlay, background and rebind freeze; same-envelope lo-fi differs in both styles. No idle redraw/queue, reacquisition, exact freeze and bounded resume; reduced motion, synthetic pointer cancel/multitouch, tap/drag and accessible recenter.");
    }
}
