package io.domc.stillwave;

public final class TransportPresentationTest {
    private static void same(Object want,Object got){
        if(!want.equals(got))throw new AssertionError(want+" != "+got);
    }
    private static TransportPresentation render(boolean connected,boolean playing,boolean loading,boolean engaged,boolean waking,boolean dawning,boolean muted,String timer,String error){
        return TransportPresentation.from(connected,playing,loading,engaged,waking,dawning,muted,"Фокус",timer,error);
    }
    public static void main(String[] args){
        TransportPresentation unknown=render(false,false,false,false,false,false,false,"Таймер сна · 1:00","stale");
        same("Подключение…",unknown.title);same("Проигрыватель ещё подключается",unknown.status);same("",unknown.error);same(false,unknown.enabled);same(false,unknown.retry);
        TransportPresentation loading=render(true,false,true,true,false,false,false,"Без таймера","");
        same("Отмена",loading.action);same("Отменить подготовку",loading.accessibleAction);same("Подготовка звука",loading.status);same(true,loading.enabled);
        same("Остановлено",render(true,false,false,false,false,false,false,"Без таймера","").status);
        same("Пауза · Таймер сна · 1:00",render(true,false,false,true,false,false,false,"Таймер сна · 1:00","").status);
        TransportPresentation dawn=render(true,true,false,true,true,true,true,"Рассвет · до сигнала 0:40","");
        same("Рассвет",dawn.title);same("Играет · Рассвет · до сигнала 0:40 · Общая громкость 0%",dawn.status);
        same("Пробуждение",render(true,true,false,true,true,false,false,"Без таймера","").title);
        same("Пауза",dawn.action);same("Поставить на паузу",dawn.accessibleAction);
        TransportPresentation error=render(true,false,false,false,false,false,false,"Без таймера","Ошибка");
        same(true,error.retry);same("Ошибка",error.error);
        same(false,render(true,true,false,true,false,false,false,"Без таймера","Ошибка").retry);
        same(false,render(true,false,true,true,false,false,false,"Без таймера","Ошибка").retry);
        same(TransportPresentation.Command.DISABLED,unknown.command);
        same(TransportPresentation.Command.CANCEL,loading.command);
        same(TransportPresentation.Command.PAUSE,dawn.command);
        same(TransportPresentation.Command.PLAY,error.command);
        same(false,TransportPresentation.Command.PAUSE.matches(true,false,false));
        same(false,TransportPresentation.Command.CANCEL.matches(true,true,false));
        same(false,TransportPresentation.Command.PLAY.matches(true,false,true));
        same(false,TransportPresentation.Command.PLAY.matches(false,false,false));
        same(true,TransportPresentation.Command.PAUSE.matches(true,true,false));
        same(true,TransportPresentation.Command.CANCEL.matches(true,false,true));
        same(true,TransportPresentation.Command.PLAY.matches(true,false,false));
        System.out.println("TransportPresentation: 31 assertions passed");
    }
}
