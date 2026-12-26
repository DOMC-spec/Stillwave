package io.domc.stillwave;

/** Test the pictures and interaction, not the data structures producing them. */
final class ImmersionStylesTest {
    static class Ink implements ImmersionArt.Ink {
        float minX=Float.POSITIVE_INFINITY,minY=minX,maxX=-minX,maxY=-minX;
        int cubics,lines,fills,dots,strokes;
        void at(float x,float y){minX=Math.min(minX,x);minY=Math.min(minY,y);maxX=Math.max(maxX,x);maxY=Math.max(maxY,y);}
        public void sky(float w,float h,int a,int b,int c){}
        public void begin(float x,float y){at(x,y);}
        public void line(float x,float y){lines++;at(x,y);}
        public void cubic(float a,float b,float c,float d,float x,float y){cubics++;at(x,y);}
        public void fill(int c){fills++;}
        public void stroke(int c,float w){strokes++;}
        public void disc(float x,float y,float r,int c){dots++;at(x-r,y-r);at(x+r,y+r);}
    }
    static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
    static Ink sample(ImmersionArt a){Ink g=new Ink();a.draw(g,360,760,2);return g;}
    static void attacks(){
        // A held tone may keep a fold bent, but may not invent repeated beats.
        ImmersionArt.Accents a=new ImmersionArt.Accents();
        for(int i=0;i<5;i++)a.accept(.03f,.64f,0,.75f);
        float hit=a.beat();ok(hit>.12f&&a.note()<.01f,"a bass onset opens independently of a treble note");
        for(int i=0;i<120;i++)a.accept(.03f,.64f,0,.75f);
        ok(a.beat()<hit*.10f,"held bass is not a new beat");
        for(int i=0;i<5;i++)a.accept(.03f,.64f,.57f,.75f);
        ok(a.note()>.12f&&a.beat()<hit*.10f,"high transient accents the fold without a false bass beat");
    }
    static void release(){
        for(boolean print:new boolean[]{false,true}){
            ImmersionArt a=ReactiveArtTest.art("focus"),neutral=ReactiveArtTest.art("focus");
            a.printed(print);neutral.printed(print);a.aim(1,-.8f);
            for(int i=0;i<30;i++){a.advance(.033f,.5f,.2f,.3f,.62f);neutral.advance(.033f,.5f,.2f,.3f,.62f);}
            double displaced=ReactiveArtTest.diff(ReactiveArtTest.plot(a,2),ReactiveArtTest.plot(neutral,2));
            a.release();
            a.advance(.033f,.5f,.2f,.3f,.62f);neutral.advance(.033f,.5f,.2f,.3f,.62f);
            ok(ReactiveArtTest.diff(ReactiveArtTest.plot(a,2),ReactiveArtTest.plot(neutral,2))>.8*displaced,"drag release must not snap");
            for(int i=0;i<165;i++){a.advance(.033f,.5f,.2f,.3f,.62f);neutral.advance(.033f,.5f,.2f,.3f,.62f);}
            ok(ReactiveArtTest.diff(ReactiveArtTest.plot(a,2),ReactiveArtTest.plot(neutral,2))<.2,"release returns to its own flowing center");
        }
    }
    static void printMotion(){
        for(String id:ReactiveArtTest.IDS){
            for(int ch=0;ch<4;ch++){
                ImmersionArt a=ReactiveArtTest.art(id);a.printed(true);
                ImmersionArtTest.Geometry before=ReactiveArtTest.plot(a,2);
                ReactiveArtTest.feed(a,ch,1);double attack=ReactiveArtTest.diff(before,ReactiveArtTest.plot(a,2));
                ReactiveArtTest.feed(a,ch,15);double held=ReactiveArtTest.diff(before,ReactiveArtTest.plot(a,2));
                ok(attack<6&&held>.3&&held>attack,id+" print reacts smoothly to channel "+ch);
            }
            ImmersionArt a=ReactiveArtTest.art(id);a.printed(true);
            a.aim(1,-1);
            for(int i=0;i<140;i++){
                a.advance(1f/30,.94f,.99f,.94f,.98f);
                for(int[] wh:new int[][]{{360,760},{760,360}}){
                    ImmersionArtTest.Geometry g=new ImmersionArtTest.Geometry();g.reset();a.draw(g,wh[0],wh[1],i/30f);
                    ok(g.left>=1&&g.top>=1&&g.right<=wh[0]-1&&g.bottom<=wh[1]-1,id+" print hinge cut off in drag at "+i);
                }
            }
        }
    }
    static void printNight(){
        ImmersionArt a=ReactiveArtTest.art("walk"),b=ReactiveArtTest.art("walk");
        a.printed(true);b.printed(true);b.night(true);
        ImmersionArtTest.Geometry day0=ReactiveArtTest.plot(a,2),night0=ReactiveArtTest.plot(b,2);
        for(int i=0;i<36;i++){a.advance(.033f,.6f,.68f,.44f,.67f);b.advance(.033f,.6f,.68f,.44f,.67f);}
        double day=ReactiveArtTest.diff(day0,ReactiveArtTest.plot(a,2)),night=ReactiveArtTest.diff(night0,ReactiveArtTest.plot(b,2));
        ok(night<day*.55,"night print limits travel");
        for(int pixel:ImmersionArtTest.pixels(ImmersionArtTest.render(b,180,360,2)))
            for(int shift=0;shift<=16;shift+=8)ok(((pixel>>>shift)&255)<70,"night ink is restrained");
        int[] last=null;
        for(int i=0;i<30;i++){
            int level=i%2;a.advance(.033f,level,level,level,level);
            int[] now=ImmersionArtTest.pixels(ImmersionArtTest.render(a,128,200,2+i*.033f));
            if(last!=null){
                int changed=0;double sum=0;
                for(int j=0;j<last.length;j++){
                    int x=now[j],y=last[j];
                    double delta=.2126*(((x>>>16)&255)-((y>>>16)&255))
                        +.7152*(((x>>>8)&255)-((y>>>8)&255))+.0722*((x&255)-(y&255));
                    sum+=delta;if(Math.abs(delta)>64)changed++;
                }
                ok(changed<now.length*.12&&Math.abs(sum)<255*now.length*.015,"full-frame flash in print");
            }
            last=now;
        }
    }
    static void lofiRelief(){
        float[] mix=new float[MixProfile.KEYS.length];java.util.Arrays.fill(mix,.62f);
        for(String id:new String[]{"focus","walk"})for(boolean print:new boolean[]{false,true}){
            double day=0;
            for(boolean night:new boolean[]{false,true}){
                ImmersionArt a=new ImmersionArt(MixProfile.KEYS),b=new ImmersionArt(MixProfile.KEYS);
                for(ImmersionArt art:new ImmersionArt[]{a,b}){
                    art.update(id,false,art==b,.8f,mix,false);art.printed(print);art.night(night);
                }
                for(int i=0;i<60;i++)for(ImmersionArt art:new ImmersionArt[]{a,b})
                    art.advance(.033f,.5f,.64f,.28f,.8f);
                double displacement=ReactiveArtTest.diff(ReactiveArtTest.plot(a,2),ReactiveArtTest.plot(b,2));
                if(!night){day=displacement;ok(day>4,id+" lo-fi relief must be legible without color: "+day);}
                else{
                    ok(displacement<day*.55,id+" night lo-fi relief amplitude");
                    for(int pixel:ImmersionArtTest.pixels(ImmersionArtTest.render(b,180,360,2)))
                        for(int shift=0;shift<=16;shift+=8)ok(((pixel>>>shift)&255)<70,"lo-fi night channel too bright");
                }
            }
        }
    }
    static void orbitPalette(ImmersionArt a){
        a.printPalette(0xff330b34,0xffffafd5,0xffffa4ec,0xffb7bfff,0xfff44fbc,0xffa51b7a,0xffa855a5);
    }
    static void orbitReference(){
        ImmersionArt a=ReactiveArtTest.art("focus");a.printed(true);orbitPalette(a);
        Ink exact=new Ink(){
            @Override public void sky(float w,float h,int x,int y,int z){ok(x==0xff330b34&&x==y&&y==z,"flat approved paper");}
            @Override public void disc(float x,float y,float r,int c){
                if(dots==0)ok(Math.abs(x-112)<.01&&Math.abs(y-164)<.01&&r==8&&c==0xffffafd5,"first orbit reference anchor and pink palette");
                super.disc(x,y,r,c);
            }
            @Override public void stroke(int c,float w){
                if(strokes==0)ok(c==0xffffafd5&&w==16,"reference outer arc color and thickness");
                super.stroke(c,w);
            }
        };
        a.draw(exact,376,794,0);
        ok(exact.strokes==15&&exact.dots==11,"reference topology");
        for(int[] wh:new int[][]{{360,760},{760,360},{320,320}}){
            a.printInsets(18,96,23,63);
            a.aim(1,-1);a.ripple(.6f,.45f);
            for(int i=0;i<60;i++){
                a.advance(.033f,1,1,1,1);
                ImmersionArtTest.Geometry g=new ImmersionArtTest.Geometry();g.reset();
                a.draw(g,wh[0],wh[1],i*.033f);
                ok(g.left>=18&&g.top>=96&&g.right<=wh[0]-23&&g.bottom<=wh[1]-63,"safe area under meter and drag");
            }
        }
        a.printInsets(0,490,0,490);
        Ink empty=new Ink();a.draw(empty,360,760,0);
        ok(empty.dots==0&&empty.strokes==0,"no room: paper only, not overlapping controls");
    }
    public static void main(String[] args) throws Exception {lofiRelief();orbitReference();
        attacks();release();printMotion();printNight();
        ImmersionArt a=ReactiveArtTest.art("focus");
        Ink silk=sample(a);
        ok(silk.cubics>0&&silk.dots==0,"default is a continuous sheet without orbit particles");
        ok(silk.maxY-silk.minY>655&&silk.maxX-silk.minX>245,"composition uses portrait height and width");
        ok(a.printed(true),"can select the alternative visual");
        Ink printed=sample(a);
        ok(printed.cubics>0&&printed.fills==0&&printed.strokes==15&&printed.dots==11,"approved 12 orbit clusters contain 15 open arcs and 11 dots");
        ok(printed.maxY-printed.minY>490&&printed.maxX-printed.minX>245,"print uses portrait height and width");
        ok(!a.printed(true)&&a.printed(false),"style changes are idempotent and reversible");
        if(args.length>0){
            a.printed(true);orbitPalette(a);
            javax.imageio.ImageIO.write(ImmersionArtTest.render(a,393,873,0),"png",new java.io.File(args[0]));
        }
        System.out.println("PASS: two large distinct compositions; approved orbit clusters, separated onsets, spring release, four live bands and bounded art, restrained night and nonflashing print.");
    }
}
