package io.domc.stillwave;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.MotionEvent;
import java.util.function.Supplier;

/** Kinetic print driven by the live layer meter. No mic, audio effects or transport writes.
 * The activity owns accessible controls, transport and the window's fullscreen state. */
final class ImmersionView extends View {
    private static final long FRAME_MS=35; // 28.6 logical fps, actual display frames follow vsync
    private final ImmersionArt art=new ImmersionArt(MixProfile.KEYS);
    private final ImmersionArt.Motion motion=new ImmersionArt.Motion();
    private final CanvasInk ink=new CanvasInk();
    private final ResonanceField field=new ResonanceField();
    private ImmersionStyle style=ImmersionStyle.CLOTH;
    private static final String OLD_DESCRIPTION="Узор погружения. Потяни его во время воспроизведения. После отпускания он плавно вернётся в центр. Нажатие создаёт складку.";
    private static final String FIELD_DESCRIPTION="Резонанс. Перетащи любую фигуру. Коснись фона для волны. Два касания фона или кнопка в меню Вид вернут фигуры на место.";
    private final int slop,doubleSlop;
    private long firstTap=-1,downAt;
    private float firstX,firstY;
    private boolean grabbed;
    private Supplier<AudioVisualSignal.Frame> source;
    private long nextFrame;
    private boolean active=true,covered,attached,aggregateVisible,playing,frameQueued,dragged;
    private int pointer=-1;
    private float downX,downY,originX,originY,clickX=.5f,clickY=.5f;
    private final Runnable frame=()->{
        if(!frameQueued)return;
        frameQueued=false;
        if(eligible())invalidate();else freeze();
    };

    ImmersionView(Context context){
        super(context);
        ViewConfiguration config=ViewConfiguration.get(context);
        slop=config.getScaledTouchSlop();doubleSlop=config.getScaledDoubleTapSlop();
        setClickable(true);setFocusable(true);
        setContentDescription(OLD_DESCRIPTION);
    }
    void setSignalSource(Supplier<AudioVisualSignal.Frame> value){
        if(source!=value){source=value;reconcile(true);}
    }
    void setPlayback(PlaybackService.State s){
        playing=s!=null&&s.playing&&!s.loading;
        boolean changed=s!=null&&art.update(s.scene,s.waking,s.lofi,playing?s.masterVolume:0,s.levels,true);
        if(s!=null)field.scene(s.scene,s.waking,s.lofi);
        reconcile(changed);
    }
    boolean isResonance(){return style==ImmersionStyle.RESONANCE;}
    void setStyle(ImmersionStyle next){
        if(style==next)return;
        cancelGesture();style=next;art.printed(next==ImmersionStyle.PRINT);
        setContentDescription(isResonance()?FIELD_DESCRIPTION:OLD_DESCRIPTION);reconcile(true);
    }
    void resonancePalette(int bg,int violet,int rose,int peach,int mid,int deep,int mauve){
        field.palette(bg,violet,rose,peach,mid,deep,mauve);if(isResonance())invalidate();
    }
    void resonanceInsets(int l,int t,int r,int b){field.insets(l,t,r,b);if(isResonance())invalidate();}
    float[] resonanceAnchors(){return field.saveAnchors();}
    void restoreResonanceAnchors(float[] values){field.restoreAnchors(values);if(isResonance())invalidate();}
    void resetFigures(){cancelGesture();field.reset();if(isResonance())invalidate();}
    void setNightMode(boolean enabled){field.night(enabled);reconcile(art.night(enabled));}
    void setActive(boolean enabled){if(active!=enabled){active=enabled;reconcile(true);}}

