package io.domc.stillwave;

/** Presentation only: the catalog order and user/audio levels never change on filtering. */
final class MixerSections {
    static final String[] NAMES={"Генераторы музыки","Записи музыки","Вода и погода","Лес и камин","Цветные шумы"};
    private static final int ALL=(1<<NAMES.length)-1;
    boolean activeOnly=true;
    int allOpen,activeOpen=ALL;
    static int group(String key){
        switch(key){
            case "sleep_music":case "wake_music":return 0;
            case "recorded_sleep":case "recorded_relax":case "sleep_recording":case "wake_recording":return 1;
            case "rain":case "ocean":case "wind":case "storm":case "creek":case "window_rain":return 2;
            case "forest":case "night_forest":case "fireplace":return 3;
            case "white_noise":case "pink_noise":case "brown_noise":return 4;
            default:throw new IllegalArgumentException("Uncategorized layer: "+key);
        }
    }
    void restore(int all,int selected,boolean only){allOpen=all&ALL;activeOpen=selected&ALL;activeOnly=only;}
    boolean expanded(int i){return ((activeOnly?activeOpen:allOpen)&(1<<i))!=0;}
    void toggle(int i){if(activeOnly)activeOpen^=1<<i;else allOpen^=1<<i;}
    boolean include(float level,boolean tracking){return include(level,tracking,true);}
    boolean include(float level,boolean tracking,boolean known){return !activeOnly||!known||level>0||tracking;}
    static String levelLabel(boolean connected,boolean available,float level){
        if(!available)return "Нет файла";
        if(!connected)return "—";
        int percent=Math.max(0,Math.min(100,Math.round(level*100)));
        return percent==0&&level>0?"<1%":percent+"%";
    }
}
