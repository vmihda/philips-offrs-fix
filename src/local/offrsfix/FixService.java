package local.offrsfix;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

/**
 * Without mains power the TV forgets the time and boots with the firmware build date. It stores that
 * date as "last work time", and after network time sync concludes it was idle for over 30 days. This
 * raises the panel refresh counter. The TV runs that check for the first 5 minutes after boot, so for
 * 6 minutes this service corrects the stored date after a clock jump and clears the false flag.
 */
public class FixService extends Service {
    private static final String TAG = "OffRSFix";
    private static final String LAST_WORK_TIME = "persist.odm.tpv.sys.lastworktime";
    private static final String REASON = "persist.odm.tpv.sys.offrsjb_reason";
    private static final long RUN_MS = 6 * 60 * 1000L;
    private static final long POLL_MS = 250L;
    private static final long JUMP_MS = 60 * 60 * 1000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running;
    private long startedAt;
    private long clockOffset;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            long offset = System.currentTimeMillis() - SystemClock.elapsedRealtime();
            if (Math.abs(offset - clockOffset) > JUMP_MS) {
                Log.i(TAG, "clock jumped by " + (offset - clockOffset) + " ms, correcting last work time");
                setProperty(LAST_WORK_TIME, Long.toString(System.currentTimeMillis()));
            }
            clockOffset = offset;
            if ("over30days".equals(getProperty(REASON))) {
                Log.i(TAG, "false over30days flag found, clearing");
                setProperty(REASON, "normal");
            }
            if (SystemClock.elapsedRealtime() - startedAt < RUN_MS) {
                handler.postDelayed(this, POLL_MS);
            } else {
                Log.i(TAG, "done");
                stopSelf();
            }
        }
    };

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(
                new NotificationChannel(TAG, "OffRS Fix", NotificationManager.IMPORTANCE_MIN));
        startForeground(1, new Notification.Builder(this, TAG)
                .setSmallIcon(android.R.drawable.ic_popup_sync)
                .setContentTitle("OffRS Fix").build());
        if (!running) {
            running = true;
            startedAt = SystemClock.elapsedRealtime();
            // A clock still near the firmware build date has not been synchronised yet. If it was
            // synchronised before this service started, treat that as a jump as well.
            boolean synced = System.currentTimeMillis() - Build.TIME > 24 * 60 * 60 * 1000L;
            clockOffset = synced ? 0 : System.currentTimeMillis() - startedAt;
            Log.i(TAG, "started, uptime " + startedAt + " ms, clock synced: " + synced
                    + ", reason: " + getProperty(REASON));
            handler.post(poll);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(poll);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    /** Uses the property service that the TV's own software offers to apps. */
    private void setProperty(String name, String value) {
        Intent intent = new Intent("org.droidtv.tptvservice.setProperty")
                .setComponent(new ComponentName("org.droidtv.tv.tptvservice",
                        "org.droidtv.tv.tptvservice.agent.SetPropertyService"))
                .putExtra("PName", name)
                .putExtra("PValue", value);
        try {
            if (startService(intent) == null) {
                Log.e(TAG, "property service not found");
            }
        } catch (RuntimeException e) {
            Log.e(TAG, "property service refused the request", e);
        }
    }

    private static String getProperty(String name) {
        try {
            return (String) Class.forName("android.os.SystemProperties")
                    .getMethod("get", String.class).invoke(null, name);
        } catch (ReflectiveOperationException e) {
            Log.e(TAG, "cannot read " + name, e);
            return "";
        }
    }
}