    // Independent of the Activity lifecycle: a dialog can appear without onPause.
    void setCovered(boolean value){if(covered!=value){covered=value;reconcile(!covered);}}
    private boolean visibleNow(){
        return attached&&active&&!covered&&aggregateVisible&&hasWindowFocus()&&getWindowVisibility()==VISIBLE&&isShown();
    }
    private boolean eligible(){return visibleNow()&&playing&&art.hasEnergy()&&source!=null&&ValueAnimator.areAnimatorsEnabled();}
    private static boolean audible(AudioVisualSignal.Frame f){
        return f!=null&&(f.rms>0||f.low>0||f.high>0||f.peak>0);
    }
    private void freeze(){
        motion.update(0,false,false,false,false);
        if(frameQueued){removeCallbacks(frame);frameQueued=false;}
        nextFrame=0;
        // A visible, silent or reduced-motion field may be rearranged without running any animation.
        if(!isResonance()||!visibleNow())cancelGesture();
    }
    private void reconcile(boolean pictureChanged){
        // Visibility can be dispatched from View construction before fields are initialized.
        if(motion==null)return;
        if(!eligible())freeze();
        else if(!motion.running()){
            // MainActivity's regular visible transport snapshot also wakes a quiet print.
            // No per-frame polling, scheduling or invalidations during an actual silent passage.
            if(audible(source.get()))pictureChanged=true;
        }
        if(pictureChanged&&visibleNow()){prepareGradient();invalidate();}
    }
    private void cancelGesture(){
        if(isResonance()){field.endDrag(false);grabbed=false;firstTap=-1;}
        else if(pointer>=0&&dragged)art.aim(originX,originY);
        pointer=-1;dragged=false;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(isResonance())return fieldTouch(e);
        if(!eligible()||!motion.running()){cancelGesture();return false;}
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_POINTER_UP){
            cancelGesture();return true;
        }
        if(action==MotionEvent.ACTION_DOWN){
            cancelGesture();pointer=e.getPointerId(0);downX=e.getX(0);downY=e.getY(0);
            originX=art.targetX();originY=art.targetY();return true;
        }
        if(pointer<0)return false;
        int idx=e.findPointerIndex(pointer);
        if(idx<0){cancelGesture();return true;}
        float x=e.getX(idx),y=e.getY(idx),dx=x-downX,dy=y-downY;
        if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
            dragged|=dx*dx+dy*dy>slop*slop;
            if(dragged)art.aim(originX+dx*3/Math.max(1,getWidth()),originY+dy*3/Math.max(1,getHeight()));
            if(action==MotionEvent.ACTION_UP){
                pointer=-1;
                if(dragged)art.release();else{
                    clickX=x/Math.max(1,getWidth());clickY=y/Math.max(1,getHeight());performClick();
                }
                dragged=false;
            }
        }
        return true;
    }
    private boolean fieldTouch(MotionEvent e){
        if(!visibleNow()){cancelGesture();return false;}
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_POINTER_UP){
            cancelGesture();invalidate();return true;
        }
        if(action==MotionEvent.ACTION_DOWN){
            if(pointer>=0)cancelGesture();
            pointer=e.getPointerId(0);downX=e.getX(0);downY=e.getY(0);downAt=e.getEventTime();dragged=false;
            grabbed=field.beginDrag(downX,downY);
            if(grabbed||downAt-firstTap>ViewConfiguration.getDoubleTapTimeout())firstTap=-1;
            return true;
        }
        if(pointer<0)return false;
        int idx=e.findPointerIndex(pointer);if(idx<0){cancelGesture();invalidate();return true;}
        if(action!=MotionEvent.ACTION_MOVE&&action!=MotionEvent.ACTION_UP)return true;
        float x=e.getX(idx),y=e.getY(idx),dx=x-downX,dy=y-downY;
        dragged|=dx*dx+dy*dy>slop*slop;
        if(dragged){firstTap=-1;if(grabbed){field.dragTo(x,y);invalidate();}}
        if(action==MotionEvent.ACTION_UP){
            field.endDrag(dragged);pointer=-1;
            boolean tap=!grabbed&&!dragged&&field.hit(x,y)<0&&e.getEventTime()-downAt<ViewConfiguration.getLongPressTimeout();
            grabbed=dragged=false;
            if(tap){
                dx=firstX-downX;dy=firstY-downY;
                if(firstTap>=0&&downAt>=firstTap&&downAt-firstTap<=ViewConfiguration.getDoubleTapTimeout()
                        &&dx*dx+dy*dy<=doubleSlop*doubleSlop){
                    super.performClick();resetFigures();
                }else{
                    firstTap=e.getEventTime();firstX=downX;firstY=downY;
                    clickX=x/Math.max(1,getWidth());clickY=y/Math.max(1,getHeight());performClick();
                }
            }else firstTap=-1;
        }
        return true;
    }
    @Override public boolean performClick(){
        if(isResonance()){
            if(!visibleNow())return false;
            super.performClick();
            // Transport can remain in "playing" while the actual signal has become silent
            // since the last frame. Do not emboss a stationary, false pulse in that gap.
            if(eligible()&&motion.running()&&audible(source.get())){
                field.wave(clickX*getWidth(),clickY*getHeight());invalidate();
            }
            clickX=clickY=.5f;return true;
        }
        if(!eligible()||!motion.running())return false;
        super.performClick();
        art.aim(0,0);art.ripple(clickX,clickY);
        clickX=clickY=.5f;invalidate();return true;
    }
    private void prepareGradient(){
        int w=getWidth(),h=getHeight();
        if(ink!=null&&!isResonance()&&w>0&&h>0)ink.prepare(h/(Math.min(w,h)/360f),art.skyStop(0),art.skyStop(1),art.skyStop(2));
    }
    @Override protected void onSizeChanged(int x,int y,int oldX,int oldY){
        super.onSizeChanged(x,y,oldX,oldY);if(field!=null)cancelGesture();prepareGradient();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();attached=true;
        aggregateVisible=getWindowVisibility()==VISIBLE&&isShown();reconcile(true);
    }
    @Override public void onVisibilityAggregated(boolean visible){
        super.onVisibilityAggregated(visible);aggregateVisible=visible;reconcile(visible);
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);reconcile(focused);
    }
    @Override protected void onWindowVisibilityChanged(int visibility){
        super.onWindowVisibilityChanged(visibility);reconcile(visibility==VISIBLE);
    }
    @Override protected void onDetachedFromWindow(){
        attached=false;aggregateVisible=false;reconcile(false);
        super.onDetachedFromWindow();
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        long now=SystemClock.uptimeMillis();
        AudioVisualSignal.Frame meter=eligible()?source.get():null;
        if(audible(meter)){
            motion.update(now,true,true,true,true);
            float dt=motion.step(now);
            if(isResonance())field.advance(dt,meter.rms,meter.low,meter.high,meter.peak);
            else art.advance(dt,meter.rms,meter.low,meter.high,meter.peak);
        }else freeze();
        int px=getWidth(),py=getHeight();
        // Framework-requested repaints can still paint the frozen picture while inactive.
        if(px<=0||py<=0)return;
        float unit=Math.min(px,py)/360f;
        int saved=canvas.save();
        ink.canvas=canvas;
        try{
            if(isResonance())field.draw(ink,px,py);
            else{canvas.scale(unit,unit);art.draw(ink,px/unit,py/unit,motion.seconds());}
        }finally{
            ink.canvas=null;canvas.restoreToCount(saved);
        }
        if(motion.running()&&!frameQueued){
            // Pace by deadlines, not by the sum of render time + delay + waiting for
            // vsync. After a stall, skip missed frames rather than posting a burst.
            long done=SystemClock.uptimeMillis();
            if(nextFrame==0)nextFrame=now+FRAME_MS;
            if(nextFrame<=done)nextFrame+=((done-nextFrame)/FRAME_MS+1)*FRAME_MS;
            frameQueued=postDelayed(frame,nextFrame-done);
        }
    }

    /** Reuse one path/paint and rebuild the gradient only on resize/scene change. */
    private static final class CanvasInk implements ImmersionArt.Ink {
        Canvas canvas;
        private final Path path=new Path();
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
        private final int[] stops=new int[3];
        private static final float[] OFFSETS={0,.59f,1};
        private LinearGradient sky;
        private float height;
        CanvasInk(){p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
        void prepare(float h,int top,int horizon,int bottom){
            if(sky==null||height!=h||stops[0]!=top||stops[1]!=horizon||stops[2]!=bottom){
                stops[0]=top;stops[1]=horizon;stops[2]=bottom;height=h;
                sky=new LinearGradient(0,0,0,h,stops,OFFSETS,Shader.TileMode.CLAMP);
            }
        }
        @Override public void sky(float w,float h,int top,int horizon,int bottom){
            // Already prepared on layout/scene selection; fallback for direct/offscreen drawing.
            if(top==horizon&&top==bottom){
                p.setStyle(Paint.Style.FILL);p.setColor(top);canvas.drawRect(0,0,w,h,p);return;
            }
            prepare(h,top,horizon,bottom);
            p.setStyle(Paint.Style.FILL);p.setColor(0xffffffff);p.setShader(sky);
            canvas.drawRect(0,0,w,h,p);p.setShader(null);
        }
        @Override public void begin(float x,float y){path.rewind();path.moveTo(x,y);}
        @Override public void line(float x,float y){path.lineTo(x,y);}
        @Override public void cubic(float a,float b,float c,float d,float x,float y){path.cubicTo(a,b,c,d,x,y);}
        @Override public void fill(int argb){
            path.close();p.setStyle(Paint.Style.FILL);p.setColor(argb);canvas.drawPath(path,p);
        }
        @Override public void stroke(int argb,float width){
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setColor(argb);canvas.drawPath(path,p);
        }
        @Override public void disc(float x,float y,float r,int argb){
            p.setStyle(Paint.Style.FILL);p.setColor(argb);canvas.drawCircle(x,y,r,p);
        }
    }
}
