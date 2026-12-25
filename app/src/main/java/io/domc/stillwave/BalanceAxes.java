package io.domc.stillwave;

/** Presentation of three independent layer levels, rounded only at the UI boundary. */
final class BalanceAxes {
    private int white, ocean, melody;
    int white(){return white;}
    int ocean(){return ocean;}
    int y(){return melody;}

    /** If both are muted, display the neutral midpoint without introducing new sound. */
    int x(){
        int total = white + ocean;
        return total==0 ? 50 : Math.round(100f * ocean / total);
    }
    void sync(float white, float ocean, float melody){
        this.white=percent(white); this.ocean=percent(ocean); this.melody=percent(melody);
    }
    boolean moveX(int percent){
        int next=clamp(percent);
        if(next==x())return false;
        white=100-next; ocean=next; return true;
    }
    boolean moveY(int percent){
        int next=clamp(percent);
        if(next==melody)return false;
        melody=next; return true;
    }
    private static int percent(float value){
        return Float.isNaN(value)||Float.isInfinite(value)?0:Math.round(Math.max(0,Math.min(1,value))*100);
    }
    private static int clamp(int percent){return Math.max(0,Math.min(100,percent));}
}
