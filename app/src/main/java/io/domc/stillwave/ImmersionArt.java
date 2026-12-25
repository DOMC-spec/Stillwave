package io.domc.stillwave;

/** Kinetic intaglio: a single moving sheet, cut into softly lit contour bands.
 * Geometry is in points (360 across the short edge); no bitmap, sensor or waveform. */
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
    // Ground (three stops), shadow, broad face, reflected edge, bright thread, patina.
    private static final int[][] PALETTES={
        {0xff110f1b,0xff291923,0xff13111c,0xff3a2638,0xff97524f,0xffd88b78,0xfff3c4a4,0xff945b8b},
        {0xff09171f,0xff102b34,0xff101920,0xff183c48,0xff337981,0xff71b3aa,0xffc7e4c9,0xff4777a0},
        {0xff10101e,0xff1d1b32,0xff111321,0xff2e2a47,0xff5d547c,0xff9285ae,0xffd4bfd8,0xff526286},
        {0xff101a19,0xff1e2b27,0xff101a1a,0xff263c38,0xff527e6a,0xff96af81,0xffdfe2a6,0xff629a9e},
        {0xff1c1323,0xff302035,0xff1d1723,0xff483142,0xffa26367,0xffe6a878,0xfff5d6a5,0xffa276ac}
    };
    // Stable per-scene framing includes the outer construction arcs over a full
    // motion cycle. No auto-fitting every frame (which would make the print pump).
    private static final float[] HALF_X={1.65f,1.10f,1.34f,1.32f,1.10f},
        HALF_Y={1.48f,1.38f,1.32f,1.36f,1.12f},
        CENTER_X={.32f,.03f,.16f,.09f,-.02f},CENTER_Y={-.12f,.06f,-.08f,.05f,.31f};
    private static final int RAIN=0,WATER=1,TREES=2,WIND=3,GRAIN=4,FIRE=5,MUSIC=6,CHANNELS=7;
    // Values repeat at the seam (last knot == first). Cubic interpolation makes 32 knots
    // sufficient on a long edge as well. Two fixed rows serve the entire mesh.
    private static final int KNOTS=32, BANDS=20;
    private static final double TAU=2*Math.PI;
    private static final float[] C=new float[KNOTS+1],S=new float[KNOTS+1],
        C2=new float[KNOTS+1],S2=new float[KNOTS+1],C3=new float[KNOTS+1],S3=new float[KNOTS+1],
        FAN_C=new float[KNOTS+1],FAN_S=new float[KNOTS+1];
    static{
        for(int i=0;i<=KNOTS;i++){
            double a=TAU*(i%KNOTS)/KNOTS;
            C[i]=(float)Math.cos(a); S[i]=(float)Math.sin(a);
            C2[i]=(float)Math.cos(2*a); S2[i]=(float)Math.sin(2*a);
            double f=1.6*Math.PI*i/KNOTS;FAN_C[i]=(float)Math.cos(f);FAN_S[i]=(float)Math.sin(f);
            C3[i]=(float)Math.cos(3*a); S3[i]=(float)Math.sin(3*a);
        }
    }
    private final Contour first=new Contour(),second=new Contour();
    private float turn,breath,drift,pace,lean,stretchX,stretchY,cx,cy,cosTilt,sinTilt;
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
    private static float cos(double x){return (float)Math.cos(x);}
    private static int tint(int rgb,float alpha){
        return (rgb&0xffffff)|(Math.round(255*clamp(alpha))<<24);
    }
    private static int blend(int a,int b,float f){
        f=clamp(f);
        int r=(a>>16)&255,g=(a>>8)&255,k=a&255;
        return 0xff000000|(Math.round(r+(((b>>16)&255)-r)*f)<<16)
            |(Math.round(g+(((b>>8)&255)-g)*f)<<8)|Math.round(k+((b&255)-k)*f);
    }

    /** One row of the loom. Reversible paths close each band without storing a mesh. */
    private static final class Contour{
        final float[] x=new float[KNOTS+1],y=new float[KNOTS+1];
        void start(Ink ink,int i){ink.begin(x[i],y[i]);}
        void trace(Ink ink,int from,int to,boolean loop){
            int dir=to>from?1:-1;
            for(int i=from;i!=to;i+=dir){
                int j=i+dir,prev=i-dir,after=j+dir;
                if(prev<0)prev=loop?KNOTS-1:0;
                if(prev>KNOTS)prev=loop?1:KNOTS;
                if(after<0)after=loop?KNOTS-1:0;
                if(after>KNOTS)after=loop?1:KNOTS;
                ink.cubic(x[i]+(x[j]-x[prev])/6,y[i]+(y[j]-y[prev])/6,
                          x[j]-(x[after]-x[i])/6,y[j]-(y[after]-y[i])/6,x[j],y[j]);
            }
        }
    }

    void draw(Ink g,float w,float h,float t){
        if(w<=0||h<=0)return;
        int[] c=PALETTES[scene];
        g.sky(w,h,c[0],c[1],c[2]);
        boolean loop=scene!=COAST&&scene!=DAWN;
        // The entire print has one transport-owned clock. Night damps excursions, not
        // elapsed time: the view can switch back without restarting or catching up.
        float speed=scene==SLEEP?.16f:scene==COAST?.36f:scene==DAWN?.39f:.44f;
        double time=t*(double)speed;
        float amp=night?.31f:1f;
        turn=amp*sin(time); breath=amp*sin(time*.71); drift=amp*sin(time*1.23);
        pace=amp*sin(time*.49); lean=amp*sin(time*.85);
        stretchX=Math.min(w*.46f,h*.83f)/HALF_X[scene];
        stretchY=Math.min(h*.44f,w*.65f)/HALF_Y[scene];
        cx=w*.5f+stretchX*(.047f*drift-CENTER_X[scene]);
        cy=h*.5f+stretchY*(.045f*breath-CENTER_Y[scene]);
        boolean wide=w>h;
        float angle;
        switch(scene){
            case COAST: angle=wide?-.13f:-.68f;break;
            case SLEEP: angle=wide?-.26f:-.38f;break;
            case GROVE: angle=wide?.12f:-.20f;break;
            case DAWN: angle=wide?-.07f:.18f;break;
            default: angle=wide?-.25f:-.48f;
        }
        angle+=(.15f+.065f*energy[WIND])*lean;
        cosTilt=cos(angle);sinTilt=sin(angle);

        // A broken construction contour floats outside the denser cut. Its gaps are
        // intentional: quiet negative space, rather than a loop of orbiting particles.
        contour(first,1.15f);
        first.start(g,3);first.trace(g,3,13,loop);g.stroke(tint(c[6],.23f),.65f);
        first.start(g,15);first.trace(g,15,29,loop);g.stroke(tint(c[7],.45f),.65f);
        g.disc(first.x[13],first.y[13],1.35f,tint(c[6],.7f));

        Contour prev=first,curr=second;
        contour(prev,0);
        for(int i=1;i<=BANDS;i++){
            float v=i/(float)BANDS;
            contour(curr,v);
            prev.start(g,0);prev.trace(g,0,KNOTS,loop);
            g.line(curr.x[KNOTS],curr.y[KNOTS]);
            curr.trace(g,KNOTS,0,loop);
            // Laminae share their edges. Each crest has a colored face, a deeper
            // reverse side and fine engraved highlights instead of a uniform wireframe.
            float crest=.5f+.5f*cos(TAU*(v*1.42-.27+.064*breath));
            int face=blend(c[3],c[4],.15f+crest*.72f);
            face=blend(face,c[7],(.07f+.16f*energy[TREES])*(1-crest));
            if(i==6||i==7)face=blend(face,c[5],.26f+.18f*energy[FIRE]);
            g.fill(tint(face,.83f));
            curr.start(g,0);curr.trace(g,0,KNOTS,loop);
            boolean selvage=i==1||i==BANDS;
            int edge=blend(c[5],c[6],.16f+.53f*crest+.19f*energy[MUSIC]);
            g.stroke(tint(edge,selvage?.77f:.24f+.32f*crest+.12f*energy[GRAIN]),
                selvage?1.12f:.55f+.18f*energy[RAIN]);
            // Selective specular seams extend only along a fraction of the fabric.
            if(i==6||i==15){
                int a=i==6?3:18,b=i==6?12:26;
                curr.start(g,a);curr.trace(g,a,b,loop);
                g.stroke(tint(c[6],.54f+.20f*energy[FIRE]),.95f);
            }
            Contour tmp=prev;prev=curr;curr=tmp;
        }
        if(night){g.begin(0,0);g.line(w,0);g.line(w,h);g.line(0,h);g.fill(0xb8000000);}
    }

    /** v follows the warp; i follows the weft. Closed shapes share a smooth seam.
     * Scene-specific geometry, not a palette swap: twist, current, shell, bloom, fan. */
    private void contour(Contour row,float v){
        float d=2*v-1, swell=.16f*breath+.025f*pace, curl=.19f*turn+.10f*energy[WATER];
        float skew=.12f*energy[WIND], ridge=.06f*energy[TREES];
        double orientation=scene==GROVE?v*(1.56f+.32f*turn):(-.92+.32*v+.09*turn)*Math.PI;
        float rc=(scene==GROVE||scene==DAWN)?cos(orientation):0,rs=(scene==GROVE||scene==DAWN)?sin(orientation):0;
        for(int i=0;i<=KNOTS;i++){
            float u=i/(float)KNOTS,c=C[i],s=S[i],c2=C2[i],s2=S2[i],c3=C3[i],s3=S3[i];
            float x,y;
            switch(scene){
                case COAST: { // a serpentine, tapered silk cut on the bias
                    float taper=4*u*(1-u),broad=.39f+swell+ridge;
                    x=(u-.5f)*1.92f+(.15f+curl)*s2+.045f*drift*s+d*taper*(.12f+.21f*c2);
                    y=(broad*s+.16f*c2+.14f*turn*c)+d*taper*(.24f+.19f*s+.09f*lean*c2+skew);
                    break;
                }
                case SLEEP: { // a quiet, asymmetric shell with an off-centre aperture
                    float radius=.24f+.67f*v;
                    x=radius*(c+.135f*c2+(.075f+curl*.42f)*s3)-.19f*(1-v)+v*.10f*turn;
                    y=radius*(.86f*s+.14f*s2+(.05f+ridge)*c3)+.19f*(1-v)+v*(.09f*breath*c2+skew*s);
                    break;
                }
                case GROVE: { // three interleaved lobes; the crest winds from core to rim
                    float radius=(.28f+.47f*v)*(1+(.23f+ridge)*c3*rc
                            +(.23f+ridge)*s3*rs+(.09f+curl*.5f)*s2);
                    x=radius*c+.13f*(1-v)+.08f*breath*s2*v;
                    y=radius*s-.16f*(1-v)+v*(.07f*drift*c2+skew*c);
                    break;
                }
                case DAWN: { // open spiral fan; each cut peels from the same fold
                    float radius=(.20f+.70f*u)*(.65f+.44f*v);
                    x=radius*(FAN_C[i]*rc-FAN_S[i]*rs)+(.12f+.09f*drift)*(1-u)+.11f*d;
                    y=radius*(FAN_S[i]*rc+FAN_C[i]*rs)+(.28f+.10f*breath)*d+(.10f+ridge+skew)*u*s;
                    break;
                }
                default: { // a saddle with a half-shadow at the fold (a flattened torus)
                    float twist=.22f*c+.17f*s2+curl*s;
                    x=(.71f+d*twist)*c+.12f*s2+.11f*drift*s+d*(.13f+ridge)*s;
                    y=(.51f+d*twist)*s+(.21f+swell)*c2+d*(.18f*c2+.14f*s+skew*c);
                }
            }
            row.x[i]=cx+stretchX*(cosTilt*x-sinTilt*y);
            row.y[i]=cy+stretchY*(sinTilt*x+cosTilt*y);
        }
    }
}
