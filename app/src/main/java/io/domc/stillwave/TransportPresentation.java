package io.domc.stillwave;

/** A passive presentation of the current service snapshot, never a playback command. */
final class TransportPresentation {
    enum Command {
        DISABLED, PLAY, PAUSE, CANCEL;
        static Command from(boolean connected,boolean playing,boolean loading){
            return !connected?DISABLED:loading?CANCEL:playing?PAUSE:PLAY;
        }
        boolean matches(boolean connected,boolean playing,boolean loading){
            return this!=DISABLED&&this==from(connected,playing,loading);
        }
    }
    final Command command;
    final String title,status,action,accessibleAction,error;
    final boolean enabled,retry;
    private TransportPresentation(String title,String status,String action,String accessibleAction,String error,boolean enabled,boolean retry,Command command){
        this.title=title;this.status=status;this.action=action;this.accessibleAction=accessibleAction;
        this.error=error;this.enabled=enabled;this.retry=retry;this.command=command;
    }
    static TransportPresentation from(boolean connected,boolean playing,boolean loading,boolean engaged,
                                      boolean waking,boolean dawning,boolean muted,String scene,String timer,String error){
        if(!connected)return new TransportPresentation("Подключение…","Проигрыватель ещё подключается","Слушать","Слушать","",false,false,Command.DISABLED);
        String title=waking?(dawning?"Рассвет":"Пробуждение"):scene;
        String status=loading?"Подготовка звука":playing?"Играет":engaged?"Пауза":"Остановлено";
        if(timer!=null&&!timer.isEmpty()&&!"Без таймера".equals(timer))status+=" · "+timer;
        if(muted)status+=" · Общая громкость 0%";
        String actual=error==null?"":error;
        return new TransportPresentation(title,status,loading?"Отмена":playing?"Пауза":"Слушать",
                loading?"Отменить подготовку":playing?"Поставить на паузу":"Слушать",actual,true,
                !actual.isEmpty()&&!playing&&!loading,Command.from(connected,playing,loading));
    }
}
