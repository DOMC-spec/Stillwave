package io.domc.stillwave;

/** Read-only projection of independent user-space gains. Pad coordinates are not percentages of the layers. */
final class BalanceAxes {
    static final int WHITE=0,OCEAN=1,SLEEP=2,WAKE=3;
    private final float[] levels=new float[4];
    int white(){return percent(WHITE);}
    int ocean(){return percent(OCEAN);}
    int sleep(){return percent(SLEEP);}
    int wake(){return percent(WAKE);}
    int percent(int layer){return Math.round(100f*levels[layer]);}
    String value(int layer){
        int p=percent(layer);
        if(p==0&&levels[layer]>0f)return "<1%";
        if(p==100&&levels[layer]<1f)return ">99%";
        return p+"%";
    }
    int x(){
        float total=levels[WHITE]+levels[OCEAN];
        return total==0f?50:Math.round(100f*levels[OCEAN]/total);
    }
    int y(){return Math.max(sleep(),wake());}
    void sync(float white,float ocean,float sleep,float wake){
        levels[WHITE]=level(white);levels[OCEAN]=level(ocean);
        levels[SLEEP]=level(sleep);levels[WAKE]=level(wake);
    }
    boolean wouldMoveX(int p){
        return p!=x()||(p==0&&levels[OCEAN]>0f)||(p==100&&levels[WHITE]>0f);
    }
    boolean wouldMoveY(int p){
        float top=Math.max(levels[SLEEP],levels[WAKE]);
        return p!=y()||(p==0&&top>0f)||(p==100&&top<1f);
    }
    boolean wouldSet(int layer,int p){return levels[layer]!=p/100f;}
    private static float level(float v){return Float.isNaN(v)||Float.isInfinite(v)?0f:Math.max(0f,Math.min(1f,v));}
}
