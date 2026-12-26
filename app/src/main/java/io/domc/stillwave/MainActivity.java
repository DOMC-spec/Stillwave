package io.domc.stillwave;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.AudioManager;
import android.os.*;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int WR=-2, FULL=-1;
    private static final String[] IDS={"focus","relax","sleep","nature","walk"}, NAMES={"Фокус","Отдых","Сон","Природа","Прогулка"};
    // A walking profile must never enter the alarm selector or its transport.
    private static final String[] ALARM_IDS={"focus","relax","sleep","nature"}, ALARM_NAMES=Arrays.copyOf(NAMES,ALARM_IDS.length);
    private static final int STEP_REQUEST=2401,AUTO_STEP_REQUEST=2402;
    private static final String FAVORITES_KEY="favorite_scenes_v1";
    private FavoriteScenes favorites;
    private String autoPermissionToken;
    private Part bookmark,autoButton,scenarioButton;
    private TextView whyAuto;
    private final ArrayList<View> sessionActions=new ArrayList<>();
    private static final String[] LINES={"Ровный фон для одного дела.","Мягкие волны, чтобы выдохнуть.","Тихий фон для конца дня.","Лесной пейзаж, не выходя из дома.","Мягкий бит в твоём темпе."};
    private static final String[] LAYERS=PlaybackService.KEYS;
    private static final int[] BALANCE_LAYERS={MixProfile.WHITE_NOISE,MixProfile.OCEAN,MixProfile.SLEEP_MUSIC,MixProfile.WAKE_MUSIC};
    private final boolean[] available=new boolean[LAYERS.length];
    private final Handler handler=new Handler(Looper.getMainLooper());
    private PlaybackService service; private boolean visible;
    private SessionBinding binding;
    private FrameLayout stage,immersionScreen;
    private ImmersionView immersion;private boolean resumed,nightArt;
    private AlertDialog appearanceDialog;
    private TextView immersionHint;private long gestureHintUntil;private boolean immersionWasPlaying;
    private int priorSystemUi,priorBarsBehavior,restoreBars;
    private android.window.OnBackInvokedCallback routeBack;
    private View routeInvoker;
    private Boolean restoredInvokerAccessibility;
    private TransportPresentation.Command renderedTransport=TransportPresentation.Command.DISABLED;
    private PlaybackService renderedTransportService;
    private boolean renderedDawning,renderedWaking,renderedRetry;
    private long renderedMixRevision;
    private Part immersionEntry;
    private LinearLayout root,body,nav; private ScrollView scroll;
    private TextView timerCountdown,timerStatus;
    private PlaybackService renderedTimerService;
    private long renderedTimerRevision=-1;
    private SessionTimerPresentation.Kind renderedTimerKind=SessionTimerPresentation.Kind.UNKNOWN;
    private boolean immersionReturnAccessibility;
    private Part timerClear,alarmCancel,alarmEntry;
    private TimerRow sleepTimerRow,pomoTimerRow;
    private TextView sceneName,sceneSub,sceneNo,badge,sessionStatus,adaptCaption,timerLabel,alarmLabel,playText,errorText;
    private TextView transportTitle,transportStatus; private LinearLayout transportErrors; private Part retryPart;
    private AlertDialog transportConfirm;
    private Glyph playIcon; private Part playPart,stopPart;private WaveArt art; private Switch adapt;
    private boolean syncing;
    private long checkedAlarmAt=-10_000L,cachedAlarmAt;
    private final Part[] modeParts=new Part[IDS.length];private final TextView[] modeLabels=new TextView[IDS.length];private final Glyph[] modeIcons=new Glyph[IDS.length];
    private final SeekBar[] sliders=new SeekBar[LAYERS.length];private final TextView[] percents=new TextView[LAYERS.length];
    private final MixerSections sections=new MixerSections();
    private final SectionCard[] sectionCards=new SectionCard[MixerSections.NAMES.length];
    private final LinearLayout[] layerRows=new LinearLayout[LAYERS.length];
    private final boolean[] trackingLayer=new boolean[LAYERS.length];
    private TextView scopeSummary,mixerSceneLabel;
    private Part scopeActive,scopeAll,showAllLayers,saveMixerButton;
    private int appliedPalette;
    private BalanceMixerView balanceMixer;
    private SceneBalanceView sceneBalance;
    private Part exactBalanceButton;
    private boolean exactBalanceExpanded;
    private LinearLayout sleepPanel;private RadioGroup sleepChoices;
    private RadioButton deepChoice,classicChoice;
    private LinearLayout activityPanel,walkPanel;
    private TextView activityTitle,rhythmLabel,manualLabel,cadenceNote,musicHint;
    private MaterialSlider rhythmSlider,manualSlider;
    private Switch lofiSwitch,stepSwitch;
    private String displayedActivityScene;
    private boolean stepHardware;
    private final StepOptIn optIn=new StepOptIn();
    private PlaybackService renderedService;
    private int tab, selectedColor=-1;private final int[] scrollPositions=new int[3];
    private SharedPreferences mixes,ui;
    private interface PageBuilder { void render(LinearLayout content,Bundle draft); }
    private final class PageFrame {
        final String key; final Bundle draft; final LinearLayout surface; final ScrollView scroller; final View returnFocus; final boolean returnAccessibility;
        Runnable refresh;
        PageFrame(String key,Bundle draft,LinearLayout surface,ScrollView scroller,View returnFocus,boolean returnAccessibility){
            this.key=key;this.draft=draft;this.surface=surface;this.scroller=scroller;this.returnFocus=returnFocus;this.returnAccessibility=returnAccessibility;
        }
    }
    private final ArrayList<PageFrame> pages=new ArrayList<>();
    private ArrayList<Bundle> pendingPages;private Bundle pendingRootFocus;

    private final Runnable tick=new Runnable(){@Override public void run(){if(!visible)return;refresh();handler.postDelayed(this,450);}};
    /** Retain the application-context binding across rotation, not an Activity or any View. */
    private static final class SessionBinding implements ServiceConnection {
        private final Context app;
        private MainActivity display;
        private PlaybackService live;
        private boolean bound;
        SessionBinding(Context app){this.app=app;}
        void attach(MainActivity next){
            display=next;
            if(!bound)bound=app.bindService(new Intent(app,PlaybackService.class),this,Context.BIND_AUTO_CREATE);
            publish();
        }
        void detach(MainActivity old,boolean retain){
            if(display==old)display=null;
            if(!retain&&bound){app.unbindService(this);bound=false;live=null;}
        }
        void publish(){if(display!=null){display.service=live;display.refresh();}}
        @Override public void onServiceConnected(ComponentName n,IBinder b){live=((PlaybackService.LocalBinder)b).getService();publish();}
        @Override public void onServiceDisconnected(ComponentName n){live=null;publish();}
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);setVolumeControlStream(AudioManager.STREAM_MUSIC);getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        mixes=getSharedPreferences("named_mixes_v1",MODE_PRIVATE);ui=getSharedPreferences("ui_v1",MODE_PRIVATE);
        favorites=new FavoriteScenes(ui.getAll().get(FAVORITES_KEY));
        if(state!=null)autoPermissionToken=state.getString("autoPermissionToken");
        stepHardware=getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_SENSOR_STEP_DETECTOR);
        if(state!=null){exactBalanceExpanded=state.getBoolean("exactBalanceExpanded");optIn.pending=state.getBoolean("stepPrompt");optIn.granted=state.getBoolean("applyStepGrant");optIn.revision=state.getLong("stepRevision");
            sections.restore(state.getInt("allOpen"),state.getInt("activeOpen",sections.activeOpen),state.getBoolean("activeOnly",sections.activeOnly));tab=Math.max(0,Math.min(2,state.getInt("tab")));int[] pos=state.getIntArray("scroll");if(pos!=null&&pos.length==3)System.arraycopy(pos,0,scrollPositions,0,3);}
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        getWindow().setStatusBarColor(0x00000000);getWindow().setNavigationBarColor(0x00000000);
        if(Build.VERSION.SDK_INT>=29){getWindow().setNavigationBarContrastEnforced(false);getWindow().setStatusBarContrastEnforced(false);}
        root=col();root.setBackgroundColor(color(R.color.sw_background));
        root.setOnApplyWindowInsetsListener((v,i)->{int l,t,r,b;if(Build.VERSION.SDK_INT>=30){android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());l=a.left;t=a.top;r=a.right;b=a.bottom;}
            else{l=i.getSystemWindowInsetLeft();t=i.getSystemWindowInsetTop();r=i.getSystemWindowInsetRight();b=i.getSystemWindowInsetBottom();}v.setPadding(l,t,r,b);return i;});
        appliedPalette=paletteSignature();stage=new FrameLayout(this);stage.addView(root,new FrameLayout.LayoutParams(FULL,FULL));setContentView(stage);root.requestApplyInsets();build();
        if(state!=null){nightArt=state.getBoolean("nightArt");if(state.getBoolean("immersed")){showImmersion();immersionReturnAccessibility=state.getBoolean("immersionReturnAccessibility");}else{pendingPages=state.getParcelableArrayList("pages");pendingRootFocus=state.getBundle("pageRootFocus");}}
        binding=(SessionBinding)getLastNonConfigurationInstance();
        if(binding==null)binding=new SessionBinding(getApplicationContext());
        binding.attach(this);
    }
    @Override protected void onStart(){super.onStart();if(appliedPalette!=paletteSignature()){recreate();return;}visible=true;checkedAlarmAt=-10_000L;handler.post(tick);}
    @Override protected void onResume(){super.onResume();resumed=true;if(immersion!=null)immersion.setActive(true);}
    @Override protected void onPause(){resumed=false;if(immersion!=null)immersion.setActive(false);super.onPause();}
    @Override protected void onStop(){visible=false;handler.removeCallbacks(tick);if(art!=null)art.update(index(),false);super.onStop();}
    @Override public Object onRetainNonConfigurationInstance(){return binding;}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);if(appearanceDialog!=null)appearanceDialog.dismiss();if(transportConfirm!=null)transportConfirm.dismiss();removeRouteBack();if(binding!=null)binding.detach(this,isChangingConfigurations());service=null;super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);scrollPositions[tab]=scroll.getScrollY();out.putBoolean("immersed",immersion!=null);out.putBoolean("immersionReturnAccessibility",immersionReturnAccessibility);out.putBoolean("nightArt",nightArt);out.putInt("tab",tab);out.putBoolean("exactBalanceExpanded",exactBalanceExpanded);out.putBoolean("stepPrompt",optIn.pending);out.putBoolean("applyStepGrant",optIn.granted);out.putLong("stepRevision",optIn.revision);out.putInt("allOpen",sections.allOpen);out.putInt("activeOpen",sections.activeOpen);out.putBoolean("activeOnly",sections.activeOnly);out.putString("autoPermissionToken",autoPermissionToken);out.putIntArray("scroll",scrollPositions);savePages(out);}
    @Override public void onBackPressed(){if(!handleRouteBack())super.onBackPressed();}
    private boolean handleRouteBack(){
        if(immersion!=null)closeImmersion();else if(!pages.isEmpty())closePage();else if(tab!=0)go(0);else return false;
        return true;
    }
    private void updateRouteBack(){
        if(Build.VERSION.SDK_INT<33)return;
        if(immersion!=null||!pages.isEmpty()||tab!=0){
            if(routeBack==null){routeBack=()->handleRouteBack();getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,routeBack);}
        }else removeRouteBack();
    }
    private void removeRouteBack(){if(Build.VERSION.SDK_INT>=33&&routeBack!=null){getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(routeBack);routeBack=null;}}
    private boolean accessibilityFocused(View view){return view!=null&&view.isShown()&&view.createAccessibilityNodeInfo().isAccessibilityFocused();}
    private void returnTo(View view,boolean accessibility){
        if(view!=null&&view.isAttachedToWindow()&&view.isShown()&&view.isEnabled()){
            view.requestFocus();
            if(accessibility)view.post(()->{if(view.isShown())view.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,null);});
        }
    }
    // Read through Resources at view creation: v31 overlays select the current system tones.
    private int color(int role){return getColor(role);}
    private int paletteSignature(){
        int h=17;
        for(int role:new int[]{R.color.sw_background,R.color.sw_surface,R.color.sw_surface_high,R.color.sw_on_surface,R.color.sw_muted,R.color.sw_primary,R.color.sw_secondary,R.color.sw_on_accent,R.color.sw_nav,R.color.sw_selected_surface,R.color.sw_track,
                R.color.sw_res_paper,R.color.sw_res_violet,R.color.sw_res_rose,R.color.sw_res_peach,
                R.color.sw_res_mid,R.color.sw_res_deep,R.color.sw_res_mauve})h=31*h+color(role);
        return h;
    }
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private int d(float n){return Math.round(getResources().getDisplayMetrics().density*n);}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:d(w),h<0?h:d(h));}
    private void weight(LinearLayout row,View v,int h){row.addView(v,new LinearLayout.LayoutParams(0,h<0?h:d(h),1f));}
    private void add(LinearLayout parent,View child){parent.addView(child,lp(FULL,WR));}
    private void pad(View v,int x,int y){v.setPadding(d(x),d(y),d(x),d(y));}
    private void gap(LinearLayout l,int n){View v=new View(this);v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);l.addView(v,lp(l.getOrientation()==LinearLayout.HORIZONTAL?n:1,l.getOrientation()==LinearLayout.VERTICAL?n:1));}
    private GradientDrawable shape(int color,int r){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(d(r));return g;}
    private RippleDrawable surface(int color,int r){return new RippleDrawable(ColorStateList.valueOf(0x35ffffff),shape(color,r),shape(-1,r));}
    private TextView tx(String s,float size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(TypedValue.COMPLEX_UNIT_SP,size);v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));v.setIncludeFontPadding(false);return v;}
    private TextView caption(Part cell,String name,int color,boolean bold){
        TextView t=(TextView)getLayoutInflater().inflate(R.layout.selector_caption,cell,false);
        t.setText(name);t.setTextColor(color);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        cell.addView(t);return t;
    }
    private TextView eyebrow(String s){TextView t=tx(s,11,color(R.color.sw_secondary),true);t.setLetterSpacing(.10f);return t;}
    private void text(TextView v,String s){if(v!=null&&!s.contentEquals(v.getText()))v.setText(s);}
    private class Part extends LinearLayout{
        Part(int color,int radius,Runnable run){super(MainActivity.this);setGravity(Gravity.CENTER);setMinimumHeight(d(48));setBackground(surface(color,radius));setClickable(true);setFocusable(true);setOnClickListener(v->{View previous=routeInvoker;routeInvoker=v;try{run.run();}finally{routeInvoker=previous;}});setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
        @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
    }
    private final class ScenePart extends Part {
        private final Paint check=new Paint(Paint.ANTI_ALIAS_FLAG);
        ScenePart(int fill,int radius,Runnable run){super(fill,radius,run);}
        @Override protected void dispatchDraw(Canvas canvas){
            super.dispatchDraw(canvas);
            if(!isSelected())return;
            check.setColor(color(R.color.sw_on_accent));check.setStyle(Paint.Style.STROKE);
            check.setStrokeWidth(d(1.7f));check.setStrokeCap(Paint.Cap.ROUND);
            float end=getWidth()-d(8),top=d(8);
            canvas.drawLine(end-d(8),top+d(3),end-d(5),top+d(6),check);
            canvas.drawLine(end-d(5),top+d(6),end,top,check);
        }
        @Override public void setSelected(boolean selected){super.setSelected(selected);invalidate();}
    }
    private void asButton(Part p,String name){p.setContentDescription(name);for(int i=0;i<p.getChildCount();i++)p.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
    private Part iconButton(String key,String label,int color,int tint,Runnable action){Part b=new Part(color,16,action);b.addView(new Glyph(this,key,tint),lp(23,23));asButton(b,label);return b;}
    private Part wordButton(String label,int color,int tint,Runnable action){Part b=new Part(color,16,action);pad(b,12,10);TextView t=tx(label,15,tint,true);t.setGravity(Gravity.CENTER);b.addView(t);asButton(b,label);return b;}
    private LinearLayout box(int color,int radius){LinearLayout l=col();l.setBackground(shape(color,radius));pad(l,16,15);return l;}
    private boolean belongsToOrigin(View origin,View candidate){
        for(View v=candidate;v!=null;v=v.getParent() instanceof View?(View)v.getParent():null)
            if(v==origin)return true;
        return false;
    }
    /** Secondary pages keep the originating views alive. Each editable field updates draft synchronously. */
    private void showPage(String key,String title,Bundle draft,PageBuilder builder){
        pendingPages=null;pendingRootFocus=null;
        if(draft==null)draft=new Bundle();
        if(!pages.isEmpty()&&pages.get(pages.size()-1).key.equals(key))return;
        View origin=pages.isEmpty()?root:pages.get(pages.size()-1).surface;
        // Cold restoration can reconstruct a valid semantic target before the
        // new window attaches. Ordinary callbacks must not retain detached
        // buttons (e.g. after transitioning from the alarm editor).
        boolean validInvoker=belongsToOrigin(origin,routeInvoker)&&(restoredInvokerAccessibility!=null
                ||(routeInvoker.isAttachedToWindow()&&routeInvoker.isShown()));
        View focus=validInvoker?routeInvoker:focusedTarget(origin);
        boolean accessibility=validInvoker&&restoredInvokerAccessibility!=null?restoredInvokerAccessibility:accessibilityFocused(focus);
        LinearLayout surface=col();surface.setBackgroundColor(color(R.color.sw_background));
        surface.setOnApplyWindowInsetsListener((v,i)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                v.setPadding(a.left,a.top,a.right,a.bottom);
            }else v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        LinearLayout head=row();pad(head,12,6);Part back=wordButton("Назад",color(R.color.sw_surface),color(R.color.sw_on_surface),this::closePage);
        head.addView(back,lp(WR,WR));gap(head,12);TextView heading=tx(title,23,color(R.color.sw_on_surface),true);weight(head,heading,WR);add(surface,head);
        if(Build.VERSION.SDK_INT>=28)heading.setAccessibilityHeading(true);
        ScrollView scroller=new ScrollView(this);scroller.setVerticalScrollBarEnabled(true);surface.addView(scroller,new LinearLayout.LayoutParams(FULL,0,1));
        LinearLayout wrap=col();wrap.setGravity(Gravity.CENTER_HORIZONTAL);scroller.addView(wrap);LinearLayout content=col();pad(content,16,12);
        wrap.addView(content,lp(getResources().getConfiguration().screenWidthDp>600?600:FULL,WR));
        origin.setVisibility(View.GONE);stage.addView(surface,new FrameLayout.LayoutParams(FULL,FULL));surface.requestApplyInsets();
        PageFrame frame=new PageFrame(key,draft,surface,scroller,focus,accessibility);pages.add(frame);
        updateRouteBack();
        surface.setFocusableInTouchMode(true);surface.requestFocus();builder.render(content,draft);
        if(accessibility)heading.post(()->{if(heading.isShown())heading.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,null);});
    }
    private Bundle pageDraft(){return pages.isEmpty()?null:pages.get(pages.size()-1).draft;}
    private void pageRefresh(Runnable refresh){if(!pages.isEmpty())pages.get(pages.size()-1).refresh=refresh;}
    private void closePage(){
        if(pages.isEmpty())return;
        PageFrame closed=pages.remove(pages.size()-1);
        ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(closed.surface.getWindowToken(),0);
        stage.removeView(closed.surface);
        View destination=pages.isEmpty()?root:pages.get(pages.size()-1).surface;destination.setVisibility(View.VISIBLE);destination.requestApplyInsets();
        returnTo(closed.returnFocus,closed.returnAccessibility);
        updateRouteBack();
        refresh();
    }
    private void closePages(){while(!pages.isEmpty())closePage();}
    private Bundle describeFocus(View container,View focus,boolean accessibility){
        if(focus==null)return null;
        ArrayList<Integer> reversed=new ArrayList<>();View v=focus;
        while(v!=container){
            if(!(v.getParent() instanceof ViewGroup))return null;
            ViewGroup group=(ViewGroup)v.getParent();reversed.add(group.indexOfChild(v));v=group;
        }
        int[] path=new int[reversed.size()];for(int i=0;i<path.length;i++)path[i]=reversed.get(path.length-1-i);
        Bundle result=new Bundle();result.putBoolean("accessibility",accessibility);result.putIntArray("path",path);result.putString("type",focus.getClass().getName());
        if(focus.getContentDescription()!=null)result.putString("description",focus.getContentDescription().toString());
        if(focus instanceof EditText){EditText field=(EditText)focus;result.putInt("selectionStart",field.getSelectionStart());result.putInt("selectionEnd",field.getSelectionEnd());}
        return result;
    }
    private View locateFocus(View container,Bundle saved){
        if(saved==null)return null;int[] path=saved.getIntArray("path");if(path==null)return null;View v=container;
        for(int i:path){if(!(v instanceof ViewGroup)||i<0||i>=((ViewGroup)v).getChildCount()){v=null;break;}v=((ViewGroup)v).getChildAt(i);}
        if(matchesFocus(v,saved))return v;
        // Responsive rows can be reparented on rotation. Only recover a unique semantic target.
        if(saved.getString("description")==null)return null;
        ArrayList<View> matches=new ArrayList<>();collectFocusTargets(container,saved,matches);
        return matches.size()==1?matches.get(0):null;
    }
    private boolean matchesFocus(View v,Bundle saved){
        return v!=null&&v.getClass().getName().equals(saved.getString("type"))&&Objects.equals(v.getContentDescription()==null?null:v.getContentDescription().toString(),saved.getString("description"));
    }
    private void collectFocusTargets(View v,Bundle saved,ArrayList<View> matches){
        if(matchesFocus(v,saved))matches.add(v);
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++)collectFocusTargets(group.getChildAt(i),saved,matches);}
    }
    private View restoreFocus(View container,Bundle saved,boolean apply){
        View v=locateFocus(container,saved);if(v==null||!apply)return v;
        returnTo(v,saved.getBoolean("accessibility"));
        if(v instanceof EditText){EditText field=(EditText)v;int start=saved.getInt("selectionStart",-1),end=saved.getInt("selectionEnd",-1);
            if(start>=0&&end>=0&&start<=field.length()&&end<=field.length())field.setSelection(start,end);}
        return v;
    }
    private View focusedTarget(View container){
        if(accessibilityFocused(container))return container;
        if(container instanceof ViewGroup){ViewGroup group=(ViewGroup)container;for(int i=0;i<group.getChildCount();i++){
            View found=accessibilityTarget(group.getChildAt(i));if(found!=null)return found;
        }}
        return container.findFocus();
    }
    private View accessibilityTarget(View v){
        if(accessibilityFocused(v))return v;
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++){
            View found=accessibilityTarget(group.getChildAt(i));if(found!=null)return found;
        }}return null;
    }
    private void savePages(Bundle out){
        ArrayList<Bundle> saved=new ArrayList<>();
        if(pendingPages!=null){saved.addAll(pendingPages);out.putBundle("pageRootFocus",pendingRootFocus);}
        else{
            View rootTarget=pages.isEmpty()?focusedTarget(root):pages.get(0).returnFocus;
            out.putBundle("pageRootFocus",describeFocus(root,rootTarget,pages.isEmpty()?accessibilityFocused(rootTarget):pages.get(0).returnAccessibility));
            for(int i=0;i<pages.size();i++){
                PageFrame frame=pages.get(i);Bundle entry=new Bundle();entry.putString("key",frame.key);
                entry.putBundle("draft",new Bundle(frame.draft));entry.putInt("scroll",frame.scroller.getScrollY());
                View focus=i+1<pages.size()?pages.get(i+1).returnFocus:focusedTarget(frame.surface);
                entry.putBundle("focus",describeFocus(frame.surface,focus,i+1<pages.size()?pages.get(i+1).returnAccessibility:accessibilityFocused(focus)));saved.add(entry);
            }
        }
        out.putParcelableArrayList("pages",saved);
    }
    private void restorePagesWhenReady(){
        if(pendingPages==null)return;
        ArrayList<Bundle> saved=pendingPages;Bundle rootFocus=pendingRootFocus;pendingPages=null;pendingRootFocus=null;
        View origin=root;Bundle originFocus=rootFocus;
        for(Bundle entry:saved){
            String key=entry.getString("key");if(key==null)break;
            int depth=pages.size();
            routeInvoker=restoreFocus(origin,originFocus,false);restoredInvokerAccessibility=originFocus==null?null:originFocus.getBoolean("accessibility");
            try{restorePage(key,entry.getBundle("draft"));}finally{routeInvoker=null;restoredInvokerAccessibility=null;}
            if(pages.size()==depth)break;
            PageFrame frame=pages.get(pages.size()-1);
            frame.scroller.post(()->frame.scroller.scrollTo(0,entry.getInt("scroll")));
            origin=frame.surface;originFocus=entry.getBundle("focus");
        }
        restoreFocus(origin,originFocus,true);
    }
    private void restorePage(String key,Bundle draft){
        switch(key){
            case "collection": showCollection();break;
            case "mixManage": collectionDialog();break;
            case "mixDetail": if(draft!=null)mixDetailPage(draft);break;
            case "saveMix": if(draft!=null)saveMixPage(draft);break;
            case "sleepTimer": showPage(key,"Таймер сна",draft,this::buildSleepEditor); break;
            case "pomodoroTimer": showPage(key,"Pomodoro",draft,this::buildPomoEditor); break;
            case "scenarioList": showPage(key,"Сценарии",draft,this::buildScenarioList); break;
            case "scenarioEditor":
                if(draft!=null)try{ScenarioPlan plan=ScenarioPlan.valueOf(draft.getString("plan",""));showPage(key,plan.label,draft,this::buildScenarioEditor);}catch(IllegalArgumentException ignored){}
                break;
            case "auto": showPage(key,"Авто",draft,this::buildAutoEditor); break;
            case "nightOffer": if(draft!=null)showPage(key,"Будильник установлен",draft,this::buildNightOffer); break;
            case "alarmEditor": showPage(key,"Будильник",draft,this::buildAlarmEditor); break;
            case "settings": showSettings();break;
            case "stats": statsDialog();break;
            case "about": showAbout();break;
            case "credits": credits();break;
            // SW-UX route owners: insert your unique key(s) here. Never apply draft on restoration.
            default: break;
        }
    }
    private void go(int next){pendingPages=null;pendingRootFocus=null;closePages();if(next==tab){scroll.smoothScrollTo(0,0);return;}scrollPositions[tab]=scroll.getScrollY();tab=next;build();}
    private boolean shortWideShell(){android.content.res.Configuration c=getResources().getConfiguration();return c.screenWidthDp>=600&&c.screenHeightDp<480;}
    private void build(){
        if(balanceMixer!=null)balanceMixer.setEditingEnabled(false);
        if(sceneBalance!=null)sceneBalance.disable();
        sceneBalance=null;exactBalanceButton=null;
        bookmark=autoButton=scenarioButton=null;whyAuto=null;sessionActions.clear();
        immersionEntry=null;root.removeAllViews();balanceMixer=null;sceneName=sceneSub=sceneNo=badge=sessionStatus=adaptCaption=timerLabel=alarmLabel=playText=errorText=null;adapt=null;art=null;playPart=stopPart=null;
        sleepPanel=null;sleepChoices=null;deepChoice=classicChoice=null;
        activityPanel=walkPanel=null;activityTitle=rhythmLabel=manualLabel=cadenceNote=musicHint=null;
        rhythmSlider=manualSlider=null;lofiSwitch=stepSwitch=null;displayedActivityScene=null;
        scopeSummary=mixerSceneLabel=null;scopeActive=scopeAll=showAllLayers=saveMixerButton=null;Arrays.fill(trackingLayer,false);Arrays.fill(layerRows,null);Arrays.fill(sectionCards,null);
        selectedColor=-2;Arrays.fill(modeParts,null);Arrays.fill(sliders,null);Arrays.fill(percents,null);
        int sw=getResources().getConfiguration().screenWidthDp;int margin=sw<365?16:21;
        LinearLayout head=row();head.setMinimumHeight(d(55));pad(head,margin,6);
        if(tab==0){Glyph mark=new Glyph(this,"brand",color(R.color.sw_primary));head.addView(mark,lp(29,29));gap(head,8);}
        TextView app=tx(tab==0?"Stillwave":tab==1?"Микшер":"Таймеры",24,color(R.color.sw_on_surface),true);app.setLetterSpacing(-.04f);weight(head,app,WR);head.addView(iconButton("settings","Настройки",color(R.color.sw_surface),color(R.color.sw_muted),this::showSettings),lp(48,48));add(root,head);
        scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(true);
        root.addView(scroll,new LinearLayout.LayoutParams(FULL,0,1f));
        LinearLayout wrap=col();wrap.setGravity(Gravity.CENTER_HORIZONTAL);scroll.addView(wrap);
        body=col();
        pad(body,margin,0);wrap.addView(body,lp(sw>600?600:FULL,WR));gap(body,6);
        if(tab==0)scenePage();if(tab==1)mixerPage();if(tab==2)timersPage();
        gap(body,20);transport(root);
        boolean compactNav=shortWideShell();
        nav=row();nav.setMinimumHeight(d(compactNav?52:76));nav.setBackgroundColor(color(R.color.sw_nav));pad(nav,10,4);
        String[] ns={"Сцена","Микшер","Таймеры"},icons={"scene","mix","timer"};
        for(int i=0;i<ns.length;i++){
            final int id=i;boolean selected=tab==i;
            int co=color(selected?R.color.sw_secondary:R.color.sw_muted);
            Part p=new Part(Color.TRANSPARENT,20,()->go(id));p.setOrientation(compactNav?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);pad(p,2,4);
            FrameLayout indicator=new FrameLayout(this);
            if(selected)indicator.setBackground(shape(color(R.color.sw_selected_surface),16));
            indicator.addView(new Glyph(this,icons[i],co),new FrameLayout.LayoutParams(d(24),d(24),Gravity.CENTER));
            p.addView(indicator,lp(compactNav?40:60,32));gap(p,4);
            TextView label=caption(p,ns[i],co,selected);
            if(compactNav)label.setLayoutParams(new LinearLayout.LayoutParams(0,WR,1));
            p.setSelected(selected);asButton(p,ns[i]);weight(nav,p,WR);if(i+1<ns.length)gap(nav,5);
        }
        add(root,nav);updateRouteBack();refresh();ScrollView target=scroll;int y=scrollPositions[tab];target.post(()->{if(target==scroll)target.scrollTo(0,y);});
    }
    /** One accessible destination: the title, supporting text and icon are a single hit target. */
    private final class SceneEntry extends Part {
        final TextView subtitle;
        SceneEntry(String icon,String title,String hint,Runnable action){
            super(Color.TRANSPARENT,0,action);
            setGravity(Gravity.START|Gravity.CENTER_VERTICAL);setMinimumHeight(d(60));pad(this,14,9);
            addView(new Glyph(MainActivity.this,icon,color(R.color.sw_secondary)),lp(24,24));gap(this,12);
            LinearLayout words=col();add(words,tx(title,16,color(R.color.sw_on_surface),true));gap(words,2);
            subtitle=tx(hint,14,color(R.color.sw_muted),false);add(words,subtitle);weight(this,words,WR);
            gap(this,8);addView(new Glyph(MainActivity.this,"arrow",color(R.color.sw_muted)),lp(20,20));
            asButton(this,title);words.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        void hint(String value){text(subtitle,value);}
    }
    private void sceneDivider(LinearLayout list){
        View divider=new View(this);divider.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        divider.setBackgroundColor(color(R.color.sw_track));divider.setAlpha(.45f);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(FULL,Math.max(1,d(.5f)));
        params.leftMargin=d(50);params.rightMargin=d(14);list.addView(divider,params);
    }
    private void scenePage(){
        LinearLayout hero=col();hero.setBackground(shape(color(R.color.sw_surface),24));hero.setClipToOutline(true);
        FrameLayout top=new FrameLayout(this);art=new WaveArt(this);art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);top.addView(art,new FrameLayout.LayoutParams(FULL,FULL));
        hero.addView(top,lp(FULL,getResources().getConfiguration().screenHeightDp<540?100:139));
        LinearLayout feet=row();pad(feet,16,12);
        LinearLayout words=col();sceneName=tx("Сцена",28,color(R.color.sw_on_surface),true);sceneName.setLetterSpacing(-.035f);
        add(words,sceneName);gap(words,4);sceneSub=tx("Подключаем проигрыватель…",14,color(R.color.sw_muted),false);add(words,sceneSub);weight(feet,words,WR);gap(feet,12);
        bookmark=iconButton("saved","В избранное",color(R.color.sw_surface_high),color(R.color.sw_on_surface),this::toggleFavorite);
        bookmark.setBackground(surface(color(R.color.sw_surface_high),24));feet.addView(bookmark,lp(48,48));
        add(hero,feet);add(body,hero);gap(body,12);
        LinearLayout choiceRow=null;int columns=sceneColumns();
        for(int i=0;i<IDS.length;i++){
            if(i%columns==0){choiceRow=row();choiceRow.setGravity(Gravity.TOP);if(i>0)gap(body,5);add(body,choiceRow);}
            final int n=i;
            Part p=new ScenePart(color(R.color.sw_surface),17,()->withService(()->service.selectScene(IDS[n])));
            modeParts[i]=p;p.setOrientation(LinearLayout.VERTICAL);p.setMinimumHeight(d(60));pad(p,3,7);
            modeIcons[i]=new Glyph(this,IDS[i],color(R.color.sw_muted));
            p.addView(modeIcons[i],lp(21,21));gap(p,5);
            modeLabels[i]=caption(p,NAMES[i],color(R.color.sw_muted),true);
            asButton(p,"Сцена: "+NAMES[i]);
            if(i%columns!=0)gap(choiceRow,5);
            weight(choiceRow,p,WR);
        }
        gap(body,12);LinearLayout destinations=col();destinations.setBackground(shape(color(R.color.sw_surface),22));destinations.setClipToOutline(true);
        immersionEntry=new SceneEntry("immersion","Погружение","Три интерактивных вида",this::showImmersion);
        add(destinations,immersionEntry);sceneDivider(destinations);
        add(destinations,new SceneEntry("collection","Моя коллекция","Избранное и свои миксы",this::showCollection));sceneDivider(destinations);
        autoButton=new SceneEntry("auto","Авто","Выбор сцены по расписанию",()->withService(this::autoDialog));
        add(destinations,autoButton);sceneDivider(destinations);
        scenarioButton=new SceneEntry("scenario","Сценарии","Готовые последовательности",()->withService(this::scenarioPicker));
        sessionActions.add(scenarioButton);add(destinations,scenarioButton);add(body,destinations);
        whyAuto=tx("",14,color(R.color.sw_secondary),false);gap(body,5);add(body,whyAuto);
        gap(body,8);sessionStatus=tx("",13,color(R.color.sw_muted),false);add(body,sessionStatus);
    }
    private LinearLayout adaptiveRow(){
        return getResources().getConfiguration().screenWidthDp<320||getResources().getConfiguration().fontScale>1.3f?col():row();
    }
    private void addShortcut(LinearLayout group,View action){
        if(group.getChildCount()>0)gap(group,6);
        if(group.getOrientation()==LinearLayout.HORIZONTAL)weight(group,action,WR);else add(group,action);
    }
    private void toggleFavorite(){
        if(service==null)return;
        PlaybackService.State state=service.snapshot();if(state.waking)return;
        favorites.toggle(state.scene);ui.edit().putStringSet(FAVORITES_KEY,new HashSet<>(favorites.list())).apply();
        refresh();
        bookmark.announceForAccessibility(favorites.contains(state.scene)?"Сцена в избранном":"Сцена убрана из избранного");
    }
    private ImmersionStyle immersionStyle(){
        java.util.Map<String,?> prefs=ui.getAll();
        return ImmersionStyle.saved(prefs.get("immersion_style"),prefs.get("immersion_print"));
    }
    /** Full-screen visual overlay. Playback, audio focus, brightness and screen timeout belong to their owners. */
    private void showImmersion(){
        if(immersion!=null)return;
        immersionReturnAccessibility=accessibilityFocused(immersionEntry);
        immersionScreen=new FrameLayout(this);immersionScreen.setBackgroundColor(color(R.color.sw_background));
        immersion=new ImmersionView(this);
        nightArt=ui.getBoolean("immersion_night",nightArt);
        immersion.setStyle(immersionStyle());
        immersion.resonancePalette(color(R.color.sw_res_paper),color(R.color.sw_res_violet),color(R.color.sw_res_rose),
                color(R.color.sw_res_peach),color(R.color.sw_res_mid),color(R.color.sw_res_deep),color(R.color.sw_res_mauve));
        immersion.setSignalSource(()->service!=null?service.visualSignal():AudioVisualSignal.Frame.SILENT);
        immersionWasPlaying=false;immersion.setActive(resumed);immersion.setNightMode(nightArt);
        immersionScreen.addView(immersion,new FrameLayout.LayoutParams(FULL,FULL));
        // Insets apply to controls only; the art continues behind the cutout and transient bars.
        FrameLayout controls=new FrameLayout(this);controls.setAlpha(nightArt?.64f:1f);
        controls.setOnApplyWindowInsetsListener((view,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets a=insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                view.setPadding(a.left,a.top,a.right,a.bottom);
            }else view.setPadding(insets.getStableInsetLeft(),insets.getStableInsetTop(),insets.getStableInsetRight(),insets.getStableInsetBottom());
            return insets;
        });
        // A low-contrast dark surface also works when the phone uses a light system theme.
        Part exit=wordButton("Выйти",0xca211f28,0xffe6e1e8,this::closeImmersion);
        asButton(exit,"Выйти из погружения");
        FrameLayout.LayoutParams corner=new FrameLayout.LayoutParams(WR,WR,Gravity.TOP|Gravity.END);
        corner.setMargins(d(12),d(8),d(12),0);controls.addView(exit,corner);
        Part appearance=wordButton("Вид",0xca211f28,0xffe6e1e8,()->immersionOptions(controls));
        asButton(appearance,"Вид погружения и ночной режим");
        FrameLayout.LayoutParams opposite=new FrameLayout.LayoutParams(WR,WR,Gravity.TOP|Gravity.START);
        opposite.setMargins(d(12),d(8),d(12),0);controls.addView(appearance,opposite);
        FrameLayout.LayoutParams base=new FrameLayout.LayoutParams(WR,WR,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        base.setMargins(d(12),0,d(12),d(14));
        immersionHint=tx("",13,0xffe6e1e8,false);immersionHint.setGravity(Gravity.CENTER);
        immersionHint.setBackground(shape(0xca211f28,15));pad(immersionHint,10,5);
        controls.addView(immersionHint,base);
        ImmersionView fieldView=immersion;TextView fieldHint=immersionHint;
        View.OnLayoutChangeListener keepReachable=(v,l,t,r,b,ol,ot,or,ob)->{
            fieldView.resonanceInsets(controls.getPaddingLeft()+d(3),Math.max(exit.getBottom(),appearance.getBottom())+d(3),
                    controls.getPaddingRight()+d(3),controls.getPaddingBottom()+d(14)+Math.max(d(36),fieldHint.getMeasuredHeight()));
        };
        controls.addOnLayoutChangeListener(keepReachable);exit.addOnLayoutChangeListener(keepReachable);appearance.addOnLayoutChangeListener(keepReachable);fieldHint.addOnLayoutChangeListener(keepReachable);
        immersionScreen.addView(controls,new FrameLayout.LayoutParams(FULL,FULL));stage.addView(immersionScreen,new FrameLayout.LayoutParams(FULL,FULL));
        updateRouteBack();
        root.setVisibility(View.GONE);setImmersiveBars(true);controls.requestApplyInsets();exit.requestFocus();refresh();
    }
    private void immersionOptions(FrameLayout controls){
        if(immersion==null||appearanceDialog!=null)return;
        ImmersionStyle current=immersionStyle();
        LinearLayout form=fields();RadioGroup options=new RadioGroup(this);
        for(ImmersionStyle style:ImmersionStyle.values()){
            RadioButton b=new RadioButton(this);b.setTag(style);b.setId(View.generateViewId());b.setText(style.label);
            b.setTextSize(16);b.setTextColor(color(R.color.sw_on_surface));b.setMinHeight(d(48));
            options.addView(b,new RadioGroup.LayoutParams(FULL,WR));
            if(style==current)options.check(b.getId());
        }
        Button reset=new Button(this);reset.setText("Сбросить фигуры");reset.setAllCaps(false);reset.setMinimumHeight(d(48));
        reset.setTextColor(color(R.color.sw_secondary));reset.setBackground(surface(color(R.color.sw_surface_high),16));
        reset.setOnClickListener(v->{
            if(immersion!=null){immersion.resetFigures();toast("Фигуры на исходных местах");}
        });
        reset.setVisibility(current==ImmersionStyle.RESONANCE?View.VISIBLE:View.GONE);
        options.setOnCheckedChangeListener((group,id)->{
            RadioButton choice=group.findViewById(id);if(choice==null)return;
            ImmersionStyle value=(ImmersionStyle)choice.getTag();
            ui.edit().putString("immersion_style",value.key).apply();
            reset.setVisibility(value==ImmersionStyle.RESONANCE?View.VISIBLE:View.GONE);
            if(immersion!=null){immersion.setStyle(value);refresh();}
        });
        add(form,options);add(form,reset);gap(form,8);
        Switch night=new Switch(this);night.setText("Ночной режим");night.setTextSize(15);
        night.setTextColor(color(R.color.sw_on_surface));night.setTrackTintList(null);night.setThumbTintList(null);
        night.setTrackResource(R.drawable.sw_switch_track);night.setThumbResource(R.drawable.sw_switch_thumb);
        night.setSplitTrack(false);night.setSwitchMinWidth(d(52));night.setMinimumHeight(d(48));night.setChecked(nightArt);
        night.setOnCheckedChangeListener((button,checked)->{
            nightArt=checked;controls.setAlpha(checked?.64f:1f);ui.edit().putBoolean("immersion_night",checked).apply();
            if(immersion!=null){immersion.setNightMode(checked);refresh();}
        });
        add(form,night);
        ImmersionView under=immersion;
        AlertDialog choices=dialog("Вид погружения").setView(scrollForm(form)).setPositiveButton("Готово",null).create();
        appearanceDialog=choices;under.setCovered(true);
        choices.setOnDismissListener(ignored->{
            if(appearanceDialog==choices)appearanceDialog=null;
            // Do not mark the Activity resumed or restart audio; only release this dialog's gate.
            under.setCovered(false);
        });
        choices.show();
    }
    private void closeImmersion(){
        if(immersion==null)return;
        immersion.setActive(false);if(appearanceDialog!=null)appearanceDialog.dismiss();stage.removeView(immersionScreen);immersionScreen=null;immersion=null;immersionHint=null;
        setImmersiveBars(false);root.setVisibility(View.VISIBLE);root.requestApplyInsets();
        updateRouteBack();returnTo(immersionEntry,immersionReturnAccessibility);refresh();
    }
    private void setImmersiveBars(boolean open){
        Window w=getWindow();
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController c=w.getInsetsController();if(c==null)return;
            if(open){
                priorBarsBehavior=c.getSystemBarsBehavior();WindowInsets in=w.getDecorView().getRootWindowInsets();
                restoreBars=0;
                for(int bar:new int[]{WindowInsets.Type.statusBars(),WindowInsets.Type.navigationBars()})
                    if(in==null||in.isVisible(bar))restoreBars|=bar;
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);c.hide(WindowInsets.Type.systemBars());
            }else{c.setSystemBarsBehavior(priorBarsBehavior);if(restoreBars!=0)c.show(restoreBars);}
        }else{
            View decor=w.getDecorView();
            if(open){priorSystemUi=decor.getSystemUiVisibility();decor.setSystemUiVisibility(priorSystemUi|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);}
            else decor.setSystemUiVisibility(priorSystemUi);
        }
    }
    /** Reflow at larger system font sizes, rather than truncating names or shrinking accessible text. */
    private int sceneColumns(){
        int widthDp=getResources().getConfiguration().screenWidthDp;
        int available=d(Math.min(widthDp,600))-body.getPaddingLeft()-body.getPaddingRight();
        TextView sample=tx("",12,color(R.color.sw_muted),true);
        int needed=d(48);
        for(String name:NAMES)needed=Math.max(needed,(int)Math.ceil(sample.getPaint().measureText(name))+d(12));
        return available>=5*needed+4*d(5)?5:available>=3*needed+2*d(5)?3:available>=2*needed+d(5)?2:1;
    }
    private void transport(LinearLayout into){
        LinearLayout footer=col();footer.setBackgroundColor(color(R.color.sw_surface));pad(footer,12,8);
        transportErrors=col();transportErrors.setVisibility(View.GONE);
        errorText=tx("",13,color(R.color.sw_primary),false);
        ScrollView errorScroll=new ScrollView(this){
            @Override protected void onMeasure(int w,int h){
                super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(d(64),View.MeasureSpec.AT_MOST));
            }
        };
        errorScroll.addView(errorText);add(transportErrors,errorScroll);
        retryPart=wordButton("Повторить воспроизведение",color(R.color.sw_surface_high),color(R.color.sw_on_surface),()->{
            if(renderedRetry&&service==renderedTransportService&&service!=null){PlaybackService.State fresh=service.snapshot();if(!fresh.loading&&!fresh.playing&&fresh.error!=null&&!fresh.error.isEmpty())transportAction(false);else refresh();}
        });add(transportErrors,retryPart);gap(transportErrors,4);add(footer,transportErrors);
        boolean stacked=!shortWideShell()&&(getResources().getConfiguration().fontScale>1.3f||getResources().getConfiguration().screenWidthDp<365);
        LinearLayout line=stacked?col():row(),words=col();
        transportTitle=tx("Подключение…",16,color(R.color.sw_on_surface),true);transportStatus=tx("Проигрыватель ещё подключается",12,color(R.color.sw_muted),false);
        add(words,transportTitle);gap(words,3);add(words,transportStatus);
        LinearLayout controls=row();playPart=new Part(color(R.color.sw_primary),19,()->transportAction(false));
        pad(playPart,8,7);playIcon=new Glyph(this,"play",color(R.color.sw_on_accent));playPart.addView(playIcon,lp(22,22));gap(playPart,5);playText=tx("Слушать",14,color(R.color.sw_on_accent),true);playPart.addView(playText);asButton(playPart,"Слушать");weight(controls,playPart,WR);gap(controls,6);
        stopPart=iconButton("stop","Остановить звук и сбросить таймер",color(R.color.sw_surface_high),color(R.color.sw_on_surface),()->transportAction(true));controls.addView(stopPart,lp(48,48));
        if(stacked){add(line,words);gap(line,6);add(line,controls);}
        else{weight(line,words,WR);gap(line,8);line.addView(controls,lp(shortWideShell()?240:182,WR));}
        add(footer,line);add(into,footer);
    }
    private void transportAction(boolean stop){
        if(service==null||service!=renderedTransportService){refresh();return;}
        final PlaybackService expected=service;final TransportPresentation.Command command=renderedTransport;PlaybackService.State before=expected.snapshot();
        if(renderedDawning!=before.dawning||renderedWaking!=before.waking||renderedMixRevision!=before.mixRevision||!command.matches(true,before.playing,before.loading)){refresh();return;}
        if(before.dawning&&(stop||before.playing||before.loading)){
            if(transportConfirm!=null&&transportConfirm.isShowing())return;
            final long alarm=AlarmScheduler.nextAt(this);final String alarmId=AlarmScheduler.planIdentity(this);
            if(!resumed||alarm<=0||alarmId==null){toast("Рассвет или план изменились. Проверь текущее пробуждение.");refresh();return;}
            transportConfirm=dialog(stop?"Остановить рассвет?":"Приостановить рассвет?")
                    .setMessage("Это также отменит запланированный сигнал будильника.")
                    .setNegativeButton("Назад",null).setPositiveButton("Отменить будильник",(d,w)->{
                        if(resumed&&service==expected){
                            PlaybackService.State fresh=expected.snapshot();
                            if(fresh.dawning&&fresh.mixRevision==before.mixRevision&&AlarmScheduler.nextAt(this)==alarm&&AlarmEditorReview.samePlan(alarmId,AlarmScheduler.planIdentity(this))&&command.matches(true,fresh.playing,fresh.loading)){runTransport(expected,stop,command);return;}
                        }
                        toast("Рассвет или план изменились. Команда не выполнена.");
                        refresh();
                    }).create();
            transportConfirm.setOnDismissListener(d->transportConfirm=null);transportConfirm.show();return;
        }
        runTransport(expected,stop,command);
    }
    /** Shared settings entry point. Muting an active Dawn stops playback AND cancels its signal. */
    private void requestMasterVolume(int percent,Runnable reconcile){
        final PlaybackService expected=service;
        if(expected==null){reconcile.run();return;}
        PlaybackService.State before=expected.snapshot();
        if(percent==0&&before.dawning){
            reconcile.run();
            if(!resumed||transportConfirm!=null&&transportConfirm.isShowing())return;
            final long at=AlarmScheduler.nextAt(this);final String id=AlarmScheduler.planIdentity(this);
            if(at<=0||id==null){toast("Рассвет или план изменились. Проверь текущее пробуждение.");return;}
            transportConfirm=dialog("Выключить звук рассвета?")
                .setMessage("Громкость 0% остановит рассвет и отменит основной сигнал будильника.")
                .setNegativeButton("Назад",null).setPositiveButton("Отменить будильник",(d,w)->{
                    if(resumed&&service==expected){
                        PlaybackService.State fresh=expected.snapshot();
                        if(fresh.dawning&&fresh.mixRevision==before.mixRevision&&AlarmScheduler.nextAt(this)==at&&AlarmEditorReview.samePlan(id,AlarmScheduler.planIdentity(this))){
                            expected.setMasterVolume(0f);alarmChanged();return;
                        }
                    }
                    toast("Рассвет или план изменились. Громкость не изменена.");
                }).create();
            transportConfirm.setOnDismissListener(d->{transportConfirm=null;reconcile.run();});transportConfirm.show();return;
        }
        expected.setMasterVolume(percent/100f);reconcile.run();refresh();
    }
    private void runTransport(PlaybackService expected,boolean stop,TransportPresentation.Command command){
        if(service!=expected){refresh();return;}PlaybackService.State fresh=expected.snapshot();
        if(!command.matches(true,fresh.playing,fresh.loading)){refresh();return;}
        if(stop)expected.stopPlayback();else if(command==TransportPresentation.Command.PLAY)expected.play();else expected.pause();
        refresh();
    }
    private void mixerPage(){
        LinearLayout current=adaptiveRow();mixerSceneLabel=tx("Подключение…",16,color(R.color.sw_muted),true);
        addShortcut(current,mixerSceneLabel);
        addShortcut(current,wordButton("Коллекция",color(R.color.sw_surface),color(R.color.sw_secondary),this::showCollection));
        add(body,current);gap(body,8);
        boolean padMode=MixerPresentation.isPad(ui);
        LinearLayout modes=adaptiveRow();
        Part detailed=wordButton("Подробный",color(R.color.sw_surface),color(R.color.sw_on_surface),()->chooseMixerMode(false));
        Part balance=wordButton("Баланс",color(R.color.sw_surface),color(R.color.sw_on_surface),()->chooseMixerMode(true));
        selectMixerButton(detailed,!padMode);selectMixerButton(balance,padMode);
        addShortcut(modes,detailed);addShortcut(modes,balance);add(body,modes);gap(body,8);
        addActivityProfile();addSleepProfile();addMixerView();gap(body,12);
        LinearLayout adaptive=row();adaptive.setBackground(shape(color(R.color.sw_surface),17));pad(adaptive,13,7);LinearLayout words=col();add(words,tx("Баланс по времени суток",16,color(R.color.sw_on_surface),true));gap(words,3);adaptCaption=tx("Меняет баланс, не сцену",12,color(R.color.sw_muted),false);add(words,adaptCaption);weight(adaptive,words,WR);
        adapt=new Switch(this);adapt.setTrackTintList(null);adapt.setThumbTintList(null);adapt.setTrackResource(R.drawable.sw_switch_track);adapt.setThumbResource(R.drawable.sw_switch_thumb);adapt.setSplitTrack(false);adapt.setSwitchMinWidth(d(52));adapt.setContentDescription("Баланс по времени суток");adapt.setMinimumHeight(d(48));adapt.setMinimumWidth(d(50));adapt.setOnCheckedChangeListener((b,on)->{if(!syncing&&service!=null){service.setAdaptive(on);refresh();}});adaptive.addView(adapt,lp(WR,WR));adaptive.setOnClickListener(v->{if(adapt.isEnabled())adapt.toggle();});adaptive.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);add(body,adaptive);gap(body,8);
        gap(body,8);sessionStatus=tx("",13,color(R.color.sw_muted),false);add(body,sessionStatus);
    }
    private static boolean walk(PlaybackService.State s){return s!=null&&!s.waking&&"walk".equals(s.scene);}
    private static boolean rhythmic(PlaybackService.State s){return walk(s)||(s!=null&&!s.waking&&"focus".equals(s.scene));}
    private boolean hasStepPermission(){
        return Build.VERSION.SDK_INT<29||checkSelfPermission(android.Manifest.permission.ACTIVITY_RECOGNITION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
    private void addActivityProfile(){
        activityPanel=col();activityPanel.setVisibility(View.GONE);
        LinearLayout card=box(color(R.color.sw_surface),18);activityTitle=tx("",20,color(R.color.sw_on_surface),true);add(card,activityTitle);gap(card,7);
        rhythmLabel=tx("",17,color(R.color.sw_on_surface),true);add(card,rhythmLabel);
        rhythmSlider=new MaterialSlider(this,color(R.color.sw_primary));rhythmSlider.setMax(100);
        add(card,rhythmSlider);listenActivity(rhythmSlider,false);
        lofiSwitch=styledSwitch("Lo-fi вместо минимал-техно");lofiSwitch.setText("Lo-fi вместо минимал-техно");add(card,lofiSwitch);
        lofiSwitch.setOnCheckedChangeListener((btn,on)->{
            if(syncing||btn!=lofiSwitch||service==null)return;PlaybackService.State state=service.snapshot();
            if(rhythmic(state)&&state.scene.equals(displayedActivityScene))service.setLofi(on);
            refresh();
        });
        musicHint=tx("",13,color(R.color.sw_muted),false);add(card,musicHint);
        walkPanel=col();gap(walkPanel,10);manualLabel=tx("",16,color(R.color.sw_on_surface),true);add(walkPanel,manualLabel);
        manualSlider=new MaterialSlider(this,color(R.color.sw_secondary));manualSlider.setMin(55);manualSlider.setMax(160);
        manualSlider.setContentDescription("Ручной темп, ударов в минуту");add(walkPanel,manualSlider);listenActivity(manualSlider,true);
        stepSwitch=styledSwitch("Подстраивать темп под шаг");stepSwitch.setText("Подстраивать темп под шаг");add(walkPanel,stepSwitch);
        cadenceNote=tx("",13,color(R.color.sw_muted),false);add(walkPanel,cadenceNote);
        stepSwitch.setOnCheckedChangeListener((btn,on)->{
            if(syncing||btn!=stepSwitch||service==null)return;
            PlaybackService.State state=service.snapshot();
            switch(optIn.choose(on,walk(state)&&"walk".equals(displayedActivityScene),
                    stepHardware||state.stepAvailable,hasStepPermission(),state.mixRevision)){
                case DISABLE:service.setWalkSync(false);break;
                case ENABLE:service.setWalkSync(true);break;
                case REQUEST:requestPermissions(new String[]{android.Manifest.permission.ACTIVITY_RECOGNITION},STEP_REQUEST);break;
                default:break;
            }
            refresh();
        });
        add(card,walkPanel);add(activityPanel,card);gap(activityPanel,9);add(body,activityPanel);
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(code==AUTO_STEP_REQUEST){
            String request=autoPermissionToken;autoPermissionToken=null;
            Bundle draft=autoEditorDraft();
            if(draft!=null&&request!=null&&request.equals(draft.getString("permissionToken"))){
                boolean granted=results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED&&hasStepPermission();
                // Permission changes only the currently open draft; Save is still required.
                if(AutoEditorDraft.acceptGrant(request,draft.getString("permissionToken"),draft.getBoolean("autoOn"),granted))draft.putBoolean("movement",true);
                draft.remove("permissionToken");
                if(!granted)toast("Без доступа к шагам Авто учитывает только другие выбранные признаки.");
            }
            refresh();return;
        }
        if(code!=STEP_REQUEST)return;
        boolean granted=results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED&&hasStepPermission();
        if(!optIn.result(granted))return;
        if(!granted)toast("Без доступа к шагам остаётся ручной темп.");
        refresh();
    }
    private void listenActivity(MaterialSlider slider,boolean manual){
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            private boolean dragging;private long revision;private PlaybackService source;
            public void onStartTrackingTouch(SeekBar bar){dragging=true;source=service;revision=service==null?-1:service.snapshot().mixRevision;}
            public void onStopTrackingTouch(SeekBar bar){dragging=false;source=null;refresh();}
            public void onProgressChanged(SeekBar bar,int progress,boolean user){
                if(!user||syncing||service==null||bar!=(manual?manualSlider:rhythmSlider)||!bar.isShown())return;
                PlaybackService.State state=service.snapshot();
                if(!rhythmic(state)||!state.scene.equals(displayedActivityScene)||(manual&&!walk(state))||
                    (dragging&&(source!=service||revision!=state.mixRevision)))return;
                if(manual){service.setWalkBpm(progress);text(manualLabel,manualText(progress));}
                else{service.setRhythm(progress/100f);text(rhythmLabel,rhythmText(state.lofi,progress));}
            }
        });
    }
    private String manualText(int bpm){return "Ручной темп · "+bpm+" уд/мин";}
    private String rhythmText(boolean lofi,int pct){return "Эмбиент → "+(lofi?"lo-fi":"минимал-техно")+" · "+pct+"%";}
    private void refreshActivityProfile(PlaybackService.State s){
        if(activityPanel==null)return;
        boolean show=rhythmic(s),walkingScene=walk(s);
        String previous=displayedActivityScene;displayedActivityScene=show?s.scene:null;
        activityPanel.setVisibility(show?View.VISIBLE:View.GONE);if(!show)return;
        boolean newScene=!s.scene.equals(previous);
        syncing=true;
        text(activityTitle,walkingScene?"Ритм прогулки":"Ритм фокуса");
        if(newScene||!rhythmSlider.isPressed())rhythmSlider.setProgress(Math.round(s.rhythm*100));
        if(newScene||!manualSlider.isPressed())manualSlider.setProgress(Math.round(s.walkBpm));
        text(rhythmLabel,rhythmText(s.lofi,rhythmSlider.getProgress()));
        String range="Ритм: от эмбиента до "+(s.lofi?"lo-fi":"минимал-техно");
        if(!range.equals(rhythmSlider.getContentDescription()))rhythmSlider.setContentDescription(range);
        lofiSwitch.setChecked(s.lofi);walkPanel.setVisibility(walkingScene?View.VISIBLE:View.GONE);
        boolean silent=s.levels[MixProfile.SLEEP_MUSIC]<=0;musicHint.setVisibility(silent?View.VISIBLE:View.GONE);
        if(silent)text(musicHint,"Музыкальный слой выключен. Прибавьте «Музыка сцены» в микшере.");
        if(walkingScene){
            text(manualLabel,manualText(manualSlider.getProgress()));stepSwitch.setChecked(s.walkSync||optIn.pending);
            stepSwitch.setEnabled(!optIn.pending&&(s.walkSync||s.stepAvailable||stepHardware));
            String target="Целевой темп · "+Math.round(s.effectiveBpm)+" уд/мин (плавная подстройка)";
            String manualTarget="Цель: "+Math.round(s.walkBpm)+" уд/мин.";
            String note=optIn.pending?"Ожидаем разрешения Android…":
                    !stepHardware&&!s.stepAvailable?"Датчик шагов не найден. "+manualTarget:
                    !s.walkSync?"Ручной режим. "+manualTarget+" Можно разрешить датчик шага без геолокации.":
                    !s.stepAvailable?"Датчик недоступен. "+manualTarget:
                    !s.playing?"Датчик включится во время воспроизведения прогулки. "+manualTarget:
                    s.walking?"Обнаружены шаги. "+target:"Нет свежих шагов. "+target+". Ориентир — ручной темп.";
            text(cadenceNote,note);
        }
        syncing=false;
    }
    private void addSleepProfile(){
        sleepPanel=col();sleepPanel.setVisibility(View.GONE);
        LinearLayout card=box(color(R.color.sw_surface),18);add(card,tx("Профиль музыки сна",20,color(R.color.sw_on_surface),true));gap(card,4);
        add(card,tx("В глубоком профиле ноты появляются реже. В классическом мелодия меняется чаще.",14,color(R.color.sw_muted),false));
        sleepChoices=new RadioGroup(this);sleepChoices.setOrientation(LinearLayout.VERTICAL);sleepChoices.setSaveEnabled(false);
        deepChoice=profileChoice("Глубокий");classicChoice=profileChoice("Классический");
        add(card,sleepChoices);add(sleepPanel,card);gap(sleepPanel,9);add(body,sleepPanel);
        sleepChoices.setOnCheckedChangeListener((group,id)->{
            if(syncing||service==null||group!=sleepChoices)return;
            PlaybackService.State s=service.snapshot();
            if(!s.waking&&"sleep".equals(s.scene)&&(id==deepChoice.getId()||id==classicChoice.getId()))
                service.setDeepSleep(id==deepChoice.getId());
        });
    }
    private RadioButton profileChoice(String title){
        RadioButton choice=new RadioButton(this);choice.setId(View.generateViewId());choice.setSaveEnabled(false);
        choice.setText(title);choice.setContentDescription("Профиль музыки сна: "+title);
        choice.setTextSize(16);choice.setTextColor(color(R.color.sw_on_surface));choice.setMinHeight(d(48));
        choice.setEnabled(false);sleepChoices.addView(choice,new RadioGroup.LayoutParams(FULL,WR));return choice;
    }
    private void refreshSleepProfile(PlaybackService.State s){
        if(sleepPanel==null)return;
        boolean enabled=s!=null&&!s.waking&&"sleep".equals(s.scene);
        syncing=true;
        sleepPanel.setVisibility(enabled?View.VISIBLE:View.GONE);
        deepChoice.setEnabled(enabled);classicChoice.setEnabled(enabled);
        if(!enabled){if(sleepChoices.getCheckedRadioButtonId()!=View.NO_ID)sleepChoices.clearCheck();}
        else sleepChoices.check((s.deepSleep?deepChoice:classicChoice).getId());
        syncing=false;
    }
    private void chooseMixerMode(boolean padMode){
        if(MixerPresentation.isPad(ui)==padMode)return;
        MixerPresentation.setPad(ui,padMode);scrollPositions[tab]=0;build();
    }
    private void selectMixerButton(Part button,boolean selected){
        if(button.isSelected()==selected)return;
        button.setSelected(selected);
        button.setBackground(surface(color(selected?R.color.sw_selected_surface:R.color.sw_surface),16));
        ((TextView)button.getChildAt(0)).setTextColor(color(R.color.sw_on_surface));
    }
    private void addMixerView(){
        boolean padMode=MixerPresentation.isPad(ui);
        LinearLayout actions=adaptiveRow();
        if(!padMode){scopeSummary=tx("Подключение…",14,color(R.color.sw_muted),true);addShortcut(actions,scopeSummary);}
        saveMixerButton=wordButton("Сохранить микс",color(R.color.sw_surface_high),color(R.color.sw_on_surface),this::saveDialog);
        addShortcut(actions,saveMixerButton);add(body,actions);gap(body,7);
        if(!padMode){addMixerSliders();return;}
        sceneBalance=new SceneBalanceView(this,new SceneBalanceView.Listener(){
            public void balance(float x,float music){if(service!=null){service.setContextBalance(x,music);refresh();}}
            public boolean isCurrent(long revision,String scene,boolean lofi){
                if(service==null||service!=renderedService)return false;
                PlaybackService.State state=service.snapshot();
                return !state.waking&&state.mixRevision==revision&&state.scene.equals(scene)&&state.lofi==lofi;
            }
        });
        add(body,sceneBalance);gap(body,6);
        exactBalanceButton=wordButton("Точный баланс четырёх дорожек",color(R.color.sw_surface_high),color(R.color.sw_on_surface),()->{
            exactBalanceExpanded=!exactBalanceExpanded;refresh();
        });
        add(body,exactBalanceButton);gap(body,6);
        balanceMixer=new BalanceMixerView(this,new BalanceMixerView.Listener(){
            public void noise(float white,float ocean){if(service!=null){service.setNoiseBalance(white,ocean);refresh();}}
            public void music(float level){if(service!=null){service.setMusicBalance(level);refresh();}}
            public void layer(int channel,float level){if(service!=null){service.setLevel(BALANCE_LAYERS[channel],level);refresh();}}
            public boolean isCurrent(long revision){return service!=null&&service==renderedService&&balanceMixer!=null&&balanceMixer.isShown()&&service.snapshot().mixRevision==revision;}
        });
        add(body,balanceMixer);
    }
    private final class SectionCard {
        final String title;final LinearLayout outer=col(),contents=col();
        final Part header;final Glyph arrow;final TextView count;
        SectionCard(int group){
            title=MixerSections.NAMES[group];gap(outer,6);
            LinearLayout card=col();card.setBackground(shape(color(R.color.sw_surface),18));add(outer,card);
            header=new Part(color(R.color.sw_surface),18,()->{sections.toggle(group);refresh();});
            header.setGravity(Gravity.CENTER_VERTICAL);pad(header,12,8);LinearLayout words=col();
            add(words,tx(title,16,color(R.color.sw_on_surface),true));gap(words,3);
            count=tx("",13,color(R.color.sw_muted),false);add(words,count);weight(header,words,WR);
            arrow=new Glyph(MainActivity.this,"arrow",color(R.color.sw_secondary));header.addView(arrow,lp(20,20));
            asButton(header,title);add(card,header);pad(contents,14,4);add(card,contents);
        }
        void show(boolean any,boolean expanded,boolean connected,int active,int total){
            outer.setVisibility(any?View.VISIBLE:View.GONE);contents.setVisibility(expanded?View.VISIBLE:View.GONE);
            arrow.setRotation(expanded?90:0);
            String summary=connected?"Включено "+active+" из "+total:"Подключение…";text(count,summary);
            String desc=title+". "+summary+". "+(expanded?"Свернуть":"Раскрыть");
            if(!desc.contentEquals(header.getContentDescription()))header.setContentDescription(desc);
        }
    }
    private void addMixerSliders(){
        LinearLayout scope=adaptiveRow();
        scopeActive=wordButton("Включённые",color(R.color.sw_surface),color(R.color.sw_on_surface),()->setMixerScope(true));
        scopeAll=wordButton("Все",color(R.color.sw_surface),color(R.color.sw_on_surface),()->setMixerScope(false));
        addShortcut(scope,scopeActive);addShortcut(scope,scopeAll);add(body,scope);
        showAllLayers=wordButton("Показать все",color(R.color.sw_surface_high),color(R.color.sw_on_surface),()->setMixerScope(false));
        showAllLayers.setVisibility(View.GONE);add(body,showAllLayers);
        for(int g=0;g<sectionCards.length;g++){sectionCards[g]=new SectionCard(g);add(body,sectionCards[g].outer);}
        for(int i=0;i<LAYERS.length;i++){
            int group=MixerSections.group(LAYERS[i]);LinearLayout sheet=col();layerRows[i]=sheet;add(sectionCards[group].contents,sheet);
            String raw=MixProfile.recordingKey(LAYERS[i]);
            available[i]=raw==null||getResources().getIdentifier(raw,"raw",getPackageName())!=0;
            String title=LayerLabels.title(LAYERS[i]);
            LinearLayout label=row();TextView name=tx(title,16,color(R.color.sw_on_surface),true);weight(label,name,WR);percents[i]=tx("—",14,color(R.color.sw_secondary),true);label.addView(percents[i]);add(sheet,label);
            SeekBar s=new MaterialSlider(this,color(i%2==0?R.color.sw_primary:R.color.sw_secondary));s.setMax(100);s.setContentDescription("Громкость: "+title);sliders[i]=s;
            final int n=i;s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                private PlaybackService source;private long revision;private boolean dragging;
                private boolean valid(){return sliders[n]==s&&s.isShown()&&s.isEnabled()&&available[n]&&service!=null&&(!dragging||(source==service&&revision==service.snapshot().mixRevision));}
                public void onProgressChanged(SeekBar s,int v,boolean user){if(user&&valid()){text(percents[n],v+"%");service.setLevel(n,v/100f);if(!dragging)refresh();}}
                public void onStartTrackingTouch(SeekBar s){trackingLayer[n]=true;dragging=true;source=service;revision=service==null?Long.MIN_VALUE:service.snapshot().mixRevision;}
                public void onStopTrackingTouch(SeekBar s){if(valid()&&(s.getProgress()==0||s.getProgress()==100))service.setLevel(n,s.getProgress()/100f);trackingLayer[n]=false;dragging=false;source=null;refresh();}});
            add(sheet,s);
        }
    }
    private Switch styledSwitch(String description){
        Switch sw=new Switch(this);sw.setTextSize(16);sw.setTextColor(color(R.color.sw_on_surface));
        sw.setTrackTintList(null);sw.setThumbTintList(null);sw.setTrackResource(R.drawable.sw_switch_track);
        sw.setThumbResource(R.drawable.sw_switch_thumb);sw.setSplitTrack(false);sw.setSwitchMinWidth(d(52));
        sw.setSwitchPadding(d(8));sw.setMinimumHeight(d(48));sw.setContentDescription(description);return sw;
    }
    private void setMixerScope(boolean active){
        if(sections.activeOnly==active)return;
        sections.activeOnly=active;refresh();
    }
    private void refreshSections(PlaybackService.State s){
        if(tab!=1||scopeSummary==null)return;
        selectMixerButton(scopeActive,sections.activeOnly);selectMixerButton(scopeAll,!sections.activeOnly);
        boolean connected=s!=null;int allActive=0;
        boolean[] shown=new boolean[LAYERS.length],groups=new boolean[sectionCards.length];
        int[] counts=new int[sectionCards.length],totals=new int[sectionCards.length];
        boolean removing=false;
        for(int i=0;i<LAYERS.length;i++){
            int group=MixerSections.group(LAYERS[i]);float level=connected&&available[i]?s.levels[i]:0;
            totals[group]++;if(level>0){counts[group]++;allActive++;}
            shown[i]=sections.include(level,trackingLayer[i],connected);groups[group]|=shown[i];
            removing|=layerRows[i].getVisibility()==View.VISIBLE&&!shown[i];
        }
        // Keep the first surviving visible row in place if a zeroed row above it disappears.
        // Never rebuild the activity or move the anchor during a drag.
        if(removing&&scroll.getHeight()>0){
            View anchor=null;int offset=Integer.MAX_VALUE;int[] window=new int[2];scroll.getLocationInWindow(window);int top=window[1];
            for(int i=0;i<LAYERS.length;i++){
                View row=layerRows[i];int group=MixerSections.group(LAYERS[i]);
                if(!shown[i]||!row.isShown()||!sections.expanded(group))continue;
                row.getLocationInWindow(window);int y=window[1]-top;
                if(y+row.getHeight()>0&&y<scroll.getHeight()&&y<offset){anchor=row;offset=y;}
            }
            if(anchor!=null)keepMixerAnchor(anchor,offset);
        }
        for(int i=0;i<LAYERS.length;i++)layerRows[i].setVisibility(shown[i]?View.VISIBLE:View.GONE);
        for(int g=0;g<sectionCards.length;g++)sectionCards[g].show(groups[g],sections.expanded(g),connected,counts[g],totals[g]);
        boolean empty=connected&&sections.activeOnly&&allActive==0;
        showAllLayers.setVisibility(empty?View.VISIBLE:View.GONE);
        text(scopeSummary,!connected?"Подключение…":empty?"Все слои выключены":"Включено "+allActive+" из "+LAYERS.length);
    }
    private void keepMixerAnchor(View anchor,int offset){
        ScrollView target=scroll;int oldY=target.getScrollY();
        target.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener(){
            public void onGlobalLayout(){
                if(target.getViewTreeObserver().isAlive())target.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                if(target!=scroll||!anchor.isShown()||target.getScrollY()!=oldY)return;
                int[] pos=new int[2];target.getLocationInWindow(pos);int top=pos[1];anchor.getLocationInWindow(pos);
                target.scrollBy(0,pos[1]-top-offset);
            }
        });
    }
    private void timersPage(){
        LinearLayout info=box(color(R.color.sw_selected_surface),20);
        timerLabel=tx("Состояние сессии неизвестно",18,color(R.color.sw_on_surface),true);add(info,timerLabel);
        timerCountdown=tx("",30,color(R.color.sw_on_surface),true);timerCountdown.setFontFeatureSettings("tnum");add(info,timerCountdown);
        timerStatus=tx("",13,color(R.color.sw_muted),false);add(info,timerStatus);
        timerClear=wordButton("Снять таймер сессии",color(R.color.sw_surface_high),color(R.color.sw_on_surface),this::clearSessionTimer);
        add(info,timerClear);timerClear.setVisibility(View.GONE);timerCountdown.setVisibility(View.GONE);timerStatus.setVisibility(View.GONE);
        add(body,info);gap(body,10);
        LinearLayout wake=box(color(R.color.sw_surface),20);
        alarmEntry=new Part(color(R.color.sw_surface),14,this::alarmDialog);alarmEntry.setGravity(Gravity.CENTER_VERTICAL);pad(alarmEntry,0,6);
        LinearLayout label=col();add(label,tx("Мягкий будильник",16,color(R.color.sw_on_surface),true));
        alarmLabel=tx("",13,color(R.color.sw_muted),false);add(label,alarmLabel);weight(alarmEntry,label,WR);gap(alarmEntry,8);
        TextView go=tx("›",24,color(R.color.sw_secondary),true);alarmEntry.addView(go);asButton(alarmEntry,"Настроить будильник");add(wake,alarmEntry);
        alarmCancel=wordButton("Отменить будильник",color(R.color.sw_surface_high),color(R.color.sw_on_surface),this::cancelAlarmFromTimers);alarmCancel.setVisibility(View.GONE);add(wake,alarmCancel);add(body,wake);gap(body,5);
        add(body,tx("Для важного подъёма поставь запасной будильник в системных «Часах».",13,color(R.color.sw_muted),false));gap(body,16);
        add(body,tx("Таймеры и сценарии",18,color(R.color.sw_on_surface),true));gap(body,6);
        LinearLayout list=box(color(R.color.sw_surface),20);pad(list,7,5);
        sleepTimerRow=timerRow("Таймер сна","Звук плавно стихнет",ui.getInt("sleepMinutes",30)+" мин","timer",this::sleepDialog);
        pomoTimerRow=timerRow("Pomodoro","Работа и отдых по циклу",ui.getInt("work",25)+" / "+ui.getInt("break",5)+" мин","timer",this::pomoDialog);
        Part scenarios=timerRow("Сценарии","7 готовых последовательностей","","mix",this::scenarioPicker);
        sessionActions.add(sleepTimerRow);sessionActions.add(pomoTimerRow);sessionActions.add(scenarios);
        add(list,sleepTimerRow);add(list,pomoTimerRow);add(list,scenarios);add(body,list);gap(body,8);
        add(body,tx("Таймеры и сценарии заменяют друг друга. Будильник независим. Отсчёт идёт только во время воспроизведения.",13,color(R.color.sw_muted),false));
    }
    private final class TimerRow extends Part{
        final String title,subtitle;
        final TextView subtitleView,valueView;
        TimerRow(String title,String subtitle,String value,String icon,Runnable action){
            super(color(R.color.sw_surface),14,action);this.title=title;this.subtitle=subtitle;
            setGravity(Gravity.CENTER_VERTICAL);pad(this,9,10);
            addView(new Glyph(MainActivity.this,icon,color(R.color.sw_secondary)),lp(22,22));gap(this,10);
            LinearLayout words=col();add(words,tx(title,16,color(R.color.sw_on_surface),true));
            subtitleView=tx(subtitle,13,color(R.color.sw_muted),false);add(words,subtitleView);weight(this,words,WR);
            boolean stack=getResources().getConfiguration().screenWidthDp<360||getResources().getConfiguration().fontScale>1.3f;
            valueView=stack?null:tx("",13,color(R.color.sw_secondary),true);
            if(valueView!=null){gap(this,8);addView(valueView,lp(WR,WR));}
            gap(this,8);addView(tx("›",22,color(R.color.sw_muted),false),lp(WR,WR));asButton(this,title);showValue(value);
        }
        void showValue(String value){
            text(subtitleView,subtitle+(valueView==null&&!value.isEmpty()?" · "+value:""));
            if(valueView!=null){text(valueView,value);valueView.setVisibility(value.isEmpty()?View.GONE:View.VISIBLE);}
            String label=title+". "+subtitle+(value.isEmpty()?"":". "+value);
            if(!label.contentEquals(getContentDescription()))setContentDescription(label);
        }
    }
    private TimerRow timerRow(String title,String subtitle,String value,String icon,Runnable action){return new TimerRow(title,subtitle,value,icon,action);}
    private SessionTimerPresentation timerPresentation(PlaybackService.State s){
        return s==null?SessionTimerPresentation.from(false,false,false,false,false,false,false,0,false,null,0,null,null,0,0):
            SessionTimerPresentation.from(true,s.playing,s.loading,s.night,s.nightSettling,s.waking,s.dawning,s.sleepRemainingMs,s.pomodoro,s.phase,s.phaseRemainingMs,s.scenario==null?null:s.scenario.label,s.scenarioPhase,s.scenarioRemainingMs,s.wakeRemainingMs);
    }
    private void clearSessionTimer(){
        if(service==null||service!=renderedTimerService){refresh();return;}
        PlaybackService.State fresh=service.snapshot();
        if(fresh.sessionRevision==renderedTimerRevision&&timerPresentation(fresh).kind==renderedTimerKind)
            service.clearSessionTimer(renderedTimerRevision);
        refresh();
    }
    private void cancelAlarmFromTimers(){
        final long at=AlarmScheduler.nextAt(this);final String id=AlarmScheduler.planIdentity(this);
        if(at<=0||id==null){alarmChanged();return;}
        dialog("Отменить будильник?").setMessage("Сигнал: "+alarmClock(at)+". Также будет отменён запланированный рассвет.")
            .setNegativeButton("Назад",null).setPositiveButton("Отменить",(d,w)->{
                if(resumed&&AlarmScheduler.nextAt(this)==at&&AlarmEditorReview.samePlan(id,AlarmScheduler.planIdentity(this))){
                    AlarmScheduler.cancel(this);alarmChanged();toast("Будильник отменён");
                }else{alarmChanged();toast("План изменился. Проверь будильник снова.");}
            }).show();
    }
    private void refreshTimerPage(SessionTimerPresentation timer,long alarm,String alarmText){
        if(timerLabel==null)return;
        text(timerLabel,timer.title);text(timerCountdown,timer.countdown);timerCountdown.setVisibility(timer.hasCountdown()?View.VISIBLE:View.GONE);
        String status=timer.phase.isEmpty()?timer.status:timer.phase+" · "+timer.status; text(timerStatus,status);timerStatus.setVisibility(status.isEmpty()?View.GONE:View.VISIBLE);
        text((TextView)timerClear.getChildAt(0),timer.clearLabel());if(!timer.clearLabel().contentEquals(timerClear.getContentDescription()))timerClear.setContentDescription(timer.clearLabel());timerClear.setVisibility(timer.canClear()?View.VISIBLE:View.GONE);
        sleepTimerRow.showValue(ui.getInt("sleepMinutes",30)+" мин");pomoTimerRow.showValue(ui.getInt("work",25)+" / "+ui.getInt("break",5)+" мин");
        text(alarmLabel,alarmText);String label=(alarm>0?"Изменить будильник":"Настроить будильник")+". "+alarmText;
        if(!label.contentEquals(alarmEntry.getContentDescription()))alarmEntry.setContentDescription(label);
        alarmCancel.setVisibility(alarm>0?View.VISIBLE:View.GONE);
    }
    private void withService(Runnable act){if(service==null){toast("Проигрыватель ещё подключается");return;}act.run();refresh();}
    private int index(){return sceneIndex(service==null?null:service.snapshot().scene);}
    private int sceneIndex(String id){for(int i=0;i<IDS.length;i++)if(IDS[i].equals(id))return i;return 0;}
    private String dayPart(){int h=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);return h<6||h>=22?"ночной":h<11?"утренний":h<17?"дневной":"вечерний";}
    private long nextAlarm(){long now=SystemClock.elapsedRealtime();if(now-checkedAlarmAt>=10_000L||(cachedAlarmAt>0&&cachedAlarmAt<=System.currentTimeMillis())){cachedAlarmAt=AlarmScheduler.nextAt(this);checkedAlarmAt=now;}return cachedAlarmAt;}
    private void alarmChanged(){checkedAlarmAt=-10_000L;refresh();}
    private String alarmClock(long t){return new SimpleDateFormat("d MMM, HH:mm",new Locale("ru","RU")).format(new Date(t));}
    private void refresh(){
        PlaybackService.State s=service!=null?service.snapshot():null;boolean playing=s!=null&&s.playing,loading=s!=null&&s.loading;
        if(s!=null&&optIn.granted&&optIn.consume(walk(s),s.mixRevision,hasStepPermission())){
            service.setWalkSync(true);s=service.snapshot();
        }
        refreshActivityProfile(s);refreshSleepProfile(s);
        for(View action:sessionActions)action.setEnabled(s!=null&&!s.waking);
        if(autoButton!=null){
            autoButton.setEnabled(s!=null&&!s.waking);String label=s!=null&&s.smartAuto?"Авто · вкл.":"Авто";
            if(autoButton instanceof SceneEntry)((SceneEntry)autoButton).hint(s!=null&&s.smartAuto?"Включён автоматический выбор":"Выбор сцены по расписанию");
            if(!label.contentEquals(autoButton.getContentDescription()))autoButton.setContentDescription(label);
        }
        if(whyAuto!=null){boolean show=s!=null&&s.smartAuto;whyAuto.setVisibility(show?View.VISIBLE:View.GONE);if(show)text(whyAuto,"Почему эта сцена: "+s.autoReason);}
        if(bookmark!=null){boolean favorite=s!=null&&favorites.contains(s.scene);bookmark.setSelected(favorite);bookmark.setEnabled(s!=null&&!s.waking);
            String label=s==null?"Избранное недоступно":(favorite?"Убрать из избранного: ":"В избранное: ")+NAMES[sceneIndex(s.scene)];
            if(!label.contentEquals(bookmark.getContentDescription()))bookmark.setContentDescription(label);
            ((Glyph)bookmark.getChildAt(0)).change(favorite?"saved-fill":"saved",color(favorite?R.color.sw_secondary:R.color.sw_on_surface));}
        if(immersion!=null){
            immersion.setPlayback(s);
            if(playing&&!immersionWasPlaying)gestureHintUntil=SystemClock.elapsedRealtime()+7000;
            immersionWasPlaying=playing;
            boolean hint=!nightArt&&(!playing||SystemClock.elapsedRealtime()<gestureHintUntil);
            immersionHint.setVisibility(hint?View.VISIBLE:View.GONE);
            if(hint)text(immersionHint,loading?"Готовим звук…":immersion.isResonance()
                    ?(playing?"Потяни фигуру за край и отпусти. Она вернётся на место.":"Пауза. Потяни любую фигуру и отпусти.")
                    :playing?(immersionStyle()==ImmersionStyle.PRINT?"Потяни орбиты или коснись, чтобы сдвинуть узор":"Потяни узор и отпусти. Коснись, чтобы создать складку."):"Пауза. Включи звук на экране сцены, чтобы оживить узор.");
        }
        int n=s==null?-1:sceneIndex(s.scene);SessionTimerPresentation timerView=timerPresentation(s);String timer=timerView.summary();
        if(art!=null){
            if(s!=null)art.update(n,playing&&visible&&immersion==null&&pages.isEmpty());art.setAlpha(s==null?.45f:1f);
            text(sceneName,s==null?"Сцена":NAMES[n]);text(sceneSub,s==null?"Подключаем проигрыватель…":LINES[n]);
        }
        if(modeParts[0]!=null)for(Part part:modeParts)part.setEnabled(s!=null&&!s.waking);
        int selected=s==null?-2:n;
        if(modeParts[0]!=null&&selectedColor!=selected){
            for(int i=0;i<IDS.length;i++){boolean on=i==selected;int co=color(on?R.color.sw_on_accent:R.color.sw_muted);
                modeParts[i].setBackground(surface(color(on?R.color.sw_secondary:R.color.sw_surface),17));modeIcons[i].change(IDS[i],co);modeLabels[i].setTextColor(co);modeParts[i].setSelected(on);}
            selectedColor=selected;
        }
        if(adapt!=null){syncing=true;adapt.setEnabled(s!=null);adapt.setChecked(s!=null&&s.adaptive);syncing=false;text(adaptCaption,s==null?"Подключение…":s.adaptive?("Вкл. · "+dayPart()+" баланс. Не меняет сцену и ручные уровни."):"Выкл. · Меняет баланс текущей сцены, не саму сцену.");}
        if(tab==1&&mixerSceneLabel!=null){text(mixerSceneLabel,s==null?"Подключение…":NAMES[n]);saveMixerButton.setEnabled(s!=null);}
        for(int i=0;i<LAYERS.length;i++)if(sliders[i]!=null){
            if(s==null||!available[i]){
                sliders[i].setEnabled(false);sliders[i].setProgress(0);sliders[i].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                text(percents[i],MixerSections.levelLabel(s!=null,available[i],0));continue;
            }
            sliders[i].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            if(!sliders[i].isPressed()){int p=Math.max(0,Math.min(100,Math.round(s.levels[i]*100)));if(sliders[i].getProgress()!=p)sliders[i].setProgress(p);text(percents[i],MixerSections.levelLabel(true,true,s.levels[i]));}
            sliders[i].setEnabled(true);
        }
        refreshSections(s);
        if(service!=renderedService){
            if(sceneBalance!=null)sceneBalance.disable();
            if(balanceMixer!=null)balanceMixer.setEditingEnabled(false);
        }
        renderedService=service;
        if(sceneBalance!=null){
            boolean waking=s!=null&&s.waking;
            sceneBalance.setVisibility(waking?View.GONE:View.VISIBLE);
            if(s==null||waking)sceneBalance.disable();
            else sceneBalance.show(s.scene,s.lofi,rhythmic(s)?s.rhythm:MixProfile.environmentBalance(s.levels),s.levels[MixProfile.SLEEP_MUSIC],s.mixRevision);
            exactBalanceButton.setVisibility(waking?View.GONE:View.VISIBLE);
            String display=exactBalanceExpanded?"Скрыть точный баланс":"Точный баланс четырёх дорожек";
            text((TextView)exactBalanceButton.getChildAt(0),display);
            if(!display.contentEquals(exactBalanceButton.getContentDescription()))exactBalanceButton.setContentDescription(display);
            boolean exact=waking||exactBalanceExpanded;
            balanceMixer.setVisibility(exact?View.VISIBLE:View.GONE);
            if(exact&&s!=null)balanceMixer.showLevels(s.levels[MixProfile.WHITE_NOISE],s.levels[MixProfile.OCEAN],s.levels[MixProfile.SLEEP_MUSIC],s.levels[MixProfile.WAKE_MUSIC],s.mixRevision);
            else balanceMixer.setEditingEnabled(false);
        }
        long alarm=nextAlarm();boolean mutedMaster=s!=null&&s.masterVolume==0f;
        String issue=alarm==0?AlarmScheduler.finalIssue(this):"";
        String alarmText=alarm>0?"Сигнал: "+alarmClock(alarm)+(AlarmScheduler.hasDawn(this)?" · рассвет с "+alarmClock(alarm-AlarmTime.LEAD):"")+(mutedMaster?". Общая громкость 0%: будильник не будет слышен!":!AlarmScheduler.canSchedule(this)?". Нужно разрешение Android":""):
                !issue.isEmpty()?"Последний будильник: "+issue:AlarmScheduler.canSchedule(this)?"Не установлен":"Нужно разрешение Android";
        renderedTimerService=service;renderedTimerRevision=s==null?-1:s.sessionRevision;renderedTimerKind=timerView.kind;
        refreshTimerPage(timerView,alarm,alarmText);
        if(sessionStatus!=null){String st="";if(alarm>0)st="План сигнала "+alarmClock(alarm)+(mutedMaster?" (без звука)":"");text(sessionStatus,st);sessionStatus.setVisibility(st.isEmpty()?View.GONE:View.VISIBLE);}
        if(playPart!=null){
            TransportPresentation transport=TransportPresentation.from(s!=null,playing,loading,s!=null&&s.engaged,
                    s!=null&&s.waking,s!=null&&s.dawning,mutedMaster,s==null?"":NAMES[n],timer,s==null?"":s.error);
            renderedTransport=transport.command;renderedTransportService=service;renderedDawning=s!=null&&s.dawning;renderedWaking=s!=null&&s.waking;renderedMixRevision=s==null?-1:s.mixRevision;renderedRetry=transport.retry;
            text(playText,transport.action);playIcon.change(playing||loading?"pause":"play",color(R.color.sw_on_accent));
            if(!transport.accessibleAction.contentEquals(playPart.getContentDescription()))playPart.setContentDescription(transport.accessibleAction);
            playPart.setEnabled(transport.enabled);playPart.setAlpha(transport.enabled?1:.6f);stopPart.setEnabled(transport.enabled);stopPart.setAlpha(transport.enabled?1:.6f);
            text(transportTitle,transport.title);text(transportStatus,transport.status);
            transportErrors.setVisibility(transport.error.isEmpty()?View.GONE:View.VISIBLE);text(errorText,transport.error);
            retryPart.setVisibility(transport.retry?View.VISIBLE:View.GONE);
        }
        restorePagesWhenReady();
        if(!pages.isEmpty()){
            Runnable callback=pages.get(pages.size()-1).refresh;
            if(callback!=null)callback.run();
        }
    }
    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    private AlertDialog.Builder dialog(String title){return new AlertDialog.Builder(this).setTitle(title);}
    private LinearLayout fields(){LinearLayout f=col();pad(f,23,12);return f;}
    private ScrollView scrollForm(View form){ScrollView sc=new ScrollView(this);sc.addView(form);return sc;}
    private NumberPicker picker(int min,int max,int value){NumberPicker p=new NumberPicker(this);p.setMinValue(min);p.setMaxValue(max);p.setValue(Math.max(min,Math.min(max,value)));p.setWrapSelectorWheel(false);return p;}
    private boolean canEditTimer(){return service!=null&&!service.snapshot().waking;}
    private EditText minuteField(LinearLayout container,Bundle draft,String key,String label,int fallback,int min,int max){
        add(container,tx(label+" ("+min+"–"+max+")",15,color(R.color.sw_on_surface),true));
        EditText field=new EditText(this);field.setSingleLine(true);field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);field.setText(draft.getString(key,Integer.toString(fallback)));field.setContentDescription(label);field.setMinimumHeight(d(56));add(container,field);
        field.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){draft.putString(key,s.toString());}
            public void afterTextChanged(android.text.Editable s){}
        });return field;
    }
    private int validatedMinutes(EditText field,int min,int max){
        try{int value=Integer.parseInt(field.getText().toString().trim());if(value>=min&&value<=max)return value;}catch(NumberFormatException ignored){}
        field.setError("Введите число от "+min+" до "+max);field.requestFocus();return -1;
    }
    private void timerEditorActions(LinearLayout content,Bundle draft,String title,Runnable confirm){
        gap(content,14);Part action=wordButton(title,color(R.color.sw_primary),color(R.color.sw_on_accent),()->{if(pageDraft()==draft&&canEditTimer())confirm.run();});
        add(content,action);gap(content,8);add(content,wordButton("Отмена",color(R.color.sw_surface_high),color(R.color.sw_on_surface),this::closePage));
        action.setEnabled(canEditTimer());pageRefresh(()->action.setEnabled(canEditTimer()));
    }
    private void sleepDialog(){
        if(!canEditTimer())return;
        showPage("sleepTimer","Таймер сна",new Bundle(),this::buildSleepEditor);
    }
    private void buildSleepEditor(LinearLayout content,Bundle draft){
        EditText field=minuteField(content,draft,"minutes","Длительность таймера сна в минутах",ui.getInt("sleepMinutes",30),5,120);
        add(content,tx("Отсчёт идёт, пока играет звук. В конце звук плавно стихнет. Установка не запускает воспроизведение.",14,color(R.color.sw_muted),false));
        timerEditorActions(content,draft,"Установить таймер сна",()->{
            int m=validatedMinutes(field,5,120);if(m<0)return;service.setSleepTimer(m);ui.edit().putInt("sleepMinutes",m).apply();closePage();refresh();
        });
    }
    private void pomoDialog(){
        if(!canEditTimer())return;
        showPage("pomodoroTimer","Pomodoro",new Bundle(),this::buildPomoEditor);
    }
    private void buildPomoEditor(LinearLayout content,Bundle draft){
        EditText work=minuteField(content,draft,"work","Минуты работы",ui.getInt("work",25),1,120);gap(content,10);
        EditText rest=minuteField(content,draft,"rest","Минуты отдыха",ui.getInt("break",5),1,60);
        add(content,tx("Работа включает «Фокус», отдых — «Отдых». Цикл повторяется до остановки. Если звук на паузе, нажми «Слушать».",14,color(R.color.sw_muted),false));
        timerEditorActions(content,draft,"Установить Pomodoro",()->{
            int wm=validatedMinutes(work,1,120);if(wm<0)return;int bm=validatedMinutes(rest,1,60);if(bm<0)return;
            service.setPomodoro(wm,bm);ui.edit().putInt("work",wm).putInt("break",bm).apply();closePage();refresh();
        });
    }
    private void alarmDialog(){
        Bundle draft=new Bundle();Calendar c=Calendar.getInstance();long now=AlarmScheduler.nextAt(this);if(now>0)c.setTimeInMillis(now);
        draft.putInt("h",now>0?c.get(Calendar.HOUR_OF_DAY):ui.getInt("alarmH",7));
        draft.putInt("m",now>0?c.get(Calendar.MINUTE):ui.getInt("alarmM",0));
        draft.putInt("scene",ui.getInt("alarmScene",1));draft.putInt("gain",ui.getInt("alarmGain",55));draft.putInt("music",ui.getInt("alarmMusic",50));
        draft.putBoolean("dawn",ui.getBoolean("alarmDawn",false));
        draft.putString("prior",AlarmScheduler.planIdentity(this));
        reviewAlarmDraft(draft);
        showPage("alarmEditor","Будильник",draft,this::buildAlarmEditor);
    }
    private AlarmTime.Preview alarmCandidate(Bundle draft,long now){
        return AlarmTime.preview(now,java.time.ZoneId.systemDefault(),draft.getInt("h",7),draft.getInt("m",0));
    }
    private void reviewAlarmDraft(Bundle draft){
        long now=System.currentTimeMillis();AlarmTime.Preview p=alarmCandidate(draft,now);
        draft.putLong("at",p.at);draft.putString("zone",p.zone.getId());
        draft.putBoolean("reviewDawn",AlarmEditorReview.dawnScheduled(p.at,now,draft.getBoolean("dawn")));
    }
    private String alarmReviewText(Bundle draft){
        java.time.ZoneId zone=java.time.ZoneId.of(draft.getString("zone"));long at=draft.getLong("at");
        java.time.format.DateTimeFormatter fmt=java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm",new Locale("ru","RU")).withZone(zone);
        String plan="Основной сигнал: "+fmt.format(java.time.Instant.ofEpochMilli(at))+". Один раз.";
        if(draft.getBoolean("reviewDawn"))plan+="\nРассвет: "+fmt.format(java.time.Instant.ofEpochMilli(at-AlarmTime.LEAD))+". Пауза или остановка рассвета отменяет сигнал.";
        else if(draft.getBoolean("dawn"))plan+="\nДо сигнала не более 5 минут: только основной сигнал.";
        return plan;
    }
    private void buildAlarmEditor(LinearLayout f,Bundle draft){
        if(!draft.containsKey("at"))reviewAlarmDraft(draft);
        TextView current=tx("",14,color(R.color.sw_secondary),true);add(f,current);gap(f,8);
        TextView time=tx("",19,color(R.color.sw_on_surface),true);add(f,time);
        TextView planned=tx("",15,color(R.color.sw_on_surface),true);
        TextView error=tx("",14,color(R.color.sw_secondary),true);error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        Runnable showPreview=()->{
            text(time,String.format(Locale.ROOT,"%02d:%02d",draft.getInt("h",7),draft.getInt("m",0)));
            text(planned,alarmReviewText(draft));
        };
        add(f,wordButton("Выбрать время",color(R.color.sw_surface_high),color(R.color.sw_on_surface),()->{
            if(pageDraft()!=draft)return;
            new TimePickerDialog(this,(v,hour,minute)->{
                if(pageDraft()!=draft)return;
                draft.putInt("h",hour);draft.putInt("m",minute);reviewAlarmDraft(draft);showPreview.run();text(error,"");
            },draft.getInt("h",7),draft.getInt("m",0),true).show();
        }));gap(f,12);
        add(f,tx("Сцена пробуждения",15,color(R.color.sw_on_surface),true));
        Spinner scenes=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,ALARM_NAMES);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        scenes.setAdapter(adapter);scenes.setContentDescription("Сцена пробуждения");scenes.setSelection(Math.max(0,Math.min(ALARM_IDS.length-1,draft.getInt("scene",1))));
        f.addView(scenes,lp(FULL,51));
        scenes.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> a,View v,int pos,long id){draft.putInt("scene",pos);}
            public void onNothingSelected(android.widget.AdapterView<?> a){}
        });
        gap(f,8);
        addAlarmSlider(f,draft,"gain","Целевой уровень микса",20,80,55,color(R.color.sw_primary));
        addAlarmSlider(f,draft,"music","Генератор пробуждения",0,100,50,color(R.color.sw_secondary));
        Switch dawn=styledSwitch("Рассвет за 5 минут");dawn.setText("Рассвет за 5 минут");dawn.setChecked(draft.getBoolean("dawn"));add(f,dawn);
        dawn.setOnCheckedChangeListener((btn,on)->{draft.putBoolean("dawn",on);reviewAlarmDraft(draft);showPreview.run();text(error,"");});
        gap(f,8);add(f,planned);showPreview.run();gap(f,10);
        add(f,tx("После перезагрузки установи заново. Громкость медиа и режим «Не беспокоить» не меняются. Для важных пробуждений используй также системные «Часы».",14,color(R.color.sw_muted),false));
        gap(f,10);TextView availability=tx("",14,color(R.color.sw_secondary),true);add(f,availability);
        Part permission=wordButton("Разрешить точные будильники",color(R.color.sw_surface_high),color(R.color.sw_on_surface),()->{
            if(pageDraft()==draft&&!AlarmScheduler.canSchedule(this)&&!AlarmScheduler.requestPermission(this))
                text(error,"Открой вручную: Настройки → Приложения → Специальный доступ → Будильники и напоминания. Затем вернись к черновику.");
        });add(f,permission);add(f,error);gap(f,6);
        final Part[] action={null};
        action[0]=wordButton("Установить будильник",color(R.color.sw_primary),color(R.color.sw_on_accent),()->{
            if(pageDraft()!=draft||!resumed)return;
            long now=System.currentTimeMillis();AlarmTime.Preview candidate=alarmCandidate(draft,now);
            String currentId=AlarmScheduler.planIdentity(this);
            if(!AlarmEditorReview.samePlan(draft.getString("prior"),currentId)
                    ||!AlarmEditorReview.matches(draft.getLong("at"),draft.getString("zone"),draft.getBoolean("reviewDawn"),candidate,now,draft.getBoolean("dawn"))){
                draft.putString("prior",currentId);reviewAlarmDraft(draft);showPreview.run();
                text(error,"План, время или часовой пояс изменились. Проверь новый план и подтверди ещё раз.");return;
            }
            if(service==null||service.snapshot().masterVolume==0f||!AlarmScheduler.canSchedule(this)){text(error,"Будильник не установлен. Проверь предупреждение выше.");return;}
            int id=scenes.getSelectedItemPosition(),targetGain=draft.getInt("gain",55),music=draft.getInt("music",50);
            if(id<0||id>=ALARM_IDS.length){text(error,"Выбери сцену пробуждения.");return;}
            if(AlarmScheduler.scheduleReviewedAt(this,candidate,ALARM_IDS[id],targetGain/100f,music/100f,draft.getBoolean("reviewDawn"),currentId)){
                ui.edit().putInt("alarmH",draft.getInt("h")).putInt("alarmM",draft.getInt("m")).putInt("alarmScene",id).putInt("alarmGain",targetGain).putInt("alarmMusic",music).putBoolean("alarmDawn",draft.getBoolean("dawn")).apply();
                PageFrame closedEditor=pages.get(pages.size()-1);
                closePage();alarmChanged();
                if(AlarmScheduler.hasDawn(this))offerNight(candidate.at,closedEditor);
                else toast("Будильник установлен: "+alarmClock(candidate.at)+(draft.getBoolean("dawn")?". Только основной сигнал.":""));
            }else{
                long failedAt=System.currentTimeMillis();AlarmTime.Preview failedCandidate=alarmCandidate(draft,failedAt);
                if(!AlarmEditorReview.matches(draft.getLong("at"),draft.getString("zone"),draft.getBoolean("reviewDawn"),failedCandidate,failedAt,draft.getBoolean("dawn"))){
                    reviewAlarmDraft(draft);showPreview.run();text(error,"Время изменилось. Проверь новый план и подтверди ещё раз.");
                }else text(error,"Не удалось установить будильник. Проверь состояние плана и разрешение Android.");
                alarmChanged();
            }
        });
        add(f,action[0]);gap(f,8);add(f,wordButton("Назад без изменений",color(R.color.sw_surface_high),color(R.color.sw_on_surface),this::closePage));
        Runnable update=()->{
            long at=AlarmScheduler.nextAt(this);boolean permitted=AlarmScheduler.canSchedule(this);
            String issue=at<=0?AlarmScheduler.finalIssue(this):"";
            text(current,at>0?"Сейчас установлен: "+alarmClock(at):"Сейчас будильник не установлен"+(issue.isEmpty()?"":"\nПоследний запуск: "+issue));
            permission.setVisibility(!permitted?View.VISIBLE:View.GONE);
            boolean ready=service!=null&&service.snapshot().masterVolume>0f&&permitted;
            text(availability,!permitted?"Нужно разрешение Android. Возвращение из настроек не установит будильник автоматически.":service==null?"Проигрыватель ещё подключается.":!ready?"Общая громкость Stillwave 0%. Подними её в настройках, чтобы будильник было слышно.":"");
            String title=at>0?"Заменить будильник":"Установить будильник";
            text((TextView)action[0].getChildAt(0),title);if(!title.contentEquals(action[0].getContentDescription()))action[0].setContentDescription(title);action[0].setEnabled(ready);
        };
        update.run();pageRefresh(update);
    }
    private void addAlarmSlider(LinearLayout f,Bundle draft,String key,String title,int min,int max,int fallback,int tint){
        TextView label=tx("",15,color(R.color.sw_on_surface),true);add(f,label);
        SeekBar slider=new MaterialSlider(this,tint);slider.setContentDescription(title);slider.setMin(min);slider.setMax(max);slider.setProgress(draft.getInt(key,fallback));add(f,slider);
        text(label,title+": "+slider.getProgress()+"%");
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){draft.putInt(key,p);text(label,title+": "+p+"%");}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
    }
    private void offerNight(long at,PageFrame closedEditor){
        Bundle draft=new Bundle();draft.putLong("at",at);draft.putString("id",AlarmScheduler.planIdentity(this));
        // A successful installation replaces the editor. Its original invoker
        // must remain the return target even before the posted a11y focus runs.
        View previousInvoker=routeInvoker;Boolean previousAccessibility=restoredInvokerAccessibility;
        View origin=pages.isEmpty()?root:pages.get(pages.size()-1).surface;
        View target=closedEditor.returnFocus;
        if(belongsToOrigin(origin,target)&&target.isAttachedToWindow()&&target.isShown()){
            routeInvoker=target;restoredInvokerAccessibility=closedEditor.returnAccessibility;
        }
        try{showPage("nightOffer","Будильник установлен",draft,this::buildNightOffer);}
        finally{routeInvoker=previousInvoker;restoredInvokerAccessibility=previousAccessibility;}
    }
    private void buildNightOffer(LinearLayout content,Bundle draft){
        final long at=draft.getLong("at");final String id=draft.getString("id");
        add(content,tx("Сигнал: "+alarmClock(at),20,color(R.color.sw_on_surface),true));gap(content,8);
        add(content,tx("Рассвет начнётся в "+alarmClock(at-AlarmTime.LEAD)+". Android может показать его как ближайший будильник, но время подъёма не изменилось. До рассвета приложение не запустит звук само. Если хочешь ночной фон, включи сцену «Сон» сейчас: она заменит текущий микс и таймер. В начале фон плавно станет тише (до 20 минут), затем останется ровным и стихнет перед рассветом. Пауза ночью выключит фон, но оставит утренний будильник.",14,color(R.color.sw_muted),false));
        gap(content,12);TextView notice=tx("",14,color(R.color.sw_secondary),true);add(content,notice);
        Part night=wordButton("Включить «Сон»",color(R.color.sw_primary),color(R.color.sw_on_accent),()->{
            if(pageDraft()!=draft||!resumed||service==null||id==null||!id.equals(AlarmScheduler.nightId(this,at))||!service.startNightUntilDawn(at,id)){
                toast("Ночной фон не включён. Проверь время и громкость.");refresh();return;
            }
            closePage();refresh();
        });
        add(content,night);gap(content,8);add(content,wordButton("Только будильник",color(R.color.sw_surface_high),color(R.color.sw_on_surface),this::closePage));
        Runnable update=()->{
            boolean current=id!=null&&id.equals(AlarmScheduler.nightId(this,at));
            boolean connected=service!=null,ready=current&&connected&&!service.snapshot().waking&&service.snapshot().masterVolume>0f;
            night.setEnabled(ready);
            text(notice,!current?"План изменился или рассвет уже начался. Ночной фон не будет запущен.":!connected?"Проигрыватель ещё подключается.":!ready?"Проверь громкость и состояние проигрывателя.":"");
        };
        update.run();pageRefresh(update);
    }
    /** Quick plays and management use the existing on-device preferences, not another store. */
    private void showCollection(){collectionPage(false);}
    private void collectionDialog(){collectionPage(true);}
    private void collectionPage(boolean manage){
        showPage(manage?"mixManage":"collection",manage?"Мои миксы":"Моя коллекция",new Bundle(),(content,draft)->{
            final class Rows implements Runnable{
                Map<String,?> prior;
                List<String> previousFavorites;
                final List<View> playRows=new ArrayList<>();
                Part save;
                @Override public void run(){
                    Map<String,?> all=mixes.getAll();List<String> fav=favorites.list();
                    if(!all.equals(prior)||!fav.equals(previousFavorites)){
                        prior=all;previousFavorites=fav;playRows.clear();content.removeAllViews();
                        List<String> names=MixCollection.names(all);
                        boolean valid=false;
                        if(!manage&&!fav.isEmpty()){
                            add(content,eyebrow("ИЗБРАННЫЕ СЦЕНЫ"));gap(content,8);
                            LinearLayout group=collectionGroup();
                            for(String id:fav){
                                int index=sceneIndex(id);String name=NAMES[index];
                                SceneEntry entry=new SceneEntry("play",name,"Слушать · "+LINES[index],()->playFavorite(id));
                                entry.setContentDescription("Слушать · "+name);addCollectionRow(group,entry);playRows.add(entry);
                            }
                            add(content,group);gap(content,14);valid=true;
                        }
                        LinearLayout group=collectionGroup();
                        for(String key:names){
                            Object stored=all.get(key);MixPreset preset=MixPreset.parse(stored);
                            if(!manage&&preset==null)continue;
                            String label=preset==null?"Запись повреждена":NAMES[sceneIndex(preset.scene)];
                            SceneEntry entry=new SceneEntry(manage?"mix":"play",key,manage?label:"Слушать · "+label,
                                ()->{if(manage)mixDetail(key);else playSavedMix(key,stored,true);});
                            entry.setContentDescription(manage?key+" · "+label:"Слушать микс · "+key);
                            addCollectionRow(group,entry);if(!manage)playRows.add(entry);valid=true;
                        }
                        if(group.getChildCount()>0){
                            if(!manage){add(content,eyebrow("МОИ МИКСЫ"));gap(content,8);}
                            add(content,group);gap(content,14);
                        }
                        if(!valid){
                            add(content,tx(manage?"Нет сохранённых миксов":"Коллекция пока пуста",20,color(R.color.sw_on_surface),true));gap(content,6);
                            add(content,tx("Добавь сцену закладкой или сохрани настройки микшера.",14,color(R.color.sw_muted),false));gap(content,16);
                        }
                        LinearLayout tools=collectionGroup();
                        save=new SceneEntry("saved","Сохранить текущий микс","Сцена и базовые уровни 18 дорожек",MainActivity.this::saveDialog);addCollectionRow(tools,save);
                        if(!manage&&!all.isEmpty())addCollectionRow(tools,new SceneEntry("collection","Управление миксами","Загрузить без запуска или удалить",MainActivity.this::collectionDialog));
                        add(content,tools);gap(content,14);
                        if(!manage)add(content,tx("Избранная сцена или микс запускается одним нажатием. Миксы хранятся на устройстве.",14,color(R.color.sw_muted),false));
                    }
                    boolean ready=service!=null;
                    for(View v:playRows)collectionEnabled(v,ready&&!service.snapshot().waking);
                    if(save!=null)collectionEnabled(save,ready);
                }
            }
            Rows rows=new Rows();rows.run();pageRefresh(rows);
        });
    }
    private LinearLayout collectionGroup(){
        LinearLayout group=col();group.setBackground(shape(color(R.color.sw_surface),20));group.setClipToOutline(true);return group;
    }
    private void addCollectionRow(LinearLayout group,View row){
        if(group.getChildCount()>0)sceneDivider(group);add(group,row);
    }
    private void collectionEnabled(View view,boolean enabled){view.setEnabled(enabled);view.setAlpha(enabled?1f:.6f);}
    private boolean collectionPlaybackReady(){
        if(service==null){toast("Проигрыватель ещё подключается");return false;}
        if(service.snapshot().waking){toast("Сначала останови пробуждение");return false;}
        return true;
    }
    private void playFavorite(String id){
        if(!collectionPlaybackReady())return;
        if(!favorites.contains(id)){toast("Сцена больше не в избранном");refresh();return;}
        service.selectScene(id);service.play();go(0);
    }
    private void playSavedMix(String key,Object expected,boolean start){
        if(!collectionPlaybackReady())return;
        Map<String,?> latest=mixes.getAll();
        if(!MixCollection.unchanged(latest,key,expected)){toast("Микс изменился. Выбери его снова.");refresh();return;}
        MixPreset preset=MixPreset.parse(latest.get(key));
        if(preset==null){toast("Запись повреждена");refresh();return;}
        // applyMix preserves prior transport and handles guidance/timers. Only an explicit play starts it.
        service.applyMix(preset.scene,preset.levels);
        if(start)service.play();else toast("Загружено: "+key);
        go(0);
    }
    private void mixDetail(String key){
        Bundle draft=new Bundle();draft.putString("mixKey",key);mixDetailPage(draft);
    }
    private void mixDetailPage(Bundle draft){
        String key=draft.getString("mixKey");if(key==null)return;
        showPage("mixDetail",key,draft,(content,state)->{
            final class Detail implements Runnable{
                Object prior;boolean rendered,existed;
                Part play,load;
                @Override public void run(){
                    Map<String,?> all=mixes.getAll();boolean exists=all.containsKey(key);Object value=all.get(key);
                    if(!rendered||exists!=existed||!Objects.equals(value,prior)){
                        rendered=true;existed=exists;prior=value;content.removeAllViews();play=load=null;
                        if(!exists){add(content,tx("Микс не найден. Вернись к списку.",16,color(R.color.sw_muted),false));return;}
                        MixPreset preset=MixPreset.parse(value);
                        if(preset==null){
                            add(content,tx("Запись повреждена. Её можно удалить.",16,color(R.color.sw_on_surface),false));gap(content,16);
                        }else{
                            add(content,tx("Сцена «"+NAMES[sceneIndex(preset.scene)]+"». Загрузка вернёт сохранённые уровни.",16,color(R.color.sw_on_surface),false));gap(content,16);
                            play=wordButton("Слушать микс",color(R.color.sw_primary),color(R.color.sw_on_accent),()->playSavedMix(key,value,true));add(content,play);gap(content,8);
                            load=wordButton("Загрузить без запуска",color(R.color.sw_surface_high),color(R.color.sw_on_surface),()->playSavedMix(key,value,false));add(content,load);gap(content,16);
                        }
                        add(content,wordButton("Удалить микс",color(R.color.sw_surface),color(R.color.sw_primary),()->confirmDeleteMix(key,value)));
                    }
                    boolean ready=service!=null&&!service.snapshot().waking;
                    if(play!=null)collectionEnabled(play,ready);
                    if(load!=null)collectionEnabled(load,ready);
                }
            }
            Detail detail=new Detail();detail.run();pageRefresh(detail);
        });
    }
    private void confirmDeleteMix(String key,Object expected){
        if(!MixCollection.unchanged(mixes.getAll(),key,expected)){toast("Микс изменился. Проверь запись.");refresh();return;}
        dialog("Удалить микс?").setMessage("Микс «"+key+"» исчезнет с этого устройства.")
            .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(a,b)->{
                if(!MixCollection.unchanged(mixes.getAll(),key,expected)){toast("Микс изменился. Проверь запись.");refresh();return;}
                mixes.edit().remove(key).apply();toast("Микс удалён");closePage();
            }).show();
    }
    private void scenarioPicker(){
        if(!canEditTimer())return;
        showPage("scenarioList","Сценарии",new Bundle(),this::buildScenarioList);
    }
    private void buildScenarioList(LinearLayout content,Bundle draft){
        add(content,tx("Выбери готовую последовательность. Длительность можно изменить перед запуском.",14,color(R.color.sw_muted),false));gap(content,10);
        LinearLayout list=box(color(R.color.sw_surface),20);pad(list,7,5);List<Part> entries=new ArrayList<>();
        for(ScenarioPlan plan:ScenarioPlan.values()){
            Part entry=timerRow(plan.label,NAMES[sceneIndex(plan.scene)],plan.defaultMinutes+" мин","timer",()->scenarioDialog(plan));entries.add(entry);add(list,entry);
        }
        add(content,list);gap(content,10);Part cancel=wordButton("Снять сценарий",color(R.color.sw_surface_high),color(R.color.sw_on_surface),()->{
            if(canEditTimer()&&service.snapshot().scenario!=null){service.cancelScenario();refresh();}
        });add(content,cancel);
        Runnable update=()->{boolean ready=canEditTimer();for(Part entry:entries)entry.setEnabled(ready);cancel.setVisibility(ready&&service.snapshot().scenario!=null?View.VISIBLE:View.GONE);};
        update.run();pageRefresh(update);
    }
    private void scenarioDialog(ScenarioPlan plan){
        if(!canEditTimer())return;
        Bundle draft=new Bundle();draft.putString("plan",plan.name());showPage("scenarioEditor",plan.label,draft,this::buildScenarioEditor);
    }
    private void buildScenarioEditor(LinearLayout content,Bundle draft){
        ScenarioPlan plan=ScenarioPlan.valueOf(draft.getString("plan",""));
        EditText field=minuteField(content,draft,"minutes","Длительность сценария в минутах",plan.defaultMinutes,1,120);
        add(content,tx("Сценарий заменит таймер сессии и ночной фон, но не будильник. Пауза остановит отсчёт, а в конце звук плавно стихнет.",14,color(R.color.sw_muted),false));
        timerEditorActions(content,draft,"Начать сценарий",()->{int minutes=validatedMinutes(field,1,120);if(minutes<0)return;service.setScenario(plan,minutes);service.play();closePage();refresh();});
    }
    private String clockMinute(int value){return String.format(Locale.ROOT,"%02d:%02d",value/60,value%60);}
    private Bundle autoEditorDraft(){
        if(!pages.isEmpty()&&pages.get(pages.size()-1).key.equals("auto"))return pageDraft();
        if(pendingPages!=null&&!pendingPages.isEmpty()){
            Bundle entry=pendingPages.get(pendingPages.size()-1);
            if("auto".equals(entry.getString("key")))return entry.getBundle("draft");
        }
        return null;
    }
    private EditText autoTimeField(LinearLayout container,Bundle draft,String key,String label){
        add(container,tx(label+" · ЧЧ:ММ",15,color(R.color.sw_on_surface),true));
        EditText field=new EditText(this);field.setSingleLine(true);field.setInputType(android.text.InputType.TYPE_CLASS_DATETIME|android.text.InputType.TYPE_DATETIME_VARIATION_TIME);
        field.setText(draft.getString(key));field.setContentDescription(label+", ЧЧ:ММ");field.setMinimumHeight(d(56));add(container,field);
        field.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){draft.putString(key,s.toString());field.setError(null);}
            public void afterTextChanged(android.text.Editable s){}
        });return field;
    }
    private void autoDialog(){
        PlaybackService.State state=service==null?null:service.snapshot();if(state==null||state.waking)return;
        Bundle draft=new Bundle();draft.putBoolean("autoOn",state.smartAuto);draft.putBoolean("light",state.autoLight);draft.putBoolean("movement",state.autoMovement);
        draft.putString("bed",clockMinute(state.bedtimeMinute));draft.putString("wake",clockMinute(state.wakeMinute));
        showPage("auto","Авто",draft,this::buildAutoEditor);
    }
    private void buildAutoEditor(LinearLayout content,Bundle draft){
        LinearLayout choosing=box(color(R.color.sw_surface),18);
        Switch enabled=styledSwitch("Выбирать сцену автоматически");enabled.setText("Выбирать сцену автоматически");enabled.setChecked(draft.getBoolean("autoOn"));add(choosing,enabled);
        add(choosing,tx("Сцена зависит от местного времени. Вручную выбранная сцена выключает Авто. Таймер, сценарий и пробуждение временно приостанавливают Авто.",14,color(R.color.sw_muted),false));
        gap(choosing,6);TextView reason=tx("",13,color(R.color.sw_muted),false);add(choosing,reason);add(content,choosing);
        gap(content,12);add(content,eyebrow("РАСПИСАНИЕ"));gap(content,6);
        LinearLayout schedule=box(color(R.color.sw_surface),18);
        LinearLayout times=adaptiveRow();LinearLayout bedWrap=col(),wakeWrap=col();
        EditText bedtime=autoTimeField(bedWrap,draft,"bed","Ложусь"),wake=autoTimeField(wakeWrap,draft,"wake","Встаю");
        addShortcut(times,bedWrap);addShortcut(times,wakeWrap);add(schedule,times);
        add(schedule,tx("Не ставит будильник и не запускает звук. Адаптация по времени суток в микшере меняет только баланс текущей сцены, не саму сцену. Ручные уровни сохраняются.",13,color(R.color.sw_muted),false));add(content,schedule);
        gap(content,12);add(content,eyebrow("ДАТЧИКИ"));gap(content,6);LinearLayout sensors=box(color(R.color.sw_surface),18);
        Switch light=styledSwitch("Учитывать освещение");light.setText("Учитывать освещение");light.setChecked(draft.getBoolean("light"));add(sensors,light);
        TextView lightNote=tx("",13,color(R.color.sw_muted),false);add(sensors,lightNote);
        Switch movement=styledSwitch("Учитывать шаги");movement.setText("Учитывать шаги");movement.setChecked(draft.getBoolean("movement"));add(sensors,movement);
        TextView stepNote=tx("",13,color(R.color.sw_muted),false);add(sensors,stepNote);
        gap(sensors,6);add(sensors,tx("Датчики необязательны. Без GPS, микрофона и записи маршрута.",13,color(R.color.sw_muted),false));add(content,sensors);
        gap(content,14);Part save=wordButton("Сохранить Авто",color(R.color.sw_primary),color(R.color.sw_on_accent),()->{
            if(pageDraft()!=draft||service==null||service.snapshot().waking||autoPermissionToken!=null)return;
            int bed=AutoEditorDraft.minute(draft.getString("bed")),rise=AutoEditorDraft.minute(draft.getString("wake"));
            if(bed<0){bedtime.setError("Введите время ЧЧ:ММ");bedtime.requestFocus();return;}
            if(rise<0||!AutoEditorDraft.valid(draft.getString("bed"),draft.getString("wake"))){wake.setError(rise<0?"Введите время ЧЧ:ММ":"Укажите разное время сна и подъёма");wake.requestFocus();return;}
            PlaybackService.State live=service.snapshot();boolean on=draft.getBoolean("autoOn");
            // Disable first when requested, so updating a disabled schedule cannot cause an Auto scene change.
            if(!on)service.setSmartAuto(false);
            service.setAutoSchedule(bed,rise);service.setAutoLight(draft.getBoolean("light")&&(live.autoLightAvailable||live.autoLight));
            boolean track=draft.getBoolean("movement");
            if(!track)service.setAutoMovement(false);
            else if(hasStepPermission()){if(!service.setAutoMovement(true)&&on){service.setAutoMovement(false);toast("Датчик шагов недоступен. Авто работает по расписанию.");}}
            else if(on){service.setAutoMovement(false);toast("Нет доступа к шагам. Авто работает по расписанию.");}
            if(on)service.setSmartAuto(true);
            closePage();
        });add(content,save);gap(content,8);add(content,wordButton("Отмена",color(R.color.sw_surface_high),color(R.color.sw_on_surface),this::closePage));
        final boolean[] rendering={false};
        Runnable update=()->{
            PlaybackService.State live=service==null?null:service.snapshot();boolean ready=live!=null&&!live.waking,active=draft.getBoolean("autoOn"),permitted=hasStepPermission();
            boolean lightAvailable=live!=null&&live.autoLightAvailable,stepAvailable=live!=null&&live.stepAvailable;
            boolean stepHardwarePresent=stepHardware||stepAvailable,waiting=autoPermissionToken!=null;
            rendering[0]=true;enabled.setEnabled(ready);bedtime.setEnabled(ready);wake.setEnabled(ready);
            light.setEnabled(ready&&active&&(lightAvailable||draft.getBoolean("light")));
            movement.setEnabled(ready&&active&&!waiting&&(stepAvailable||!permitted&&stepHardwarePresent||draft.getBoolean("movement")));
            movement.setChecked(draft.getBoolean("movement"));rendering[0]=false;
            text(reason,live==null?"Подключение…":live.smartAuto?live.autoReason:"Авто выключен. Сцену выбираешь ты.");
            text(lightNote,live==null?"Подключение…":lightAvailable?"По желанию.":"Датчик недоступен. Авто работает по расписанию.");
            text(stepNote,live==null?"Подключение…":waiting?"Ожидание разрешения Android…":!stepHardwarePresent||permitted&&!stepAvailable?"Датчик недоступен. Авто работает по расписанию.":!permitted?"Требуется разрешение Android на физическую активность.":"Разрешение получено; изменения вступят в силу после сохранения.");
            save.setEnabled(ready&&!waiting);
        };
        enabled.setOnCheckedChangeListener((btn,on)->{if(rendering[0])return;draft.putBoolean("autoOn",on);if(!on){draft.remove("permissionToken");}update.run();});
        light.setOnCheckedChangeListener((btn,on)->{if(!rendering[0])draft.putBoolean("light",on);});
        movement.setOnCheckedChangeListener((btn,on)->{
            if(rendering[0])return;
            if(!on||hasStepPermission()){draft.putBoolean("movement",on);if(!on){draft.remove("permissionToken");}update.run();return;}
            if(service==null||service.snapshot().waking||!draft.getBoolean("autoOn")||!stepHardware||autoPermissionToken!=null){update.run();return;}
            autoPermissionToken=UUID.randomUUID().toString();draft.putString("permissionToken",autoPermissionToken);update.run();
            requestPermissions(new String[]{android.Manifest.permission.ACTIVITY_RECOGNITION},AUTO_STEP_REQUEST);
        });
        update.run();pageRefresh(update);
    }
    private void statsDialog(){showPage("stats","Статистика прослушивания",null,this::buildStatsPage);}
    private void buildStatsPage(LinearLayout form,Bundle draft){
        LinearLayout opt=box(color(R.color.sw_surface),20);
        Switch collect=styledSwitch("Считать время прослушивания");collect.setText("Считать время прослушивания");add(opt,collect);
        gap(opt,5);add(opt,tx("Только на этом устройстве. Учитывается воспроизведение без пауз, подготовки звука и полностью заглушённых миксов.",14,color(R.color.sw_muted),false));
        gap(opt,8);add(opt,tx("Системная громкость не проверяется. Истории отдельных сеансов нет.",13,color(R.color.sw_muted),false));add(form,opt);
        gap(form,14);LinearLayout totalsCard=box(color(R.color.sw_surface),20);add(form,totalsCard);
        TextView totals=tx("",20,color(R.color.sw_on_surface),true);add(totalsCard,totals);
        TextView notice=tx("",14,color(R.color.sw_muted),false);gap(totalsCard,6);add(totalsCard,notice);
        TextView[] values=new TextView[ListeningLedger.KEYS.length];
        for(int i=0;i<values.length;i++){
            String key=ListeningLedger.KEYS[i];gap(totalsCard,12);LinearLayout line=row();
            weight(line,tx("wake".equals(key)?"Пробуждение":NAMES[sceneIndex(key)],15,color(R.color.sw_on_surface),false),WR);
            values[i]=tx("—",15,color(R.color.sw_on_surface),true);line.addView(values[i],lp(WR,WR));add(totalsCard,line);
        }
        final boolean[] syncingStats={false};final long[] total={0L};
        final Runnable[] updateRef={null};
        gap(totalsCard,16);Part erase=wordButton("Очистить статистику",color(R.color.sw_surface_high),color(R.color.sw_on_surface),()->{
            final PlaybackService expected=service;if(expected==null||total[0]<=0)return;
            dialog("Очистить статистику?").setMessage("Время всех сцен обнулится. Миксы и избранное останутся.")
                .setNegativeButton("Отмена",null).setPositiveButton("Очистить",(a,i)->{
                    if(service==expected){expected.clearListeningStats();updateRef[0].run();refresh();}
                    else toast("Проигрыватель изменился. Повтори действие.");
                }).show();
        });add(totalsCard,erase);
        Runnable update=()->{
            PlaybackService current=service;syncingStats[0]=true;
            collect.setEnabled(current!=null);if(current!=null)collect.setChecked(current.listeningStatsEnabled());
            syncingStats[0]=false;long sum=0L;
            for(int i=0;i<values.length;i++){
                long ms=current==null?0:current.listeningMillis(ListeningLedger.KEYS[i]);sum+=ms;
                text(values[i],current==null?"—":listened(ms));
            }
            total[0]=sum;text(totals,"Всего: "+(current==null?"—":listened(sum)));
            text(notice,current==null?"Проигрыватель отключён":sum==0?"Данных пока нет.":"Итоги на устройстве.");
            erase.setEnabled(current!=null&&sum>0);erase.setAlpha(erase.isEnabled()?1f:.5f);
        };
        updateRef[0]=update;collect.setOnCheckedChangeListener((btn,on)->{
            if(syncingStats[0])return;PlaybackService current=service;
            if(current!=null){current.setListeningStats(on);refresh();}else update.run();
        });
        update.run();pageRefresh(update);
    }
    private String listened(long ms){long sec=ms/1000;return sec<60?sec+" с":sec<3600?sec/60+" мин":sec/3600+" ч "+(sec/60)%60+" мин";}
    private void saveDialog(){
        if(service==null){toast("Дождись подключения проигрывателя");return;}
        PlaybackService.State s=service.snapshot();Bundle draft=new Bundle();
        draft.putString("encoded",MixPreset.encode(s.scene,s.baseLevels));draft.putString("name","");
        saveMixPage(draft);
    }
    private void saveMixPage(Bundle draft){
        if(MixPreset.parse(draft.getString("encoded"))==null)return;
        showPage("saveMix","Сохранить микс",draft,(content,state)->{
            add(content,tx("Сохраняются текущая сцена и базовые уровни 18 дорожек, не общая громкость, темп или таймеры.",16,color(R.color.sw_muted),false));gap(content,16);
            add(content,tx("Название микса",16,color(R.color.sw_on_surface),true));gap(content,6);
            EditText input=new EditText(this);input.setSingleLine(true);input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            input.setMinHeight(d(56));input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(48)});input.setHint("Например, дождь у окна");
            input.setContentDescription("Название микса");input.setText(state.getString("name",""));add(content,input);gap(content,12);
            input.addTextChangedListener(new android.text.TextWatcher(){
                public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                public void onTextChanged(CharSequence s,int start,int before,int count){state.putString("name",s.toString());}
                public void afterTextChanged(android.text.Editable e){}
            });
            Part save=wordButton("Сохранить микс",color(R.color.sw_primary),color(R.color.sw_on_accent),()->commitMixDraft(state,input));add(content,save);gap(content,8);
            add(content,wordButton("Отмена",color(R.color.sw_surface_high),color(R.color.sw_on_surface),this::closePage));
            Runnable update=()->collectionEnabled(save,service!=null);update.run();pageRefresh(update);
        });
    }
    private void commitMixDraft(Bundle draft,EditText input){
        if(service==null){toast("Проигрыватель ещё подключается");return;}
        String name=MixCollection.name(input.getText().toString()),value=draft.getString("encoded");
        if(name==null){input.setError("Введи название до 48 символов");return;}
        if(MixPreset.parse(value)==null){toast("Не удалось сохранить микс");return;}
        Map<String,?> all=mixes.getAll();
        if(all.containsKey(name)){
            Object expected=all.get(name);
            dialog("Заменить микс?").setMessage("Новые уровни заменят сохранённые в «"+name+"».")
                .setNegativeButton("Отмена",null).setPositiveButton("Заменить",(a,b)->{
                    if(service==null){toast("Проигрыватель ещё подключается");return;}
                    if(!MixCollection.unchanged(mixes.getAll(),name,expected)){toast("Микс изменился. Подтверди замену ещё раз.");return;}
                    saveMix(name,value);
                }).show();
        }else saveMix(name,value);
    }
    private void saveMix(String name,String val){
        mixes.edit().putString(name,val).apply();toast("Сохранено: "+name);closePage();
    }
    private void showSettings(){showPage("settings","Настройки",null,this::buildSettingsPage);}
    private void settingsHeading(LinearLayout form,String title){TextView h=tx(title,18,color(R.color.sw_on_surface),true);if(Build.VERSION.SDK_INT>=28)h.setAccessibilityHeading(true);add(form,h);gap(form,8);}
    private void buildSettingsPage(LinearLayout form,Bundle draft){
        settingsHeading(form,"Воспроизведение");
        LinearLayout output=box(color(R.color.sw_surface),20);add(form,output);
        Switch concurrent=styledSwitch("Совместное воспроизведение");concurrent.setText("Совместное воспроизведение");add(output,concurrent);
        add(output,tx("Можно слушать вместе с музыкой или видео. Во время звонков Android может приглушить звук. Отключение наушников всё равно ставит Stillwave на паузу.",14,color(R.color.sw_muted),false));
        gap(output,16);
        TextView masterLabel=tx("",16,color(R.color.sw_on_surface),true);add(output,masterLabel);
        MaterialSlider master=new MaterialSlider(this,color(R.color.sw_primary));master.setMax(100);
        master.setContentDescription("Общая громкость Stillwave");add(output,master);
        TextView masterHint=tx("",13,color(R.color.sw_muted),false);add(output,masterHint);gap(output,6);
        add(output,tx("Меняет только звук Stillwave, включая пробуждение. Не меняет системную громкость.",13,color(R.color.sw_muted),false));
        final class MasterControls implements SeekBar.OnSeekBarChangeListener,Runnable {
            boolean syncingControls,tracking,cancelled;PlaybackService dragService;
            @Override public void run(){
                PlaybackService current=service;PlaybackService.State state=current==null?null:current.snapshot();
                syncingControls=true;concurrent.setEnabled(state!=null);master.setEnabled(state!=null);
                if(state==null){
                    if(tracking&&dragService!=current)dragService=null;
                    master.setProgress(0);text(masterLabel,"Громкость Stillwave · —");
                    text(masterHint,"Проигрыватель отключён. Значение неизвестно.");masterHint.setTextColor(color(R.color.sw_muted));
                }else{
                    concurrent.setChecked(state.sharedAudio);
                    if(!tracking||dragService!=current)master.setProgress(Math.round(state.masterVolume*100));
                    updateMasterText(masterLabel,masterHint,Math.round(state.masterVolume*100));
                }
                syncingControls=false;
            }
            void apply(int progress){
                if(!master.isAttachedToWindow()||!master.isShown()||service==null){run();return;}
                requestMasterVolume(progress,this);
            }
            @Override public void onProgressChanged(SeekBar s,int progress,boolean user){
                if(!user||syncingControls)return;
                if(tracking){if(dragService==null||dragService!=service)return;if(progress!=0)apply(progress);}
                else apply(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar s){tracking=true;cancelled=false;dragService=service;}
            @Override public void onStopTrackingTouch(SeekBar s){
                boolean valid=!cancelled&&dragService!=null&&dragService==service;tracking=false;dragService=null;
                if(valid&&s.getProgress()==0)apply(0);else run();
            }
        }
        MasterControls controls=new MasterControls();master.setOnSeekBarChangeListener(controls);
        master.setOnTouchListener((v,event)->{if(event.getActionMasked()==MotionEvent.ACTION_CANCEL)controls.cancelled=true;return false;});
        concurrent.setOnCheckedChangeListener((v,on)->{
            if(controls.syncingControls)return;PlaybackService current=service;
            if(current!=null){current.setSharedAudio(on);PlaybackService.State state=current.snapshot();if(state.error!=null&&!state.error.isEmpty())toast(state.error);}
            controls.run();refresh();
        });
        gap(form,18);settingsHeading(form,"Вид микшера");LinearLayout mixer=box(color(R.color.sw_surface),20);add(form,mixer);
        RadioGroup choices=new RadioGroup(this);choices.setOrientation(RadioGroup.VERTICAL);
        RadioButton detailed=new RadioButton(this),balance=new RadioButton(this);
        RadioButton[] options={detailed,balance};String[] titles={"Подробный — все уровни отдельно","Баланс — двумерный регулятор"};
        for(int i=0;i<options.length;i++){RadioButton option=options[i];option.setId(View.generateViewId());option.setText(titles[i]);option.setTextColor(color(R.color.sw_on_surface));option.setTextSize(15);option.setMinHeight(d(48));choices.addView(option,new RadioGroup.LayoutParams(FULL,WR));}
        add(mixer,choices);choices.check(MixerPresentation.isPad(ui)?balance.getId():detailed.getId());
        choices.setOnCheckedChangeListener((g,id)->{
            boolean padMode=id==balance.getId();if(MixerPresentation.isPad(ui)==padMode)return;
            MixerPresentation.setPad(ui,padMode);
            if(tab==1){scrollPositions[tab]=scroll.getScrollY();build();}
        });
        gap(mixer,8);add(mixer,wordButton("Открыть микшер",color(R.color.sw_surface_high),color(R.color.sw_secondary),()->go(1)));
        gap(form,18);settingsHeading(form,"Приложение");LinearLayout app=box(color(R.color.sw_surface),20);add(form,app);
        SceneEntry stats=new SceneEntry("timer","Статистика прослушивания","Добровольно, без истории сеансов",this::statsDialog);add(app,stats);
        sceneDivider(app);add(app,new SceneEntry("info","О приложении","Stillwave Beta "+appVersion(),this::showAbout));
        Runnable update=()->{controls.run();stats.setEnabled(service!=null);stats.setAlpha(service==null?.5f:1f);};
        update.run();pageRefresh(update);
    }
    private void updateMasterText(TextView label,TextView hint,int progress){
        text(label,"Громкость Stillwave · "+progress+"%");
        text(hint,progress==0?"Внимание: при 0% не будет слышно и будильник Stillwave.":"");
        hint.setTextColor(color(progress==0?R.color.sw_primary:R.color.sw_muted));
    }
    private String appVersion(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(android.content.pm.PackageManager.NameNotFoundException ignored){return "—";}}
    private void showAbout(){showPage("about","О приложении",null,(form,draft)->{
        LinearLayout info=box(color(R.color.sw_surface),20);add(form,info);
        LinearLayout brand=row();brand.addView(new Glyph(this,"brand",color(R.color.sw_primary)),lp(28,28));gap(brand,8);weight(brand,tx("Stillwave",24,color(R.color.sw_on_surface),true),WR);add(info,brand);
        gap(info,8);add(info,tx("Версия "+appVersion()+" Beta · DOMC",15,color(R.color.sw_muted),false));gap(info,12);
        add(info,tx("Независимая студия фоновых звуков. Все записи и сохранённые миксы находятся на устройстве, без аккаунта и сети.",15,color(R.color.sw_on_surface),false));
        gap(info,12);add(info,tx("Адаптация баланса учитывает местное время. Датчик шага используется только с разрешения, без записи маршрута. Микрофон и геолокация не нужны. Регулируй громкость комфортно. Stillwave не является медицинским устройством.",15,color(R.color.sw_on_surface),false));
        gap(form,14);LinearLayout attribution=box(color(R.color.sw_surface),20);add(form,attribution);add(attribution,new SceneEntry("info","Источники звуков","Авторство и лицензии",this::credits));
    });}
    private void credits(){showPage("credits","Источники звуков",null,(form,draft)->{
        String s="Информация о происхождении записей не найдена.";int id=getResources().getIdentifier("sound_credits","raw",getPackageName());
        if(id!=0)try(BufferedReader br=new BufferedReader(new InputStreamReader(getResources().openRawResource(id),"UTF-8"))){StringBuilder b=new StringBuilder();String line;while((line=br.readLine())!=null)b.append(line).append('\n');s=b.toString().trim();}catch(IOException ignored){}
        LinearLayout info=box(color(R.color.sw_surface),20);TextView v=tx(s,14,color(R.color.sw_on_surface),false);v.setTextIsSelectable(true);add(info,v);add(form,info);
    });}
}
