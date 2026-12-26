package io.domc.stillwave;

/** Public presentation seam: snapshot data is mapped to visible timer labels and allowed actions. */
final class SessionTimerPresentationTest {
    private static SessionTimerPresentation view(boolean connected, boolean playing, boolean loading,
                boolean night, boolean settling, boolean waking, boolean dawn, long sleep,
                boolean pomo, String phase, long phaseLeft, String scenario, String scenarioPhase,
                long scenarioLeft, long wakeLeft) {
        return SessionTimerPresentation.from(connected, playing, loading, night, settling, waking, dawn,
                sleep, pomo, phase, phaseLeft, scenario, scenarioPhase, scenarioLeft, wakeLeft);
    }
    private static void eq(Object actual,Object expected){if(!expected.equals(actual))
        throw new AssertionError("Expected "+expected+" but got "+actual);}
    public static void main(String[] args) {
        SessionTimerPresentation v=view(false,false,false,false,false,false,false,0,false,"off",0,null,null,0,0);
        eq(v.title,"Состояние сессии неизвестно");eq(v.canClear(),false);
        v=view(true,false,false,false,false,false,false,0,false,"off",0,null,null,0,0);
        eq(v.title,"Без таймера");eq(v.canClear(),false);
        v=view(true,false,false,false,false,false,false,60_001,false,"off",0,null,null,0,0);
        eq(v.countdown,"01:01");eq(v.status,"На паузе");eq(v.canClear(),true);
        v=view(true,true,false,false,false,false,false,7_342_999,false,"off",0,null,null,0,0);
        eq(v.countdown,"2:02:23");eq(v.status,"Отсчёт идёт");
        v=view(true,true,false,false,false,false,false,0,true,"break",301_000,null,null,0,0);
        eq(v.title,"Pomodoro: Отдых");eq(v.countdown,"05:01");
        v=view(true,false,true,false,false,false,false,0,false,"off",0,"Чтение","Вход",1_800_000,0);
        eq(v.title,"Чтение");eq(v.countdown,"30:00");eq(v.status,"Подготовка звука");eq(v.phase,"Вход");
        v=view(true,true,false,true,true,false,false,28_800_000,false,"off",0,null,null,0,0);
        eq(v.title,"Подготовка ко сну");eq(v.countdown,"8:00:00");eq(v.clearLabel(),"Выключить ночной фон");
        v=view(true,true,false,false,false,true,true,0,false,"off",0,null,null,0,240_000);
        eq(v.title,"Рассвет");eq(v.phase,"До сигнала");eq(v.canClear(),false);
        v=view(true,false,false,false,false,true,false,0,false,"off",0,null,null,0,600_000);
        eq(v.title,"Пробуждение");eq(v.status,"На паузе");eq(v.canClear(),false);
        eq(SessionTimerPresentation.duration(-1),"00:00");
        eq(SessionTimerPresentation.duration(3_599_001),"1:00:00");
        System.out.println("PASS: unknown/empty and exclusive session kinds, countdown, freeze labels, night and wake actions");
    }
}
