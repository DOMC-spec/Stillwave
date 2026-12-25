package io.domc.stillwave;

/** Stable, versioned on-device format. Levels are stored at the UI's 1% resolution. */
final class MixPreset {
    final String scene;final float[] levels;
    private MixPreset(String scene,float[] levels){this.scene=scene;this.levels=levels;}
    static String encode(String scene,float[] levels){
        if(levels==null||levels.length!=6||!validScene(scene))throw new IllegalArgumentException("Invalid mix");
        StringBuilder b=new StringBuilder("1|").append(scene).append('|');
        for(int i=0;i<6;i++){float v=levels[i];if(!(v>=0 && v<=1))throw new IllegalArgumentException("Invalid level");if(i>0)b.append(',');b.append(Math.round(v*100));}
        return b.toString();
    }
    static MixPreset parse(String text){
        if(text==null||text.length()>100)return null;String[] a=text.split("\\|",-1);
        if(a.length!=3||!a[0].equals("1")||!validScene(a[1]))return null;
        String[] parts=a[2].split(",",-1);if(parts.length!=6)return null;float[] levels=new float[6];
        try{for(int i=0;i<6;i++){int n=Integer.parseInt(parts[i]);if(n<0||n>100)return null;levels[i]=n/100f;}}
        catch(NumberFormatException e){return null;}return new MixPreset(a[1],levels);
    }
    private static boolean validScene(String s){return "focus".equals(s)||"relax".equals(s)||"sleep".equals(s)||"nature".equals(s);}
}
