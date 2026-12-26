package io.domc.stillwave;

/** Exercise the presentation state used by both detailed mixer entry points. */
public final class MixerSectionsTest {
    private static void yes(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    public static void main(String[] args){
        MixerSections model=new MixerSections();int mask=0;int[] counts=new int[MixerSections.NAMES.length];
        yes(model.activeOnly,"The first view exposes audible lanes rather than a wall of sliders");model.activeOnly=false;
        for(String key:MixProfile.KEYS){
            int group=MixerSections.group(key);counts[group]++;
            yes(!model.expanded(group),"All groups start closed");mask|=1<<group;
        }
        yes(mask==(1<<counts.length)-1&&MixProfile.KEYS.length==18,"Every category populated");
        yes(counts[MixerSections.group("sleep_music")]==2&&MixerSections.group("wake_music")==MixerSections.group("sleep_music"),"Two live lanes");
        yes(counts[MixerSections.group("wake_recording")]==4&&MixerSections.group("sleep_recording")!=MixerSections.group("sleep_music"),"Four recordings separate");
        int group=MixerSections.group("ocean");model.toggle(group);
        yes(model.expanded(group)&&model.include(0,false)&&model.include(.5f,false),"Opening leaves all gains reachable");
        model.activeOnly=true;
        yes(model.expanded(group)&&model.expanded(MixerSections.group("white_noise")),"Quick scope opens active groups");
        yes(!model.include(0,false)&&model.include(.01f,false),"Quick scope includes only nonzero");
        yes(model.include(0,true),"Keep zero row in place until user releases");
        yes(model.include(0,false,false),"Unknown gains remain reachable while disconnected");
        yes(!model.include(0,false,true),"Known zero is hidden in active scope");
        yes(MixerSections.levelLabel(false,true,1).equals("—"),"Unknown gain never looks like 100%");
        yes(MixerSections.levelLabel(true,false,1).equals("Нет файла"),"Missing recording is not a percentage");
        yes(MixerSections.levelLabel(true,true,0).equals("0%"),"Real zero");
        yes(MixerSections.levelLabel(true,true,.001f).equals("<1%"),"Nonzero is not mislabeled as zero");
        model.toggle(group);yes(!model.expanded(group),"Can collapse in active scope");
        model.activeOnly=false;yes(model.expanded(group),"Full scope remembers its own open groups");
        model.activeOnly=true;yes(!model.expanded(group),"Quick scope remembers its own open groups");
        MixerSections rotated=new MixerSections();rotated.restore(model.allOpen,model.activeOpen,true);
        yes(rotated.activeOnly&&!rotated.expanded(group),"Recreation restores the user's view");
        rotated.activeOnly=false;yes(rotated.expanded(group),"Recreation restores both scopes");
        System.out.println("PASS: 18 stable lanes in 5 categories, zero-drag containment, independent scope masks, recreation");
    }
}
