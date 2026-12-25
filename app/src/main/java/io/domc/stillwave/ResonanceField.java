package io.domc.stillwave;

/** The owner's asymmetric reference in its original 540 x 960 drawing coordinates.
 * This module produces the actual painted contours. It has no Android or audio dependency. */
final class ResonanceField {
    private static final float REF_W=540,REF_H=960;
    private static final int COUNT=11,POINTS=100;
    // x, y, radius, profile, ink index
    private static final int[][] FORMS={
        {169,247,62,0,0},{347,208,19,4,2},{423,301,43,3,4},{88,367,28,2,1},
        {270,390,69,2,1},{444,430,18,0,0},{148,535,42,3,5},{354,562,58,0,0},
        {83,633,18,4,2},{243,651,27,1,3},{450,665,18,2,1}
    };
    private static final double TAU=2*Math.PI;
    private static final double[] COS=new double[POINTS],SIN=COS.clone();
    private static final double[][] PETALS=new double[7][POINTS];
    static {
        for(int j=0;j<POINTS;j++){
            double a=TAU*j/POINTS;COS[j]=Math.cos(a);SIN[j]=Math.sin(a);
            for(int n=3;n<=6;n++)PETALS[n][j]=Math.cos(n*a);
        }
    }
    private final float[][] px=new float[COUNT][POINTS],py=new float[COUNT][POINTS];
    private final float[] ax=new float[COUNT],ay=new float[COUNT];
    private final int[] inks={0xffdabcf4,0xffeaacc7,0xfff4c5a5,0xffa78dbd,0xff77608a,0xff7f6380};
    private int paper=0xff19151e;
    private double angle;
    private static final float WAVE_END=1.6f;
    private final ImmersionArt.Accents attacks=new ImmersionArt.Accents();
    private float envelope,bass,treble,accent,speed=1,speedTarget=1,calm=1,calmTarget=1;
    private float waveAge=WAVE_END,waveU,waveV;
    private boolean night;
    void palette(int background,int violet,int rose,int peach,int mid,int deep,int mauve){
        paper=background;inks[0]=violet;inks[1]=rose;inks[2]=peach;inks[3]=mid;inks[4]=deep;inks[5]=mauve;
    }
    void night(boolean value){night=value;}
    void scene(String id,boolean waking,boolean lofi){
        boolean sleep=!waking&&"sleep".equals(id),soft=!waking&&lofi&&("focus".equals(id)||"walk".equals(id));
        speedTarget=sleep?.40f:waking?.84f:"relax".equals(id)?.66f:"nature".equals(id)?.77f:"walk".equals(id)?1.11f:1;
        if(soft)speedTarget*=.82f;
        calmTarget=sleep?.58f:soft?.80f:1;
    }
    private static float smooth(float old,float next,float dt){
        next=bound(next,0,1);return old+(next-old)*(1-(float)Math.exp(-dt*(next>old?5.25:3.4)));
    }
    /** Called only for accepted, audible frames. No synthetic beats or wall-clock catch-up. */
    void advance(float dt,float rms,float low,float high,float peak){
        dt=bound(dt,0,.09f);attacks.accept(dt,low,high,peak);
        envelope=smooth(envelope,rms,dt);bass=smooth(bass,low,dt);treble=smooth(treble,high,dt);accent=smooth(accent,peak,dt);
        float follow=1-(float)Math.exp(-dt*2);
        speed+=(speedTarget-speed)*follow;calm+=(calmTarget-calm)*follow;
        angle=(angle+dt*TAU/10*speed*(night?.36:1)*(.94+.42*envelope+.20*accent))%TAU;
        waveAge=Math.min(WAVE_END,waveAge+dt);
    }
    void wave(float x,float y){
        if(width<=0||height<=0)return;
        waveAge=0;waveU=width>height?1-y/height:x/width;waveV=width>height?x/width:y/height;
    }
    private int tone(int argb,float dim){
        if(!night)return argb;
        return 0xff000000|(Math.round((argb>>16&255)*dim)<<16)|(Math.round((argb>>8&255)*dim)<<8)|Math.round((argb&255)*dim);
    }
    private final float[] cx=new float[COUNT],cy=cx.clone(),ox=cx.clone(),oy=cx.clone();
    private final float[] left=cx.clone(),right=cx.clone(),top=cx.clone(),bottom=cx.clone();
    private float width,height,insetLeft,insetTop,insetRight,insetBottom;
    private int held=-1;
    private float grabX,grabY,holdX,holdY,startX,startY;
    ResonanceField(){reset();}
    void reset(){
        held=-1;waveAge=WAVE_END;for(int i=0;i<COUNT;i++){ax[i]=FORMS[i][0]/REF_W;ay[i]=FORMS[i][1]/REF_H;}
    }
    void insets(float l,float t,float r,float b){
        insetLeft=l;insetTop=t;insetRight=r;insetBottom=b;
    }
    /** Save only committed centers, not a half-finished gesture; no device preferences. */
    float[] saveAnchors(){
        float[] out=new float[2*COUNT];
        for(int i=0;i<COUNT;i++){out[i*2]=held==i?startX:ax[i];out[i*2+1]=held==i?startY:ay[i];}
        return out;
    }
    void restoreAnchors(float[] values){
        if(values==null||values.length!=2*COUNT)return;
        for(float f:values)if(!Float.isFinite(f)||f<0||f>1)return;
        held=-1;for(int i=0;i<COUNT;i++){ax[i]=values[i*2];ay[i]=values[i*2+1];}
    }
    /** Top-to-bottom in paint order. Crossing test uses the visible polygon, not an oversize circle. */
    int hit(float x,float y){
        if(width<=0||height<=0)return -1;
        for(int i=COUNT-1;i>=0;i--){
            float dx=x-cx[i],dy=y-cy[i];
            if(dx<left[i]||dx>right[i]||dy<top[i]||dy>bottom[i])continue;
            boolean inside=false;
            for(int j=0,k=POINTS-1;j<POINTS;k=j++){
                float a=py[i][j],b=py[i][k];
                if((a>dy)!=(b>dy)&&dx<(px[i][k]-px[i][j])*(dy-a)/(b-a)+px[i][j])inside=!inside;
            }
            if(inside)return i;
        }
        return -1;
    }
    boolean beginDrag(float x,float y){
        endDrag(false);held=hit(x,y);if(held<0)return false;
        startX=ax[held];startY=ay[held];
        holdX=cx[held];holdY=cy[held];grabX=holdX-x;grabY=holdY-y;return true;
    }
    void dragTo(float x,float y){
        if(held<0)return;
        holdX=x+grabX;holdY=y+grabY;pin(held);
    }
    void endDrag(boolean commit){
        if(held>=0&&!commit){ax[held]=startX;ay[held]=startY;}
        held=-1;
    }
    private static float bound(float v,float lo,float hi){return hi<lo?(hi+lo)/2:Math.max(lo,Math.min(hi,v));}
    private void pin(int i){
        float x=bound(holdX,insetLeft-left[i],width-insetRight-right[i])-ox[i];
        float y=bound(holdY,insetTop-top[i],height-insetBottom-bottom[i])-oy[i];
        if(width>height){ax[i]=bound(1-y/height,0,1);ay[i]=bound(x/width,0,1);}
        else{ax[i]=bound(x/width,0,1);ay[i]=bound(y/height,0,1);}
    }
    void draw(ImmersionArt.Ink ink,float w,float h){
        if(w<=0||h<=0)return;
        int bg=tone(paper,.24f);ink.sky(w,h,bg,bg,bg);
        boolean wide=w>h;
        if(width!=w||height!=h)endDrag(false);
        width=w;height=h;
        // Never clip a whole body in an unusually short split-screen or behind the controls.
        float unit=Math.min(Math.min(w,h)/REF_W, Math.max(0,Math.min(
                w-insetLeft-insetRight,h-insetTop-insetBottom))/300f);
        double fx=270+108*Math.sin(angle),fy=444+135*Math.cos(angle);
        float amp=calm*(night?.27f:1);
        float waveX=(wide?waveV:waveU)*w,waveY=(wide?1-waveU:waveV)*h;
        for(int i=0;i<COUNT;i++){
            int[] spec=FORMS[i];int r0=spec[2],kind=spec[3];
            double dx=spec[0]-fx,dy=spec[1]-fy,rho=Math.hypot(dx,dy);
            double phase=4*angle-rho*.026+i*.11,c=Math.cos(phase),s=Math.sin(phase),wave=(1+c)*.5;
            double drift=9+19*(1-Math.min(1,r0/70.0));
            float u=(float)((drift*Math.sin(2*angle+i*1.72)+11*s*dx/Math.max(1,rho))*unit);
            float v=(float)((drift*.7*Math.cos(2*angle-i*.89)+11*s*dy/Math.max(1,rho))*unit);
            ox[i]=(wide?v:u)*amp;oy[i]=(wide?-u:v)*amp;
            if(waveAge<WAVE_END&&unit>0){
                double rx=(wide?ay[i]:ax[i])*w+ox[i]-waveX,ry=(wide?1-ax[i]:ay[i])*h+oy[i]-waveY;
                double dist=Math.hypot(rx,ry),q=(dist/unit-275*waveAge)/54;
                double push=amp*unit*21*Math.exp(-q*q)*(1-waveAge/WAVE_END)/Math.max(1,dist);
                ox[i]+=rx*push;oy[i]+=ry*push;
            }
            // Large bodies swell to bass; small pieces respond to the high attack. Fixed colors never strobe.
            double pulse=(r0>=40?.115*bass+.09*attacks.beat():.085*treble+.12*attacks.note());
            double r=r0*unit*(.96+amp*(-.11+.22*wave+pulse))*(1+amp*.04*Math.sin(angle+i));
            double phi=amp*(.55*s+.27*treble*Math.sin(i+.4))+i*.53-(wide?Math.PI/2:0);
            double cs=Math.cos(phi),sn=Math.sin(phi),stretch=1+amp*(.12*c+.052*accent);
            wave=.5+amp*(wave-.5);
            left[i]=right[i]=top[i]=bottom[i]=0;
            for(int j=0;j<POINTS;j++){
                double rad;
                switch(kind){
                    case 0:rad=1+(.05+.18*wave)*PETALS[5][j];break;
                    case 1:rad=1+(.10+.06*wave)*PETALS[4][j];break;
                    case 2:rad=1+(.10+.10*wave)*PETALS[3][j];break;
                    case 3:double n=2.6+3*wave;rad=Math.pow(Math.pow(Math.abs(COS[j]),n)+Math.pow(Math.abs(SIN[j]),n),-1/n);break;
                    default:rad=1+.04*wave*PETALS[6][j];
                }
                double a=r*rad*COS[j]*stretch,b=r*rad*SIN[j]/stretch;
                float dxp=(float)(a*cs-b*sn),dyp=(float)(a*sn+b*cs);
                px[i][j]=dxp;py[i][j]=dyp;
                left[i]=Math.min(left[i],dxp);right[i]=Math.max(right[i],dxp);
                top[i]=Math.min(top[i],dyp);bottom[i]=Math.max(bottom[i],dyp);
            }
            if(held==i)pin(i);
            float x=cx[i]=bound((wide?ay[i]:ax[i])*w+ox[i],insetLeft-left[i],w-insetRight-right[i]);
            float y=cy[i]=bound((wide?1-ax[i]:ay[i])*h+oy[i],insetTop-top[i],h-insetBottom-bottom[i]);
            ink.begin(x+px[i][0],y+py[i][0]);
            for(int j=1;j<POINTS;j++)ink.line(x+px[i][j],y+py[i][j]);
            ink.fill(tone(inks[spec[4]],.26f));
        }
        if(waveAge<.65f){
            float q=waveAge/.65f,r=unit*(12+40*q);ink.begin(waveX+r,waveY);
            for(int j=1;j<=POINTS;j++)ink.line(waveX+r*(float)COS[j%POINTS],waveY+r*(float)SIN[j%POINTS]);
            int stroke=(tone(inks[3],.24f)&0xffffff)|(Math.round(150*(1-q))<<24);
            ink.stroke(stroke,Math.max(1,unit));
        }
    }
}
