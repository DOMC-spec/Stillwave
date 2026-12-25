package io.domc.stillwave;

/** Readback is a projection; a stationary pad never normalises independent detailed edits. */
public final class BalanceAxesTest {
    private static void eq(int n,int want){if(n!=want)throw new AssertionError(n+" != "+want);}
    private static void ok(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        BalanceAxes p=new BalanceAxes();
        p.sync(.15f,.35f,.2f,.37f);
        eq(p.white(),15);eq(p.ocean(),35);eq(p.sleep(),20);eq(p.wake(),37);
        eq(p.x(),70);eq(p.y(),37);
        ok(!p.wouldMoveX(70));ok(!p.wouldMoveY(37));
        ok(p.wouldMoveX(100));ok(p.wouldMoveY(0));eq(p.sleep(),20);eq(p.ocean(),35);
        p.sync(.008f,.0089f,0f,.004f);eq(p.x(),53);eq(p.y(),0);ok(p.wouldMoveY(0));
        p.sync(.009f,.0105f,.999f,0);eq(p.x(),54);eq(p.y(),100);ok(p.wouldMoveY(100));
        p.sync(.5f,.001f,.25f,0);eq(p.x(),0);ok(p.wouldMoveX(0));
        p.sync(.001f,.5f,.25f,0);eq(p.x(),100);ok(p.wouldMoveX(100));
        p.sync(0,0,0,0);eq(p.x(),50);ok(!p.wouldMoveX(50));eq(p.white()+p.ocean(),0);
        p.sync(Float.NaN,Float.NEGATIVE_INFINITY,Float.POSITIVE_INFINITY,-3f);eq(p.x(),50);eq(p.y(),0);
        System.out.println("PASS: four independent readbacks, unchanged non-normalised/silent blends, exact pad boundaries");
    }
}
