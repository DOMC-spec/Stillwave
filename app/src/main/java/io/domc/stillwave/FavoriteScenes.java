package io.domc.stillwave;

import java.util.*;

/** Only canonical manual scenes can be bookmarked; tolerate unknown/future preference values. */
final class FavoriteScenes {
    private static final List<String> SCENES=Arrays.asList("focus","relax","sleep","nature","walk");
    private final Set<String> saved=new HashSet<>();
    FavoriteScenes(Object value){
        if(value instanceof Collection<?>)for(Object o:(Collection<?>)value)if(SCENES.contains(o))saved.add((String)o);
    }
    boolean contains(String id){return saved.contains(id);}
    void toggle(String id){if(SCENES.contains(id)&&!saved.remove(id))saved.add(id);}
    List<String> list(){List<String> ids=new ArrayList<>(SCENES);ids.retainAll(saved);return ids;}
}
