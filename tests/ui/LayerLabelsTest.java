package io.domc.stillwave;
import java.util.HashSet;

public final class LayerLabelsTest {
    public static void main(String[] args){
        String[] keys={"rain","ocean","forest","wind","white_noise","brown_noise","sleep_music","wake_music",
            "pink_noise","storm","creek","fireplace","night_forest","window_rain","recorded_sleep","recorded_relax","sleep_recording","wake_recording"};
        HashSet<String> unique=new HashSet<>();
        for(String k:keys){String label=LayerLabels.title(k);if(label.contains(k)||!unique.add(label))throw new AssertionError("Missing or repeated catalog title: "+k);}
        if(!LayerLabels.title("recorded_sleep").equals("Тёплый фарфор · сон")||!LayerLabels.title("recorded_relax").equals("Сад после дождя · отдых"))throw new AssertionError("Recorded works are not identifiable by title");
        if(!LayerLabels.title("unlisted_stream").contains("unlisted_stream"))throw new AssertionError("Unknown ID hidden");
        if(!LayerLabels.title("sleep_music").contains("генератор")||!LayerLabels.title("wake_music").contains("генератор"))throw new AssertionError("Live music not identified");
        System.out.println("PASS: 18 distinct Russian layer labels; both generators and recording alternatives are identifiable");
    }
}
