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
import android.widget.EditText;
import java.util.Collections;

/** Fresh disposable install; checks native collection routes and existing preference contract. */
public final class CollectionUiProbe extends Instrumentation {
    private Activity activity;
    private Throwable failed;
    private static final String VALID="3|relax|15,10,5,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0";
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    @Override public void onStart(){
        try{
            Context c=getTargetContext();
            SharedPreferences mixes=c.getSharedPreferences("named_mixes_v1",Context.MODE_PRIVATE);
            require(mixes.getAll().isEmpty(),"Use only a fresh disposable install");
            c.getSharedPreferences("ui_v1",Context.MODE_PRIVATE).edit().putStringSet("favorite_scenes_v1",Collections.singleton("focus")).commit();
            mixes.edit().putString("Проба",VALID).putInt("Повреждён",42).commit();
            Intent launch=c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
            activity=startActivitySync(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            await("Слушать");
            idle(()->tap("Моя коллекция"));
            idle(()->{
                require(visible("Слушать · Фокус")!=null,"Favorite action missing");
                require(visible("Слушать микс · Проба")!=null,"Quick mix action missing");
                tap("Управление миксами");
            });
            idle(()->tap("Проба · Отдых"));
            idle(()->tap("Загрузить без запуска"));
            await("Слушать");
            idle(()->tap("Моя коллекция"));
            idle(()->tap("Сохранить текущий микс"));
            idle(()->{
                EditText field=input();field.setText("   ");tap("Сохранить микс");
                require(field.getError()!=null,"Blank name accepted");
                field.setText(" Проба ");tap("Сохранить микс");
            });
            confirm("Заменить микс?","Отмена");
            idle(()->{
                require(" Проба ".contentEquals(input().getText()),"Cancel lost draft");
                require(VALID.equals(mixes.getString("Проба",null)),"Cancel changed stored mix");
                input().setText(" Новый ");tap("Сохранить микс");
            });
            idle(()->{
                require(mixes.getString("Новый","").startsWith("3|relax|"),"Save did not normalize name or scene");
                require(visible("Слушать микс · Новый")!=null,"Save result absent from collection");
                tap("Управление миксами");
            });
            idle(()->tap("Повреждён · Запись повреждена"));
            idle(()->tap("Удалить микс"));
            confirm("Удалить микс?","Отмена");
            idle(()->{require(mixes.getInt("Повреждён",0)==42,"Cancelled deletion removed corrupt entry");tap("Удалить микс");});
            confirm("Удалить микс?","Удалить");
            idle(()->{
                require(!mixes.contains("Повреждён"),"Corrupt entry not deleted");
                require(visible("Проба · Отдых")!=null,"Delete did not restore management");
                tap("Назад");
            });
            idle(()->tap("Слушать микс · Проба"));
            await("Поставить на паузу");
            idle(()->tap("Моя коллекция"));
            idle(()->tap("Управление миксами"));
            idle(()->tap("Новый · Отдых"));
            idle(()->tap("Загрузить без запуска"));
            await("Поставить на паузу");
            idle(()->tap("Остановить звук и сбросить таймер"));
            Bundle status=new Bundle();status.putString("result","Collection route checks passed");finish(Activity.RESULT_OK,status);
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
    private EditText input(){View v=visible("Название микса");require(v instanceof EditText,"Save field missing");return (EditText)v;}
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
