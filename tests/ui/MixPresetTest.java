package io.domc.stillwave;
public final class MixPresetTest {
  public static void main(String[] args) {
    MixPreset saved = MixPreset.parse("1|sleep|0,8,31,75,99,100");
    if (saved==null || !saved.scene.equals("sleep") || saved.levels[3]!=.75f || saved.levels[5]!=1f) throw new AssertionError("saved levels");
    if (!"1|sleep|0,8,31,75,99,100".equals(MixPreset.encode(saved.scene,saved.levels))) throw new AssertionError("save");
    for(String invalid:new String[]{"","2|sleep|0,8,31,75,99,100","1|???|0,8,31,75,99,100","1|focus|0,8,31","1|focus|0,8,31,75,99,101","1|focus|x,8,31,75,99,100"})if(MixPreset.parse(invalid)!=null)throw new AssertionError(invalid);
    System.out.println("Saved mix roundtrip and invalid-data cases passed.");
  }
}
