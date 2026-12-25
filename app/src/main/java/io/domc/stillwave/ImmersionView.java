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

/** Offline kinetic print driven by the live mix settings, not an audio waveform.
 * The activity owns accessible controls, transport and the window's fullscreen state. */
final class ImmersionView extends View {
    private static final long FRAME_MS=36; // 27.8 logical fps, actual display frames follow vsync
    private final ImmersionArt art=new ImmersionArt(MixProfile.KEYS);
    private final ImmersionArt.Motion motion=new ImmersionArt.Motion();
    private final CanvasInk ink=new CanvasInk();
    private long nextFrame;
    private boolean active=true,attached,aggregateVisible,playing,frameQueued;
    private final Runnable frame=()->{
        frameQueued=false;
        syncClock(SystemClock.uptimeMillis());
        if(motion.running())invalidate();
    };

    ImmersionView(Context context){
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClickable(false);setFocusable(false);
    }
    void setPlayback(PlaybackService.State s){
        playing=s!=null&&s.playing&&!s.loading;
        boolean changed=art.update(s==null?null:s.scene,s!=null&&s.waking,s==null?0:s.masterVolume,s==null?null:s.levels);
        reconcile(changed);
    }
    void setNightMode(boolean enabled){reconcile(art.night(enabled));}
    void setActive(boolean enabled){if(active!=enabled){active=enabled;reconcile(true);}}

    private boolean visibleNow(){
        return attached&&active&&aggregateVisible&&getWindowVisibility()==VISIBLE&&isShown();
    }
    private boolean syncClock(long now){
        boolean visible=visibleNow();
        boolean changed=motion.update(now,visible,visible&&playing&&ValueAnimator.areAnimatorsEnabled(),playing,art.hasEnergy());
        if(changed)nextFrame=0;
        if(!motion.running()&&frameQueued){removeCallbacks(frame);frameQueued=false;}
        return changed;
    }
    private void reconcile(boolean pictureChanged){
        // Visibility can be dispatched from View construction before fields are initialized.
        if(motion==null)return;
        boolean clockChanged=syncClock(SystemClock.uptimeMillis());
        if((pictureChanged||clockChanged)&&visibleNow())invalidate();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();attached=true;
        aggregateVisible=getWindowVisibility()==VISIBLE&&isShown();reconcile(true);
    }
    @Override public void onVisibilityAggregated(boolean visible){
        super.onVisibilityAggregated(visible);aggregateVisible=visible;reconcile(visible);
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
        syncClock(now);
        int px=getWidth(),py=getHeight();
        // Framework-requested repaints can still paint the frozen picture while inactive.
        if(px<=0||py<=0)return;
        float unit=Math.min(px,py)/360f;
        int saved=canvas.save();
        ink.canvas=canvas;
        try{
            canvas.scale(unit,unit);art.draw(ink,px/unit,py/unit,motion.seconds(now));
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
        @Override public void sky(float w,float h,int top,int horizon,int bottom){
            if(sky==null||height!=h||stops[0]!=top||stops[1]!=horizon||stops[2]!=bottom){
                stops[0]=top;stops[1]=horizon;stops[2]=bottom;height=h;
                sky=new LinearGradient(0,0,0,h,stops,OFFSETS,Shader.TileMode.CLAMP);
            }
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
