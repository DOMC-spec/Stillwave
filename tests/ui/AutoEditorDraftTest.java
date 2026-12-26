package io.domc.stillwave;
public final class AutoEditorDraftTest {
    private static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        check(AutoEditorDraft.minute("00:00")==0);
        check(AutoEditorDraft.minute("23:59")==1439);
        for(String bad:new String[]{"24:00","12:60","7:05","1200",""," 07:05","-1:00","ab:cd"})check(AutoEditorDraft.minute(bad)==-1);
        check(!AutoEditorDraft.valid("07:30","07:30"));
        check(AutoEditorDraft.valid("23:00","07:00"));
        check(!AutoEditorDraft.valid("23:00","24:00"));
        check(AutoEditorDraft.acceptGrant("42","42",true,true));
        check(!AutoEditorDraft.acceptGrant("42","43",true,true));
        check(!AutoEditorDraft.acceptGrant("42","42",false,true));
        check(!AutoEditorDraft.acceptGrant("42","42",true,false));
        check(!AutoEditorDraft.acceptGrant(null,null,true,true));
        System.out.println("Auto draft tests passed");
    }
}
