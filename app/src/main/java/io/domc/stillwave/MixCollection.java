package io.domc.stillwave;

import java.util.*;

/** Collection-name and stale-entry checks, without changing the existing preference format. */
final class MixCollection {
    private MixCollection(){}
    static String name(String raw){
        if(raw==null)return null;
        String normalized=raw.trim();
        return normalized.isEmpty()||normalized.length()>48?null:normalized;
    }
    static List<String> names(Map<String,?> entries){
        List<String> names=new ArrayList<>(entries.keySet());
        names.sort(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder()));
        return names;
    }
    static boolean unchanged(Map<String,?> entries,String name,Object expected){
        return entries.containsKey(name)&&Objects.equals(entries.get(name),expected);
    }
}
