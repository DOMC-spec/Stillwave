package io.domc.stillwave;

public final class BalancePresentationTest {
    private static void eq(Object expected,Object actual){if(!expected.equals(actual))throw new AssertionError(expected+" != "+actual);}
    public static void main(String[] args){
        eq("Эмбиент\n75%",BalancePresentation.edge("Эмбиент",.75f,true));
        eq("Lo-fi\n25%",BalancePresentation.edge("Lo-fi",.25f,true));
        eq("Природа\n100%",BalancePresentation.edge("Природа",1f,true));
        eq("Шумы\n0%",BalancePresentation.edge("Шумы",0f,true));
        eq("Шумы\n<1%",BalancePresentation.edge("Шумы",.001f,true));
        eq("Природа\n>99%",BalancePresentation.edge("Природа",.999f,true));
        eq("Шумы\n—",BalancePresentation.edge("Шумы",.5f,false));
        eq(true,BalancePresentation.stack(320,1f));
        eq(true,BalancePresentation.stack(393,2f));
        eq(false,BalancePresentation.stack(393,1f));
        eq("—",BalancePresentation.value(1f,false));
        System.out.println("PASS: known complementary proportions, real endpoints, disconnected labels and responsive layout");
    }
}
