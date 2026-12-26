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
import android.widget.TextView;

/** Independent native UX08 probe; run only on a fresh isolated install. */
public final class TimerUiProbe extends Instrumentation {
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
            idle(()->{
                require(shown("Без таймера")&&!shown("Снять таймер сессии"),"Disconnected/empty timer state");
                require(shown("Настроить будильник"),"Alarm entry missing");
                tap("Таймер сна.");
            });
            idle(()->{set("Длительность таймера сна в минутах","4");tap("Установить таймер сна");require(shown("Длительность таймера сна в минутах"),"Invalid sleep closed editor");});
            idle(()->{set("Длительность таймера сна в минутах","120");tap("Установить таймер сна");});
            idle(()->{require(shown("2:00:00")&&shown("На паузе")&&shown("Слушать"),"Sleep must be paused and use hours");require(shown("Таймер сна. Звук плавно стихнет. 120 мин"),"Sleep preference not refreshed");tap("Pomodoro.");});
            idle(()->{set("Минуты работы","0");tap("Установить Pomodoro");require(shown("Минуты работы"),"Invalid work closed editor");set("Минуты работы","25");set("Минуты отдыха","61");tap("Установить Pomodoro");require(shown("Минуты отдыха"),"Invalid rest closed editor");set("Минуты отдыха","5");tap("Установить Pomodoro");});
            idle(()->{require(shown("Pomodoro: Работа")&&shown("25:00")&&shown("На паузе")&&shown("Слушать"),"Pomodoro replaces sleep without autoplay");tap("Сценарии.");});
            final String[] titles={"Глубокая работа","Чтение","Программирование","Короткий сон","Отдых","Медитация","Подготовка ко сну"};
            final int[] defaults={50,30,45,20,25,10,30};
            for(int i=0;i<titles.length;i++){
                final String title=titles[i];final int minutes=defaults[i];
                idle(()->tap(title+"."));
                idle(()->{EditText input=(EditText)find("Длительность сценария в минутах",false);require(input!=null&&input.isShown()&&Integer.toString(minutes).contentEquals(input.getText()),"Wrong default: "+title);tap("Отмена");});
            }
            idle(()->{tap("Чтение.");set("Длительность сценария в минутах","121");tap("Начать сценарий");require(shown("Длительность сценария в минутах"),"Invalid scenario closed editor");tap("Назад");});
            idle(()->tap("Назад"));
            idle(()->{require(shown("Pomodoro: Работа")&&shown("25:00"),"Scenario preview mutated current session");tap("Снять таймер сессии");});
            idle(()->require(shown("Без таймера")&&!shown("Снять таймер сессии"),"Clear did not restore no-timer state"));
            Bundle result=new Bundle();result.putString("stream","\nPASS: "+checks+" native checks for compact timers, validation, seven scenario defaults, explicit cancel/back, replacement without autoplay.\n");finish(Activity.RESULT_OK,result);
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
