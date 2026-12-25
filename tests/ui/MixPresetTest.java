package io.domc.stillwave;
public final class MixPresetTest {
  public static void main(String[] args) {
    MixPreset saved = MixPreset.parse("1|sleep|0,8,31,75,99,100");
    if (saved==null || !saved.scene.equals("sleep") || saved.levels[3]!=.75f || saved.levels[5]!=1f) throw new AssertionError("saved levels");
    if(saved.levels.length!=8||saved.levels[6]!=0||saved.levels[7]!=0)throw new AssertionError("legacy must keep both new beds silent");
    saved.levels[6]=.37f;saved.levels[7]=.23f;
    String current=MixPreset.encode(saved.scene,saved.levels);
    if (!"2|sleep|0,8,31,75,99,100,37,23".equals(current)) throw new AssertionError("save");
    MixPreset loaded=MixPreset.parse(current); if(loaded==null||loaded.levels[6]!=.37f||loaded.levels[7]!=.23f)throw new AssertionError("music roundtrip");
    for(String invalid:new String[]{"","2|sleep|0,8,31,75,99,100","1|sleep|0,8,31,75,99,100,37,23","2|sleep|0,8,31,75,99,100,37,101","1|???|0,8,31,75,99,100","1|focus|0,8,31","1|focus|0,8,31,75,99,101","1|focus|x,8,31,75,99,100"})if(MixPreset.parse(invalid)!=null)throw new AssertionError(invalid);
    System.out.println("Saved mix roundtrip and invalid-data cases passed.");
  }
}
