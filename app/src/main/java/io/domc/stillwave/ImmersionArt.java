package io.domc.stillwave;

/** Two original full-screen compositions. The independent layer mix sets
 * the material; the recent audible envelope bends a continuous sheet or moves ink orbits.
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
        float amp=(night?.26f:1f)*(scene==SLEEP?.68f:1f);
        double speed=scene==SLEEP?.19:scene==COAST?.41:scene==WALK?.69:.52;
        double time=(t+winding*.72)*speed;
        if(print){orbits(g,w,h,time,amp);return;}
        g.sky(w,h,c[0],c[1],c[2]);
        silk(g,w,h,time,amp,c);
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
    /** The approved print composition is twelve asymmetric clusters of round ink arcs
     * and dots. Canonical portrait coordinates are 360 x 620. Rotating that sheet
     * follows the long axis in landscape rather than introducing a second design. */
    private static final class Mark {
        final float r,x,y,start,sweep,width;
        final int ink;
        final boolean dot;
        Mark(float r,float x,float y,float start,float sweep,float width,int ink,boolean dot){
            this.r=r;this.x=x;this.y=y;this.start=start;this.sweep=sweep;
            this.width=width;this.ink=ink;this.dot=dot;
        }
    }
    private static Mark arc(float r,float start,float end,int ink,float width){
        return new Mark(r,0,0,start,end-start,width,ink,false);
    }
    private static Mark dot(float x,float y,float r,int ink){
        return new Mark(r,x,y,0,0,0,ink,true);
    }
    private static final class Cluster {
        final float x,y,angle,bound;
        final Mark[] marks;
        Cluster(float x,float y,float angle,Mark... marks){
            this.x=x;this.y=y;this.angle=angle;this.marks=marks;
            float b=0;
            for(Mark m:marks)b=Math.max(b,m.dot?(float)Math.hypot(m.x,m.y)+m.r:m.r*1.03f+m.width*.5f);
            bound=b;
        }
    }
    private static final Cluster[] ORBITS={
        new Cluster(104,96,-16,arc(77,8,212,1,16),arc(51,62,326,2,12),arc(25,198,402,3,11),dot(0,0,8,1)),
        new Cluster(277,178,27,arc(47,198,421,5,17),arc(24,18,176,3,10),dot(4,2,6,2)),
        new Cluster(72,260,5,arc(30,194,365,4,12),dot(21,19,7,2)),
        new Cluster(205,330,-40,arc(92,14,205,2,21),arc(62,202,413,3,15),arc(37,-60,118,1,13),dot(0,0,12,4)),
        new Cluster(60,440,19,arc(39,70,315,6,11),arc(18,215,390,1,9)),
        new Cluster(292,454,-58,arc(30,-30,180,4,10),dot(-21,24,8,3)),
        new Cluster(151,539,-12,arc(57,15,254,5,18),arc(31,130,369,1,11),dot(0,0,7,2)),
        new Cluster(300,583,30,arc(29,20,240,3,12)),
        new Cluster(317,65,0,dot(0,0,9,3),dot(-19,13,4,1)),
        new Cluster(19,174,0,dot(0,0,5,6)),
        new Cluster(302,284,0,dot(0,0,7,1)),
        new Cluster(29,565,0,dot(0,0,8,4))
    };
    private final int[] orbitPalette={0xff19151e,0xffdabcf4,0xffeaacc7,0xfff4c5a5,0xffa78dbd,0xff77608a,0xff7f6380};
    void printPalette(int bg,int one,int two,int three,int four,int five,int six){
        orbitPalette[0]=bg;orbitPalette[1]=one;orbitPalette[2]=two;orbitPalette[3]=three;
        orbitPalette[4]=four;orbitPalette[5]=five;orbitPalette[6]=six;
    }
    private float insetL,insetT,insetR,insetB;
    void printInsets(float l,float t,float r,float b){
        insetL=Math.max(0,l);insetT=Math.max(0,t);insetR=Math.max(0,r);insetB=Math.max(0,b);
    }
    private int orbitColor(int i){return night?blend(0xff000000,orbitPalette[i],.24f):orbitPalette[i];}
    private static float inside(float n,float bound,float length){return Math.max(bound,Math.min(length-bound,n));}
    private final Sheet sheet=new Sheet();
    private static final class Sheet {
        float left,top,scale;
        boolean wide;
        float x(float x,float y){return left+scale*(wide?y:x);}
        float y(float x,float y){return top+scale*(wide?360-x:y);}
        void draw(Ink g,Mark m,float cx,float cy,float angle,float factor,int color){
            float r=m.r*factor;
            if(m.dot){
                float x=cx+factor*(m.x*cos(angle)-m.y*sin(angle));
                float y=cy+factor*(m.x*sin(angle)+m.y*cos(angle));
                g.disc(x(x,y),y(x,y),r*scale,color);return;
            }
            double a=angle+Math.toRadians(m.start),sweep=Math.toRadians(m.sweep);
            int steps=(int)Math.ceil(Math.abs(m.sweep)/45);
            double da=sweep/steps;
            float k=(float)(4.0/3*Math.tan(da/4));
            float px=cx+r*cos(a),py=cy+r*sin(a);
            g.begin(x(px,py),y(px,py));
            for(int i=0;i<steps;i++){
                double next=a+da;
                float nx=cx+r*cos(next),ny=cy+r*sin(next);
                float ax=px-k*r*sin(a),ay=py+k*r*cos(a);
                float bx=nx+k*r*sin(next),by=ny-k*r*cos(next);
                g.cubic(x(ax,ay),y(ax,ay),x(bx,by),y(bx,by),x(nx,ny),y(nx,ny));
                a=next;px=nx;py=ny;
            }
            g.stroke(color,m.width*factor*scale);
        }
    }
    private void orbits(Ink g,float w,float h,double time,float amp){
        int paper=orbitColor(0);
        g.sky(w,h,paper,paper,paper);
        boolean wide=w>h;
        float l=Math.max(8,insetL+4),r=Math.max(8,insetR+4);
        float t=Math.max(wide?48:68,insetT+4),b=Math.max(wide?48:106,insetB+4);
        float aw=w-l-r,ah=h-t-b;
        if(aw<=0||ah<=0)return;
        float bw=wide?620:360,bh=wide?360:620;
        sheet.wide=wide;sheet.scale=Math.min(aw/bw,ah/bh);
        sheet.left=l+(aw-bw*sheet.scale)/2;sheet.top=t+(ah-bh*sheet.scale)/2;
        for(int i=0;i<ORBITS.length;i++){
            Cluster cluster=ORBITS[i];
            float phase=i*.79f,sign=i%2==0?1:-1;
            float dx=amp*(3f*(sin(time*.68+phase)-sin(phase))+9*panX+5*envelope*sign+4*treble*cos(phase)+7*softness*sign);
            float dy=amp*(3f*(cos(time*.56+phase)-cos(phase))+9*panY+6*bass*cos(phase)+5*accent*sin(phase)+4*softness);
            float near=Math.max(0,1-(float)Math.hypot(sheet.x(cluster.x,cluster.y)/w-rippleX,sheet.y(cluster.x,cluster.y)/h-rippleY)*3);
            float pulse=amp*near*sin(PI*rippleLife)*rippleLife;
            dx+=pulse*sign*12;dy+=pulse*8;
            float angle=(float)Math.toRadians(cluster.angle+amp*(7*(sin(time*.54+phase)-sin(phase))+7*bass*sign+6*treble+3*attacks.note()+4*accent+21*softness*sign)+pulse*14);
            float size=1+amp*(.025f*(sin(time*.39+phase)-sin(phase))+.055f*envelope+.06f*bass+.04f*attacks.beat())+pulse*.04f;
            float bound=cluster.bound*size;
            float cx=inside(cluster.x+dx,bound,360),cy=inside(cluster.y+dy,bound,620);
            for(Mark mark:cluster.marks)sheet.draw(g,mark,cx,cy,angle,size,orbitColor(mark.ink));
        }
    }
}
