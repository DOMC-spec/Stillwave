package io.domc.stillwave.test;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;

/** Fresh disposable install; checks native settings routes and existing preference contract. */
public final class SettingsUiProbe extends Instrumentation {
    private Activity activity;
    private Throwable failed;
    private static final String VALID="3|relax|15,10,5,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0";
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    @Override public void onStart(){
        try{
            Context c=getTargetContext();
            SharedPreferences stats=c.getSharedPreferences("listening_totals_v1",Context.MODE_PRIVATE);
            SharedPreferences mixes=c.getSharedPreferences("named_mixes_v1",Context.MODE_PRIVATE);
            require(stats.getAll().isEmpty()&&mixes.getAll().isEmpty(),"Use only a fresh disposable install");
            // Pre-existing persisted aggregates with opt-in absent: default off and real 60s total.
            stats.edit().putLong("focus",45000L).putLong("wake",15000L).commit();
            mixes.edit().putString("Проба",VALID).commit();
            activity=startActivitySync(c.getPackageManager().getLaunchIntentForPackage(c.getPackageName()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            await("Слушать");
            idle(()->tap("Настройки"));await("Статистика прослушивания");
            idle(()->tap("Статистика прослушивания"));
            idle(()->{
                require(visible("Назад")!=null,"Settings child is not a full page");
                require(!toggle().isChecked(),"Collection enabled by default");
                require(findText(activity.getWindow().getDecorView(),"Всего: 1 мин"),"Incorrect persisted total");
                require(findText(activity.getWindow().getDecorView(),"Пробуждение"),"Wake total absent");
                changeListeningToggle(true);
                changeListeningToggle(false);
                require(findText(activity.getWindow().getDecorView(),"Всего: 1 мин"),"Opt-out lost totals");
                tap("Очистить статистику");
            });
            confirm("Очистить статистику?","Отмена");
            idle(()->{require(findText(activity.getWindow().getDecorView(),"Всего: 1 мин"),"Cancel cleared totals");tap("Очистить статистику");});
            confirm("Очистить статистику?","Очистить");
            idle(()->{
                require(findText(activity.getWindow().getDecorView(),"Всего: 0 с"),"Clear did not reset");
                require(VALID.equals(mixes.getString("Проба",null)),"Clear changed saved mixes");
                tap("Назад");tap("О приложении");tap("Источники звуков");
                require(visible("Назад")!=null&&findTextContaining(activity.getWindow().getDecorView(),"CC0"),"Credits route or source attribution missing");
                tap("Назад");require(visible("Источники звуков")!=null,"Credits back wrong");
                tap("Назад");require(visible("Статистика прослушивания")!=null,"About back wrong");
                tap("Назад");require(visible("Настройки")!=null,"Settings back wrong");
            });
            Bundle status=new Bundle();status.putString("result","Settings route checks passed");finish(Activity.RESULT_OK,status);
        }catch(Throwable failure){Bundle status=new Bundle();status.putString("result",failure.toString());finish(Activity.RESULT_CANCELED,status);}
    }
    private void idle(Runnable task){
        waitForIdleSync();runOnMainSync(()->{try{task.run();}catch(Throwable t){failed=t;}});
        if(failed!=null)throw new AssertionError(failed);
    }
    private View visible(String description){return find(activity.getWindow().getDecorView(),description);}
    private View find(View view,String description){
        if(!view.isShown())return null;
        if(description.contentEquals(view.getContentDescription()==null?"":view.getContentDescription()))return view;
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){View hit=find(group.getChildAt(i),description);if(hit!=null)return hit;}}
        return null;
    }
    private android.widget.Switch toggle(){View v=visible("Считать время прослушивания");require(v instanceof android.widget.Switch,"Statistics toggle missing");return (android.widget.Switch)v;}
    private void changeListeningToggle(boolean expected){
        android.widget.Switch control=toggle();
        require(control.isEnabled()&&control.isClickable()&&control.isChecked()!=expected,"Statistics toggle unavailable or unexpected initial state");
        control.performClick();
        require(toggle().isChecked()==expected,"Statistics toggle did not transition to desired state");
    }
    private boolean findText(View view,String expected){return findText(view,expected,false);}
    private boolean findTextContaining(View view,String expected){return findText(view,expected,true);}
    private boolean findText(View view,String expected,boolean contains){
        if(!view.isShown())return false;
        if(view instanceof android.widget.TextView){String text=((android.widget.TextView)view).getText().toString();if(contains?text.contains(expected):text.equals(expected))return true;}
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)if(findText(group.getChildAt(i),expected,contains))return true;}
        return false;
    }
    private void tap(String description){
        View v=visible(description);require(v!=null&&v.isEnabled()&&v.performClick(),"Action missing: "+description);
    }
    private void await(String description){
        long end=SystemClock.uptimeMillis()+6000;boolean[] ready={false};
        do{idle(()->{View v=visible(description);ready[0]=v!=null&&v.isEnabled();});if(ready[0])return;SystemClock.sleep(80);}while(SystemClock.uptimeMillis()<end);
        throw new AssertionError("Action did not become available: "+description);
    }
    private void confirm(String title,String label){
        long end=SystemClock.uptimeMillis()+4000;
        do{AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();if(root!=null&&dialogTitle(root,title))
            for(AccessibilityNodeInfo button:root.findAccessibilityNodeInfosByText(label))
                if(button.getText()!=null&&label.equalsIgnoreCase(button.getText().toString())&&button.isVisibleToUser()&&button.isEnabled()&&button.isClickable()&&button.performAction(AccessibilityNodeInfo.ACTION_CLICK))return;
            SystemClock.sleep(60);
        }while(SystemClock.uptimeMillis()<end);
        throw new AssertionError("Confirmation not found: "+label);
    }
    private boolean dialogTitle(AccessibilityNodeInfo root,String title){
        for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(title))
            if(node.getText()!=null&&title.equalsIgnoreCase(node.getText().toString())&&node.isVisibleToUser())return true;
        return false;
    }
    private static void require(boolean value,String label){if(!value)throw new AssertionError(label);}
}
