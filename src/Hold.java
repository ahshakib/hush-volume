package app.hush.volume;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.content.SharedPreferences;

/** One repeat clock per control. Never keep changing audio after a stream switch. */
final class Hold implements Runnable {
    interface Owner {
        boolean valid();
        void changed();
    }
    private final View view;
    private final Audio audio;
    private final Owner owner;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private long started;
    private int stream, direction, count;
    private boolean armed;
    Hold(View target, Audio engine, Owner listener) {
        view=target; audio=engine; owner=listener;
    }
    void begin(int s, int dir) {
        stop();
        stream=s; direction=dir; count=0;
        SharedPreferences p=Boot.prefs(view.getContext());
        if (!p.getBoolean("repeat",true)) return;
        started=SystemClock.elapsedRealtime();
        armed=true;
        ui.postDelayed(this, Gesture.HOLD_MS);
    }
    boolean repeated() { return count!=0; }
    void stop() { armed=false; ui.removeCallbacks(this); }
    @Override public void run() {
        if (!armed || !view.isShown() || view.getWindowVisibility()!=View.VISIBLE ||
                !owner.valid() || audio.stream()!=stream || SystemClock.elapsedRealtime()-started>6500) {
            stop(); return;
        }
        SharedPreferences p=Boot.prefs(view.getContext());
        Level l=audio.range(stream);
        int old=audio.get(stream);
        int next=l.repeat(old,direction,p.getBoolean("fine",false),count++);
        int actual=audio.set(stream,next);
        if (actual!=old) audio.tick(view);
        owner.changed();
        if (armed && actual==next && actual!=old && actual!=l.min && actual!=l.max)
            ui.postDelayed(this,l.delay(p.getInt("speed",1)));
        else stop();
    }
}
