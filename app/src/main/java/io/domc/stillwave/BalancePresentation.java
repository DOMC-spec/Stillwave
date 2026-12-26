package io.domc.stillwave;

/** Formatting and responsive layout policy for the two native balance surfaces. */
final class BalancePresentation {
    private BalancePresentation(){}
    static boolean stack(int widthDp,float fontScale){return widthDp<360||fontScale>1.3f;}
    static String value(float level,boolean known){
        if(!known)return "—";
        int p=Math.round(level*100f);
        return p==0&&level>0?"<1%":p==100&&level<1?">99%":p+"%";
    }
    static String edge(String name,float level,boolean known){return name+"\n"+value(level,known);}
}
