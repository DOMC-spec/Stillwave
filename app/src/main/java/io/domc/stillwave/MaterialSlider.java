package io.domc.stillwave;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.widget.SeekBar;

/**
 * An offline, continuous M3-style slider. SeekBar owns hit testing, key events, range
 * accessibility and progress; only the track/handle rendering is custom.
 */
final class MaterialSlider extends SeekBar {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final float[] radii = new float[8];
    private final float density;
    private final int active, inactive;

    MaterialSlider(Context context,int active){
        super(context);
        this.active=active;
        inactive=context.getColor(R.color.sw_track);
        density=getResources().getDisplayMetrics().density;
        int inset=Math.round(14*density);
        setPadding(inset,0,inset,0);
        setMinimumHeight(Math.round(52*density));
        setBackground(null);
        setFocusable(true);
    }

    @Override protected synchronized void onMeasure(int widthSpec,int heightSpec){
        super.onMeasure(widthSpec,heightSpec);
        // AbsSeekBar measures its intrinsic drawable instead of View's minimum height.
        int height=Math.max(getMeasuredHeight(),getSuggestedMinimumHeight());
        setMeasuredDimension(getMeasuredWidthAndState(),resolveSizeAndState(height,heightSpec,0));
    }

    @Override public CharSequence getAccessibilityClassName(){return SeekBar.class.getName();}

    @Override protected synchronized void onDraw(Canvas c){
        // Symmetric padding makes drawing coordinates match the framework's touch range in RTL too.
        float left=getPaddingLeft(),right=getWidth()-getPaddingRight();
        if(right<=left)return;
        float cy=getHeight()*.5f;
        float f=(getProgress()-getMin())/(float)Math.max(1,getMax()-getMin());
        float x=left+(right-left)*f;
        float handle=(isPressed()?1.5f:2f)*density,gap=6*density;
        c.save();
        if(getLayoutDirection()==LAYOUT_DIRECTION_RTL)c.scale(-1,1,getWidth()*.5f,cy);
        if(isFocused()||isPressed()){
            paint.setColor(active);paint.setAlpha(isEnabled()?42:18);
            c.drawRoundRect(x-9*density,cy-24*density,x+9*density,cy+24*density,9*density,9*density,paint);
        }
        int alpha=isEnabled()?255:100;
        segment(c,left,x-handle-gap,cy,true,active,alpha);
        segment(c,x+handle+gap,right,cy,false,inactive,alpha);
        paint.setColor(active);paint.setAlpha(alpha);
        // End stop stays inside the inactive part of the track.
        if(right-x>handle+gap+10*density)c.drawCircle(right-8*density,cy,2*density,paint);
        float halfHeight=Math.min(22*density,cy-1);
        c.drawRoundRect(x-handle,cy-halfHeight,x+handle,cy+halfHeight,handle,handle,paint);
        c.restore();
    }

    private void segment(Canvas c,float x0,float x1,float y,boolean start,int color,int alpha){
        if(x1<=x0)return;
        float half=8*density;
        float outer=Math.min(half,(x1-x0)*.5f),inner=Math.min(2*density,outer);
        float l=start?outer:inner,r=start?inner:outer;
        radii[0]=radii[1]=radii[6]=radii[7]=l;
        radii[2]=radii[3]=radii[4]=radii[5]=r;
        rect.set(x0,y-half,x1,y+half);
        path.rewind();path.addRoundRect(rect,radii,Path.Direction.CW);
        paint.setColor(color);paint.setAlpha(alpha);c.drawPath(path,paint);
    }
}
