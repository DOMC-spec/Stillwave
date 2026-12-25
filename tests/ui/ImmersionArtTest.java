package io.domc.stillwave;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;

/** Exercise the same vector composition used on Android using the host JDK's rasterizer. */
public final class ImmersionArtTest {
    private static final String[] KEYS={"rain","ocean","forest","wind","white_noise","brown_noise","sleep_music","wake_music","pink_noise","storm","creek","fireplace","night_forest","window_rain","recorded_sleep","recorded_relax","sleep_recording","wake_recording"};
    static class Raster implements ImmersionArt.Ink {
        final BufferedImage image;
        final Graphics2D g;
        final Path2D.Float p=new Path2D.Float();
        Raster(int w,int h){
            image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            g=image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            float unit=Math.min(w,h)/360f;
            g.scale(unit,unit);
        }
        public void sky(float w,float h,int top,int horizon,int bottom){
            g.setPaint(new LinearGradientPaint(0f,0f,0f,h,new float[]{0f,.59f,1f},
                new Color[]{new Color(top),new Color(horizon),new Color(bottom)}));
            g.fill(new java.awt.geom.Rectangle2D.Float(0,0,w,h));
        }
        public void begin(float x,float y){p.reset();p.moveTo(x,y);}
        public void line(float x,float y){p.lineTo(x,y);}
        public void cubic(float a,float b,float c,float d,float x,float y){p.curveTo(a,b,c,d,x,y);}
        public void fill(int argb){p.closePath();g.setColor(new Color(argb,true));g.fill(p);}
        public void stroke(int argb,float width){g.setColor(new Color(argb,true));g.setStroke(new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(p);}
        public void disc(float x,float y,float r,int argb){g.setColor(new Color(argb,true));g.fill(new Ellipse2D.Float(x-r,y-r,2*r,2*r));}
    }
    static BufferedImage render(ImmersionArt art,int w,int h,float t){
        Raster r=new Raster(w,h);
        float unit=Math.min(w,h)/360f;
        art.draw(r,w/unit,h/unit,t);
        r.g.dispose();
        return r.image;
    }
    static int[] pixels(BufferedImage b){return b.getRGB(0,0,b.getWidth(),b.getHeight(),null,0,b.getWidth());}
    static void require(boolean value,String what){if(!value)throw new AssertionError(what);}
    /** Visible motion must involve the print itself, not just a few tiny particles. */
    static void visibleMotion(){
        ImmersionArt art=new ImmersionArt(KEYS);
        float[] mix=new float[KEYS.length]; Arrays.fill(mix,.55f);
        for(String scene:new String[]{"focus","relax","sleep","nature","dawn"}){
            art.update(scene,scene.equals("dawn"),.8f,mix);
            int[] a=pixels(render(art,240,400,2)),b=pixels(render(art,240,400,4));
            int moved=0;
            for(int i=0;i<a.length;i++){
                int delta=0;
                for(int s=0;s<24;s+=8)delta+=Math.abs(((a[i]>>s)&255)-((b[i]>>s)&255));
                if(delta>32)moved++;
            }
            require(moved>a.length*.022,scene+" only "+moved+" pixels changed visibly in two seconds");
        }
    }
    /** Observe the ink, not private phase parameters. Path endpoints/control hulls fit
     * the reading area even on a narrow phone and a wide rotated display. */
    static final class Geometry implements ImmersionArt.Ink{
        final float[] points=new float[18000];
        int n,paths; float left,top,right,bottom;
        void at(float x,float y){
            require(Float.isFinite(x)&&Float.isFinite(y),"finite geometry");
            points[n++]=x;points[n++]=y;left=Math.min(left,x);top=Math.min(top,y);
            right=Math.max(right,x);bottom=Math.max(bottom,y);
        }
        void reset(){n=0;paths=0;left=top=Float.MAX_VALUE;right=bottom=-Float.MAX_VALUE;}
        public void sky(float w,float h,int a,int b,int c){}
        public void begin(float x,float y){at(x,y);paths++;}
        public void line(float x,float y){at(x,y);}
        public void cubic(float a,float b,float c,float d,float x,float y){at(a,b);at(c,d);at(x,y);}
        public void fill(int argb){}
        public void stroke(int argb,float width){}
        public void disc(float x,float y,float r,int argb){at(x-r,y-r);at(x+r,y+r);}
    }
    static void fitAndContinuity(){
        Geometry a=new Geometry(),b=new Geometry();
        ImmersionArt art=new ImmersionArt(KEYS);
        float[] mix=new float[KEYS.length];Arrays.fill(mix,1);
        for(String scene:new String[]{"focus","relax","sleep","nature","dawn"}){
            art.update(scene,scene.equals("dawn"),1,mix);
            for(int[] size:new int[][]{{360,800},{800,360},{360,360}}){
                int w=size[0],h=size[1];
                for(int t=0;t<180;t+=3){
                    a.reset();art.draw(a,w,h,t);
                    require(a.left>=2&&a.top>=2&&a.right<=w-2&&a.bottom<=h-2,
                        scene+" crops its contour at "+t+"s, "+w+"x"+h+": "+a.left+","+a.top+" to "+a.right+","+a.bottom);
                    b.reset();art.draw(b,w,h,t+.036f);
                    require(a.n==b.n&&a.paths<=90,"bounded paths and no particle respawns");
                    for(int i=0;i<a.n;i++)
                        require(Math.abs(b.points[i]-a.points[i])<Math.min(w,h)*.019f,"no one-frame position jump");
                }
            }
        }
    }
    static double travel(ImmersionArt art){
        Geometry a=new Geometry(),b=new Geometry();
        double total=0;
        for(int t=0;t<120;t++){
            a.reset();art.draw(a,360,760,t);b.reset();art.draw(b,360,760,t+.1f);
            for(int i=0;i<a.n;i++)total+=Math.abs(b.points[i]-a.points[i]);
        }
        return total;
    }
    static void restrainedMotion(){
        ImmersionArt art=new ImmersionArt(KEYS);
        float[] mix=new float[KEYS.length];Arrays.fill(mix,.65f);
        double focus=0,sleep=0;
        for(String scene:new String[]{"focus","relax","sleep","nature","dawn"}){
            art.update(scene,scene.equals("dawn"),.9f,mix);
            art.night(false);double day=travel(art);art.night(true);double night=travel(art);
            require(night>0&&night<day*.52,scene+" night must also reduce motion, not only luminance");
            if(scene.equals("focus"))focus=day;if(scene.equals("sleep"))sleep=day;
        }
        require(sleep<focus*.65,"sleep should move more slowly than focus over two minutes");
    }
    static void motionPauses(){
        ImmersionArt.Motion clock=new ImmersionArt.Motion();
        clock.update(1000,true,true,true,true);
        require(clock.running()&&Math.abs(clock.seconds(2000)-1)<.001f,"real playback advances");
        boolean[][] blocked={{false,true,true,true},{true,false,true,true},{true,true,false,true},{true,true,true,false}};
        for(boolean[] p:blocked){
            clock.update(2000,p[0],p[1],p[2],p[3]);
            require(!clock.running()&&clock.seconds(6000)==1,"freeze on hide / reduced motion / pause / silence");
            clock.update(6000,true,true,true,true);
            require(clock.running()&&clock.seconds(6000)==1,"resume without jumping");
            clock=new ImmersionArt.Motion();clock.update(1000,true,true,true,true);
        }
    }
    public static void main(String[] args)throws Exception{
        ImmersionArt art=new ImmersionArt(KEYS);
        float[] silence=new float[KEYS.length];
        int[][] portraits=new int[4][];
        String[] scenes={"focus","relax","sleep","nature"};
        for(int i=0;i<scenes.length;i++){
            art.update(scenes[i],false,1f,silence);
            portraits[i]=pixels(render(art,200,400,0));
            for(int j=0;j<i;j++)require(!Arrays.equals(portraits[i],portraits[j]),"distinct scene: "+scenes[i]);
            for(int rgb:portraits[i])require((rgb&0xffffff)!=0,"no unpainted region");
        }
        art.update("relax",false,1f,silence);
        int[] baseline=pixels(render(art,260,150,0));
        for(int i=0;i<KEYS.length;i++){
            float[] one=new float[KEYS.length]; one[i]=.8f;
            require(art.update("relax",false,1f,one),"snapshot changed for "+KEYS[i]);
            require(!art.update("relax",false,1f,one),"identical snapshots do not invalidate");
            int[] now=pixels(render(art,260,150,0));
            require(!Arrays.equals(baseline,now),"mix layer influences composition: "+KEYS[i]);
            require(!Arrays.equals(now,pixels(render(art,260,150,4))),"time advances lit artwork: "+KEYS[i]);
            art.update("relax",false,0,one);
            require(Arrays.equals(baseline,pixels(render(art,260,150,0))),"mute removes layer energy");
        }
        art.update("sleep",true,1,silence);
        int[] dawn=pixels(render(art,260,150,0));
        art.update("sleep",false,1,silence);
        int[] day=pixels(render(art,260,150,0));
        require(!Arrays.equals(dawn,day),"wake session gets a dawn scene");
        require(art.night(true),"night mode engaged");
        int[] night=pixels(render(art,260,150,0));
        for(int i=0;i<day.length;i++)for(int shift=0;shift<=16;shift+=8)
            require(((night[i]>>shift)&255)<=((day[i]>>shift)&255)*.45+1,"night visibly dims each color channel");
        art.night(false);
        require(Arrays.equals(day,pixels(render(art,260,150,0))),"day colors restored exactly");
        visibleMotion();fitAndContinuity();restrainedMotion();motionPauses();
        System.out.println("Immersion: 4 scenes + wake, 18 mix layers, night luminance, lifecycle/reduced-motion clock");
        if(args.length>0){
            String[] ids={"focus","relax","sleep","nature","dawn"};
            for(String id:ids){
                float[] mix=new float[KEYS.length]; mix[1]=.42f;mix[2]=.35f;mix[3]=.4f;mix[6]=.55f;
                art.update(id,"dawn".equals(id),.86f,mix);
                javax.imageio.ImageIO.write(render(art,360,760,12),"png",new java.io.File(args[0],id+"-portrait.png"));
                javax.imageio.ImageIO.write(render(art,760,360,12),"png",new java.io.File(args[0],id+"-landscape.png"));
            }
        }
    }
}
