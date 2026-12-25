package io.domc.stillwave;

/** Pad redraw must be a read operation, never an implicit gain edit. */
public final class BalanceAxesTest {
    private static void eq(int n, int want){ if(n!=want)throw new AssertionError(n+" != "+want); }
    private static void ok(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        BalanceAxes p = new BalanceAxes();
        p.sync(.15f,.35f,.2f);
        eq(p.white(),15); eq(p.ocean(),35); eq(p.x(),70); eq(p.y(),20);
        ok(!p.moveX(70)); eq(p.white(),15); eq(p.ocean(),35);  // same unnormalised blend
        ok(p.moveY(77)); eq(p.white(),15); eq(p.ocean(),35); eq(p.y(),77);
        ok(!p.moveY(77)); ok(p.moveX(100)); eq(p.white(),0); eq(p.ocean(),100); eq(p.y(),77);
        ok(p.moveX(-200)); eq(p.white(),100); eq(p.ocean(),0); ok(!p.moveX(-10));
        ok(p.moveY(250)); eq(p.y(),100); ok(!p.moveY(100)); ok(p.moveY(-3)); eq(p.y(),0);
        p.sync(.008f,.0089f,.004f); eq(p.x(),53); eq(p.y(),0);
        ok(p.moveY(0)); ok(!p.moveY(0));
        p.sync(.009f,.0105f,.999f); eq(p.x(),54); eq(p.y(),100); ok(p.moveY(100));
        p.sync(.5f,.001f,.25f);eq(p.x(),0);ok(p.moveX(0));eq(p.ocean(),0);
        p.sync(.001f,.5f,.25f);eq(p.x(),100);ok(p.moveX(100));eq(p.white(),0);
        p.sync(0,0,0); eq(p.x(),50); ok(!p.moveX(50)); eq(p.white()+p.ocean(),0);
        p.sync(Float.NaN,Float.NEGATIVE_INFINITY,Float.POSITIVE_INFINITY);
        eq(p.x(),50); eq(p.y(),0);
        for(int x=0;x<=100;x++){p.moveX(x);eq(p.x(),x);eq(p.white()+p.ocean(),100);
            p.sync(p.white()/100f,p.ocean()/100f,x/100f);eq(p.x(),x);eq(p.y(),x);}
        System.out.println("PASS: XY blend, silent/unnormalised readback, independent axes and boundaries");
    }
}
