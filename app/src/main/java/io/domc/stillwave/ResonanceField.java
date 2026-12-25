package io.domc.stillwave;

/** The owner's asymmetric reference in its original 540 x 960 drawing coordinates.
 * This module produces the actual painted contours. It has no Android or audio dependency. */
final class ResonanceField {
    private static final float REF_W=540;
    private static final int COUNT=11,POINTS=100;
    // x, y, radius, profile, ink index
    private static final int[][] FORMS={
        {169,247,62,0,0},{347,208,19,4,2},{423,301,43,3,4},{88,367,28,2,1},
        {270,390,69,2,1},{444,430,18,0,0},{148,535,42,3,5},{354,562,58,0,0},
        {83,633,18,4,2},{243,651,27,1,3},{450,665,18,2,1}
    };
    // Visual size only: use the original radius for motion and audio-band selection.
    // Order matches the approved «Баланс» rendering, including its six larger satellites.
    private static final float[] VISUAL_SCALE={1.5f,2.45f,1.5f,2.25f,1.5f,2.6f,1.83f,1.5f,2.6f,1.5f,2.6f};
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
        if(!geometryReady||!Float.isFinite(x)||!Float.isFinite(y))return;
        x=bound(x,0,width);y=bound(y,0,height);
        waveAge=0;waveU=width>height?1-y/height:x/width;waveV=width>height?x/width:y/height;
    }
    private int tone(int argb,float dim){
        if(!night)return argb;
        return 0xff000000|(Math.round((argb>>16&255)*dim)<<16)|(Math.round((argb>>8&255)*dim)<<8)|Math.round((argb&255)*dim);
    }
    private final float[] cx=new float[COUNT],cy=cx.clone(),ox=cx.clone(),oy=cx.clone();
    private final float[] left=cx.clone(),right=cx.clone(),top=cx.clone(),bottom=cx.clone();
    private final float[] restX=cx.clone(),restY=cx.clone(),restPhi=cx.clone(),paintPhi=cx.clone();
    private final Body[] bodies=new Body[COUNT];
    private float width,height,insetLeft,insetTop,insetRight,insetBottom;
    private int held=-1;
    private boolean geometryReady,heldDisturbed;
    private float contactX,contactY,pointerX,pointerY,heldPhi,heldX,heldY;
    private long lastMove;
    /** Transient spring offsets from the immutable, gently moving rest pose. All geometry
     * is in device pixels and this state is deliberately never serialized. */
    private static final class Body {
        float x,y,vx,vy,turn,angularVelocity,blend;
        final float[] localX=new float[POINTS],localY=new float[POINTS];
        void clear(){x=y=vx=vy=turn=angularVelocity=blend=0;}
        boolean live(){return x!=0||y!=0||turn!=0||blend!=0||vx!=0||vy!=0||angularVelocity!=0;}
    }
    ResonanceField(){for(int i=0;i<COUNT;i++)bodies[i]=new Body();reset();}
    void reset(){resetPhysics();waveAge=WAVE_END;}
    void resetPhysics(){held=-1;for(Body b:bodies)b.clear();}
    void snapReleased(){for(int i=0;i<COUNT;i++)if(i!=held)bodies[i].clear();}
    boolean insets(float l,float t,float r,float b){
        if(!Float.isFinite(l)||!Float.isFinite(t)||!Float.isFinite(r)||!Float.isFinite(b))return false;
        if(insetLeft==l&&insetTop==t&&insetRight==r&&insetBottom==b)return false;
        insetLeft=l;insetTop=t;insetRight=r;insetBottom=b;
        // A captured contour has pixel dimensions suited to the old safe strip. Drop it
        // and reject hits until the first draw in the new strip rather than clip it.
        resetPhysics();geometryReady=false;return true;
    }
    boolean recovering(){for(int i=0;i<COUNT;i++)if(i!=held&&bodies[i].live())return true;return false;}
    /** A damped 2D and angular Hooke spring, substepped at <= 1/120 s. Starts with
     * the bounded velocity of the release and settles exactly, never an idle loop. */
    void stepPhysics(float seconds){
        float dt=bound(seconds,0,.09f);if(dt<=0)return;
        int n=(int)Math.ceil(dt*120);float h=dt/n,drag=night?15f:11.5f;
        for(int i=0;i<COUNT;i++){
            Body b=bodies[i];if(i==held||!b.live())continue;
            for(int j=0;j<n;j++){
                b.vx+=(-105*b.x-drag*b.vx)*h;b.vy+=(-105*b.y-drag*b.vy)*h;
                b.angularVelocity+=(-100*b.turn-drag*b.angularVelocity)*h;
                b.x+=b.vx*h;b.y+=b.vy*h;b.turn+=b.angularVelocity*h;
            }
            b.blend*=Math.exp(-dt*9.5f);
            float eps=Math.max(.15f,.00055f*Math.min(width,height));
            if(Math.abs(b.x)<eps&&Math.abs(b.y)<eps&&Math.abs(b.turn)<.003f&&
                    Math.abs(b.vx)<eps*8&&Math.abs(b.vy)<eps*8&&Math.abs(b.angularVelocity)<.035f&&b.blend<.002f)b.clear();
        }
    }
    /** Top-to-bottom in paint order. Crossing test uses the visible polygon, not an oversize circle. */
    int hit(float x,float y){
        if(!geometryReady||!Float.isFinite(x)||!Float.isFinite(y)||width<=insetLeft+insetRight||height<=insetTop+insetBottom)return -1;
        for(int i=COUNT-1;i>=0;i--){
            float dx=x-cx[i],dy=y-cy[i];
            // Include the antialiased edge by at most one device pixel.
            if(dx<left[i]-1||dx>right[i]+1||dy<top[i]-1||dy>bottom[i]+1)continue;
            boolean inside=false;
            for(int j=0,k=POINTS-1;j<POINTS;k=j++){
                float a=py[i][j],b=py[i][k],ex=px[i][k]-px[i][j],ey=b-a;
                float ux=dx-px[i][j],uy=dy-a,t=bound((ux*ex+uy*ey)/Math.max(.0001f,ex*ex+ey*ey),0,1);
                float edgeX=ux-t*ex,edgeY=uy-t*ey;
                if(edgeX*edgeX+edgeY*edgeY<=1)return i;
                if((a>dy)!=(b>dy)&&ux<ex*(dy-a)/(b-a))inside=!inside;
            }
            if(inside)return i;
        }
        return -1;
    }
    boolean beginDrag(float x,float y,long now){
        endDrag(false,now,false);held=hit(x,y);if(held<0)return false;
        int i=held;Body b=bodies[i];heldPhi=paintPhi[i];heldDisturbed=b.live();
        double c=Math.cos(heldPhi),s=Math.sin(heldPhi);
        // Capture the exact painted contour in its own local frame and the local contact.
        // Freeze morphing of this one silhouette until release, so a petal cannot slide
        // out from under a stationary finger while the underlying sonic pose evolves.
        for(int j=0;j<POINTS;j++){
            b.localX[j]=(float)(c*px[i][j]+s*py[i][j]);
            b.localY[j]=(float)(-s*px[i][j]+c*py[i][j]);
        }
        float gx=x-cx[i],gy=y-cy[i];
        contactX=(float)(c*gx+s*gy);contactY=(float)(-s*gx+c*gy);
        pointerX=x;pointerY=y;heldX=cx[i];heldY=cy[i];lastMove=now;
        b.vx=b.vy=b.angularVelocity=0;b.blend=1;
        return true;
    }
    private static float bound(float v,float lo,float hi){return hi<lo?(hi+lo)/2:Math.max(lo,Math.min(hi,v));}
    private static float angleBetween(float a,float b){return (float)Math.atan2(Math.sin(a-b),Math.cos(a-b));}
    void dragTo(float x,float y,long now,boolean animate){
        if(held<0)return;
        if(!Float.isFinite(x)||!Float.isFinite(y)){endDrag(false,now,false);return;}
        int i=held;Body b=bodies[i];float dx=x-pointerX,dy=y-pointerY;
        if(dx==0&&dy==0)return;
        float dt=bound((now-lastMove)*.001f,.008f,.12f),oldPhi=heldPhi;
        float r=(float)Math.hypot(contactX,contactY);
        float radius=0;
        for(int j=0;j<POINTS;j++)radius=Math.max(radius,(float)Math.hypot(b.localX[j],b.localY[j]));
        float lever=bound(r/Math.max(1,radius),0,1);
        // A center grab translates. At the tip, tangential dragging redirects the lever
        // about the finger, while a radial motion is a translation. The clamped angle
        // increment prevents an implausible spin from a discontinuous input event.
        if(animate&&lever>.12f){
            double c=Math.cos(heldPhi),s=Math.sin(heldPhi);
            float gx=(float)(c*contactX-s*contactY),gy=(float)(s*contactX+c*contactY);
            float torque=angleBetween((float)Math.atan2(gy+dy,gx+dx),(float)Math.atan2(gy,gx));
            float grip=bound((lever-.12f)/.62f,0,1);
            // The elastic tether also tugs the center toward its moving rest, creating
            // a small natural torque when the center trails an off-center contact.
            float tether=cross(gx,gy,restX[i]-heldX,restY[i]-heldY)/Math.max(1,r*r);
            heldPhi+=bound(grip*(torque*.96f-tether*dt*.36f),-.45f,.45f);
            heldPhi=angleBetween(heldPhi,0);
        }
        pointerX=x;pointerY=y;
        double c=Math.cos(heldPhi),s=Math.sin(heldPhi);
        float wantedX=(float)(x-c*contactX+s*contactY),wantedY=(float)(y-s*contactX-c*contactY);
        float l=0,rgt=0,t=0,bot=0;
        for(int j=0;j<POINTS;j++){
            float fx=(float)(b.localX[j]*c-b.localY[j]*s),fy=(float)(b.localX[j]*s+b.localY[j]*c);
            l=Math.min(l,fx);rgt=Math.max(rgt,fx);t=Math.min(t,fy);bot=Math.max(bot,fy);
        }
        float nextX=bound(wantedX,insetLeft-l,width-insetRight-rgt),nextY=bound(wantedY,insetTop-t,height-insetBottom-bot);
        float maxVelocity=Math.min(width,height)*2.8f;
        b.vx=bound(.35f*b.vx+.65f*(nextX-heldX)/dt,-maxVelocity,maxVelocity);
        b.vy=bound(.35f*b.vy+.65f*(nextY-heldY)/dt,-maxVelocity,maxVelocity);
        b.angularVelocity=bound(.35f*b.angularVelocity+.65f*angleBetween(heldPhi,oldPhi)/dt,-5,5);
        heldX=nextX;heldY=nextY;b.x=heldX-restX[i];b.y=heldY-restY[i];b.turn=angleBetween(heldPhi,restPhi[i]);lastMove=now;
    }
    private static float cross(float ax,float ay,float bx,float by){return ax*by-ay*bx;}
    void endDrag(boolean release,long now,boolean animate){
        if(held<0)return;
        Body b=bodies[held];
        if(!release||!animate){b.clear();}
        else{
            // Holding still before lifting must not preserve a stale throw velocity.
            float f=(float)Math.exp(-Math.max(0,now-lastMove)*.018);
            b.vx*=f;b.vy*=f;b.angularVelocity*=f;
            b.turn=angleBetween(heldPhi,restPhi[held]);
            // Releasing an already returning body with no new pointer movement must
            // resume from this pose. In contrast an untouched static body needs no clock.
            if(!heldDisturbed&&Math.abs(b.x)<.05f&&Math.abs(b.y)<.05f&&Math.abs(b.turn)<.0005f
                    &&Math.abs(b.vx)<.05f&&Math.abs(b.vy)<.05f&&Math.abs(b.angularVelocity)<.005f)b.clear();
        }
        held=-1;
    }
    void draw(ImmersionArt.Ink ink,float w,float h){
        if(w<=0||h<=0){geometryReady=false;return;}
        int bg=tone(paper,.24f);ink.sky(w,h,bg,bg,bg);
        boolean wide=w>h;
        if(width!=w||height!=h)resetPhysics();
        width=w;height=h;
        // Keep the approved 540×1200 portrait anchors unchanged within its design
        // margins; in a smaller usable window compress the field, not individual
        // centers against the same edge. In landscape the reference rotates
        // in screen coordinates (x = v, y = 1-u), but system insets remain physical.
        float shortMargin=.03f,lead=.14f,trail=.08f;
        float nominalL=wide?lead:shortMargin,nominalR=wide?trail:shortMargin;
        float nominalT=wide?shortMargin:lead,nominalB=wide?shortMargin:trail;
        float trimL=Math.max(0,insetLeft-w*nominalL),trimR=Math.max(0,insetRight-w*nominalR);
        float trimT=Math.max(0,insetTop-h*nominalT),trimB=Math.max(0,insetBottom-h*nominalB);
        float stageW=Math.max(0,w-(trimL+trimR)/(1-nominalL-nominalR));
        float stageH=Math.max(0,h-(trimT+trimB)/(1-nominalT-nominalB));
        float originX=trimL+(w-stageW)*nominalL,originY=trimT+(h-stageH)*nominalT;
        // Tight long axes leave less room between rows. Limit radius and drift together.
        float unit=Math.min((wide?stageH:stageW)/REF_W,(wide?stageW:stageH)/1100f);
        double fx=270+108*Math.sin(angle),fy=444+135*Math.cos(angle);
        float amp=calm*(night?.27f:1);
        float waveX=(wide?waveV:waveU)*w,waveY=(wide?1-waveU:waveV)*h;
        for(int i=0;i<COUNT;i++){
            int[] spec=FORMS[i];int r0=spec[2],kind=spec[3];
            double dx=spec[0]-fx,dy=spec[1]-fy,rho=Math.hypot(dx,dy);
            // The approved asymmetric spacing now occupies the native artwork rather than
            // retaining the video mockup's large empty footer.
            float ax=spec[0]/REF_W,ay=.19f+.70f*(spec[1]-208)/457f;
            float anchorX=originX+(wide?ay:ax)*stageW,anchorY=originY+(wide?1-ax:ay)*stageH;
            double phase=4*angle-rho*.026+i*.11,c=Math.cos(phase),s=Math.sin(phase),wave=(1+c)*.5;
            double drift=9+19*(1-Math.min(1,r0/70.0));
            float u=(float)((drift*Math.sin(2*angle+i*1.72)+11*s*dx/Math.max(1,rho))*unit);
            float v=(float)((drift*.7*Math.cos(2*angle-i*.89)+11*s*dy/Math.max(1,rho))*unit);
            ox[i]=(wide?v:u)*amp;oy[i]=(wide?-u:v)*amp;
            if(waveAge<WAVE_END&&unit>0){
                double rx=anchorX+ox[i]-waveX,ry=anchorY+oy[i]-waveY;
                double dist=Math.hypot(rx,ry),q=(dist/unit-275*waveAge)/54;
                double push=amp*unit*21*Math.exp(-q*q)*(1-waveAge/WAVE_END)/Math.max(1,dist);
                ox[i]+=rx*push;oy[i]+=ry*push;
            }
            // Large bodies swell to bass; small pieces respond to the high attack. Fixed colors never strobe.
            double pulse=(r0>=40?.115*bass+.09*attacks.beat():.085*treble+.12*attacks.note());
            double r=r0*unit*VISUAL_SCALE[i]*(.96+amp*(-.11+.22*wave+pulse))*(1+amp*.04*Math.sin(angle+i));
            double phi=amp*(.55*s+.27*treble*Math.sin(i+.4))+i*.53-(wide?Math.PI/2:0);
            restPhi[i]=(float)phi;
            Body b=bodies[i];
            double baseC=Math.cos(phi),baseS=Math.sin(phi),stretch=1+amp*(.12*c+.052*accent);
            double visualPhi=held==i?heldPhi:phi+b.turn;
            paintPhi[i]=(float)visualPhi;
            double cs=Math.cos(visualPhi),sn=Math.sin(visualPhi);
            wave=.5+amp*(wave-.5);
            float restL=0,restR=0,restT=0,restB=0;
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
                double a=r*rad*COS[j]*stretch,baseY=r*rad*SIN[j]/stretch;
                float rx=(float)(a*baseC-baseY*baseS),ry=(float)(a*baseS+baseY*baseC);
                restL=Math.min(restL,rx);restR=Math.max(restR,rx);restT=Math.min(restT,ry);restB=Math.max(restB,ry);
                float blend=held==i?1:b.blend;
                if(held==i&&!heldDisturbed&&(Math.abs(b.localX[j]-a)>.05||Math.abs(b.localY[j]-baseY)>.05))heldDisturbed=true;
                a+=(b.localX[j]-a)*blend;
                double yy=baseY;
                yy+=(b.localY[j]-yy)*blend;
                float dxp=(float)(a*cs-yy*sn),dyp=(float)(a*sn+yy*cs);
                px[i][j]=dxp;py[i][j]=dyp;
                left[i]=Math.min(left[i],dxp);right[i]=Math.max(right[i],dxp);
                top[i]=Math.min(top[i],dyp);bottom[i]=Math.max(bottom[i],dyp);
            }
            restX[i]=bound(anchorX+ox[i],insetLeft-restL,w-insetRight-restR);
            restY[i]=bound(anchorY+oy[i],insetTop-restT,h-insetBottom-restB);
            float x=cx[i]=bound(held==i?heldX:restX[i]+b.x,insetLeft-left[i],w-insetRight-right[i]);
            float y=cy[i]=bound(held==i?heldY:restY[i]+b.y,insetTop-top[i],h-insetBottom-bottom[i]);
            if(held==i){heldX=x;heldY=y;b.x=x-restX[i];b.y=y-restY[i];}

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
        geometryReady=true;
    }
}
