package io.domc.stillwave;
import java.util.*;

public final class MixCollectionTest {
    private static void require(boolean value,String label){if(!value)throw new AssertionError(label);}
    public static void main(String[] args){
        require("Дождь".equals(MixCollection.name("  Дождь  ")),"trim");
        require(MixCollection.name("   ")==null,"blank");
        require(MixCollection.name(String.join("",Collections.nCopies(48,"a")))!=null,"48");
        require(MixCollection.name(String.join("",Collections.nCopies(49,"a")))==null,"49");
        Map<String,Object> entries=new HashMap<>();
        entries.put("Дождь","value");entries.put("bad",2);entries.put("legacy","1|sleep|10,20,0,0,0,0");
        require(MixCollection.names(entries).size()==3,"corrupt selectable in management");
        require(MixCollection.unchanged(entries,"bad",2),"corrupt deletable");
        require(!MixCollection.unchanged(entries,"bad","2"),"wrong type stale");
        entries.remove("bad");require(!MixCollection.unchanged(entries,"bad",2),"removed stale");
        entries.put("bad","new");require(!MixCollection.unchanged(entries,"bad",2),"replaced stale");
        System.out.println("Mix collection checks passed");
    }
}
