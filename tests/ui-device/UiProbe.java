package io.domc.stillwave.test;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import android.text.Layout;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;
import android.widget.SeekBar;
import android.widget.TextView;

/** Isolated fresh install, no app class imports. Restores both display and Sleep profile choices. */
public final class UiProbe extends Instrumentation {
    private Activity activity;
    private Throwable failed;
    private int captions;
    private final String[] faders={"Белый шум","Океан","Музыка сцены · генератор","Музыка пробуждения · генератор"};
    private final int[] levels=new int[4];

    @Override public void onCreate(Bundle arguments){super.onCreate(arguments);start();}
    @Override public void onStart(){
        try{
            Context c=getTargetContext();
            Intent launch=c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
            require(launch!=null,"Missing launcher activity");
            activity=startActivitySync(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            idle(()->tap("Сцена"));
            idle(()->{
                for(String label:new String[]{"Фокус","Отдых","Сон","Природа","Прогулка"})caption("Сцена: "+label,label);
                for(String label:new String[]{"Сцена","Микшер","Таймеры"})caption(label,label);
                TextView selected=(TextView)find(button("Сцена"),"Сцена",true);
                require(selected.getCurrentTextColor()==token("sw_secondary"),"Selected tab color mismatches app token");
                if(Build.VERSION.SDK_INT>=31){
                    require(token("sw_primary")==c.getColor(android.R.color.system_accent1_200),"Primary ignores current system palette");
                    require(token("sw_secondary")==c.getColor(android.R.color.system_accent3_200),"Secondary ignores current system palette");
                }
            });
            awaitService();
            checkTransportShell();
            checkNativeBackAndFocus();
            idle(()->{
                require(button("Моя коллекция").isShown(),"Collection shortcut missing");
                View firstRoute=button("Погружение");int routeY=-1;
                for(String label:new String[]{"Погружение","Моя коллекция","Авто","Сценарии"}){
                    View route=button(label);int[] pos=position(route);
                    require(route.getHeight()>=dp(48)&&route.isClickable()&&route.isEnabled(),"Destination is not a full accessible action: "+label);
                    require(pos[0]==position(firstRoute)[0]&&route.getWidth()==firstRoute.getWidth()&&pos[1]>routeY,"Destination rows do not share the compact column: "+label);
                    routeY=pos[1];
                }
                require(firstSlider(activity.getWindow().getDecorView())==null,"Advanced layer controls leaked onto home");
                boolean previouslySaved=find(activity.getWindow().getDecorView(),"Убрать из избранного: Фокус",false)!=null;
                String add="В избранное: Фокус", remove="Убрать из избранного: Фокус";
                tap(previouslySaved?remove:add);tap(previouslySaved?add:remove);
                require(button("Слушать").isEnabled(),"Favorite toggled playback");
            });
            checkActivityProfile();
            idle(()->tap("Погружение"));
            idle(()->{
                View exit=find(activity.getWindow().getDecorView(),"Выйти из погружения",false);
                require(exit!=null&&exit.getHeight()>=dp(48),"Missing accessible immersive exit");
                tap("Вид погружения и ночной режим");
            });
            requireCheckedDialog("Резонанс");clickInDialog("Сбросить фигуры");
            clickInDialog("Печатный ритм");clickInDialog("Ночной режим");clickInDialog("Готово");
            idle(()->activity.onBackPressed());
            idle(()->{tap("Погружение");tap("Вид погружения и ночной режим");});
            requireCheckedDialog("Печатный ритм");requireCheckedDialog("Ночной режим");
            clickInDialog("Полотно");requireCheckedDialog("Полотно");clickInDialog("Резонанс");requireCheckedDialog("Резонанс");
            clickInDialog("Ночной режим");clickInDialog("Готово");
            idle(()->activity.onBackPressed());
            idle(()->{require(button("Погружение").isShown(),"Back failed to restore scene");tap("Микшер");});
            awaitService();
            checkGroups();
            idle(()->{
                SeekBar slider=firstSlider(activity.getWindow().getDecorView());
                require(slider!=null,"No accessible native slider on default list mixer");
                require(sliderCount(activity.getWindow().getDecorView())==18,"Detailed mixer omitted layers");
                String[] required={"Музыка сцены · генератор","Музыка пробуждения · генератор","Тихие окна · запись","За окном светает · запись"};
                for(String label:required){View layer=find(activity.getWindow().getDecorView(),"Громкость: "+label,false);require(layer instanceof SeekBar&&layer.isEnabled(),"Layer missing or disabled: "+label);}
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
                for(int i=0;i<levels.length;i++)levels[i]=((SeekBar)find(activity.getWindow().getDecorView(),"Громкость: "+faders[i],false)).getProgress();
            });
            checkSleepControl();
            try{
                chooseMode("Баланс — двумерный регулятор");
                idle(this::checkSceneBalance);
                idle(()->tap("Точный баланс четырёх дорожек"));
                idle(()->{
                    View tree=activity.getWindow().getDecorView();
                    for(int i=0;i<levels.length;i++){
                        View bar=find(tree,"Громкость: "+faders[i],false);
                        require(bar instanceof SeekBar&&bar.isShown()&&bar.getHeight()>=dp(48),"Missing precise range: "+faders[i]);
                        require(((SeekBar)bar).getProgress()==levels[i],"Opening changed gain: "+faders[i]);
                    }
                });
                idle(this::checkPad);
            }finally{chooseMode("Подробный — все уровни отдельно");}
            idle(()->{
                require(sliderCount(activity.getWindow().getDecorView())==18,"Did not restore list mode");
            });
            Bundle result=new Bundle();result.putString("stream","\nPASS: "+captions+" centered captions, native Back from Mixer/Timers and secondary routes, keyboard return focus, fixed single transport on 3 tabs before/after scroll without playback, immersive entry/exit, Focus/Walk/Sleep choice without play, Walk manual range, independent styles, grouped/active scopes with 18 unchanged ranges, context-aware XY + 2 native ranges and old four-lane balance, system colors and M3 handle.\n");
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
    private void awaitService(){
        long end=SystemClock.uptimeMillis()+4000;boolean[] ready={false};
        do{
            idle(()->{View v=find(activity.getWindow().getDecorView(),"Слушать",false);ready[0]=v!=null&&v.isEnabled();});
            if(ready[0])return;
            SystemClock.sleep(60);
        }while(SystemClock.uptimeMillis()<end);
        throw new AssertionError("Playback service did not bind");
    }
    private void change(SeekBar slider,int target){
        Bundle args=new Bundle();args.putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE,target);
        require(slider.performAccessibilityAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId(),args),"Accessible range ignored "+target);
    }
    private void checkNativeBackAndFocus(){
        // Inject real Back key events through Instrumentation, not direct onBackPressed calls.
        for(String tab:new String[]{"Микшер","Таймеры"}){
            idle(()->tap(tab));
            sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
            idle(()->{require(button("Погружение").isShown(),"Native Back did not return to Scene from "+tab);});
        }
        // Verify invoking row survives secondary route and restores native keyboard focus.
        setInTouchMode(false);
        View[] origin={null};
        idle(()->{
            origin[0]=button("Сценарии");
            require(origin[0].requestFocus(),"Invoking row could not receive native keyboard focus");
            require(origin[0].createAccessibilityNodeInfo().isClickable(),"Invoking row lacks native accessibility click action");
            tap("Сценарии");
        });
        idle(()->require(button("Назад").isShown(),"Scenario editor did not open"));
        sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
        idle(()->{
            require(origin[0].isShown()&&origin[0].isFocused(),"Native route Back did not restore its invoking row");
            require(button("Слушать").isEnabled(),"Back unexpectedly engaged playback");
        });
        setInTouchMode(true);
    }
    private void checkTransportShell(){
        for(String tab:new String[]{"Сцена","Микшер","Таймеры"}){
            idle(()->tap(tab));
            idle(()->{
                checkTransportControls();
                View body=firstVisibleScroll(activity.getWindow().getDecorView());
                require(body instanceof android.widget.ScrollView,"Scrollable main body absent on "+tab);
                android.widget.ScrollView scroll=(android.widget.ScrollView)body;
                scroll.scrollTo(0,scroll.getChildAt(0).getHeight());
            });
            idle(this::checkTransportControls);
        }
        idle(()->tap("Сцена"));
        idle(()->{View v=firstVisibleScroll(activity.getWindow().getDecorView());if(v!=null)v.scrollTo(0,0);});
    }
    private void checkTransportControls(){
        View tree=activity.getWindow().getDecorView();String stop="Остановить звук и сбросить таймер";
        require(visibleCount(tree,"Слушать")==1&&visibleCount(tree,stop)==1,
                "Expected one play/stop pair on active tab; navigation must not play audio");
        for(String action:new String[]{"Слушать",stop}){
            View control=button(action);android.graphics.Rect visible=new android.graphics.Rect();
            require(control.isEnabled()&&control.getGlobalVisibleRect(visible)&&visible.height()>=dp(48),
                    "Fixed transport clipped or disabled: "+action);
        }
    }
    private int visibleCount(View v,String label){
        if(!v.isShown())return 0;
        int n=v.getContentDescription()!=null&&label.contentEquals(v.getContentDescription())?1:0;
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++)n+=visibleCount(group.getChildAt(i),label);}
        return n;
    }
    private View firstVisibleScroll(View v){
        if(!v.isShown())return null;
        if(v instanceof android.widget.ScrollView)return v;
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++){
            View child=firstVisibleScroll(group.getChildAt(i));if(child!=null)return child;
        }}
        return null;
    }
    private void checkActivityProfile(){
        idle(()->tap("Микшер"));
        View tree=activity.getWindow().getDecorView();
        String tempo="Ручной темп, ударов в минуту",style="Lo-fi вместо минимал-техно",step="Подстраивать темп под шаг";
        int[] prior=new int[3];boolean[] lofi=new boolean[2];
        idle(()->{
            SeekBar f=(SeekBar)prefix(tree,"Ритм: ",false);android.widget.Switch opt=(android.widget.Switch)find(tree,style,false);
            require(f!=null&&f.isShown()&&!find(tree,step,false).isShown(),"Focus panel/sensor separation");
            prior[0]=f.getProgress();lofi[0]=opt.isChecked();change(f,prior[0]==34?35:34);opt.performClick();
            require(button("Слушать").isEnabled(),"Focus controls started playback");tap("Сцена");tap("Сцена: Прогулка");tap("Микшер");
        });
        idle(()->{
            SeekBar rhythm=(SeekBar)prefix(tree,"Ритм: ",false),bpm=(SeekBar)find(tree,tempo,false);
            android.widget.Switch opt=(android.widget.Switch)find(tree,style,false),sync=(android.widget.Switch)find(tree,step,false);
            require(bpm.isShown()&&bpm.getMin()==55&&bpm.getMax()==160,"Walk manual tempo range");
            require(sync!=null&&sync.isShown()&&!sync.isChecked(),"Walk shouldn't opt in to motion tracking");
            require(activity.hasWindowFocus(),"Scene selection opened an unexpected dialog");
            prior[1]=rhythm.getProgress();prior[2]=bpm.getProgress();lofi[1]=opt.isChecked();
            change(rhythm,prior[1]==68?69:68);change(bpm,prior[2]==120?121:120);opt.performClick();
            require(button("Слушать").isEnabled(),"Walk settings started playback");
            tap("Сцена");tap("Сцена: Фокус");tap("Микшер");
        });
        idle(()->{
            SeekBar rhythm=(SeekBar)prefix(tree,"Ритм: ",false);android.widget.Switch opt=(android.widget.Switch)find(tree,style,false);
            require(rhythm.getProgress()==(prior[0]==34?35:34)&&opt.isChecked()!=lofi[0],"Walk changed Focus settings");
            change(rhythm,prior[0]);opt.performClick();tap("Сцена");tap("Сцена: Прогулка");tap("Микшер");
        });
        idle(()->{
            SeekBar rhythm=(SeekBar)prefix(tree,"Ритм: ",false),bpm=(SeekBar)find(tree,tempo,false);
            android.widget.Switch opt=(android.widget.Switch)find(tree,style,false);
            require(rhythm.getProgress()==(prior[1]==68?69:68)&&bpm.getProgress()==(prior[2]==120?121:120)&&opt.isChecked()!=lofi[1],"Walk values didn't survive scene roundtrip");
            change(rhythm,prior[1]);change(bpm,prior[2]);opt.performClick();tap("Сцена");tap("Сцена: Фокус");tap("Микшер");
        });
        idle(()->tap("Сцена"));
    }
    private void checkGroups(){
        String[] groups={"Генераторы музыки","Записи музыки","Вода и погода","Лес и камин","Цветные шумы"};
        View root=activity.getWindow().getDecorView();
        idle(()->{
            View only=find(root,"Включённые",false);
            require(only.isSelected()&&visibleSliders(root)>0&&visibleSliders(root)<18,"First visit should expose only audible lanes");
            find(root,"Все",false).performClick();require(visibleSliders(root)==0,"All-layers view should start collapsed");
            for(String group:groups){
                View header=prefix(root,group+". ",false);
                require(header!=null&&header.isShown()&&header.performClick(),"Category cannot expand: "+group);
            }
            require(visibleSliders(root)==18,"Could not reach all 18 individual lanes");
        });
        int[] gains=new int[18];String[] labels=new String[18];
        idle(()->{
            int i=0;
            for(SeekBar bar:ranges(root)){
                gains[i]=bar.getProgress();labels[i++]=bar.getContentDescription().toString();
            }
            require(find(root,"Включённые",false).performClick(),"No active-only scope");
        });
        idle(()->{
            int active=0;
            for(int i=0;i<18;i++){
                View bar=find(root,labels[i],false);require(bar.isShown()==(gains[i]>0),"Filter mismatch: "+labels[i]);
                if(gains[i]>0)active++;
            }
            require(active>0&&active<18&&active==visibleSliders(root),"Filter wasn't selective");
            find(root,"Все",false).performClick();
        });
        idle(()->{
            require(visibleSliders(root)==18,"Full scope lost expanded categories");
            for(int i=0;i<18;i++)require(((SeekBar)find(root,labels[i],false)).getProgress()==gains[i],"Filter changed gain: "+labels[i]);
            require(button("Подробный").isSelected()&&button("Баланс").performClick(),"No local switch to Balance");
        });
        idle(()->{
            require(button("Баланс").isSelected(),"Local mode not selected");
            require(activity.getSharedPreferences("ui_v1",android.content.Context.MODE_PRIVATE).getBoolean("mixer_layout_v2",false),"Local mode didn't persist Settings preference");
            require(button("Подробный").performClick(),"No local switch to detailed mixer");
        });
        idle(()->{
            require(button("Подробный").isSelected()&&!activity.getSharedPreferences("ui_v1",android.content.Context.MODE_PRIVATE).getBoolean("mixer_layout_v2",true),"Detailed mode not persisted");
            require(visibleSliders(root)==18,"Local modes lost expanded categories");
            for(int i=0;i<18;i++)require(((SeekBar)find(root,labels[i],false)).getProgress()==gains[i],"Switching modes changed gain: "+labels[i]);
        });
    }
    private java.util.ArrayList<SeekBar> ranges(View v){
        java.util.ArrayList<SeekBar> result=new java.util.ArrayList<>();
        if(isLayer(v))result.add((SeekBar)v);
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)result.addAll(ranges(g.getChildAt(i)));}
        return result;
    }
    private int visibleSliders(View tree){int n=0;for(SeekBar b:ranges(tree))if(b.isShown())n++;return n;}
    private RadioButton profile(String title){
        View v=find(activity.getWindow().getDecorView(),"Профиль музыки сна: "+title,false);
        require(v instanceof RadioButton,"Missing native profile control: "+title);return (RadioButton)v;
    }
    private void checkSleepControl(){
        idle(()->tap("Сцена"));
        idle(()->{tap("Сцена: Сон");tap("Микшер");});boolean[] original={false};
        idle(()->{
            RadioButton a=profile("Классический"),b=profile("Глубокий");
            require(a.isEnabled()&&b.isEnabled()&&a.isChecked()!=b.isChecked(),"No unique enabled choice");
            original[0]=b.isChecked();
            (original[0]?a:b).performClick();
            require(profile("Глубокий").isChecked()!=original[0]&&profile("Классический").isChecked()==original[0],"Profile selection did not change");
        });
        try{
            idle(()->{tap("Сцена");tap("Микшер");});
            idle(()->{
                require(profile("Глубокий").isChecked()!=original[0],"Mixer did not reflect scene choice");
                require(button("Слушать").isEnabled(),"Selecting a profile should not start audio");
            });
        }finally{
            idle(()->{profile(original[0]?"Глубокий":"Классический").performClick();tap("Сцена");tap("Сцена: Фокус");tap("Микшер");});
        }
    }
    private void chooseMode(String name){
        idle(()->tap("Настройки"));
        idle(()->{
            require(button("Назад").isShown(),"Settings is not a full page");
            String detailed="Подробный — все уровни отдельно",balance="Баланс — двумерный регулятор";
            View chosen=find(activity.getWindow().getDecorView(),name,true);
            View other=find(activity.getWindow().getDecorView(),name.equals(balance)?detailed:balance,true);
            require(chosen instanceof RadioButton&&other instanceof RadioButton&&chosen.isShown()&&chosen.isEnabled(),"Settings mixer choice unavailable: "+name);
            ((RadioButton)chosen).performClick();
            require(((RadioButton)chosen).isChecked()&&!((RadioButton)other).isChecked(),"Settings mixer radio choice did not change: "+name);
            require(activity.getSharedPreferences("ui_v1",Context.MODE_PRIVATE).getBoolean("mixer_layout_v2",false)==name.equals(balance),"Settings mixer choice not persisted");
        });
        sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
        idle(()->require(button("Микшер").isShown()&&button(name.startsWith("Баланс")?"Баланс":"Подробный").isSelected(),"Native Back did not restore selected mixer"));
    }
    private void requireCheckedDialog(String text){
        long end=SystemClock.uptimeMillis()+4000;
        do{
            AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();
            if(root!=null)for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(text))
                if(node.getText()!=null&&text.equalsIgnoreCase(node.getText().toString())&&node.isVisibleToUser()&&node.isCheckable()&&node.isChecked())return;
            SystemClock.sleep(60);
        }while(SystemClock.uptimeMillis()<end);
        throw new AssertionError("Dialog did not remember "+text);
    }
    private void clickInDialog(String text){
        long end=SystemClock.uptimeMillis()+4000;
        do{
            AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();
            if(root!=null&&dialogTitle(root,"Вид погружения")){
                for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(text)){
                    if(node.getText()!=null&&text.equalsIgnoreCase(node.getText().toString())&&node.isVisibleToUser()&&node.isEnabled()&&node.isClickable()&&node.performAction(AccessibilityNodeInfo.ACTION_CLICK))return;
                }
            }
            SystemClock.sleep(60);
        }while(SystemClock.uptimeMillis()<end);
        throw new AssertionError("Dialog choice not clickable: "+text);
    }
    private boolean dialogTitle(AccessibilityNodeInfo root,String title){
        for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(title))
            if(node.getText()!=null&&title.equalsIgnoreCase(node.getText().toString())&&node.isVisibleToUser())return true;
        return false;
    }
    private void checkSceneBalance(){
        View tree=activity.getWindow().getDecorView(),field=prefix(tree,"Поле баланса сцены.",false);
        require(field!=null&&field.isShown()&&Math.abs(field.getWidth()-field.getHeight())<=1&&field.getWidth()>=dp(96),"Context pad isn't square");
        String desc=field.getContentDescription().toString();
        require(desc.contains("Эмбиент")&&(desc.contains("Минимал-техно")||desc.contains("Lo-fi")),"Focus X axis");
        TextView ambient=(TextView)prefix(tree,"Эмбиент\n",true);
        TextView rhythmic=(TextView)prefix(tree,desc.contains("Lo-fi")?"Lo-fi\n":"Минимал-техно\n",true);
        require(ambient!=null&&rhythmic!=null&&ambient.getText().toString().endsWith("%")&&rhythmic.getText().toString().endsWith("%"),"Missing real X endpoint proportions");
        View x=prefix(tree,"Эмбиент → ",false),y=find(tree,"Громкость генератора текущей сцены",false);
        require(x instanceof SeekBar&&x.isShown()&&x.getHeight()>=dp(48),"Missing precise X axis");
        require(y instanceof SeekBar&&y.isShown()&&y.getHeight()>=dp(48),"Missing precise music axis");
        SeekBar horizontal=(SeekBar)x,music=(SeekBar)y;int priorX=horizontal.getProgress(),priorY=music.getProgress();
        change(horizontal,priorX==47?48:47);require(music.getProgress()==priorY,"Horizontal changed independent Y");
        change(music,priorY==62?63:62);require(horizontal.getProgress()==(priorX==47?48:47),"Vertical changed independent X");
        change(horizontal,priorX);change(music,priorY);
        require(button("Слушать").isEnabled(),"Balance editing started playback");
    }
    private void checkPad(){
        View tree=activity.getWindow().getDecorView();
        View field=prefix(tree,"Поле баланса.",false);
        require(field!=null&&Math.abs(field.getWidth()-field.getHeight())<=1&&field.getWidth()>=dp(96),"XY field is not usable/square");
        int[] p=position(field);
        String[] edges={"Белый шум","Океан","Музыка сцены","Музыка пробуждения"};
        for(int i=0;i<edges.length;i++){
            TextView t=(TextView)prefix(tree,edges[i]+"\n",true);require(t!=null,"Missing edge: "+edges[i]);
            Layout l=t.getLayout();require(l!=null&&l.getLineCount()>0&&l.getLineEnd(l.getLineCount()-1)==t.length(),"Cut-off edge: "+edges[i]);
            for(int j=0;j<l.getLineCount();j++)require(l.getEllipsisCount(j)==0,"Ellipsized edge: "+edges[i]);
            require(t.getHeight()-t.getPaddingBottom()-t.getPaddingTop()>=l.getHeight(),"Clipped edge height: "+edges[i]);
            int[] q=position(t);
            boolean stack=activity.getResources().getConfiguration().screenWidthDp<360||activity.getResources().getConfiguration().fontScale>1.3f;
            boolean surrounds=i==0?(stack?q[1]>=p[1]+field.getHeight()-1:q[0]+t.getWidth()<=p[0]+1):
                    i==1?(stack?q[1]>=p[1]+field.getHeight()-1:q[0]>=p[0]+field.getWidth()-1):
                    i==2?q[1]+t.getHeight()<=p[1]+1:q[1]>=p[1]+field.getHeight()-1;
            require(surrounds,"Label is not on its own side: "+edges[i]);
        }
        require(find(tree,"Точная настройка · 4 слоя",true)==null,"Redundant inner disclosure");
        require(prefix(tree,"↑ Генераторы громче",true)!=null&&prefix(tree,"↓ Генераторы тише",true)!=null,"Shared generator axis not labelled");
        require(field.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK,null),"Could not focus exact ranges");
    }
    private int[] position(View v){int[] p=new int[2];v.getLocationOnScreen(p);return p;}
    private View prefix(View v,String prefix,boolean text){
        CharSequence value=text&&v instanceof TextView?((TextView)v).getText():!text?v.getContentDescription():null;
        if(value!=null&&value.toString().startsWith(prefix))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View hit=prefix(g.getChildAt(i),prefix,text);if(hit!=null)return hit;}}
        return null;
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
    private boolean isLayer(View v){return v instanceof SeekBar&&v.getContentDescription()!=null&&v.getContentDescription().toString().startsWith("Громкость: ");}
    private int sliderCount(View v){
        int total=isLayer(v)?1:0;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)total+=sliderCount(g.getChildAt(i));}
        return total;
    }
    private SeekBar firstSlider(View v){
        if(isLayer(v))return (SeekBar)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){SeekBar hit=firstSlider(g.getChildAt(i));if(hit!=null)return hit;}}
        return null;
    }
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
