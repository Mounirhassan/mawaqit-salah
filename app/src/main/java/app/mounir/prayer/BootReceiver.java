package app.mounir.prayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Puts the floating countdown back after a reboot, but only if the user turned it on. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Prefs.floating(context)) {
            return;
        }
        try {
            context.startForegroundService(new Intent(context, PrayerService.class));
        } catch (Exception ignored) {
        }
    }
}
