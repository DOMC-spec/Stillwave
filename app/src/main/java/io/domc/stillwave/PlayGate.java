package io.domc.stillwave;

/** Distinguishes explicit in-process Play requests from stale or redelivered service intents. */
final class PlayGate {
    private long serial,current;
    private int outstanding;
    long request(){if(current!=0)return 0;current=++serial;outstanding++;return current;}
    void invalidate(){current=0;}
    void failed(long id){deliver(id);}
    boolean deliver(long id){
        if(outstanding>0)outstanding--;
        if(id<=0||id!=current)return false;
        current=0;return true;
    }
    boolean pending(){return current!=0;}
    boolean inFlight(){return outstanding!=0;}
}
