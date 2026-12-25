package io.domc.stillwave;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** No rescheduling, permission-change handling, or implicit receiver actions. */
public final class WakeAlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        Intent wake = AlarmScheduler.consume(context,intent);
        if (wake == null) return;
        try {
            context.startForegroundService(wake);
        } catch (IllegalStateException | SecurityException unavailable) {
            // System/permission did not allow foreground playback. Fail silent, do not replay later.
        }
    }
}
