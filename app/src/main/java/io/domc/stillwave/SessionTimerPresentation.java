package io.domc.stillwave;

import java.util.Locale;

/** Visible session timing derived exclusively from an observed service snapshot, never a UI clock. */
final class SessionTimerPresentation {
    enum Kind { UNKNOWN, NONE, SLEEP, POMODORO, SCENARIO, NIGHT, WAKE }
    final Kind kind;
    final String title, countdown, status, phase;

    private SessionTimerPresentation(Kind kind, String title, String countdown, String status, String phase) {
        this.kind=kind;this.title=title;this.countdown=countdown;this.status=status;this.phase=phase;
    }
    static SessionTimerPresentation from(boolean connected, boolean playing, boolean loading,
                boolean night, boolean settling, boolean waking, boolean dawn, long sleep,
                boolean pomo, String pomoPhase, long phaseLeft, String scenario, String scenarioPhase,
                long scenarioLeft, long wakeLeft) {
        if(!connected)return new SessionTimerPresentation(Kind.UNKNOWN,"Состояние сессии неизвестно","","","");
        String status=playing?"Отсчёт идёт":loading?"Подготовка звука":"На паузе";
        if(waking)return new SessionTimerPresentation(Kind.WAKE,dawn?"Рассвет":"Пробуждение",duration(wakeLeft),status,dawn?"До сигнала":"До тишины");
        if(night)return new SessionTimerPresentation(Kind.NIGHT,settling?"Подготовка ко сну":"Ночной фон",duration(sleep),status,"До рассвета");
        if(scenario!=null)return new SessionTimerPresentation(Kind.SCENARIO,scenario,duration(scenarioLeft),status,scenarioPhase==null?"":scenarioPhase);
        if(pomo)return new SessionTimerPresentation(Kind.POMODORO,"Pomodoro: "+("break".equals(pomoPhase)?"Отдых":"Работа"),duration(phaseLeft),status,"");
        if(sleep>0)return new SessionTimerPresentation(Kind.SLEEP,"Таймер сна",duration(sleep),status,"");
        return new SessionTimerPresentation(Kind.NONE,"Без таймера","","","");
    }
    boolean canClear(){return kind==Kind.SLEEP||kind==Kind.POMODORO||kind==Kind.SCENARIO||kind==Kind.NIGHT;}
    String clearLabel(){return kind==Kind.NIGHT?"Выключить ночной фон":"Снять таймер сессии";}
    boolean hasCountdown(){return !countdown.isEmpty();}
    String summary(){
        return hasCountdown()?title+" · "+(phase.isEmpty()?"":phase+" ")+countdown+("Отсчёт идёт".equals(status)?"":" · "+status):title;
    }
    static String duration(long ms) {
        long positive=Math.max(0,ms),s=positive/1000+(positive%1000==0?0:1);
        return s<3600?String.format(Locale.ROOT,"%02d:%02d",s/60,s%60):
                String.format(Locale.ROOT,"%d:%02d:%02d",s/3600,(s/60)%60,s%60);
    }
}
