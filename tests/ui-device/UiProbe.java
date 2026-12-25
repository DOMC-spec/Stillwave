package io.domc.stillwave.test;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Build;
import android.os.Bundle;
import android.text.Layout;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;
import android.widget.TextView;

/** Device-only black-box UI smoke. No app class imports, playback, alarm or data writes. */
public final class UiProbe extends Instrumentation {
    private Activity activity;
    private Throwable failed;
    private int captions;

    @Override public void onCreate(Bundle arguments){super.onCreate(arguments);start();}
    @Override public void onStart(){
        try{
            Context c=getTargetContext();
            Intent launch=c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
            require(launch!=null,"Missing launcher activity");
            activity=startActivitySync(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            idle(()->tap("Сцена"));
            idle(()->{
                for(String label:new String[]{"Фокус","Отдых","Сон","Природа"})caption("Сцена: "+label,label);
                for(String label:new String[]{"Сцена","Микшер","Таймеры"})caption(label,label);
                TextView selected=(TextView)find(button("Сцена"),"Сцена",true);
                require(selected.getCurrentTextColor()==token("sw_secondary"),"Selected tab color mismatches app token");
                if(Build.VERSION.SDK_INT>=31){
                    require(token("sw_primary")==c.getColor(android.R.color.system_accent1_200),"Primary ignores current system palette");
                    require(token("sw_secondary")==c.getColor(android.R.color.system_accent3_200),"Secondary ignores current system palette");
                }
            });
            idle(()->tap("Микшер"));
            idle(()->{
                SeekBar slider=firstSlider(activity.getWindow().getDecorView());
                require(slider!=null,"No accessible native slider on default list mixer");
                require(slider.isFocusable()&&slider.getContentDescription()!=null,"Slider lost accessibility label or keyboard focus");
                // Real draw: inspect high above the track, where only the narrow bar should be ink.
                require(slider.getHeight()>=dp(48),"Touch target below 48dp");
                Bitmap bm=Bitmap.createBitmap(slider.getWidth(),slider.getHeight(),Bitmap.Config.ARGB_8888);
                slider.draw(new Canvas(bm));
                float f=(slider.getProgress()-slider.getMin())/(float)Math.max(1,slider.getMax()-slider.getMin());
                if(slider.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL)f=1-f;
                int x=Math.round(slider.getPaddingLeft()+f*(slider.getWidth()-slider.getPaddingLeft()-slider.getPaddingRight()));
                int y=slider.getHeight()/2+dp(16);
                int ink=bm.getPixel(x,y);
                require(ink==token("sw_primary")||ink==token("sw_secondary"),"M3 vertical handle missing or wrong color");
                int adjacent=x+dp(11)<bm.getWidth()?x+dp(11):x-dp(11);
                require(bm.getPixel(adjacent,y)!=ink,"Handle is not narrow");
                bm.recycle();
            });
            Bundle result=new Bundle();result.putString("stream","\nPASS: "+captions+" centered labels, system colors, accessible slider and M3 handle.\n");
            finish(Activity.RESULT_OK,result);
        }catch(Throwable cause){
            Bundle result=new Bundle();result.putString("stream","\nFAIL: "+cause+"\n");
            finish(Activity.RESULT_CANCELED,result);
        }
    }

    private void idle(Runnable task){
        waitForIdleSync();
        runOnMainSync(()->{try{task.run();}catch(Throwable t){failed=t;}});
        if(failed!=null)throw new AssertionError(failed);
    }
    private int dp(float v){return Math.round(v*activity.getResources().getDisplayMetrics().density);}
    private int token(String name){
        Context c=activity;int id=c.getResources().getIdentifier(name,"color",c.getPackageName());
        require(id!=0,"Missing token "+name);return c.getColor(id);
    }
    private void caption(String description,String title){
        ViewGroup parent=button(description);
        TextView text=(TextView)find(parent,title,true);
        require(text!=null,"Missing text: "+title);
        Layout layout=text.getLayout();
        require(layout!=null&&layout.getLineCount()>0,"Not laid out: "+title);
        int[] p=new int[2];parent.getLocationOnScreen(p);
        float center=p[0]+parent.getWidth()*.5f;
        int[] t=new int[2];text.getLocationOnScreen(t);
        View icon=parent.getChildAt(0);
        int[] i=new int[2];icon.getLocationOnScreen(i);
        require(Math.abs(i[0]+icon.getWidth()*.5f-center)<=dp(2),"Icon off center: "+title);
        for(int line=0;line<layout.getLineCount();line++){
            float textCenter=t[0]+text.getCompoundPaddingLeft()-text.getScrollX()+(layout.getLineLeft(line)+layout.getLineRight(line))*.5f;
            require(Math.abs(textCenter-center)<=dp(2),"Text off center: "+title);
            require(layout.getEllipsisCount(line)==0,"Ellipsized caption: "+title);
        }
        require(layout.getLineEnd(layout.getLineCount()-1)==title.length(),"Clipped caption: "+title);
        require(text.getHeight()>=layout.getHeight(),"Clipped caption height: "+title);
        captions++;
    }
    private void tap(String description){require(button(description).performClick(),"Button not clickable: "+description);}
    private ViewGroup button(String description){
        View found=find(activity.getWindow().getDecorView(),description,false);
        require(found instanceof ViewGroup,"Button missing: "+description);return (ViewGroup)found;
    }
    private View find(View v,String value,boolean byText){
        if(byText?v instanceof TextView&&value.contentEquals(((TextView)v).getText())
                 :v.getContentDescription()!=null&&value.contentEquals(v.getContentDescription()))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View hit=find(g.getChildAt(i),value,byText);if(hit!=null)return hit;}}
        return null;
    }
    private SeekBar firstSlider(View v){
        if(v instanceof SeekBar)return (SeekBar)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){SeekBar hit=firstSlider(g.getChildAt(i));if(hit!=null)return hit;}}
        return null;
    }
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
