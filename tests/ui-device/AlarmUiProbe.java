package io.domc.stillwave.test;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Switch;
import android.app.AlarmManager;
import android.os.Build;
import android.widget.TextView;

/** Native UX09 editor probe; only on a fresh isolated install. Never arms a real alarm. */
public final class AlarmUiProbe extends Instrumentation {
    private Activity activity;
    private Throwable failed;
    private int checks;
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    @Override public void onStart(){
        try{
            Context c=getTargetContext();
            Intent launch=c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
            activity=startActivitySync(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            idle(()->tap("Таймеры"));
            long deadline=SystemClock.uptimeMillis()+5000;
            boolean[] ready={false};
            do{
                idle(()->ready[0]=shown("Слушать")&&find("Слушать",false).isEnabled());
                if(ready[0])break;SystemClock.sleep(70);
            }while(SystemClock.uptimeMillis()<deadline);
            require(ready[0],"Playback service did not bind");
            idle(()->{require(shown("Настроить будильник"),"Alarm entry missing");tap("Настроить будильник");});
            idle(()->{
                require(shown("Будильник")&&shown("Выбрать время"),"Unified alarm editor missing");
                require(find("Основной сигнал:",true)!=null,"Exact signal preview missing");
                SeekBar gain=(SeekBar)find("Целевой уровень микса",false),music=(SeekBar)find("Генератор пробуждения",false);
                require(gain!=null&&gain.getMin()==20&&gain.getMax()==80,"Gain range");
                require(music!=null&&music.getMin()==0&&music.getMax()==100,"Music range");
                Switch dawn=(Switch)find("Рассвет за 5 минут",false);require(dawn!=null,"Dawn toggle");
                dawn.setChecked(true);require(find("Основной сигнал:",true)!=null,"Dawn preview must retain main signal");
                gain.setProgress(20);music.setProgress(0);
                require(find("Целевой уровень микса: 20%",false)!=null&&find("Генератор пробуждения: 0%",false)!=null,"Draft updates");
                AlarmManager mgr=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
                if(Build.VERSION.SDK_INT>=31&&!mgr.canScheduleExactAlarms()){
                    require(shown("Разрешить точные будильники"),"Denied permission must provide request action");
                    require(!find("Установить будильник",false).isEnabled(),"Permission denied cannot arm");
                }
                tap("Назад без изменений");
            });
            idle(()->{require(shown("Настроить будильник")&&!shown("Отменить будильник"),"Unconfirmed draft must not arm");tap("Настроить будильник");});
            idle(()->{
                SeekBar gain=(SeekBar)find("Целевой уровень микса",false);
                require(gain.getProgress()==55,"Unconfirmed draft must not save preferences");
                tap("Назад без изменений");
            });
            Bundle result=new Bundle();result.putString("stream","\nPASS: "+checks+" native checks for alarm editor preview, validity ranges, denied permission and unconfirmed draft.\n");finish(Activity.RESULT_OK,result);
        }catch(Throwable cause){Bundle result=new Bundle();result.putString("stream","\nFAIL: "+cause+"\n");finish(Activity.RESULT_CANCELED,result);}
    }
    private void idle(Runnable task){
        waitForIdleSync();runOnMainSync(()->{try{task.run();}catch(Throwable t){failed=t;}});if(failed!=null)throw new AssertionError(failed);
    }
    private void require(boolean valid,String message){if(!valid)throw new AssertionError(message);checks++;}
    private View find(String label,boolean prefix){return find(activity.getWindow().getDecorView(),label,prefix);}
    private View find(View view,String label,boolean prefix){
        if(!view.isShown())return null;
        CharSequence d=view.getContentDescription(),t=view instanceof TextView?((TextView)view).getText():null;
        if(matches(d,label,prefix)||matches(t,label,prefix))return view;
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){View hit=find(group.getChildAt(i),label,prefix);if(hit!=null)return hit;}}
        return null;
    }
    private boolean matches(CharSequence candidate,String value,boolean prefix){return candidate!=null&&(prefix?candidate.toString().startsWith(value):value.contentEquals(candidate));}
    private boolean shown(String label){return find(label,false)!=null||find(label+".",true)!=null;}
    private void tap(String label){View found=find(label,true);require(found!=null,"Missing "+label);while(found!=null&&!found.isClickable()){if(!(found.getParent() instanceof View))break;found=(View)found.getParent();}require(found!=null&&found.isEnabled()&&found.performClick(),"Cannot tap "+label);}
    private void set(String label,String value){View v=find(label,false);require(v instanceof EditText,"Missing editor "+label);((EditText)v).setText(value);}
}
