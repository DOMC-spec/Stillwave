package io.domc.stillwave;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Two grouped gestures plus four independent native, keyboard- and TalkBack-adjustable sliders. */
final class BalanceMixerView extends LinearLayout {
    interface Listener {
        void noise(float white,float ocean);
        void music(float level);
        void layer(int channel,float level);
        boolean isCurrent(long revision);
    }
    private static final String[] SHORT={"Белый шум","Океан","Музыка сцены","Музыка пробуждения"};
    private static final String[] FULL={LayerLabels.title("white_noise"),LayerLabels.title("ocean"),LayerLabels.title("sleep_music"),LayerLabels.title("wake_music")};
    private final Listener listener;
    private final BalanceAxes axes=new BalanceAxes();
    private final Pad pad;
    private final TextView[] edges=new TextView[4],captions=new TextView[4];
    private final MaterialSlider[] sliders=new MaterialSlider[4];
    private final LinearLayout exact;
    private final Button disclosure;
    private final int surface,raised,text,muted,primary,secondary,track,marked;
    private long revision=Long.MIN_VALUE, generation;
    private boolean known;
    private final String[] previous=new String[4];
    private int previousX=-1,previousY=-1;

    BalanceMixerView(Context context,Listener listener){
        super(context);
        this.listener=listener;
        surface=color(R.color.sw_surface);raised=color(R.color.sw_surface_high);
        text=color(R.color.sw_on_surface);muted=color(R.color.sw_muted);
        primary=color(R.color.sw_primary);secondary=color(R.color.sw_secondary);
        track=color(R.color.sw_track);marked=color(R.color.sw_selected_surface);
        setOrientation(VERTICAL);setPadding(dp(12),dp(15),dp(12),dp(10));setBackground(shape(surface,24));
        addView(label("Баланс звука",20,text,true),line());
        TextView hint=label("Влево — белый шум, вправо — океан. Вверх и вниз — общая громкость генераторов сна и пробуждения. Четыре процента показывают отдельные уровни; точная настройка меняет каждый независимо.",14,muted,false);
        hint.setPadding(0,dp(4),0,dp(8));addView(hint,line());

        for(int i=0;i<edges.length;i++){
            edges[i]=label("",13,i<2?primary:secondary,true);
            edges[i].setGravity(Gravity.CENTER);edges[i].setPadding(0,dp(3),0,dp(3));
        }
        // Real wrapping TextViews outside the square, not clipped Canvas labels. The centre gets
        // 58% of the available width even in a narrow split-screen or at large font scales.
        addView(edges[BalanceAxes.SLEEP],line());
        LinearLayout middle=new LinearLayout(context);middle.setOrientation(HORIZONTAL);middle.setGravity(Gravity.CENTER_VERTICAL);
        middle.setLayoutDirection(LAYOUT_DIRECTION_LTR);pad=new Pad(context);
        middle.addView(edges[BalanceAxes.WHITE],new LayoutParams(0,LayoutParams.WRAP_CONTENT,21));
        middle.addView(pad,new LayoutParams(0,LayoutParams.WRAP_CONTENT,58));
        middle.addView(edges[BalanceAxes.OCEAN],new LayoutParams(0,LayoutParams.WRAP_CONTENT,21));
        addView(middle,line());addView(edges[BalanceAxes.WAKE],line());

        exact=new LinearLayout(context);exact.setOrientation(VERTICAL);exact.setVisibility(GONE);
        disclosure=new Button(context);
        disclosure.setAllCaps(false);disclosure.setTextSize(14);disclosure.setMinHeight(dp(48));
        disclosure.setTextColor(secondary);disclosure.setGravity(Gravity.CENTER);
        disclosure.setBackground(new RippleDrawable(ColorStateList.valueOf(track),shape(raised,16),null));
        disclosure.setText("Точная настройка · 4 слоя");
        disclosure.setOnClickListener(v->setExpanded(exact.getVisibility()!=VISIBLE));
        addView(disclosure,line());
        for(int i=0;i<sliders.length;i++){
            captions[i]=label("",14,text,true);captions[i].setPadding(0,dp(7),0,0);
            exact.addView(captions[i],line());sliders[i]=slider(context,i);exact.addView(sliders[i],line());
        }
        addView(exact,line());setEditingEnabled(false);paintState();
    }
    private void setExpanded(boolean expand){
        exact.setVisibility(expand?VISIBLE:GONE);disclosure.setText(expand?"Скрыть точную настройку":"Точная настройка · 4 слоя");
    }
    private MaterialSlider slider(Context context,int channel){
        MaterialSlider s=new MaterialSlider(context,channel<2?primary:secondary);
        s.setMax(100);s.setKeyProgressIncrement(1);s.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        s.setContentDescription("Громкость: "+FULL[channel]);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            private long start;private boolean dragging;
            private boolean valid(){return known&&s.isEnabled()&&(!dragging||generation==start)&&listener.isCurrent(revision);}
            private void adjust(int p){if(valid()&&axes.wouldSet(channel,p))listener.layer(channel,p/100f);}
            @Override public void onProgressChanged(SeekBar bar,int progress,boolean user){if(user)adjust(progress);}
            @Override public void onStartTrackingTouch(SeekBar bar){dragging=true;start=generation;}
            @Override public void onStopTrackingTouch(SeekBar bar){
                int p=bar.getProgress();if(p==0||p==100)adjust(p);dragging=false;paintState();
            }
        });return s;
    }

    void setEditingEnabled(boolean enabled){
        if(!enabled){
            if(known){generation++;known=false;}
            if(pad.touchActive())pad.release();
        }
        pad.setEnabled(enabled);for(MaterialSlider slider:sliders)slider.setEnabled(enabled);
        if(!enabled)paintState();
    }
    /** The service owns all actual values, including the music ratio and wake fallback from silence. */
    void showLevels(float white,float ocean,float sleepMusic,float wakeMusic,long newRevision){
        if(newRevision!=revision){generation++;if(pad.touchActive())pad.release();}
        revision=newRevision;known=true;axes.sync(white,ocean,sleepMusic,wakeMusic);
        setEditingEnabled(true);paintState();
    }
    private void edit(int x,int y,boolean editX,boolean editY){
        if(!known||!listener.isCurrent(revision)){if(pad.touchActive())pad.release();return;}
        x=Math.max(0,Math.min(100,x));y=Math.max(0,Math.min(100,y));
        boolean changedX=editX&&axes.wouldMoveX(x),changedY=editY&&axes.wouldMoveY(y);
        long intended=revision,started=generation;
        if(changedX)listener.noise((100-x)/100f,x/100f);
        if(changedY&&started==generation&&listener.isCurrent(intended))listener.music(y/100f);
    }
    private void paintState(){
        boolean changed=false;
        for(int i=0;i<edges.length;i++){
            String value=known?axes.value(i):"—";
            if(!value.equals(previous[i])){
                previous[i]=value;changed=true;
                edges[i].setText(SHORT[i]+"\n"+value);
                captions[i].setText(FULL[i]+" · "+value);
            }
            int progress=known?axes.percent(i):0;
            if(sliders[i].getProgress()!=progress)sliders[i].setProgress(progress);
        }
        if(changed){
            StringBuilder desc=new StringBuilder("Поле баланса. ");
            for(int i=0;i<edges.length;i++)desc.append(FULL[i]).append(": ").append(previous[i]).append(". ");
            pad.setContentDescription(desc.append("Используйте стрелки или откройте точную настройку.").toString());
        }
        if(previousX!=axes.x()||previousY!=axes.y()||changed){previousX=axes.x();previousY=axes.y();pad.invalidate();}
    }
    private LayoutParams line(){return new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT);}
    private int color(int res){return getContext().getColor(res);}
    private int dp(float px){return Math.round(getResources().getDisplayMetrics().density*px);}
    private GradientDrawable shape(int color,float radius){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(radius));return bg;
    }
    private TextView label(String words,int sp,int tint,boolean strong){
        TextView label=new TextView(getContext());
        label.setText(words);label.setTextSize(sp);label.setTextColor(tint);
        if(strong)label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return label;
    }

    /** Pointer input and keys are redundant with the accessible, individually adjustable axes. */
    private final class Pad extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect=new RectF();
        private int pointer=-1;
        Pad(Context context){super(context);setFocusable(true);setClickable(true);}
        boolean touchActive(){return pointer!=-1;}
        @Override protected void onMeasure(int ws,int hs){
            int w=resolveSize(dp(300),ws),h=resolveSize(w,hs);
            setMeasuredDimension(w,h);
        }
        private float side(){return Math.min(getWidth(),getHeight());}
        private float left(){return (getWidth()-side())/2f;}
        private float top(){return (getHeight()-side())/2f;}
        private float inset(){return Math.min(dp(24),side()/5f);}
        private float run(){return Math.max(1,side()-2*inset());}
        private void stroke(int c,int alpha,float width){
            p.setColor(c);p.setAlpha(alpha);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);
        }
        private void fill(int color,int alpha){p.setStyle(Paint.Style.FILL);p.setColor(color);p.setAlpha(alpha);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            float l=left(),t=top(),s=side(),end=l+s,bottom=t+s;
            rect.set(l+dp(1),t+dp(1),end-dp(1),bottom-dp(1));
            fill(raised,255); c.drawRoundRect(rect,dp(24),dp(24),p);
            float x0=l+inset(),y0=t+inset(),r=run(),middleX=x0+r*.5f,middleY=y0+r*.5f;
            // A lattice and restrained crosshair, intentionally not a copy of the reference art.
            for(int i=1;i<4;i++){float q=i*.25f;
                stroke(i==2?secondary:track,i==2?84:120,dp(1));
                c.drawLine(x0+r*q,y0,x0+r*q,y0+r,p);c.drawLine(x0,y0+r*q,x0+r,y0+r*q,p);
            }
            for(int i=0;i<5;i++)for(int j=0;j<5;j++){
                fill(muted,80);c.drawCircle(x0+r*i*.25f,y0+r*j*.25f,dp(1.3f),p);
            }
            // Axis endpoints remain legible on a monochrome system palette.
            stroke(muted,200,dp(1.5f));
            float step=dp(3.5f);
            c.drawLine(middleX-step,y0,middleX+step,y0,p); c.drawLine(middleX,y0-step,middleX,y0+step,p);
            c.drawLine(middleX-step,y0+r,middleX+step,y0+r,p);
            float x=x0+r*axes.x()*.01f,y=y0+r*(100-axes.y())*.01f;
            if(known){fill(primary,35);c.drawCircle(x,y,dp(isPressed()?22:18),p);
            fill(primary,255);c.drawCircle(x,y,dp(11),p);
            fill(marked,255);c.drawCircle(x,y,dp(4),p);}
            stroke(isFocused()?primary:track,255,dp(isFocused()?2:1));
            c.drawRoundRect(rect,dp(24),dp(24),p);
        }
        private void point(float x,float y){
            int mix=Math.round((x-left()-inset())/run()*100);
            int music=Math.round((1-(y-top()-inset())/run())*100);
            edit(mix,music,true,true);
        }
        private void release(){
            pointer=-1;setPressed(false);if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);invalidate();
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(!isEnabled())return false;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    if(e.getX()<left()||e.getX()>left()+side()||e.getY()<top()||e.getY()>top()+side())return false;
                    pointer=e.getPointerId(0);setPressed(true);
                    if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
                    point(e.getX(),e.getY());invalidate();return true;
                case MotionEvent.ACTION_MOVE:
                    int k=e.findPointerIndex(pointer);if(k>=0)point(e.getX(k),e.getY(k));return true;
                case MotionEvent.ACTION_POINTER_UP:
                    if(e.getPointerId(e.getActionIndex())==pointer)release();return true;
                case MotionEvent.ACTION_UP:
                    if(pointer!=-1){point(e.getX(),e.getY());release();performClick();}return true;
                case MotionEvent.ACTION_CANCEL:release();return true;
                default:return true;
            }
        }
        @Override public boolean performClick(){super.performClick();return true;}
        @Override public boolean performAccessibilityAction(int action,Bundle args){
            if(action==AccessibilityNodeInfo.ACTION_CLICK && isEnabled()){
                setExpanded(true);sliders[0].performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,null);
                return true;
            }
            return super.performAccessibilityAction(action,args);
        }
        @Override public boolean onKeyDown(int code,KeyEvent e){
            if(!isEnabled())return super.onKeyDown(code,e);
            if(code==KeyEvent.KEYCODE_DPAD_CENTER||code==KeyEvent.KEYCODE_ENTER){
                setExpanded(true);sliders[0].requestFocus();return true;
            }
            int dx=0,dy=0;
            switch(code){
                case KeyEvent.KEYCODE_DPAD_LEFT:dx=-5;break;
                case KeyEvent.KEYCODE_DPAD_RIGHT:dx=5;break;
                case KeyEvent.KEYCODE_DPAD_UP:dy=5;break;
                case KeyEvent.KEYCODE_DPAD_DOWN:dy=-5;break;
                default:return super.onKeyDown(code,e);
            }
            int nextX=Math.max(0,Math.min(100,axes.x()+dx)),nextY=Math.max(0,Math.min(100,axes.y()+dy));
            // Do not trap D-pad-only users at the edge of the field.
            if(nextX==axes.x()&&nextY==axes.y())return super.onKeyDown(code,e);
            edit(nextX,nextY,dx!=0,dy!=0);return true;
        }
    }
}
