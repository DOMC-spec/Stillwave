package io.domc.stillwave;

import android.content.Intent;
import android.os.SystemClock;
import java.time.LocalTime;

public final class ExperienceServiceTest {
    static void ok(boolean v,String m){if(!v)throw new AssertionError(m);}
    static void near(float v,float target){ServiceHost.near(v,target,"scenario gain");}
    static void programs()throws Exception{
        PlaybackService s=new PlaybackService();s.onCreate();s.setMasterVolume(.8f);
        s.setSleepTimer(30);s.setLevel(0,0);
        s.setScenario(ScenarioPlan.READING,1);
        ok(s.snapshot().scenario==ScenarioPlan.READING&&s.snapshot().sleepRemainingMs==0&&s.snapshot().levels[0]==0,"replace sleep timer or manual fader");
        ServiceHost.advance(s,180_000);ok(!s.snapshot().loading&&!s.snapshot().playing&&s.snapshot().scenarioRemainingMs==60000&&s.queued==null,"arming played");
        ServiceHost.play(s);float intro=MixerEngine.instance.musicTarget;ServiceHost.advance(s,30_000);
        ok(MixerEngine.instance.musicTarget>intro+.04f,"melody did not grow relative to rain/creek");
        ok(s.snapshot().scenarioRemainingMs==30000&&s.snapshot().scenarioPhase.equals("Основная часть"),"wrong elapsed stage");
        near(MixerEngine.instance.master,.8f*.83f);
        s.setLevel(6,.43f);s.pause();ServiceHost.advance(s,100_000);ok(s.snapshot().scenarioRemainingMs==30000,"paused deadline");
        ServiceHost.play(s);ServiceHost.advance(s,29800);
        ok(MixerEngine.instance.master<.01f,"audible near session end");near(MixerEngine.instance.musicTarget,.43f);
        ServiceHost.advance(s,500);ok(!s.snapshot().playing&&s.snapshot().scenario==null&&!s.snapshot().waking,"power off at end");
        s.setScenario(ScenarioPlan.MEDITATION,12);s.setScenario(ScenarioPlan.RELAX,0);
        ok(s.snapshot().scenario==ScenarioPlan.MEDITATION,"invalid duration destroyed session");
        s.setPomodoro(25,5);ok(s.snapshot().pomodoro&&s.snapshot().scenario==null,"pomo did not replace");
        s.setScenario(ScenarioPlan.PROGRAMMING,2);ok(!s.snapshot().pomodoro&&s.snapshot().scenario!=null,"scenario left pomo");
        ServiceHost.play(s);s.cancelScenario();ok(s.snapshot().playing&&s.snapshot().scenario==null,"cancel stopped transport");
        s.setScenario(ScenarioPlan.POWER_NAP,2);
        s.onStartCommand(WakeFixtures.finalWith(s,new Intent(s,PlaybackService.class).setAction(PlaybackService.ACTION_WAKE)
                .putExtra(PlaybackService.EXTRA_WAKE_SCENE,"nature").putExtra(PlaybackService.EXTRA_WAKE_MUSIC,.35f)),0,7);
        MixerEngine.instance.prepare();s.setScenario(ScenarioPlan.WIND_DOWN,1);s.setSleepTimer(22);s.setPomodoro(1,1);
        ok(s.snapshot().waking&&s.snapshot().playing&&s.snapshot().scenario==null
            &&!s.snapshot().pomodoro&&s.snapshot().sleepRemainingMs==0,"alarm/timers collided");
        s.stopPlayback();s.onDestroy();
    }
    static void auto()throws Exception{
        PlaybackService s=new PlaybackService();s.onCreate();
        int minute=LocalTime.now().toSecondOfDay()/60;
        int wake=(minute+1440-290)%1440,bed=(minute+420)%1440;
        s.setAutoSchedule(bed,wake);s.setSmartAuto(true);s.setAutoLight(true);
        ok(s.snapshot().smartAuto&&s.snapshot().scene.equals("focus")&&!s.snapshot().autoReason.isEmpty()&&s.sensors.lightListener==null&&s.queued==null,"idle auto/light");
        ok(!s.setAutoMovement(true),"no permission but motion enabled");
        s.motionPermission=0;ok(s.setAutoMovement(true),"explicit opt-in failed");
        s.setLevel(6,0);ServiceHost.play(s);
        ok(s.sensors.lightListener!=null&&s.sensors.listener!=null,"sensors missing after play");
        s.sensors.lux(3);ServiceHost.advance(s,21_000);
        ok(s.snapshot().scene.equals("relax")&&s.snapshot().levels[6]==0,"light recommendation/manual zero");
        for(int i=0;i<8;i++){SystemClock.time+=500;s.sensors.emit(SystemClock.time);ServiceHost.advance(s,0);}
        ServiceHost.advance(s,1000);ok(s.snapshot().scene.equals("walk")&&s.snapshot().levels[6]==0,"steps didn't select walk");
        s.pause();ok(s.sensors.listener==null&&s.sensors.lightListener==null&&!s.snapshot().playing,"sensors while paused");
        s.setAutoSchedule((minute+1440-20)%1440,(minute+200)%1440);ServiceHost.play(s);
        ok(s.snapshot().scene.equals("sleep")&&s.sensors.listener==null&&s.sensors.lightListener==null,"sleep sensors enabled");
        s.selectScene("sleep");ok(!s.snapshot().smartAuto,"explicit same scene ignored");
        s.setSmartAuto(true);s.setScenario(ScenarioPlan.READING,3);ServiceHost.advance(s,1000);
        ok(s.snapshot().scene.equals("focus")&&s.snapshot().autoReason.contains("сценари"),"auto overwrote scenario");
        s.selectScene("focus");ok(!s.snapshot().smartAuto&&s.snapshot().scenario==null,"manual didn't exit");
        s.onDestroy();
        s=new PlaybackService();s.onCreate();ok(!s.snapshot().smartAuto&&!s.snapshot().playing&&s.snapshot().bedtimeMinute==(minute+1440-20)%1440,"settings not persisted");s.onDestroy();
    }
    public static void main(String[] args)throws Exception{programs();auto();System.out.println("PASS: real service running Auto/scenarios: phases and envelopes, opt-ins and release, timer/transport/wake precedence");}
}
