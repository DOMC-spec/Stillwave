package io.domc.stillwave;

/** Validation and permission receipt matching for the unsaved Auto editor. */
final class AutoEditorDraft {
    private AutoEditorDraft(){}
    static int minute(String clock){
        if(clock==null||!clock.matches("[0-9]{2}:[0-9]{2}"))return -1;
        int hours=Integer.parseInt(clock.substring(0,2)),minutes=Integer.parseInt(clock.substring(3));
        return hours<24&&minutes<60?hours*60+minutes:-1;
    }
    static boolean valid(String bedtime,String wake){int bed=minute(bedtime),rise=minute(wake);return bed>=0&&rise>=0&&bed!=rise;}
    static boolean acceptGrant(String pending,String editor,boolean autoEnabled,boolean granted){
        return pending!=null&&pending.equals(editor)&&autoEnabled&&granted;
    }
}
