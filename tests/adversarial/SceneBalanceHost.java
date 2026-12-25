package io.domc.stillwave;

import android.content.Context;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class SceneBalanceHost {
    private static void yes(boolean value,String what){if(!value)throw new AssertionError(what);}
    private static class Session implements SceneBalanceView.Listener{
        final SceneBalanceView view=new SceneBalanceView(new Context(),this);
        float x=.337f,y=.288f;int edits;String scene="focus";boolean lofi,waking,bound=true;
        long rev=1;
        public boolean isCurrent(long r,String s,boolean f){return bound&&!waking&&rev==r&&scene.equals(s)&&lofi==f;}
        public void balance(float a,float b){edits++;x=a;y=b;show();}
        void show(){view.show(scene,lofi,x,y,rev);}
        void event(View pad,int action,float px,float py){pad.onTouchEvent(new MotionEvent(action,px,py));}
    }
    private static List<View> descendants(View v){
        List<View> r=new ArrayList<>();r.add(v);
        if(v instanceof LinearLayout)for(View c:((LinearLayout)v).kids)r.addAll(descendants(c));return r;
    }
    private static View pad(Session s){
        for(View v:descendants(s.view))if(v.getContentDescription()!=null&&v.getContentDescription().startsWith("Поле баланса сцены."))return v;
        throw new AssertionError("Accessible pad");
    }
    private static SeekBar slider(Session s,int index){
        List<SeekBar> out=new ArrayList<>();for(View v:descendants(s.view))if(v instanceof SeekBar)out.add((SeekBar)v);
        yes(out.size()==2,"Two keyboard/TalkBack native ranges");return out.get(index);
    }
    private static void exact(float a,float b,String what){yes(Float.floatToIntBits(a)==Float.floatToIntBits(b),what+": "+a+" != "+b);}
    public static void main(String[] args){
        Session s=new Session();s.show();View p=pad(s);SeekBar x=slider(s,0),y=slider(s,1);
        for(int i=0;i<30;i++)s.show();yes(s.edits==0,"Refresh wrote levels");
        yes(x.getContentDescription().contains("Минимал-техно")&&x.getProgress()==34&&y.getProgress()==29,"Focus axis");
        float x0=s.x,y0=s.y,px=24+252*x0,py=24+252*(1-y0);
        s.event(p,0,px,py);s.event(p,1,px,py);yes(s.edits==0,"Tapping existing puck shouldn't quantize levels");
        s.event(p,0,px,py);s.event(p,2,px,py-40);s.event(p,1,px,py-40);
        yes(s.edits==1&&s.y>y0,"Vertical motion");exact(s.x,x0,"Vertical changed untouched x");
        y0=s.y;py=24+252*(1-y0);s.event(p,0,px,py);s.event(p,2,px+60,py);s.event(p,1,px+60,py);
        yes(s.edits==2&&s.x>x0,"Horizontal motion");exact(s.y,y0,"Horizontal changed untouched y");
        x0=s.x;y0=s.y;p.onKeyDown(KeyEvent.KEYCODE_DPAD_UP,new KeyEvent());yes(s.edits==3&&s.y>y0,"Vertical key");exact(s.x,x0,"Vertical key rounded x");
        y0=s.y;x.simUser(93);exact(s.y,y0,"Precise X changed Y");yes(s.edits==4&&s.x>.92f,"Precise X edit");
        x0=s.x;y.simStart();y.simUser(60);y.simStop();exact(s.x,x0,"Precise Y changed X");
        s.lofi=true;s.show();yes(x.getContentDescription().contains("Lo-fi"),"Alternative label");
        s.scene="sleep";s.rev++;s.show();yes(x.getContentDescription().contains("Шумы")&&x.getContentDescription().contains("Природа"),"Calm label");
        int count=s.edits;s.event(p,0,24+252*s.x,24+252*(1-s.y));s.scene="walk";s.rev++;
        // Service switches before its UI tick. Cannot mutate new scene from old pointer.
        s.event(p,2,25,25);s.event(p,1,25,25);yes(s.edits==count,"Stale drag before readback");
        s.show();s.event(p,2,25,25);s.event(p,1,25,25);yes(s.edits==count,"Stale drag after readback");
        x.simStart();s.rev++;s.show();x.simUser(10);x.simStop();yes(s.edits==count,"Stale exact drag");
        y.simStart();s.bound=false;s.view.disable();s.bound=true;s.show();y.simUser(12);y.simStop();yes(s.edits==count,"Rebind accepted old drag");
        s.waking=true;x.simUser(5);p.onKeyDown(KeyEvent.KEYCODE_DPAD_DOWN,new KeyEvent());yes(s.edits==count,"Wake edited by scene balance");
        s.waking=false;s.event(p,0,150,150);yes(s.edits==count+1,"One atomic edit at a new point");
        s.event(p,3,150,150);s.event(p,2,270,24);s.event(p,1,270,24);yes(s.edits==count+1,"Cancelled pointer edited");
        System.out.println("PASS: Scene balance labels, native/readback/axis isolation, atomic diagonal, stale/wake/rebind/cancel gestures");
    }
}
