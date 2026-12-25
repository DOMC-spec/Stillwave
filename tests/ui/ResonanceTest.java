package io.domc.stillwave;

import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.PathIterator;

/** Capture exactly what the View paints, not hidden model coordinates. */
final class ResonanceTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static final class Ink implements ImmersionArt.Ink {
        final Path2D.Float[] forms=new Path2D.Float[11]; final int[] colors=new int[11];
        Path2D.Float path;int count,bg;
        public void sky(float w,float h,int a,int b,int c){count=0;bg=a;}
        public void begin(float x,float y){path=new Path2D.Float();path.moveTo(x,y);}
        public void line(float x,float y){path.lineTo(x,y);}
        public void cubic(float a,float b,float c,float d,float x,float y){path.curveTo(a,b,c,d,x,y);}
        public void fill(int color){path.closePath();forms[count]=path;colors[count++]=color;}
        public void stroke(int c,float w){}public void disc(float x,float y,float r,int c){}
        Rectangle2D box(int i){return forms[i].getBounds2D();}
    }
    static float[] vertex(Path2D.Float p,int n){
        PathIterator it=p.getPathIterator(null);float[] v=new float[6];
        for(int i=0;i<n;i++)it.next();it.currentSegment(v);return v;
    }
    static float[] center(Path2D.Float p){
        PathIterator it=p.getPathIterator(null);float[] v=new float[6];double x=0,y=0;int n=0;
        while(!it.isDone()){if(it.currentSegment(v)!=PathIterator.SEG_CLOSE){x+=v[0];y+=v[1];n++;}it.next();}
        return new float[]{(float)(x/n),(float)(y/n)};
    }
    static float direction(Path2D.Float p){float[] c=center(p),v=vertex(p,0);return (float)Math.atan2(v[1]-c[1],v[0]-c[0]);}
    static float deltaAngle(float a,float b){return (float)Math.atan2(Math.sin(a-b),Math.cos(a-b));}
    static void sameContour(Path2D.Float p,Path2D.Float q,float eps,String msg){
        for(int i=0;i<100;i++){float[] a=vertex(p,i),b=vertex(q,i);check(Math.hypot(a[0]-b[0],a[1]-b[1])<=eps,msg);}
    }
    static void oppositeTorqueAndRegrab(){
        for(int sign:new int[]{-1,1}){
            ResonanceField r=new ResonanceField();Ink ink=new Ink();r.draw(ink,540,960);
            Path2D.Float base=ink.forms[0];
            float[] c=center(base),v=vertex(base,0);float gx=.1f*c[0]+.9f*v[0],gy=.1f*c[1]+.9f*v[1];
            check(r.beginDrag(gx,gy,0),"tip grab clockwise/counterclockwise");
            for(int i=1;i<=12;i++){
                double a=sign*1.1*i/12;
                float x=c[0]+(float)((gx-c[0])*Math.cos(a)-(gy-c[1])*Math.sin(a));
                float y=c[1]+(float)((gx-c[0])*Math.sin(a)+(gy-c[1])*Math.cos(a));
                r.dragTo(x,y,i*16,true);r.draw(ink,540,960);
            }
            check(sign*deltaAngle(direction(ink.forms[0]),direction(base))>.52,"opposite tangential motion rotates in opposite direction");
            r.dragTo(240,630,230,true);r.draw(ink,540,960);Path2D.Float held=ink.forms[0];
            r.endDrag(true,230,true);r.draw(ink,540,960);sameContour(held,ink.forms[0],.02f,"release preserves last material pose");
            r.stepPhysics(.09f);r.draw(ink,540,960);
            Path2D.Float falling=ink.forms[0];c=center(falling);v=vertex(falling,0);
            gx=.2f*c[0]+.8f*v[0];gy=.2f*c[1]+.8f*v[1];
            check(r.hit(gx,gy)==0&&r.beginDrag(gx,gy,320),"regrab moving petal");
            r.draw(ink,540,960);sameContour(falling,ink.forms[0],.02f,"regrab does not snap");
            r.endDrag(true,320,true);
            int steps=0;while(r.recovering()&&steps++<187){r.stepPhysics(.016f);r.draw(ink,540,960);}
            check(!r.recovering()&&steps<187,"regrab spring settles within 3s");
            sameContour(base,ink.forms[0],0,"exact rest after regrab");
        }
    }
    static void safetyOnBadInputAndInsets(){
        ResonanceField r=new ResonanceField();Ink ink=new Ink();r.draw(ink,540,960);
        Path2D.Float initial=ink.forms[0];float[] c=center(initial);
        check(!r.beginDrag(Float.NaN,c[1],0),"nonfinite down rejected");
        for(float invalid:new float[]{Float.NaN,Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY}){
            check(r.beginDrag(c[0],c[1],0),"valid grab");
            r.dragTo(240,480,20,true);r.draw(ink,540,960);
            r.dragTo(invalid,480,30,true);r.endDrag(true,30,true);r.draw(ink,540,960);
            check(!r.recovering(),"invalid event must not leave recovery running");
            sameContour(initial,ink.forms[0],0,"invalid coordinate cancels exact pose");
        }
        for(boolean released:new boolean[]{false,true}){
            r.insets(0,0,0,0);r.draw(ink,540,960);c=center(ink.forms[0]);
            check(r.beginDrag(c[0],c[1],0),"drag before safe region shrinks");
            r.dragTo(240,480,20,true);r.draw(ink,540,960);
            if(released){r.endDrag(true,20,true);r.stepPhysics(.016f);r.draw(ink,540,960);}
            Path2D.Float held=ink.forms[0];
            r.insets(0,0,0,0);r.draw(ink,540,960);sameContour(held,ink.forms[0],0,"identical insets preserve pose");
            r.insets(0,440,0,440);
            check(!r.recovering()&&r.hit(240,480)==-1,"changed insets clear recovery and stale hit geometry");
            r.dragTo(300,535,32,true);r.endDrag(true,35,true);r.draw(ink,540,960);
            check(!r.recovering(),"old pointer cannot release into new viewport");
            for(int i=0;i<11;i++){Rectangle2D bounds=ink.box(i);
                check(bounds.getMinY()>=439.99&&bounds.getMaxY()<=520.01,"narrow safe strip must contain full body");}
        }
    }
    static void approvedBalance(){
        // Opaque-pixel extrema measured on the owner's «Баланс» 540×1200 preview.
        // Continuous, antialiased path edges lie just outside those pixels.
        int[][] boxes={{53,191,328,412},{296,187,400,291},{343,345,474,459},{30,450,154,586},
                {176,474,386,692},{374,567,480,678},{54,731,237,912},{283,796,448,966},
                {48,986,138,1061},{180,1000,267,1112},{388,1008,480,1122}};
        ResonanceField r=new ResonanceField();Ink ink=new Ink();r.insets(8,150,8,35);
        for(int i=0;i<30;i++)r.advance(1f/30,.26f,.42f,.20f,.30f);
        r.draw(ink,540,1200);check(ink.count==boxes.length,"all approved silhouettes present");
        for(int i=0;i<boxes.length;i++){
            int[] g=boxes[i];Rectangle2D b=ink.box(i);
            check(Math.abs(b.getMinX()-g[0])<2&&Math.abs(b.getMinY()-g[1])<2&&
                    Math.abs(b.getMaxX()-(g[2]+1))<2&&Math.abs(b.getMaxY()-(g[3]+1))<2,"balanced preview body "+i);
        }
    }
    static void responsiveBalance(){
        int[][] cases={{540,1200,8,150,8,35},{390,844,8,54,8,66},{540,960,0,0,0,0},
                {844,390,8,80,10,40},{640,220,8,83,12,70},{540,960,0,440,0,440},
                {300,300,10,100,10,40},{490,530,80,105,6,40}};
        for(int[] f:cases){
            ResonanceField r=new ResonanceField();Ink ink=new Ink();r.insets(f[2],f[3],f[4],f[5]);
            for(int k=0;k<180;k++){
                if(k>0)r.advance(.09f,1,1,1,1);
                r.draw(ink,f[0],f[1]);
                for(int i=0;i<11;i++){
                    Path2D.Float p=ink.forms[i];Rectangle2D b=ink.box(i);
                    check(b.getMinX()>=f[2]-.01&&b.getMinY()>=f[3]-.01&&b.getMaxX()<=f[0]-f[4]+.01&&
                            b.getMaxY()<=f[1]-f[5]+.01,"complete silhouette inside safe window");
                    float[] c=center(p);check(r.hit(c[0],c[1])==i,"every resting body independently hittable");
                    if(k%7!=0)continue;
                    // Sample the painted interior, not the bounding box; occasional edge
                    // contact is intentional, prolonged stacking/occlusion is not.
                    int inside=0,hidden=0;
                    for(int u=0;u<11;u++)for(int v=0;v<11;v++){
                        double x=b.getMinX()+b.getWidth()*(u+.5)/11,y=b.getMinY()+b.getHeight()*(v+.5)/11;
                        if(!p.contains(x,y))continue;
                        inside++;
                        for(int j=i+1;j<11;j++)if(ink.forms[j].contains(x,y)){hidden++;break;}
                    }
                    check(inside>0&&hidden<=.20*inside,"at least 80% of each sampled silhouette visible");
                }
            }
        }
    }
    public static void main(String[] args) throws Exception {
        approvedBalance();responsiveBalance();oppositeTorqueAndRegrab();safetyOnBadInputAndInsets();
        check(ImmersionStyle.saved(null,null)==ImmersionStyle.RESONANCE&&ImmersionStyle.saved(null,false)==ImmersionStyle.CLOTH&&ImmersionStyle.saved(null,true)==ImmersionStyle.PRINT,"unset vs explicitly stored legacy preference");
        check(ImmersionStyle.saved("resonance",true)==ImmersionStyle.RESONANCE&&ImmersionStyle.saved("print",false)==ImmersionStyle.PRINT&&ImmersionStyle.saved("cloth",true)==ImmersionStyle.CLOTH,"new style overrides legacy");

        ResonanceField r=new ResonanceField();Ink ink=new Ink();r.draw(ink,540,960);
        check(ink.count==11,"approved 11 bodies");
        if(args.length==1){ // Unscaled host raster for optional comparison against approved reference.
            java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(540,960,java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g=image.createGraphics();g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new java.awt.Color(ink.bg));g.fillRect(0,0,540,960);
            for(int i=0;i<11;i++){g.setColor(new java.awt.Color(ink.colors[i]));g.fill(ink.forms[i]);}
            g.dispose();javax.imageio.ImageIO.write(image,"png",new java.io.File(args[0]));
        }
        // Interior points from approved Asymmetric-0.png, not from production anchors.
        check(ink.forms[0].contains(168,247)&&ink.forms[4].contains(278,435)&&ink.forms[10].contains(425,833),"composition reference");
        check(ink.box(4).getWidth()>ink.box(1).getWidth()*2.2,"large and small bodies");
        check(ink.box(10).getCenterY()>.80*960&&ink.box(10).getMaxY()>.85*960,"lower composition occupies native view");
        Rectangle2D[] before=new Rectangle2D[11];
        for(int i=0;i<11;i++)before[i]=ink.box(i);
        check(r.hit(168,247)==0&&r.hit(10,900)==-1,"actual body or empty");
        // Grab near the first petal, then trace a tangential path. The same material point
        // must continue to be under the finger while the body rotates.
        float[] tip=vertex(ink.forms[0],0),ctr=center(ink.forms[0]);
        float gx=ctr[0]+.89f*(tip[0]-ctr[0]),gy=ctr[1]+.89f*(tip[1]-ctr[1]);
        check(r.beginDrag(gx,gy,0),"grab first petal");
        float oldAngle=direction(ink.forms[0]),dist=(float)Math.hypot(gx-ctr[0],gy-ctr[1]);
        for(int i=1;i<=16;i++){
            double a=1.6*i/16;
            float x=ctr[0]+(float)((gx-ctr[0])*Math.cos(a)-(gy-ctr[1])*Math.sin(a));
            float y=ctr[1]+(float)((gx-ctr[0])*Math.sin(a)+(gy-ctr[1])*Math.cos(a));
            r.dragTo(x,y,i*16,true);r.draw(ink,540,960);
            check(ink.forms[0].contains(x,y),"grab point follows finger");
            float[] c=center(ink.forms[0]),v=vertex(ink.forms[0],0);
            check(Math.hypot((c[0]+.89*(v[0]-c[0]))-x,(c[1]+.89*(v[1]-c[1]))-y)<.7,"same petal stays pinned");
            check(Math.abs(Math.hypot(x-c[0],y-c[1])-dist)<.7,"rigid lever preserved");
            for(int k=1;k<11;k++)check(before[k].equals(ink.box(k)),"only one body may move");
        }
        check(Math.abs(direction(ink.forms[0])-oldAngle)>.65,"off-center motion produces torque");
        r.dragTo(260,685,300,true);r.draw(ink,540,960);
        Rectangle2D displaced=ink.box(0);r.endDrag(true,300,true);
        check(r.recovering(),"release has a finite spring");
        boolean overshot=false;
        for(int i=0;i<240&&r.recovering();i++){
            r.stepPhysics(.016f);r.draw(ink,540,960);
            if(ink.box(0).getCenterY()<before[0].getCenterY()-1)overshot=true;
        }
        check(!r.recovering()&&ink.box(0).equals(before[0])&&overshot,"inertial overshoot and exact rest");
        check(!displaced.equals(before[0]),"real travel");
        // Another body may be grabbed while the first is returning. Neither becomes
        // permanently displaced, and grabbing the topmost body wins an overlap.
        r.beginDrag(ctr[0],ctr[1],200);r.dragTo(200,720,230,true);r.draw(ink,540,960);r.endDrag(true,230,true);
        float[] second=center(ink.forms[4]);check(r.beginDrag(second[0],second[1],240),"grab second returning scene body");
        r.dragTo(200,720,260,true);r.draw(ink,540,960);
        check(r.hit(200,720)==4,"overlap topmost owns grab");
        r.endDrag(true,260,true);
        for(int i=0;i<187&&r.recovering();i++){r.stepPhysics(.016f);r.draw(ink,540,960);}
        check(!r.recovering(),"independent springs both stop");
        for(int i=0;i<11;i++)check(before[i].equals(ink.box(i)),"all return to original positions");
        // Grab the center: a pure translation must not create spurious spin.
        check(r.beginDrag(ctr[0],ctr[1],400),"center grab");
        r.dragTo(ctr[0]+55,ctr[1]+230,416,true);r.draw(ink,540,960);
        check(Math.abs(direction(ink.forms[0])-oldAngle)<.03,"center drag does not spin");
        r.endDrag(true,416,false);r.draw(ink,540,960);
        check(!r.recovering()&&ink.box(0).equals(before[0]),"reduced motion returns immediately");
        check(r.beginDrag(gx,gy,500),"edge grab");
        r.dragTo(-500,-600,520,true);r.draw(ink,540,960);
        check(ink.box(0).getMinX()>=-.01&&ink.box(0).getMinY()>=-.01,"fully visible at edge");
        r.endDrag(false,530,true);r.draw(ink,540,960);
        check(!r.recovering()&&ink.box(0).equals(before[0]),"cancel without stale translation");
        r.beginDrag(gx,gy,600);r.dragTo(300,600,630,true);r.draw(ink,540,960);
        r.draw(ink,960,540);check(!r.recovering(),"rotation discards transient physics");
        r.draw(ink,540,960);
        for(int i=0;i<11;i++)check(before[i].equals(ink.box(i)),"rotation restores original composition");
        ResonanceField low=new ResonanceField(),high=new ResonanceField();
        for(int i=0;i<30;i++){low.advance(.035f,.1f,.8f,.01f,.3f);high.advance(.035f,.1f,.01f,.8f,.3f);}
        low.draw(ink,540,960);Rectangle2D bassBox=ink.box(0);int day=ink.colors[0];
        high.draw(ink,540,960);check(!ink.box(0).equals(bassBox),"actual bands change geometry, same clock");
        low.night(true);low.draw(ink,540,960);check((ink.colors[0]&255)<(day&255)/2,"night inks are dim");
        low.night(false);low.draw(ink,540,960);
        low.wave(210,280);low.advance(.10f,.1f,.8f,.01f,.3f);
        ResonanceField twin=new ResonanceField();
        for(int i=0;i<30;i++)twin.advance(.035f,.1f,.8f,.01f,.3f);
        twin.advance(.10f,.1f,.8f,.01f,.3f);twin.draw(ink,540,960);Rectangle2D noTap=ink.box(0);
        low.draw(ink,540,960);check(!ink.box(0).equals(noTap),"touch wave displaces a nearby body");
        ResonanceField tall=new ResonanceField();tall.insets(8,54,8,66);tall.draw(ink,390,844);
        double lowerCenter=0,lowerEdge=0;
        for(int i=0;i<11;i++){lowerCenter=Math.max(lowerCenter,ink.box(i).getCenterY());lowerEdge=Math.max(lowerEdge,ink.box(i).getMaxY());}
        check(lowerCenter>.80*844&&lowerEdge>=.88*844&&lowerEdge<=778.01,"lower forms occupy Pixel-like tall screen with safe bottom "+lowerCenter+" "+lowerEdge);
        ResonanceField constrained=new ResonanceField();constrained.insets(8,83,12,70);
        for(int step=0;step<80;step++){
            constrained.advance(.035f,1,1,1,1);constrained.draw(ink,640,220);
            for(int i=0;i<11;i++){Rectangle2D b=ink.box(i);
                check(b.getMinX()>=7.99&&b.getMaxX()<=628.01&&b.getMinY()>=82.99&&b.getMaxY()<=150.01,"controls and bottom hint reachable in small window");}
        }
        System.out.println("PASS: approved balance, full safe bounds and independent hits across 8 viewports × 180 frames; migration, independent grip/torque/spring/rotation/reset, spectral reaction, night, wave and constrained viewport");
    }
}
