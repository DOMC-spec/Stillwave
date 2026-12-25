package io.domc.stillwave;

/** Two original full-screen compositions. The independent layer mix sets
 * the material; the recent audible envelope bends a continuous sheet or opens relief panels.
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
    private static final int FOCUS=0,COAST=1,SLEEP=2,GROVE=3,DAWN=4,WALK=5;
    // Background triplet, back of cloth, first dye, crest, lamp, second dye.
    private static final int[][] PALETTES={
        {0xff171721,0xff292231,0xff181922,0xff372638,0xffad5c58,0xffefb78c,0xffffd6a5,0xff916f99},
        {0xff091d26,0xff17323b,0xff101f2a,0xff193347,0xff3d8888,0xff9ed5bc,0xffdbebcb,0xff7c7ea2},
        {0xff111422,0xff212236,0xff141728,0xff292b42,0xff655e8c,0xffa995bb,0xffd0c3d6,0xff657ca2},
        {0xff101b20,0xff20312b,0xff172323,0xff223531,0xff627c5a,0xffc0be83,0xffe6d9a1,0xff51938b},
        {0xff251b27,0xff392a38,0xff281e28,0xff4a3041,0xffbb7873,0xffedb681,0xffffdfab,0xff9975a4},
        {0xff111c27,0xff23313b,0xff18212e,0xff25394a,0xff3f8d91,0xffb3d2ab,0xfff1d89e,0xff9c84ac}
    };
    private static final int RAIN=0,WATER=1,TREES=2,WIND=3,GRAIN=4,FIRE=5,MUSIC=6,CHANNELS=7;
    private static final int KNOTS=26,BANDS=46;
    private static final double PI=Math.PI,TAU=2*PI;
    private final Contour first=new Contour(),second=new Contour();
    // Geometry is evaluated once per longitudinal knot; dye strips reuse the same surface.
    private final float[] bx=new float[KNOTS+1],by=bx.clone(),wx=bx.clone(),wy=bx.clone(),hx=bx.clone(),hy=bx.clone();
    private final float[] ox=new float[4],oy=new float[4],ix=new float[4],iy=new float[4];
    private boolean print,released,softTarget;
    private float softness;
    boolean printed(boolean value){if(print==value)return false;print=value;return true;}
    private final float[] energy=new float[CHANNELS],pending=new float[CHANNELS];
    private final int[] groups;
    private int scene=FOCUS;
    private float envelope,bass,treble,accent,aimX,aimY,panX,panY,rippleX,rippleY,rippleLife;
    /** Fast positive spectral flux relative to a slow floor. These are transient cues,
     * not pitch/tempo estimates. A steady tone cannot manufacture clocked accents. */
    static final class Accents {
        private float bed,air,beat,note;
        void accept(float dt,float low,float high,float peak){
            float body=clamp(low)*(.68f+.32f*clamp(peak)),shine=clamp(high);
            float adapt=1-(float)Math.exp(-dt*3.2);
            bed+=(body-bed)*adapt;air+=(shine-air)*adapt;
            beat=smooth(beat,clamp((body-bed-.013f)*1.7f),dt);
            note=smooth(note,clamp((shine-air-.009f)*2.1f),dt);
        }
        float beat(){return beat;}
        float note(){return note;}
    }
    private final Accents attacks=new Accents();
    private double winding;

    /** Time constants, not per-frame easing. All inputs and catch-up are bounded.
     * The owner does not advance this model at all on silence, pause or reduced motion. */
    void advance(float dt,float rms,float low,float high,float peak){
        dt=Math.min(.09f,clamp(dt));
        // Change the cut of the material, not the clock: switching at a long-running
        // timestamp must not jump phases. This morph only advances on audible frames.
        softness+=((softTarget?1f:0f)-softness)*(1f-(float)Math.exp(-dt*2.7));
        attacks.accept(dt,low,high,peak);
        envelope=smooth(envelope,response(rms),dt);
        bass=smooth(bass,response(low),dt);
        treble=smooth(treble,response(high),dt);
        accent=smooth(accent,response(peak),dt);
        if(released){
            float settle=(float)Math.exp(-dt*1.65);
            aimX*=settle;aimY*=settle;
            if(Math.abs(aimX)+Math.abs(aimY)<.001f){aimX=aimY=0;released=false;}
        }
        float follow=1f-(float)Math.exp(-dt*7.5);
        panX+=(aimX-panX)*follow;panY+=(aimY-panY)*follow;
        winding+=dt*(envelope+1.5*bass+.47*treble);
        rippleLife=Math.max(0,rippleLife-dt*(night?.63f:.77f));
    }
    // A soft knee keeps quiet app-gain signals readable without an unbounded auto-gain.
    private static float response(float x){x=clamp(x);return 2.8f*x/(1+1.8f*x);}
    private static float smooth(float current,float target,float dt){
        return current+(target-current)*(1f-(float)Math.exp(-dt*(target>current?5.25:3.4)));
    }
    void release(){released=true;}
    void aim(float x,float y){released=false;aimX=2*clamp((1+x)*.5f)-1;aimY=2*clamp((1+y)*.5f)-1;}
    float targetX(){return aimX;}
    float targetY(){return aimY;}
    void ripple(float x,float y){
        rippleX=clamp(x);rippleY=clamp(y);rippleLife=1;
    }
    private boolean lit,night;
    /** Monotonic visual time; neither pauses nor time away from the screen are played back. */
    static final class Motion {
        private boolean running;
        private long last,elapsed;
        boolean update(long now,boolean visible,boolean systemMotion,boolean transport,boolean energy){
            boolean next=visible&&systemMotion&&transport&&energy;
            if(running==next)return false;
            last=now;running=next;
            return true;
        }
        boolean running(){return running;}
        float step(long now){
            if(!running)return 0;
            long delta=Math.min(90,Math.max(0,now-last));last=now;elapsed+=delta;
            return .001f*delta;
        }
        float seconds(){return .001f*elapsed;}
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
        return update(name,waking,false,master,levels,false);
    }
    boolean update(String name,boolean waking,boolean lofi,float master,float[] levels,boolean holdOnMute){
        int next=waking?DAWN:"relax".equals(name)?COAST:"sleep".equals(name)?SLEEP:"nature".equals(name)?GROVE:"walk".equals(name)?WALK:FOCUS;
        softTarget=lofi&&(next==FOCUS||next==WALK);
        if(next!=FOCUS&&next!=WALK)softness=0; // waking and quiet scenes never inherit an active style
        boolean changed=scene!=next;
        scene=next;lit=false;
        java.util.Arrays.fill(pending,0f);
        if(levels!=null)for(int i=0;i<Math.min(groups.length,levels.length);i++){
            int group=groups[i];
            float v=clamp(levels[i])*clamp(master);
            pending[group]+=v*(1-pending[group]); // independent same-family layers without overflow
        }
        for(float value:pending)lit|=value>0;
        // Transport mute is a freeze, not a jump to a different zero-mix sheet.
        if(holdOnMute&&!lit&&!changed)return false;
        for(int i=0;i<CHANNELS;i++){
            changed|=energy[i]!=pending[i];energy[i]=pending[i];
        }
        return changed;
    }
    boolean hasEnergy(){return lit;}
    int skyStop(int i){return PALETTES[scene][i];}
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
        float amp=(night?.26f:1f)*(scene==SLEEP?.68f:1f);
        double speed=scene==SLEEP?.19:scene==COAST?.41:scene==WALK?.69:.52;
        double time=(t+winding*.72)*speed;
        if(print)press(g,w,h,time,amp,c);else silk(g,w,h,time,amp,c);
        if(rippleLife>0){
            // A touch embosses a local seam. No decorative orbit, flock or equalizer.
            float q=1-rippleLife,dx=.12f*Math.min(w,h)*q;
            float ax=(.17f+.66f*rippleX)*w,ay=(.17f+.66f*rippleY)*h;
            g.begin(ax-dx,ay);g.cubic(ax-dx*.25f,ay-dx*.42f,ax+dx*.25f,ay+dx*.42f,ax+dx,ay);
            g.stroke(tint(c[6],.56f*rippleLife),1f);
        }
        if(night){g.begin(0,0);g.line(w,0);g.line(w,h);g.line(0,h);g.fill(0xc3000000);}
    }

    /** One long bias-cut surface. Longitudinal knots carry a tangent, a twisting selvedge
     * and a bowed cross-section. The page rotates to follow its long edge. */
    private void silk(Ink g,float w,float h,double time,float amp,int[] c){
        float swing=amp*sin(time),turn=amp*sin(time*.78),glide=amp*sin(time*.53);
        float bend=amp*(.84f*bass+.23f*attacks.beat()),gloss=amp*(.82f*treble+.37f*attacks.note()),push=amp*accent;
        float phase=(scene==WALK?1.54f:scene==COAST?.71f:scene==SLEEP?-.45f:scene==GROVE?.98f:scene==DAWN?-1.03f:0);
        // Lo-fi rotates the fold towards its broad face and softens the fast bass bend.
        phase+=amp*.66f*softness;bend*=1-.32f*softness;
        float dye=.24f*energy[TREES]+.15f*energy[FIRE],taut=.12f*energy[WATER]-.06f*energy[WIND];
        for(int i=0;i<=KNOTS;i++){
            float u=i/(float)KNOTS,belly=sin(PI*u);
            float arch=sin(TAU*u+phase+.62*swing+.31*bend);
            float twist=cos(TAU*u+.58+phase+.69*turn-.54*push);
            // The broad midsurface presses across the screen; the tips taper into negative space.
            bx[i]=.085f+.83f*u+belly*((.31f+taut+.19f*bend)*arch+.105f*amp*panX
                 +.072f*glide+.069f*amp*envelope);
            by[i]=.046f+.908f*u+belly*(.042f*glide+.056f*amp*panY+.047f*bend*arch);
            wx[i]=belly*(.32f+.075f*push+.03f*energy[GRAIN])*twist;
            wy[i]=belly*(.107f+.031f*gloss)*sin(TAU*u+.58+phase+.69*turn);
            hx[i]=belly*(.058f+.085f*gloss)*sin(TAU*u*1.5+.6*swing);
            hy[i]=belly*(.045f+.072f*gloss)*cos(TAU*u*1.12-.63*turn);
        }
        Contour prev=first,curr=second;
        row(prev,w,h,-1);
        for(int j=1;j<=BANDS;j++){
            float v=j/(float)BANDS;
            row(curr,w,h,2*v-1);
            // Slightly overlap adjacent strips so antialias coverage does not print dark cracks.
            if(j>1)row(prev,w,h,2*(j-1.42f)/BANDS-1);
            prev.start(g,0);prev.trace(g,0,KNOTS,false);g.line(curr.x[KNOTS],curr.y[KNOTS]);
            curr.trace(g,KNOTS,0,false);
            float light=.5f+.5f*cos(TAU*(v*1.04-.73+.025*glide+.045*gloss));
            int dyeColor=blend(c[4],c[7],.5f+.43f*cos(PI*v)+dye*.14f);
            if(softness>0)dyeColor=blend(dyeColor,c[7],.23f*softness);
            int face=blend(c[3],dyeColor,.17f+.83f*light);
            face=blend(face,c[5],light*light*(.57f+.13f*energy[MUSIC])*(.53f+.47f*v));
            float lip=Math.max(0,1-Math.abs(v-(.76f+.027f*turn+.025f*gloss))/.12f);
            face=blend(face,c[6],lip*lip*(.22f+.12f*energy[RAIN]));
            g.fill(face);
            Contour tmp=prev;prev=curr;curr=tmp;
        }
    }
    private void row(Contour p,float w,float h,float v){
        boolean wide=w>h;
        float crown=1-v*v;
        for(int i=0;i<=KNOTS;i++){
            float x=bx[i]+v*wx[i]+crown*hx[i],y=by[i]+v*wy[i]+crown*hy[i];
            // Smooth limiting near the frame: no hard clipping as bass pushes a turn outwards.
            x=.5f+.485f*(float)Math.tanh((x-.5)*2.8);
            if(wide){p.x[i]=w*y;p.y[i]=h*(1-x);}
            else{p.x[i]=w*x;p.y[i]=h*y;}
        }
    }
    /** Four heavy print planes. Their stepped lips open a skew counterform, and shift
     * their secondary ink face rather than blinking a color on the beat. */
    private void press(Ink g,float w,float h,double time,float amp,int[] c){
        boolean wide=w>h;float sceneBias=(scene-2)*.012f;
        float breath=amp*sin(time*.77),swing=amp*sin(time*.94+.12);
        float x=.5f+sceneBias+.049f*breath+.069f*amp*panX;
        float y=.51f-sceneBias+.042f*swing+.063f*amp*panY;
        float opening=.115f+amp*(.072f*bass+.066f*accent+.084f*attacks.beat())+.032f*energy[WATER];
        float skew=.14f+.065f*swing+amp*(.054f*treble+.057f*attacks.note())+.043f*energy[WIND];
        // Less skew, a wider aperture and shallower attacks suggest a softer paper relief.
        skew-=amp*.11f*softness;
        opening+=amp*softness*(.035f-.045f*attacks.beat());
        for(int i=0;i<4;i++){
            int sx=i==0||i==3?-1:1,sy=i<2?-1:1;
            float k=amp*sin(time*.72+i*1.57);
            float ex=.5f+sx*(.408f+.018f*k)+sy*(.022f+sceneBias);
            float ey=.5f+sy*(.423f+.025f*breath)+sx*(.029f+.009f*k);
            float ax=x+sx*(opening+.045f*amp*envelope)+sy*skew;
            float ay=y+sy*(opening*.82f+.040f*amp*treble)-sx*(skew*.69f);
            // Independent hinged offsets avoid a single uniformly scaling diamond.
            ax+=amp*(.039f*sin(time*1.14+i*1.6)+.041f*attacks.note()*sy);
            ay+=amp*(.035f*cos(time*.97+i*1.73)+.038f*attacks.beat()*sx);
            // Keep each hinge strictly inside the outer page under a strong hit + drag.
            ax=.5f+.365f*(float)Math.tanh((ax-.5)*2.12);
            ay=.5f+.365f*(float)Math.tanh((ay-.5)*2.12);
            if(wide){ox[i]=w*ey;oy[i]=h*(1-ex);ix[i]=w*ay;iy[i]=h*(1-ax);}
            else{ox[i]=w*ex;oy[i]=h*ey;ix[i]=w*ax;iy[i]=h*ay;}
        }
        for(int i=0;i<4;i++){
            int j=(i+1)&3;
            float depth=.20f+.055f*breath+.12f*amp*accent+.045f*energy[RAIN];
            float dx=ix[i]+(ox[i]-ix[i])*depth,dy=iy[i]+(oy[i]-iy[i])*depth;
            float ex=ix[j]+(ox[j]-ix[j])*depth,ey=iy[j]+(oy[j]-iy[j])*depth;
            int face=i==0?blend(c[5],c[6],.14f+energy[MUSIC]*.18f):i==1?blend(c[7],c[4],.12f+.25f*energy[TREES]):
                    i==2?blend(c[4],c[5],.17f+energy[FIRE]*.15f):blend(c[3],c[7],.45f);
            // Angle of each inside edge differs: this is a hinged page, not an instrument chart.
            g.begin(ox[i],oy[i]);g.line(ox[j],oy[j]);g.line(ex,ey);g.line(dx,dy);g.fill(face);
            g.begin(dx,dy);g.line(ex,ey);g.line(ix[j],iy[j]);g.line(ix[i],iy[i]);
            g.fill(blend(face,c[3],.41f+energy[GRAIN]*.11f));
            // The broad secondary ink face glides along the *outer* cut, independently
            // of the aperture. Opposite panels hand the accent from bass to treble.
            float fold=.40f+amp*(.19f*sin(time*1.04+i*1.79)+
                    (i%2==0?.12f*bass+.23f*attacks.beat():.11f*treble+.25f*attacks.note()));
            float ax=ox[i]+(ox[j]-ox[i])*fold,ay=oy[i]+(oy[j]-oy[i])*fold;
            g.begin(ox[i],oy[i]);g.line(ax,ay);g.line(ex,ey);g.line(dx,dy);
            g.fill(tint(i%2==0?c[3]:c[6],i%2==0?.17f:.13f));
        }
    }
}
