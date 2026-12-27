package local.offrsfix;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Starts the short-lived fix after every boot. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        context.startForegroundService(new Intent(context, FixService.class));
    }
}
