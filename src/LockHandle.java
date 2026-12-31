package app.hush.volume;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.UserManager;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;

/** Supplies a system-managed overlay window only while the keyguard is showing. */
public final class LockHandle extends AccessibilityService {
    static LockHandle active;
    private boolean waiting;
    private boolean unlocked() { return getSystemService(UserManager.class).isUserUnlocked(); }
    private final BroadcastReceiver firstUnlock = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String action=intent.getAction();
            if (waiting && (Intent.ACTION_USER_UNLOCKED.equals(action) ||
                    Intent.ACTION_USER_PRESENT.equals(action)) && unlocked()) {
                stopWaiting();
                Boot.restore(LockHandle.this,Startup.FIRST_UNLOCK);
            }
        }
    };
    private void stopWaiting() {
        if (waiting) {
            waiting=false;
            unregisterReceiver(firstUnlock);
        }
    }
    @Override public void onCreate() {
        super.onCreate();
        if (unlocked()) {
            // A late system bind need not wait for the accessibility handshake.
            Boot.restore(this,Startup.LOCK_CREATED);
            return;
        }
        // Direct Boot only prepares this one-shot listener. No overlay, volume,
        // stored preferences or accessibility events are used before unlock.
        IntentFilter filter=new IntentFilter(Intent.ACTION_USER_UNLOCKED);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        if (Build.VERSION.SDK_INT>=33) registerReceiver(firstUnlock,filter,RECEIVER_NOT_EXPORTED);
        else registerReceiver(firstUnlock,filter);
        waiting=true;
        Log.i("Hush","Waiting for first unlock");
        // Unlock can race the initial isUserUnlocked check and registration.
        if (unlocked()) {
            stopWaiting();
            Boot.restore(this,Startup.FIRST_UNLOCK);
        }
    }
    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        active=this;
        changed();
        if (unlocked()) {
            stopWaiting();
            Boot.restore(this, Startup.LOCK_CONNECTED);
        }
    }
    private static void changed() {
        if (EdgeService.live!=null) EdgeService.live.updateHandle();
        EdgeService.refresh();
    }
    private void disconnect() {
        if (active==this) { active=null; changed(); }
    }
    @Override public boolean onUnbind(Intent i) { disconnect(); return super.onUnbind(i); }
    @Override public void onDestroy() { stopWaiting(); disconnect(); super.onDestroy(); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}
}
