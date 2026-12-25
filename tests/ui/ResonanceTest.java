package io.domc.stillwave;

import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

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
    public static void main(String[] args) throws Exception {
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
        check(ink.forms[0].contains(168,256)&&ink.forms[4].contains(278,387)&&ink.forms[10].contains(425,648),"composition reference");
        check(ink.box(4).getWidth()>ink.box(1).getWidth()*2.2,"large and small bodies");
        Rectangle2D[] before=new Rectangle2D[11];
        for(int i=0;i<11;i++)before[i]=ink.box(i);
        check(r.hit(168,256)==0&&r.hit(10,900)==-1,"actual body or empty");
        check(r.beginDrag(168,256),"grab first body");r.dragTo(195,695);r.endDrag(true);r.draw(ink,540,960);
        check(r.hit(195,695)==0&&r.hit(168,256)==-1,"released body stays, offset follows finger");
        for(int i=1;i<11;i++)check(before[i].equals(ink.box(i)),"only one body may move");
        // Paint order decides grabs where contours overlap.
        check(r.beginDrag(425,648),"grab last body");r.dragTo(195,695);r.endDrag(true);r.draw(ink,540,960);
        check(r.hit(195,695)==10,"topmost body owns hit");
        r.beginDrag(195,695);r.dragTo(425,648);r.endDrag(true);r.draw(ink,540,960);
        float[] save=r.saveAnchors();
        check(r.beginDrag(195,695),"grab moved body");r.dragTo(-500,-600);r.endDrag(true);r.draw(ink,540,960);
        check(ink.box(0).getMinX()>=0&&ink.box(0).getMinY()>=0,"fully visible at edge");
        ResonanceField fresh=new ResonanceField();fresh.restoreAnchors(save);fresh.draw(ink,960,540);
        check(fresh.hit(695,540-195)==0,"recreation maps dragged piece into landscape");
        fresh.reset();fresh.draw(ink,540,960);
        for(int i=0;i<11;i++)check(before[i].equals(ink.box(i)),"reset restores composition");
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
        ResonanceField constrained=new ResonanceField();constrained.insets(8,83,12,70);
        for(int step=0;step<80;step++){
            constrained.advance(.035f,1,1,1,1);constrained.draw(ink,640,220);
            for(int i=0;i<11;i++){Rectangle2D b=ink.box(i);
                check(b.getMinX()>=7.99&&b.getMaxX()<=628.01&&b.getMinY()>=82.99&&b.getMaxY()<=150.01,"controls and bottom hint reachable in small window");}
        }
        System.out.println("PASS: migration, independent drag/restore/rotation/reset, spectral reaction, night, wave and constrained viewport");
    }
}
