package app.hush.volume;

import android.content.Context;
import android.media.AudioManager;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.os.SystemClock;
import android.widget.Toast;

final class Audio {
    final AudioManager manager;
    final Context context;
    Audio(Context ctx) {
        context = ctx;
        manager = ctx.getSystemService(AudioManager.class);
    }
    int stream() {
        int mode = manager.getMode();
        return (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION)
                ? AudioManager.STREAM_VOICE_CALL : AudioManager.STREAM_MUSIC;
    }
    String name(int s) { return s == AudioManager.STREAM_MUSIC ? "Media" : "Call"; }
    Level range(int s) {
        return new Level(Build.VERSION.SDK_INT >= 28 ? manager.getStreamMinVolume(s) : 0,
                manager.getStreamMaxVolume(s));
    }
    int get(int s) { return manager.getStreamVolume(s); }
    int percent(int s) { return range(s).percent(get(s)); }
    String label(int s) {
        Level l = range(s);
        int v = get(s);
        return name(s) + "  " + l.percent(v) + "%   ·   " + v + "/" + l.max;
    }
    private long lastTick;
    void tick(View target) {
        long now=SystemClock.uptimeMillis();
        if (now-lastTick<85 || !Boot.prefs(context).getBoolean("haptic",false)) return;
        lastTick=now;
        target.performHapticFeedback(Build.VERSION.SDK_INT>=27
                ? HapticFeedbackConstants.TEXT_HANDLE_MOVE : HapticFeedbackConstants.CLOCK_TICK);
    }
    int set(int s, int value) {
        if (s != stream()) return get(s);
        try {
            if (get(s) != value) manager.setStreamVolume(s, range(s).clamp(value), 0);
        } catch (RuntimeException blocked) {
            Toast.makeText(context, "Android blocked this volume change.", Toast.LENGTH_SHORT).show();
        }
        return get(s);
    }
    int tap(int s, int dir) {
        boolean fine = Boot.prefs(context).getBoolean("fine", false);
        return set(s, range(s).tap(get(s), dir, fine));
    }
}
