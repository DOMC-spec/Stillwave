package io.domc.stillwave;

/** Presentation of three independent layer levels, rounded only at the UI boundary. */
final class BalanceAxes {
    private float white, ocean, melody;
    int white(){return percent(white);}
    int ocean(){return percent(ocean);}
    int y(){return percent(melody);}

    /** If both are muted, display the neutral midpoint without introducing new sound. */
    int x(){
        float total = white + ocean;
        return total==0f ? 50 : Math.round(100f * ocean / total);
    }
    void sync(float white, float ocean, float melody){
        this.white=level(white); this.ocean=level(ocean); this.melody=level(melody);
    }
    boolean moveX(int percent){
        int next=clamp(percent);
        if(next==x() && !(next==0&&ocean>0f) && !(next==100&&white>0f))return false;
        white=(100-next)/100f; ocean=next/100f; return true;
    }
    boolean moveY(int percent){
        int next=clamp(percent);
        if(next==y() && !(next==0&&melody>0f) && !(next==100&&melody<1f))return false;
        melody=next/100f; return true;
    }
    private static float level(float value){return Float.isNaN(value)||Float.isInfinite(value)?0f:Math.max(0f,Math.min(1f,value));}
    private static int percent(float value){return Math.round(value*100);}
    private static int clamp(int percent){return Math.max(0,Math.min(100,percent));}
}
