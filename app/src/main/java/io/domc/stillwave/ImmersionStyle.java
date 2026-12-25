package io.domc.stillwave;

/** Stable storage values; do not infer an explicit old "cloth" from a missing boolean. */
enum ImmersionStyle {
    RESONANCE("resonance","Резонанс"),CLOTH("cloth","Полотно"),PRINT("print","Печатный ритм");
    final String key,label;
    ImmersionStyle(String key,String label){this.key=key;this.label=label;}
    static ImmersionStyle saved(Object style,Object oldPrint){
        for(ImmersionStyle option:values())if(option.key.equals(style))return option;
        return oldPrint instanceof Boolean?((Boolean)oldPrint?PRINT:CLOTH):RESONANCE;
    }
}
