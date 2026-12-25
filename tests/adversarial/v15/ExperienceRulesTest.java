package io.domc.stillwave;

/** Test seams: local civil-time recommendation and elapsed-playback program, without Android. */
public final class ExperienceRulesTest {
    static void check(boolean yes,String description){if(!yes)throw new AssertionError(description);}
    static void near(float v,float target){check(Math.abs(v-target)<.0001f,v+" vs "+target);}
    static AutoGuide.Choice choice(int minute,int bed,int wake,boolean dim,boolean moving){
        return AutoGuide.choose(minute,bed,wake,dim,moving,false);
    }
    static void localSchedule(){
        check(choice(60,1380,420,false,true).scene.equals("sleep"),"overnight window outranks steps");
        check(choice(1350,1380,420,false,true).scene.equals("relax"),"before bedtime outranks steps");
        check(choice(720,1380,420,false,false).scene.equals("focus"),"daytime");
        check(choice(720,1380,420,false,true).scene.equals("walk"),"voluntary step evidence");
        check(choice(720,1380,420,true,false).scene.equals("relax"),"stable low light");
        check(choice(600,540,990,false,true).scene.equals("sleep"),"day sleeper's schedule");
        check(AutoGuide.choose(421,1380,420,false,true,true).scene.equals("sleep"),"no automatic morning wake");
        check(!AutoGuide.validSchedule(360,360)&&!AutoGuide.validSchedule(-1,720),"invalid schedule");
    }
    static void programs(){
        check(ScenarioPlan.values().length==7,"seven playable scenarios");
        for(ScenarioPlan plan:ScenarioPlan.values()){
            ScenarioTimeline time=new ScenarioTimeline();
            time.start(plan,1,100,false);
            check(time.remaining(70100)==60000,"armed countdown ran before play");
            time.resume(70100);check(time.phase(70100).equals("Начало"),"entry phase");
            float entry=time.gain(70100),middle=time.gain(100100);
            check(Math.abs(time.scorePresence(70100)-time.scorePresence(100100))>.1f,"foreground melody never changed relative to the background");
            check(Math.abs(middle-entry)>.035f&&time.phase(100100).equals("Основная часть"),"middle did not develop");
            time.pause(100100);check(time.remaining(1090100)==30000,"paused time counted");
            time.resume(1090100);check(time.phase(1119800).equals("Завершение")&&time.gain(1119800)<.1f,"smooth ending");
            near(time.gain(1120100),0);check(time.expired(1120100),"timer did not expire");
        }
        ScenarioTimeline t=new ScenarioTimeline();t.start(ScenarioPlan.DEEP_WORK,1,0,true);
        near(t.gain(0),1);float g=t.gain(59999);t.cancel(59999,true);near(t.gain(59999),g);
        near(t.gain(63999),1);check(t.plan()==null&&!t.expired(99999),"cancel left active end");
    }
    public static void main(String[] args){localSchedule();programs();System.out.println("PASS: auto civil time, privacy fallback, sleep priority and night hold");}
}
