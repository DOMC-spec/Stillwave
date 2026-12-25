package io.domc.stillwave;

import java.util.Arrays;

/** Geometry, not paint colors, is the observable result of a meter or pointer change. */
final class ReactiveArtTest {
    static final String[] IDS={"focus","relax","sleep","nature","dawn","walk"};
    static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
    static ImmersionArt art(String id){
        ImmersionArt a=new ImmersionArt(MixProfile.KEYS);float[] mix=new float[MixProfile.KEYS.length];
        Arrays.fill(mix,.64f);a.update(id,id.equals("dawn"),.73f,mix);return a;
    }
    static ImmersionArtTest.Geometry plot(ImmersionArt a,float t){
        ImmersionArtTest.Geometry g=new ImmersionArtTest.Geometry();g.reset();a.draw(g,360,760,t);return g;
    }
    static double diff(ImmersionArtTest.Geometry a,ImmersionArtTest.Geometry b){
        ok(a.n==b.n,"stable geometry topology");double sum=0;
        for(int i=0;i<a.n;i+=2)sum+=Math.hypot(a.points[i]-b.points[i],a.points[i+1]-b.points[i+1]);
        return sum/(a.n/2);
    }
    static void feed(ImmersionArt a,int channel,int n){
        for(int i=0;i<n;i++)a.advance(1f/30,channel==0?.55f:0,channel==1?.55f:0,channel==2?.55f:0,channel==3?.55f:0);
    }
    static void bands(){
        for(String id:IDS){
            for(int ch=0;ch<4;ch++){
                ImmersionArt a=art(id);ImmersionArtTest.Geometry before=plot(a,2);
                feed(a,ch,1);double attack=diff(before,plot(a,2));feed(a,ch,15);
                double audible=diff(before,plot(a,2));
                ok(attack<audible&&audible>.3,id+" channel "+ch+" subvisible "+attack+" / "+audible);
                ok(attack<6,id+" unfiltered first attack "+attack);
            }
            ImmersionArt a=art(id),b=art(id);b.night(true);
            ImmersionArtTest.Geometry day=plot(a,0),night=plot(b,0);
            for(int i=0;i<60;i++){a.advance(1f/30,.8f,.9f,.6f,.99f);b.advance(1f/30,.8f,.9f,.6f,.99f);}
            // Night overlay is a separate rect, so compare each mode to its own baseline.
            ok(diff(night,plot(b,0))<.56*diff(day,plot(a,0)),id+" night motion should be gentler");
        }
        ImmersionArtTest.Geometry focus=plot(art("focus"),1),walk=plot(art("walk"),1);
        ok(diff(focus,walk)>10,"Walk shouldn't repalette Focus");
    }
    static void drag(){
        ImmersionArt a=art("walk"),b=art("walk");a.aim(1,-1);
        feed(a,1,24);feed(b,1,24);ok(diff(plot(a,2),plot(b,2))>3,"drag must move the print");
        a.aim(0,0);feed(a,2,70);feed(b,2,70);ok(diff(plot(a,2),plot(b,2))<.15,"reset returns same geometry");
        int paths=plot(a,2).paths;a.ripple(.6f,.45f);ok(plot(a,2).paths>paths,"tap adds a wave");
        feed(a,1,75);ok(plot(a,2).paths==paths,"tap settles");
        for(String id:IDS){
            a=art(id);a.aim(-1,1);
            for(int i=0;i<900;i++){
                a.advance(1f/30,(i%31)/30f,1,(i%15)/14f,.9f);
                if(i%11==0)for(int[] size:new int[][]{{360,800},{800,360},{360,360}}){
                    ImmersionArtTest.Geometry g=new ImmersionArtTest.Geometry();g.reset();a.draw(g,size[0],size[1],i/30f);
                    ok(g.left>=1&&g.top>=1&&g.right<=size[0]-1&&g.bottom<=size[1]-1,
                        id+" loud/drag crops at "+i+" "+size[0]+"/"+size[1]+": "+g.left+","+g.top+" .. "+g.right+","+g.bottom);
                    ok(g.paths<=90,"unbounded paths");
                }
            }
        }
    }
    static void screenContrast(){
        double maxArea=0,maxMeanChange=0;
        for(String id:IDS){
            ImmersionArt a=art(id);int[] last=null;
            for(int i=0;i<32;i++){
                float s=i%2==0?1:0; // Worst-case on/off input; no whole-screen light pumping.
                a.advance(1f/30,s,s,s,s);
                int[] now=ImmersionArtTest.pixels(ImmersionArtTest.render(a,128,200,i/30f));
                if(last!=null){
                    int large=0;double sum=0;
                    for(int j=0;j<last.length;j++){
                        int x=now[j],y=last[j];
                        double delta=.2126*(((x>>16)&255)-((y>>16)&255))
                            +.7152*(((x>>8)&255)-((y>>8)&255))+.0722*((x&255)-(y&255));
                        sum+=delta;if(Math.abs(delta)>64)large++;
                    }
                    maxArea=Math.max(maxArea,large/(double)now.length);
                    maxMeanChange=Math.max(maxMeanChange,Math.abs(sum)/(255*now.length));
                }
                last=now;
            }
        }
        ok(maxArea<.12&&maxMeanChange<.015,"full frame flashes on high contrast input");
        System.out.printf(java.util.Locale.ROOT,"Alternating meter raster: max area with luma jump >64/255 %.2f%%; max mean luma change %.3f%%.%n",100*maxArea,100*maxMeanChange);
    }
    public static void main(String[] args){bands();drag();screenContrast();System.out.println("PASS: 6 different meshes, 4 meter bands, smoothed attack, restrained night, bounded high-energy framing in 3 sizes, parallax, tap and reset.");}
}
