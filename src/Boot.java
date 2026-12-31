package app.hush.volume;

import android.content.*;
import android.os.UserManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

public final class Boot extends BroadcastReceiver {
    // Startup callbacks run on the main thread. Cover the short gap between a
    // successful start request and EdgeService.onCreate(), without a timer.
    private static long requestedUntil;
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("hush", Context.MODE_PRIVATE); }
    static boolean allowed(Context c) { return Settings.canDrawOverlays(c); }
    static boolean start(Context c) {
        try {
            return c.startForegroundService(new Intent(c, EdgeService.class)) != null;
        } catch (RuntimeException ex) {
            Log.w("Hush", "Foreground service start was blocked", ex);
            return false;
        }
    }
    static void restore(Context c, Startup event) {
        // All preferences stay credential-protected, including the autostart opt-in.
        boolean unlocked = c.getSystemService(UserManager.class).isUserUnlocked();
        if (!unlocked) return;
        SharedPreferences p = prefs(c);
        EdgeService current = EdgeService.live;
        boolean enabled = p.getBoolean("handle", false);
        if (event.shouldStart(unlocked, p.getBoolean("boot", false), enabled,
                p.getBoolean("notification", false), p.getBoolean("locked", true), current!=null)) {
            if (SystemClock.elapsedRealtime() < requestedUntil) return;
            if (start(c)) {
                requestedUntil=SystemClock.elapsedRealtime()+1500;
                Log.i("Hush", "Requested controls via " + event);
            }
        } else if (event==Startup.BOOT_COMPLETED && current!=null && enabled &&
                p.getBoolean("boot", false) && !current.paused() && !EdgeService.shown()) {
            // If Android wasn't ready to attach the early window, retry just that window.
            current.updateHandle();
        }
    }
    public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) restore(c,Startup.BOOT_COMPLETED);
        else if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) restore(c,Startup.APP_UPDATED);
    }
}
