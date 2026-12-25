package io.domc.stillwave;

/** Stateless local recommendation. Day/night are relative to the person's own schedule,
 * including shift workers. A night session never turns into a morning alarm. */
final class AutoGuide {
    enum Choice {
        SLEEP("sleep","Сейчас твоё время сна. Спокойный фон без ритма.",0),
        NIGHT_HOLD("sleep","Ночная сессия продолжается без подъёма. Смени сцену, когда захочешь.",0),
        WIND_DOWN("relax","Скоро время сна. Мягкий фон без пульса.",0),
        STEPS("walk","Датчик заметил ходьбу. Пульс следует за темпом шагов.",.58f),
        DIM("relax","Вокруг устойчиво темно. Выбран более спокойный фон.",0),
        MORNING("nature","Начало твоего дня. Звучит природный фон без ритма.",0),
        DAY("focus","Дневные часы по твоему расписанию. Ровный фон для занятий.",.22f),
        EVENING("relax","Конец твоего дня. Ритм уступил место спокойному фону.",0);
        final String scene,reason;final float rhythm;
        Choice(String scene,String reason,float rhythm){this.scene=scene;this.reason=reason;this.rhythm=rhythm;}
    }
    private static int since(int minute,int start){return (minute-start+1440)%1440;}
    static boolean validSchedule(int bed,int wake){
        return bed>=0&&bed<1440&&wake>=0&&wake<1440&&bed!=wake;
    }
    static Choice choose(int minute,int bed,int wake,boolean dim,boolean moving,boolean nightHold){
        if(!validSchedule(bed,wake))throw new IllegalArgumentException("Invalid sleep window");
        int awakeMinutes=since(bed,wake),sinceWake=since(minute,wake);
        if(sinceWake>=awakeMinutes)return Choice.SLEEP;
        if(nightHold)return Choice.NIGHT_HOLD;
        int left=awakeMinutes-sinceWake;
        if(left<=Math.min(60,awakeMinutes/4))return Choice.WIND_DOWN;
        if(moving)return Choice.STEPS;
        if(dim)return Choice.DIM;
        if(sinceWake<Math.min(60,awakeMinutes/6))return Choice.MORNING;
        if(left<=Math.min(180,awakeMinutes/3))return Choice.EVENING;
        return Choice.DAY;
    }
}
