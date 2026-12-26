package io.domc.stillwave;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Glyph extends View {
    String icon;int ink;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private final Path q=new Path();
    Glyph(Context c,String key,int color){super(c);icon=key;ink=color;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void change(String key,int color){if(!icon.equals(key)||color!=ink){icon=key;ink=color;invalidate();}}
    private void poly(Canvas c,float... xy){q.reset();q.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)q.lineTo(xy[i],xy[i+1]);c.drawPath(q,p);}
    private void wave(Canvas c,float y){q.reset();q.moveTo(2,y+2);q.cubicTo(5,y+2,5,y-3,8,y-3);q.cubicTo(11,y-3,12,y+3,15,y+3);q.cubicTo(18,y+3,19,y-1,22,y-1);c.drawPath(q,p);}
    @Override protected void onDraw(Canvas c){super.onDraw(c);int size=Math.min(getWidth(), getHeight());c.save();c.translate((getWidth()-size)/2f,(getHeight()-size)/2f);c.scale(size/24f,size/24f);
        p.setStyle(Paint.Style.STROKE);p.setColor(ink);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        switch(icon){
            case "brand":p.setStrokeWidth(2.4f);wave(c,9);p.setStrokeWidth(2);p.setColor(getContext().getColor(R.color.sw_secondary));wave(c,15);break;
            case "scene":c.drawCircle(17,7,2.1f,p);poly(c,2,18,8,11,12,16,15,12,22,18);break;
            case "mix":for(int i=0;i<3;i++){float x=5+7*i,y=i==1?15:8;c.drawLine(x,3,x,y-2,p);c.drawCircle(x,y,2,p);c.drawLine(x,y+2,x,21,p);}break;
            case "timer":c.drawCircle(12,13,8,p);poly(c,12,8,12,13,15,15);c.drawLine(9,2,15,2,p);break;
            case "play":p.setStyle(Paint.Style.FILL);q.reset();q.moveTo(7,4);q.quadTo(6,3,6,5);q.lineTo(6,19);q.quadTo(6,21,8,20);q.lineTo(19,13);q.quadTo(21,12,19,11);q.close();c.drawPath(q,p);break;
            case "pause":p.setStyle(Paint.Style.FILL);c.drawRoundRect(5,4,10,20,1.3f,1.3f,p);c.drawRoundRect(14,4,19,20,1.3f,1.3f,p);break;
            case "stop":p.setStyle(Paint.Style.FILL);c.drawRoundRect(5,5,19,19,3,3,p);break;
            case "focus":p.setStrokeWidth(2.2f);c.drawArc(3,3,21,21,15,135,false,p);c.drawArc(3,3,21,21,195,135,false,p);c.drawCircle(12,12,3,p);break;
            case "relax":wave(c,10);wave(c,15);break;
            case "sleep":q.reset();q.moveTo(16.4f,3.8f);q.cubicTo(7,1,1,13,8.2f,19);q.cubicTo(12,22,18,20.8f,20.5f,16.9f);q.cubicTo(12,17.4f,9.3f,9.8f,16.4f,3.8f);c.drawPath(q,p);break;
            case "walk":c.drawCircle(15,4.3f,1.8f,p);poly(c,5,12,8,11,11,7,14,8,16,12,20,13);poly(c,12,9,10,14,14,17,15,21);poly(c,10,14,8,18,4,21);break;
            case "nature":q.reset();q.moveTo(5,17);q.cubicTo(0,9,13,4,20,4);q.cubicTo(20,14,15,21,6,18);c.drawPath(q,p);c.drawLine(3,21,14,10,p);break;
            case "settings":
                c.drawCircle(12,12,5.6f,p);c.drawCircle(12,12,2.1f,p);
                for(int i=0;i<8;i++){c.save();c.rotate(i*45,12,12);c.drawLine(12,3,12,6.4f,p);c.restore();}break;
            case "info":c.drawCircle(12,12,8.6f,p);c.drawLine(12,11,12,16,p);p.setStyle(Paint.Style.FILL);c.drawCircle(12,7.6f,1.1f,p);break;
            case "saved-fill":p.setStyle(Paint.Style.FILL);poly(c,6,20,6,4,18,4,18,20,12,16,6,20);break;
            case "saved":poly(c,6,20,6,4,18,4,18,20,12,16,6,20);break;
            case "immersion":poly(c,12,2,14.8f,9.2f,22,12,14.8f,14.8f,12,22,9.2f,14.8f,2,12,9.2f,9.2f,12,2);break;
            case "collection":c.drawRoundRect(3,6,17,21,2,2,p);poly(c,7,3,20,3,20,17);poly(c,7,10,13,10);poly(c,7,14,13,14);break;
            case "auto":c.drawCircle(12,12,4,p);for(int i=0;i<8;i++){c.save();c.rotate(i*45,12,12);c.drawLine(12,2,12,5,p);c.restore();}break;
            case "scenario":for(int i=0;i<3;i++){float y=5+7*i,x=i==1?16:8;c.drawLine(3,y,x-2,y,p);c.drawCircle(x,y,2,p);c.drawLine(x+2,y,21,y,p);}break;
            case "arrow":poly(c,10,6,16,12,10,18);break;
            default:c.drawCircle(12,12,7,p);
        }c.restore();
    }
}
