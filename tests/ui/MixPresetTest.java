package io.domc.stillwave;

import java.util.Arrays;

public final class MixPresetTest {
  private static void ok(boolean test,String what){if(!test)throw new AssertionError(what);}
  private static void zeroSuffix(float[] a,int n){for(int i=n;i<a.length;i++)ok(a[i]==0,"legacy unmuted "+i);}
  public static void main(String[] args) {
    String[] expected={"rain","ocean","forest","wind","white_noise","brown_noise","sleep_music","wake_music",
        "pink_noise","storm","creek","fireplace","night_forest","window_rain","recorded_sleep","recorded_relax","sleep_recording","wake_recording"};
    ok(Arrays.equals(expected,MixProfile.KEYS),"released key indices may not move");
    for(int i=0;i<expected.length;i++){
      String raw=MixProfile.recordingKey(expected[i]);
      if(i==6||i==7)ok(raw==null,"generated layer should not require a raw asset");
      else ok((i==16?"sleep_music":i==17?"wake_music":expected[i]).equals(raw),"wrong asset alias");
    }
    MixProfile walk=new MixProfile();ok(walk.select("walk",true),"missing walk preset");
    float[] w=walk.levels(12);ok(w[6]>=.35f&&w[6]>.0f&&w[7]==0,"walk should use main generated music");
    String serialized=MixPreset.encode("walk",w);
    ok(serialized.startsWith("3|walk|")&&MixPreset.parse(serialized).scene.equals("walk"),"walk v3 roundtrip");
    ok(MixPreset.parse("1|walk|0,8,31,75,99,100")==null&&MixPreset.parse("2|walk|0,8,31,75,99,100,37,23")==null,"walk not a legacy id");
    ok(!walk.useWake("walk",null,.35f)&&!walk.useWake("walk",w,.35f),"walk must not become an alarm preset");
    MixPreset old=MixPreset.parse("1|sleep|0,8,31,75,99,100");
    ok(old!=null&&old.scene.equals("sleep")&&old.levels.length==18&&old.levels[3]==.75f&&old.levels[5]==1f,"v1");zeroSuffix(old.levels,6);
    MixPreset prior=MixPreset.parse("2|sleep|0,8,31,75,99,100,37,23");
    ok(prior!=null&&prior.levels[6]==.37f&&prior.levels[7]==.23f,"v2");zeroSuffix(prior.levels,8);
    prior.levels[10]=.83f;prior.levels[15]=.21f;prior.levels[17]=.35f;
    String current=MixPreset.encode(prior.scene,prior.levels);
    ok("3|sleep|0,8,31,75,99,100,37,23,0,0,83,0,0,0,0,21,0,35".equals(current),"v3");
    MixPreset saved=MixPreset.parse(current);ok(saved!=null&&Arrays.equals(prior.levels,saved.levels),"18 channel roundtrip");
    for(String invalid:new String[]{"","2|sleep|0,8,31,75,99,100","3|sleep|0,8,31,75,99,100,37,23","1|sleep|0,8,31,75,99,100,37,23","2|sleep|0,8,31,75,99,100,37,101","1|???|0,8,31,75,99,100","1|focus|0,8,31","1|focus|0,8,31,75,99,101","1|focus|x,8,31,75,99,100"})ok(MixPreset.parse(invalid)==null,invalid);
    for(Object corrupted:new Object[]{Integer.valueOf(7), Boolean.TRUE, Float.valueOf(.3f), java.util.Collections.singleton("1|sleep|0,8,31,75,99,100")}) ok(MixPreset.parse(corrupted)==null,"wrong SharedPreferences value type");
    System.out.println("Saved mix v1/v2 silent migration, v3 roundtrip and invalid-data cases passed.");
  }
}
