package io.domc.stillwave;

/** Original print-like landscapes. Geometry is in points (360 across the short edge);
 * no bitmaps, samples, FFTs, sensors or generated media are needed. */
final class ImmersionArt {
    interface Ink {
        void sky(float w,float h,int top,int horizon,int bottom);
        void begin(float x,float y);
        void line(float x,float y);
        void cubic(float a,float b,float c,float d,float x,float y);
        void fill(int argb);
        void stroke(int argb,float width);
        void disc(float x,float y,float r,int argb);
    }
    private static final int FOCUS=0,COAST=1,SLEEP=2,GROVE=3,DAWN=4;
    // Sky, horizon, lower sky, light, distant land, middle land, near land, water/ink.
    private static final int[][] PALETTES={
        {0xff211f32,0xffa16e67,0xff483a49,0xffffdab2,0xff997570,0xff72555b,0xff4c3b4a,0xff302a39},
        {0xff182738,0xff88a4a8,0xff374c5b,0xffffe0b5,0xff78919a,0xff536f7e,0xff314e60,0xff223747},
        {0xff11162c,0xff66668b,0xff302f52,0xffe6daee,0xff655f80,0xff47435e,0xff322f49,0xff201e34},
        {0xff1a3033,0xff95a998,0xff405d59,0xffeed9a3,0xff7c9786,0xff526f65,0xff344f49,0xff203933},
        {0xff353048,0xffe1a383,0xff716576,0xffffe5b4,0xffbe948e,0xff99777f,0xff69596b,0xff493d55}
    };
    private static final int RAIN=0,WATER=1,TREES=2,WIND=3,GRAIN=4,FIRE=5,MUSIC=6,CHANNELS=7;
    private static final float[] ORB_X={.67f,.60f,.70f,.38f,.49f},ORB_Y={.42f,.43f,.36f,.42f,.48f};
    private final float[] energy=new float[CHANNELS],pending=new float[CHANNELS];
    private final int[] groups;
    private int scene=FOCUS;
    private boolean lit,night;
    /** Monotonic visual time; neither pauses nor time away from the screen are played back. */
    static final class Motion {
        private boolean running;
        private long since,elapsed;
        boolean update(long now,boolean visible,boolean systemMotion,boolean transport,boolean energy){
            boolean next=visible&&systemMotion&&transport&&energy;
            if(running==next)return false;
            if(running)elapsed+=Math.max(0,now-since);
            since=now;running=next;
            return true;
        }
        boolean running(){return running;}
        float seconds(long now){return (elapsed+(running?Math.max(0,now-since):0))*.001f;}
    }
    boolean night(boolean enabled){
        if(night==enabled)return false;
        night=enabled;return true;
    }
    ImmersionArt(String[] keys){
        groups=new int[keys.length];
        for(int i=0;i<keys.length;i++){
            switch(keys[i]){
                case "rain":case "storm":case "window_rain":groups[i]=RAIN;break;
                case "ocean":case "creek":groups[i]=WATER;break;
                case "forest":case "night_forest":groups[i]=TREES;break;
                case "wind":groups[i]=WIND;break;
                case "fireplace":groups[i]=FIRE;break;
                case "sleep_music":case "wake_music":case "recorded_sleep":case "recorded_relax":
                case "sleep_recording":case "wake_recording":groups[i]=MUSIC;break;
                default:groups[i]=GRAIN;break;
            }
        }
    }
    /** Returns true only if a new picture is needed, not on every timer tick. */
    boolean update(String name,boolean waking,float master,float[] levels){
        int next=waking?DAWN:"relax".equals(name)?COAST:"sleep".equals(name)?SLEEP:"nature".equals(name)?GROVE:FOCUS;
        boolean changed=scene!=next;
        scene=next;lit=false;
        java.util.Arrays.fill(pending,0f);
        if(levels!=null)for(int i=0;i<Math.min(groups.length,levels.length);i++){
            int group=groups[i];
            float v=clamp(levels[i])*clamp(master);
            pending[group]+=v*(1-pending[group]); // independent same-family layers without overflow
        }
        for(int i=0;i<CHANNELS;i++){
            changed|=energy[i]!=pending[i];energy[i]=pending[i];lit|=energy[i]>0;
        }
        return changed;
    }
    boolean hasEnergy(){return lit;}
    private static float clamp(float x){return x>0?Math.min(1,x):0;}
    private static float sin(double x){return (float)Math.sin(x);}
    private static float fract(float x){return x-(float)Math.floor(x);}
    private static float seed(int i,int spice){
        int n=(i+1)*0x1f1f1f1f+spice*0xd1b54a35;
        n=(n^(n>>>16))*0x7feb352d;n=(n^(n>>>15))*0x846ca68b;
        return ((n^(n>>>16)) & 65535)/65536f;
    }
    private static int tint(int rgb,float alpha){
        return (rgb&0xffffff)|(Math.round(255*clamp(alpha))<<24);
    }
    private static void line(Ink g,float x,float y,float endX,float endY,int color,float width){
        g.begin(x,y);g.line(endX,endY);g.stroke(color,width);
    }
    void draw(Ink g,float w,float h,float t){
        if(w<=0||h<=0)return;
        int[] c=PALETTES[scene];
        g.sky(w,h,c[0],c[1],c[2]);
        float sx=w*ORB_X[scene],sy=h*ORB_Y[scene],sr=scene==SLEEP?18f:scene==GROVE?22f:31f;
        g.disc(sx,sy,sr*2.7f,tint(c[3],.035f+.035f*energy[MUSIC]));
        g.disc(sx,sy,sr*1.65f,tint(c[3],.052f+.04f*energy[MUSIC]));
        if(scene==SLEEP){ // hand-drawn crescent, open sky visible within the curve
            g.begin(sx-11,sy-15);g.cubic(sx-19,sy+8,sx+3,sy+19,sx+16,sy+5);
            g.cubic(sx+7,sy+31,sx-33,sy+19,sx-11,sy-15);g.fill(c[3]);
            for(int i=0;i<43;i++)g.disc(w*seed(i,2),h*(.12f+.37f*seed(i,3)),i%5==0?.86f:.54f,tint(c[3],.34f+seed(i,4)*.32f));
        }else g.disc(sx,sy,sr,c[3]);

        // Long, widely spaced arcs; a halo, not a purported audio waveform.
        float song=energy[MUSIC];
        if(song>0)for(int i=0;i<3;i++){
            float r=sr+9+i*6+sin(t*.19+i)*1.5f;
            g.begin(sx-r,sy);g.cubic(sx-r,sy-r*.56f,sx-r*.56f,sy-r,sx,sy-r);
            g.cubic(sx+r*.56f,sy-r,sx+r,sy-r*.56f,sx+r,sy);
            g.stroke(tint(c[3],song*(.42f-i*.075f)),.8f);
        }
        for(int k=0;k<4;k++){
            g.begin(-2,h+2);
            for(int i=0;i<=80;i++){float u=i/80f;g.line((w+4)*u-2,ridge(u,k,h,t));}
            g.line(w+2,h+2);g.fill(c[4+k]);
            if(scene==GROVE||energy[TREES]>0){
                float trees=scene==GROVE?.44f+.56f*energy[TREES]:energy[TREES];
                treeBand(g,w,h,t,k,trees,c[4+k]);
            }
        }
        // Curved engravings along the near dunes distinguish them from the open lake.
        if(scene==FOCUS||scene==SLEEP||scene==GROVE||scene==DAWN){
            for(int i=1;i<=5;i++){
                for(int j=0;j<=38;j++){
                    float u=j/38f,y=ridge(u,3,h,t)+i*4.5f+3*sin(u*6+i*.24f);
                    if(j==0)g.begin(0,y);else g.line(w*u,y);
                }
                g.stroke(tint(c[3],.12f-i*.012f),.65f);
            }
        }
        water(g,w,h,t,c);
        air(g,w,h,t,c);
        if(night){g.begin(0,0);g.line(w,0);g.line(w,h);g.line(0,h);g.fill(0xab000000);}
    }
    private float ridge(float u,int k,float h,float t){
        float drift=lit?sin(.066*t+k*.47)*.015f:0;
        float z=u+drift*(.3f+k*.14f),height=.54f+k*.067f;
        float broad=sin(z*6.6+k*1.9+scene*.87);
        float fine=sin(z*12.3-k*.73+scene*1.3);
        if(scene==COAST){
            if(k>=2)return h*(.636f+(k-2)*.054f+.004f*broad);
            return h*(height+.05f*broad+.015f*fine);
        }
        if(scene==SLEEP){
            float tooth=1-Math.abs(fract(z*(2+k*.3f)+k*.13f)*2-1);
            return h*(height+.054f*broad+.015f*fine-tooth*.053f);
        }
        return h*(height+.051f*broad+.018f*fine);
    }
    private void treeBand(Ink g,float w,float h,float t,int k,float strength,int col){
        if(k==0||k==3||strength<=0)return;
        for(int i=0;i<46;i++){
            float u=(i+seed(i,k)*.7f)/46;
            float x=w*u,y=ridge(u,k,h,t)+1;
            float canopy=(4+12*seed(i,13))*strength*(.55f+.18f*k);
            float dx=canopy*.23f,lean=sin(t*.20+u*5)*energy[WIND]*canopy*.075f;
            g.begin(x-dx,y);g.line(x+lean,y-canopy);g.line(x+dx,y);g.fill(col);
        }
    }
    private void water(Ink g,float w,float h,float t,int[] c){
        float tide=energy[WATER],weight=scene==COAST?.55f+.45f*tide:tide;
        if(weight<=0)return;
        // Reflected light fans out towards the lower edge but never emits flashes.
        for(int i=0;i<29;i++){
            float v=i/29f,x=w*ORB_X[scene]+(seed(i,5)-.5f)*(21+v*130);
            x+=sin(t*.20+i*1.74)*weight*2.7f;
            float y=h*(.70f+.21f*v),len=(2+seed(i,7)*13)*(1+.6f*v);
            line(g,x-len,y,x+len,y,tint(c[3],weight*(.27f-.16f*v)),.76f+v*.45f);
        }
        for(int i=0;i<19;i++){
            float x=w*seed(i,14),y=h*(.69f+seed(i,15)*.29f),len=5+26*seed(i,17);
            g.begin(x-len,y);g.cubic(x-len*.38f,y-1,x+len*.28f,y+2*sin(t*.17+i),x+len,y);
            g.stroke(tint(c[3],weight*.11f),.68f);
        }
    }
    private void air(Ink g,float w,float h,float t,int[] c){
        float rain=energy[RAIN];
        if(rain>0)for(int i=0;i<29;i++){
            float u=seed(i,20),v=fract(seed(i,21)+t*.028f);
            float x=w*u+(1-v)*9,y=h*v;
            float edge=Math.min(1,Math.min(v,1-v)*8);
            line(g,x,y,x-1.6f,y+4.5f+seed(i,23)*6,tint(c[3],rain*edge*.33f),.79f);
        }
        float wind=energy[WIND];
        if(wind>0)for(int i=0;i<7;i++){
            float x=w*seed(i,25)+sin(t*.11+i)*9,y=h*(.31f+.3f*seed(i,26));
            float len=18+24*seed(i,27);
            g.begin(x-len,y+3);g.cubic(x-len*.3f,y-3,x+len*.32f,y+2,x+len,y-1);
            g.stroke(tint(c[3],wind*.29f),.83f);
        }
        float grain=energy[GRAIN];
        if(grain>0)for(int i=0;i<51;i++){
            float x=w*seed(i,29)+sin(t*.14+i*.78f)*1.5f,y=h*(.28f+.47f*seed(i,30));
            g.disc(x,y,.58f+seed(i,31)*.47f,tint(c[3],grain*(.23f+.29f*seed(i,32))));
        }
        float fire=energy[FIRE];
        if(fire>0)for(int i=0;i<20;i++){
            float v=fract(seed(i,33)+t*.023f),x=w*(.5f+(seed(i,34)-.5f)*.38f)+sin(t*.22+i)*2;
            float y=h*(.83f-.35f*v);
            g.disc(x,y,.86f+.95f*(1-v),tint(0xffffb882,fire*sin(v*Math.PI)*.78f));
        }
    }
}
