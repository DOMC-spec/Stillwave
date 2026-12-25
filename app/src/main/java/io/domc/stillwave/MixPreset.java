package io.domc.stillwave;

/** Stable, versioned on-device format. Levels are stored at the UI's 1% resolution. */
final class MixPreset {
    final String scene;final float[] levels;
    private MixPreset(String scene,float[] levels){this.scene=scene;this.levels=levels;}
    static String encode(String scene,float[] levels){
        if(levels==null||levels.length!=MixProfile.KEYS.length||!validScene(scene))throw new IllegalArgumentException("Invalid mix");
        StringBuilder b=new StringBuilder("3|").append(scene).append('|');
        for(int i=0;i<levels.length;i++){float v=levels[i];if(!(v>=0 && v<=1))throw new IllegalArgumentException("Invalid level");if(i>0)b.append(',');b.append(Math.round(v*100));}
        return b.toString();
    }
    static MixPreset parse(Object stored){
        if(!(stored instanceof String))return null;
        String text=(String) stored;
        if(text.length()>100)return null;String[] a=text.split("\\|",-1);
        if(a.length!=3||!validScene(a[1])||("walk".equals(a[1])&&!"3".equals(a[0])))return null;
        int count="1".equals(a[0])?6:"2".equals(a[0])?8:"3".equals(a[0])?MixProfile.KEYS.length:0; if(count==0)return null;
        String[] parts=a[2].split(",",-1);if(parts.length!=count)return null;
        // Missing layers in six- and eight-channel legacy presets must stay muted, including in Sleep.
        float[] levels=new float[MixProfile.KEYS.length];
        try{for(int i=0;i<count;i++){int n=Integer.parseInt(parts[i]);if(n<0||n>100)return null;levels[i]=n/100f;}}
        catch(NumberFormatException e){return null;}return new MixPreset(a[1],levels);
    }
    private static boolean validScene(String s){return "focus".equals(s)||"relax".equals(s)||"sleep".equals(s)||"nature".equals(s)||"walk".equals(s);}
}
