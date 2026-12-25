package io.domc.stillwave;

import android.content.Context;
import android.graphics.*;
import android.provider.Settings;
import android.view.View;

/** An original topographic illustration: a different colorway and terrain for each scene. */
final class WaveArt extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private int index;
    private boolean running;
    private long motion;
    private static final int[][] PALETTES={
        {0xff403445,0xff704a56,0xffffbca1,0xffab7b85,0xff5d4b68,0xff332d42},
        {0xff30394c,0xff586c83,0xffffd6af,0xff8699ab,0xff505d70,0xff2e3948},
        {0xff2a2941,0xff484561,0xffe6d9fc,0xff776a94,0xff544b6d,0xff302e46},
        {0xff253e42,0xff547676,0xfff1d6a5,0xff83a19a,0xff496a68,0xff2c4645},
        {0xff423829,0xff867046,0xffffda8d,0xffb2a57a,0xff787256,0xff4a4b41}
    };
    private static final int[] SUN_X={290,270,304,258,233},SUN_Y={66,63,58,65,56};
    private final int[][] colors;
    WaveArt(Context c){
        super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        if(android.os.Build.VERSION.SDK_INT<31){colors=PALETTES;return;}
        // Keep the printed landscapes distinct while picking up Android's wallpaper palette.
        int[] accents={c.getColor(R.color.sw_selected_surface),c.getColor(R.color.sw_selected_surface),
            c.getColor(R.color.sw_primary),c.getColor(R.color.sw_secondary),
            c.getColor(R.color.sw_surface_high),c.getColor(R.color.sw_background)};
        colors=new int[PALETTES.length][accents.length];
        for(int i=0;i<colors.length;i++)for(int k=0;k<accents.length;k++)
            colors[i][k]=mix(PALETTES[i][k],accents[k],k==2?.82f:.53f);
    }
    void update(int i,boolean play){
        if(i<0||i>=colors.length)i=0;
        boolean animate=play && Settings.Global.getFloat(getContext().getContentResolver(),Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0;
        if(index!=i||running!=animate){index=i;running=animate;motion=android.os.SystemClock.uptimeMillis();invalidate();}
    }
    private void color(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);}
    private static float line(float x,int layer,int index,double t){
        double q=x/400.0;
        return (float)(86 + layer*7 + (19-layer*.1)*Math.sin(q*5.7+index*.8+t*.64+layer*.34) +
            (9+layer*.36)*Math.sin(q*11.4+index*.5-layer*.56+t*.49) + 4*Math.sin(q*17+layer*.38));
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c); float w=getWidth(),h=getHeight(); if(w<=0||h<=0)return;
        c.save();c.scale(w/400f,h/150f);
        int[] a=colors[index]; double t=running?Math.sin((android.os.SystemClock.uptimeMillis()-motion)*0.00015)*0.32:0;
        p.setShader(new LinearGradient(0,0,350,145,a[0],a[1],Shader.TileMode.CLAMP));color(-1);c.drawRect(0,0,400,150,p);p.setShader(null);
        float sx=SUN_X[index], sy=SUN_Y[index];
        color(0x33fff3dd);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.65f);c.drawCircle(sx,sy,45,p);c.drawCircle(sx,sy,56,p);
        color(a[2]);c.drawCircle(sx,sy,index==2?23:31,p);
        if(index==2){color(a[0]);c.drawCircle(sx+9,sy-7,20,p);}
        for(int i=0;i<33;i++){float x=8+(i*137)%386,y=9+(i*37)%57; color(i%4==0?0x99fbe9da:0x50fbe9da);c.drawCircle(x,y,i%4==0?.93f:.55f,p);}
        for(int k=0;k<8;k++){
            path.reset();for(int x=0;x<=400;x+=2){float y=line(x,k,index,t);if(x==0)path.moveTo(0,y);else path.lineTo(x,y);}
            path.lineTo(400,150);path.lineTo(0,150);path.close();
            color(mix(a[3],a[5],k/7f));c.drawPath(path,p);
            color(k%2==0?0x71f8d7ce:0x3cf8d7ce);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.70f);
            path.reset();for(int x=0;x<=400;x+=4){float y=line(x,k,index,t);if(x==0)path.moveTo(0,y);else path.lineTo(x,y);}c.drawPath(path,p);
        }
        // A sparse field of contour lines breaks up the foreground, like a printed landscape.
        for(int j=1;j<=6;j++){path.reset();for(int x=0;x<=400;x+=4){float y=line(x,7,index,t)+j*3.4f;if(x==0)path.moveTo(0,y);else path.lineTo(x,y);}p.setStyle(Paint.Style.STROKE);p.setColor(0x4ab6a0ad);p.setStrokeWidth(.55f);c.drawPath(path,p);}
        c.restore();if(running&&isShown())postInvalidateDelayed(65);
    }
    private static int mix(int a,int b,float f){return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),(int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));}
}
