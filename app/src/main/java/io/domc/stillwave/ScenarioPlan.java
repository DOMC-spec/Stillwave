package io.domc.stillwave;

/** Session arrangements, in the same independent 0..1 fader space as a named mix.
 * Recorded silence and user-set zeros are never promoted to audible by the timeline. */
public enum ScenarioPlan {
    DEEP_WORK("Глубокая работа","focus",50,.60f,.96f,.72f,.24f,
            new float[]{.43f,0,0,.08f,0,.12f,.53f}),
    READING("Чтение","focus",30,.70f,.83f,.62f,0,
            new float[]{0,0,.18f,0,0,0,.24f,0,0,0,.37f}),
    PROGRAMMING("Программирование","focus",45,.62f,.98f,.76f,.41f,
            new float[]{0,0,0,0,.08f,0,.60f,0,0,0,0,0,0,.35f}),
    POWER_NAP("Короткий сон","sleep",20,.78f,.60f,.48f,0,
            new float[]{.17f,.25f,0,0,0,.19f,.42f}),
    RELAX("Отдых","relax",25,.62f,.85f,.57f,0,
            new float[]{0,.53f,0,.14f,0,0,.42f}),
    MEDITATION("Медитация","relax",10,.70f,.55f,.42f,0,
            new float[]{0,0,0,.24f,0,0,.28f,0,0,0,.26f}),
    WIND_DOWN("Подготовка ко сну","sleep",30,.82f,.62f,.38f,0,
            new float[]{0,0,0,0,0,0,.45f,0,0,0,0,.25f,.30f});

    public final String label;
    public final int defaultMinutes;
    final String scene;
    final float entry,body,settle,rhythm;
    private final float[] mix;
    ScenarioPlan(String label,String scene,int minutes,float entry,float body,float settle,float rhythm,float[] mix){
        this.label=label;this.scene=scene;this.defaultMinutes=minutes;
        this.entry=entry;this.body=body;this.settle=settle;this.rhythm=rhythm;this.mix=mix;
    }
    float[] mix(){return java.util.Arrays.copyOf(mix,MixProfile.KEYS.length);}
}
