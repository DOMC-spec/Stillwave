package io.domc.stillwave;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Scene-specific two-axis macro; all displayed values are projections of the service.
 * A move has one atomic edit and preserves the exact value of an untouched axis.
 */
final class SceneBalanceView extends LinearLayout {
    interface Listener {
        void balance(float x,float music);
        boolean isCurrent(long revision,String scene,boolean lofi);
    }
    private final Listener listener;
    private final int raised,primary,secondary,muted,track,ink;
    private final Pad pad;
    private final TextView hint,leftLabel,rightLabel,horizontal,vertical;
    private final MaterialSlider horizontalSlider,verticalSlider;
    private String scene="";
    private boolean known,lofi,active;
    private float x,y;
    private long revision,generation;

    SceneBalanceView(Context context,Listener listener){
        super(context);this.listener=listener;
        raised=color(R.color.sw_surface_high);primary=color(R.color.sw_primary);secondary=color(R.color.sw_secondary);
        muted=color(R.color.sw_muted);track=color(R.color.sw_track);ink=color(R.color.sw_on_surface);
        setOrientation(VERTICAL);setPadding(dp(13),dp(15),dp(13),dp(10));setBackground(shape(color(R.color.sw_surface),22));
        addView(label("Баланс сцены",20,ink,true),line());
        hint=label("",14,muted,false);hint.setPadding(0,dp(5),0,dp(8));addView(hint,line());

        TextView top=label("Музыка сцены ↑ 100%",15,secondary,true);top.setGravity(Gravity.CENTER);
        addView(top,line());
        LinearLayout middle=new LinearLayout(context);middle.setOrientation(HORIZONTAL);middle.setGravity(Gravity.CENTER_VERTICAL);
        middle.setLayoutDirection(LAYOUT_DIRECTION_LTR);pad=new Pad(context);
        leftLabel=label("",13,primary,true);leftLabel.setGravity(Gravity.CENTER);
        rightLabel=label("",13,primary,true);rightLabel.setGravity(Gravity.CENTER);
        middle.addView(leftLabel,new LayoutParams(0,LayoutParams.WRAP_CONTENT,21));
        middle.addView(pad,new LayoutParams(0,LayoutParams.WRAP_CONTENT,58));
        middle.addView(rightLabel,new LayoutParams(0,LayoutParams.WRAP_CONTENT,21));addView(middle,line());
        TextView bottom=label("Музыка сцены ↓ 0%",15,secondary,true);bottom.setGravity(Gravity.CENTER);
        addView(bottom,line());

        horizontal=label("",15,ink,true);horizontal.setPadding(0,dp(12),0,0);addView(horizontal,line());
        horizontalSlider=range(context,true);addView(horizontalSlider,line());
        vertical=label("",15,ink,true);addView(vertical,line());
        verticalSlider=range(context,false);addView(verticalSlider,line());
        verticalSlider.setContentDescription("Громкость генератора текущей сцены");
        disable();updateText();
    }
    private LayoutParams line(){return new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT);}
    private int color(int res){return getContext().getColor(res);}
    private int dp(float px){return Math.round(px*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,float radius){GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(radius));return bg;}
    private TextView label(String words,int sp,int tint,boolean strong){
        TextView t=new TextView(getContext());t.setText(words);t.setTextColor(tint);t.setTextSize(sp);
        if(strong)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return t;
    }
    private static float unit(float value){return Float.isNaN(value)?0f:Math.max(0f,Math.min(1f,value));}
    private static int percent(float value){return Math.round(100f*unit(value));}
    private static String display(float value){
        int p=percent(value);return p==0&&value>0?"<1%":p==100&&value<1?">99%":p+"%";
    }
    private static void text(TextView t,String value){if(!value.contentEquals(t.getText()))t.setText(value);}
    private static void description(View v,String value){if(!value.contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))v.setContentDescription(value);}

    /** Invalidates a held pointer or precision-slider drag, including across service replacement. */
    void disable(){
        if(known){generation++;known=false;}
        pad.release();pad.setEnabled(false);horizontalSlider.setEnabled(false);verticalSlider.setEnabled(false);updateText();pad.invalidate();
    }
    void show(String id,boolean alternative,float horizontal,float music,long rev){
        boolean changed=!known||revision!=rev||!scene.equals(id)||lofi!=alternative;
        float xx=unit(horizontal),yy=unit(music);boolean moved=x!=xx||y!=yy;
        if(changed){generation++;pad.release();}
        known=true;revision=rev;scene=id;lofi=alternative;
        active="focus".equals(id)||"walk".equals(id);x=xx;y=yy;
        pad.setEnabled(true);horizontalSlider.setEnabled(true);verticalSlider.setEnabled(true);
        updateText();if(changed||moved)pad.invalidate();
    }
    private void updateText(){
        String left=active?"Эмбиент":"Природа",right=active?(lofi?"Lo-fi":"Минимал-техно"):"Шумы";
        text(hint,!known?"Подключение…":(active?"Горизонталь: от мягкого фона к ритму.":"Горизонталь: природа ↔ цветные шумы. Если фон выключен, сдвиг добавит тихий звук.")+
                " Вертикаль: громкость только генератора сцены. Записи и пробуждение не меняются.");
        text(leftLabel,left);text(rightLabel,right);
        String axis=left+" → "+right;
        text(horizontal,axis+" · "+(known?display(x):"—"));
        text(vertical,"Музыка сцены · "+(known?display(y):"—"));
        description(horizontalSlider,axis);
        description(pad,"Поле баланса сцены. "+axis+": "+(known?display(x):"—")+". Музыка сцены: "+(known?display(y):"—")+
                ". Двигайте точку или используйте регуляторы ниже.");
        int xp=known?percent(x):0,yp=known?percent(y):0;
        if(horizontalSlider.getProgress()!=xp)horizontalSlider.setProgress(xp);
        if(verticalSlider.getProgress()!=yp)verticalSlider.setProgress(yp);
    }
    private boolean current(){return known&&listener.isCurrent(revision,scene,lofi);}
    private static float selected(float prior,int progress){
        if(progress==percent(prior)&&progress!=0&&progress!=100)return prior;
        return unit(progress/100f);
    }
    private void edit(int xx,int yy,boolean editX,boolean editY){
        if(!current()){pad.release();return;}
        float nextX=editX?selected(x,xx):x,nextY=editY?selected(y,yy):y;
        if(nextX!=x||nextY!=y)listener.balance(nextX,nextY);
    }
    private MaterialSlider range(Context c,boolean forX){
        MaterialSlider s=new MaterialSlider(c,forX?primary:secondary);s.setMax(100);
        s.setKeyProgressIncrement(1);s.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            private boolean dragging;private long started;
            private void adjust(int p){if(s.isEnabled()&&(!dragging||generation==started))edit(p,p,forX,!forX);}
            public void onProgressChanged(SeekBar bar,int progress,boolean user){if(user)adjust(progress);}
            public void onStartTrackingTouch(SeekBar bar){dragging=true;started=generation;}
            public void onStopTrackingTouch(SeekBar bar){
                if(bar.getProgress()==0||bar.getProgress()==100)adjust(bar.getProgress());
                dragging=false;updateText();
            }
        });
        return s;
    }

    private final class Pad extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect=new RectF();
        private int pointer=-1;
        private float lastX,lastY,offsetX,offsetY;
        Pad(Context c){super(c);setFocusable(true);setClickable(true);}
        @Override protected void onMeasure(int ws,int hs){int w=resolveSize(dp(300),ws);setMeasuredDimension(w,resolveSize(w,hs));}
        private float side(){return Math.min(getWidth(),getHeight());}
        private float inset(){return Math.min(dp(24),side()/5f);}
        private float run(){return Math.max(1,side()-2*inset());}
        private float left(){return (getWidth()-side())/2f;}
        private float top(){return (getHeight()-side())/2f;}
        private float x0(){return left()+inset();}
        private float y0(){return top()+inset();}
        private void fill(int tint,int alpha){p.setColor(tint);p.setAlpha(alpha);p.setStyle(Paint.Style.FILL);}
        private void stroke(int tint,int alpha,float width){p.setColor(tint);p.setAlpha(alpha);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float size=side(),l=left(),t=top(),r=run(),a=x0(),b=y0();
            rect.set(l+dp(1),t+dp(1),l+size-dp(1),t+size-dp(1));fill(raised,255);c.drawRoundRect(rect,dp(22),dp(22),p);
            for(int i=0;i<5;i++){
                float q=i*.25f;
                stroke(i==2?muted:track, i==2?120:220,dp(1));
                c.drawLine(a+r*q,b,a+r*q,b+r,p);c.drawLine(a,b+r*q,a+r,b+r*q,p);
                for(int j=0;j<5;j++){fill(muted,90);c.drawCircle(a+r*q,b+r*j*.25f,dp(1.25f),p);}
            }
            if(known){
                float px=a+r*x,py=b+r*(1-y);
                // Horizontal and vertical projections help connect the puck to its two labels.
                stroke(primary,170,dp(1.5f));c.drawLine(a,py,a+r,py,p);
                stroke(secondary,190,dp(1.5f));c.drawLine(px,b,px,b+r,p);
                fill(primary,50);c.drawCircle(px,py,dp(isPressed()?21:17),p);
                fill(primary,255);c.drawCircle(px,py,dp(9),p);
                fill(raised,255);c.drawCircle(px,py,dp(3),p);
            }
            stroke(isFocused()?primary:track,255,dp(isFocused()?2:1));c.drawRoundRect(rect,dp(22),dp(22),p);
        }
        void release(){
            if(pointer==-1)return;pointer=-1;setPressed(false);
            if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);invalidate();
        }
        private void point(float px,float py,boolean changeX,boolean changeY){
            edit(percent((px+offsetX-x0())/run()),percent(1-(py+offsetY-y0())/run()),changeX,changeY);
        }
        private void move(float px,float py){boolean xx=px!=lastX,yy=py!=lastY;lastX=px;lastY=py;point(px,py,xx,yy);}
        @Override public boolean onTouchEvent(MotionEvent e){
            if(!isEnabled()||!current())return false;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    if(e.getX()<left()||e.getX()>left()+side()||e.getY()<top()||e.getY()>top()+side())return false;
                    pointer=e.getPointerId(0);setPressed(true);if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
                    lastX=e.getX();lastY=e.getY();float px=x0()+run()*x,py=y0()+run()*(1-y);
                    boolean near=Math.hypot(lastX-px,lastY-py)<=dp(18);
                    offsetX=near?px-lastX:0;offsetY=near?py-lastY:0;
                    if(!near)point(lastX,lastY,true,true);
                    invalidate();return true;
                case MotionEvent.ACTION_MOVE:
                    if(pointer>=0){int k=e.findPointerIndex(pointer);if(k>=0)move(e.getX(k),e.getY(k));}return true;
                case MotionEvent.ACTION_POINTER_UP:
                    if(e.getPointerId(e.getActionIndex())==pointer)release();return true;
                case MotionEvent.ACTION_UP:
                    if(pointer>=0){move(e.getX(),e.getY());release();performClick();}return true;
                case MotionEvent.ACTION_CANCEL:release();return true;
                default:return true;
            }
        }
        @Override public boolean performClick(){super.performClick();return true;}
        @Override public boolean performAccessibilityAction(int action,Bundle args){
            if(action==AccessibilityNodeInfo.ACTION_CLICK&&current()){
                horizontalSlider.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,null);return true;
            }return super.performAccessibilityAction(action,args);
        }
        @Override public boolean onKeyDown(int code,KeyEvent e){
            if(!current())return super.onKeyDown(code,e);
            if(code==KeyEvent.KEYCODE_DPAD_CENTER||code==KeyEvent.KEYCODE_ENTER){horizontalSlider.requestFocus();return true;}
            int dx=0,dy=0;
            switch(code){
                case KeyEvent.KEYCODE_DPAD_LEFT:dx=-5;break;case KeyEvent.KEYCODE_DPAD_RIGHT:dx=5;break;
                case KeyEvent.KEYCODE_DPAD_UP:dy=5;break;case KeyEvent.KEYCODE_DPAD_DOWN:dy=-5;break;
                default:return super.onKeyDown(code,e);
            }
            int nextX=Math.max(0,Math.min(100,percent(x)+dx)),nextY=Math.max(0,Math.min(100,percent(y)+dy));
            if(nextX==percent(x)&&nextY==percent(y))return super.onKeyDown(code,e);
            edit(nextX,nextY,dx!=0,dy!=0);return true;
        }
    }
}
