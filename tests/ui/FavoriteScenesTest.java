package io.domc.stillwave;
import java.util.*;
public final class FavoriteScenesTest {
    static void same(Object a,Object b){if(!Objects.equals(a,b))throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        FavoriteScenes f=new FavoriteScenes(Arrays.asList("sleep","bogus","sleep",7,null,"walk","focus"));
        same(Arrays.asList("focus","sleep","walk"),f.list());
        f.toggle("wake");f.toggle("sleep");f.toggle("relax");
        same(Arrays.asList("focus","relax","walk"),f.list());
        same(Collections.emptyList(),new FavoriteScenes("focus,walk").list());
        same(Collections.emptyList(),new FavoriteScenes(null).list());
        same(f.list(),new FavoriteScenes(new HashSet<>(f.list())).list());
        System.out.println("FavoriteScenes: canonical order, toggle, corrupt preference, roundtrip OK");
    }
}
