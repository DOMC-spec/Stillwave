package io.domc.stillwave;

import android.content.Context;
import android.os.SystemClock;

/** Real service owner against the Android transport boundary; the fake engine acknowledges output explicitly. */
public final class ListeningServiceTest {
    private static void eq(long a,long b){if(a!=b)throw new AssertionError("Expected "+a+", got "+b);}
    public static void main(String[] args)throws Exception{
        PlaybackService s=new PlaybackService();s.onCreate();
        if(s.listeningStatsEnabled())throw new AssertionError("default stats must be off");
        s.setListeningStats(true);s.play();s.onStartCommand(((Context)s).queued,0,1);
        String start=s.snapshot().scene;
        ServiceHost.advance(s,7000);eq(0,s.listeningMillis(start)); // buffering
        MixerEngine.instance.prepare();ServiceHost.advance(s,300); // silent attack frame is not counted
        ServiceHost.advance(s,3100);eq(3100,s.listeningMillis(start));
        s.pause();ServiceHost.advance(s,100000);eq(3100,s.listeningMillis(start));
        s.setMasterVolume(0);ServiceHost.play(s);ServiceHost.advance(s,4100);
        eq(3100,s.listeningMillis(start)); // successful transport render at master zero
        s.setMasterVolume(1);ServiceHost.advance(s,300);s.selectScene("relax");ServiceHost.advance(s,500);
        ServiceHost.advance(s,2500);eq(2500,s.listeningMillis("relax"));
        s.stopPlayback();s.onDestroy();SystemClock.time+=800000;
        s=new PlaybackService();s.onCreate();eq(2500,s.listeningMillis("relax"));
        s.setListeningStats(false);ServiceHost.play(s);ServiceHost.advance(s,300);ServiceHost.advance(s,5000);
        eq(2500,s.listeningMillis("relax"));s.clearListeningStats();eq(0,s.listeningMillis("relax"));
        s.stopPlayback();s.onDestroy();System.out.println("PASS: actual service counting boundaries with buffering, master mute, scene change, process recreation and reset.");
    }
}
