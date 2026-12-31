package app.hush.volume;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.util.Log;
import android.view.*;
import android.widget.*;
import java.util.Collections;

/** Everything runs on the main thread. No polling, wakelocks or always-on animation. */
public final class EdgeService extends Service {
    private static final String CHANNEL = "controls";
    private static final String LOCK_CHANNEL = "lock_controls";
    private static final int ID = 8;
    private SharedPreferences prefs;
    private WindowManager wm;
    private KeyguardManager lock;
    private Audio audio;
    private LockHandle windowOwner;
    private boolean onLock;
    private Handle handle;
    private Readout badge;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean screen, left, busy, foreground, firstFrame;
    private float d;
    private int handleY, available, touchWidth;
    private long hiddenUntil;
    private static final long PAUSE_MS=10*60*1000L;
    boolean paused() { return Gesture.hidden(false,SystemClock.elapsedRealtime(),hiddenUntil); }
    private final Runnable resumeTimer=() -> {
        if (foreground) { updateHandle(); publish(); }
    };
    void pauseHandle(boolean hide) {
        if (lock.isKeyguardLocked() || !screen || !prefs.getBoolean("handle",false)) return;
        hiddenUntil=hide ? SystemClock.elapsedRealtime()+PAUSE_MS : 0;
        updateHandle();
        publish();
    }
    static EdgeService live;
    static Runnable changed;
    static String problem;
    static void refresh() { if (changed != null) changed.run(); }
    static boolean shown() {
        return live != null && live.handle != null && live.handle.isShown()
                && live.handle.getWindowVisibility() == View.VISIBLE && problem == null;
    }
    private boolean lockEnabled() { return prefs.getBoolean("locked", true); }
    private boolean permitted() {
        return foreground && screen && getSystemService(PowerManager.class).isInteractive()
                && (!lock.isKeyguardLocked() || lockEnabled());
    }
    private boolean lockControls() { return lockEnabled() && (!screen || lock.isKeyguardLocked()); }
    private void publish() {
        if (foreground) getSystemService(NotificationManager.class).notify(ID,notification());
    }
    private final Runnable checkLock = () -> {
        if (foreground) {
            updateHandle();
            publish();
        }
    };
    private final BroadcastReceiver screenEvents = new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
            screen = !Intent.ACTION_SCREEN_OFF.equals(i.getAction()) && getSystemService(PowerManager.class).isInteractive();
            ui.removeCallbacks(checkLock);
            if (!screen) detach();
            else updateHandle();
            publish();
            if (screen) ui.postDelayed(checkLock,550);
        }
    };
    public IBinder onBind(Intent i) { return null; }
    public void onCreate() {
        super.onCreate();
        live = this;
        prefs = Boot.prefs(this);
        wm = getSystemService(WindowManager.class);
        lock = getSystemService(KeyguardManager.class);
        audio = new Audio(this);
        d = getResources().getDisplayMetrics().density;
        screen = getSystemService(PowerManager.class).isInteractive();
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Volume controls", NotificationManager.IMPORTANCE_LOW);
        ch.setSound(null, null);
        ch.setShowBadge(false);
        ch.enableVibration(false);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        NotificationChannel lc = new NotificationChannel(LOCK_CHANNEL, "Lock screen volume", NotificationManager.IMPORTANCE_DEFAULT);
        lc.setDescription("Silent volume buttons while locked");
        lc.setSound(null, null);
        lc.enableVibration(false);
        lc.setShowBadge(false);
        lc.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        getSystemService(NotificationManager.class).createNotificationChannel(lc);
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenEvents, f, RECEIVER_NOT_EXPORTED);
        else registerReceiver(screenEvents, f);
    }
    private PendingIntent command(String op) {
        return PendingIntent.getService(this, 0, new Intent(this, EdgeService.class).setAction(op),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private Notification.Action action(String label, String op) {
        Notification.Action.Builder a = new Notification.Action.Builder(Icon.createWithResource(this, R.drawable.signal), label, command(op));
        if (Build.VERSION.SDK_INT >= 31) a.setAuthenticationRequired("hide".equals(op) || "resume".equals(op));
        return a.build();
    }
    private Notification notification() {
        if (lockControls()) {
            int stream = audio.stream();
            String volume = audio.name(stream) + "  " + audio.percent(stream) + "%";
            RemoteViews controls = new RemoteViews(getPackageName(), R.layout.locked);
            controls.setTextViewText(R.id.label, volume);
            controls.setOnClickPendingIntent(R.id.lower,command("down"));
            controls.setOnClickPendingIntent(R.id.raise,command("up"));
            Notification.Builder l = new Notification.Builder(this, LOCK_CHANNEL)
                    .setSmallIcon(R.drawable.signal).setOngoing(true).setOnlyAlertOnce(true)
                    .setShowWhen(false).setColor(0xff00765e).setContentTitle("Hush Volume")
                    .setContentText(volume).setCategory(Notification.CATEGORY_SERVICE)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setStyle(new Notification.DecoratedCustomViewStyle())
                    .setCustomContentView(controls).setCustomBigContentView(controls);
            if (Build.VERSION.SDK_INT>=31) l.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
            return l.build();
        }
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.signal).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
                .setColor(0xff007c62).setContentTitle("Hush Volume").setContentIntent(open)
                .setContentText(paused() ? "Handle hidden temporarily  ·  Tap to manage" : "Expand for volume controls  ·  Tap for settings")
                .setCategory(Notification.CATEGORY_SERVICE).setVisibility(Notification.VISIBILITY_PRIVATE)
                .addAction(action("−  Lower", "down")).addAction(action("+  Raise", "up"));
        if (prefs.getBoolean("handle",false))
            b.addAction(paused() ? action("Show now","resume") : action("Hide 10 min","hide"));
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }
    public int onStartCommand(Intent i, int flags, int id) {
        String op = i == null ? null : i.getAction();
        boolean enabled = prefs.getBoolean("handle", false);
        if (!enabled) hiddenUntil=0;
        if (!enabled && !prefs.getBoolean("notification", false)) {
            foreground=false;
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }
        try { startForeground(ID, notification()); foreground=true; }
        catch (RuntimeException ex) {
            problem = "Android stopped the service. Open app info and check battery settings.";
            Log.w("Hush", "Cannot start controls", ex);
            stopSelf();
            return START_NOT_STICKY;
        }
        if ("hide".equals(op) || "resume".equals(op)) pauseHandle("hide".equals(op));
        else updateHandle();
        if (("up".equals(op) || "down".equals(op)) && permitted()) {
            int s = audio.stream();
            audio.tap(s, "up".equals(op) ? 1 : -1);
            if (lockControls()) publish();
            if (handle != null) feedback(s,false);
            else if (!lock.isKeyguardLocked()) Toast.makeText(this, audio.label(s), Toast.LENGTH_SHORT).show();
            refresh();
        }
        return START_STICKY;
    }
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        d = getResources().getDisplayMetrics().density;
        detach();
        updateHandle();
    }
    private int px(float a) { return Math.round(a*d); }
    private WindowManager.LayoutParams make(int width, int height, boolean touchable) {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        if (!touchable) flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(width, height,
                windowOwner == null ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY :
                        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        lp.gravity = (left ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP;
        lp.setTitle(touchable ? (onLock ? "Hush lock edge" : "Hush edge") : "Hush level");
        lp.windowAnimations = 0;
        return lp;
    }
    void updateHandle() {
        hideBadge();
        problem = null;
        boolean locked=lock.isKeyguardLocked();
        boolean enabled=prefs.getBoolean("handle",false);
        boolean overlay=Boot.allowed(this);
        ui.removeCallbacks(resumeTimer);
        long remaining=hiddenUntil-SystemClock.elapsedRealtime();
        if (remaining>0 && screen) ui.postDelayed(resumeTimer,remaining);
        int mode=HandleMode.choose(screen,enabled && (locked || remaining<=0),locked,lockEnabled(),LockHandle.active!=null,overlay);
        LockHandle owner=mode==HandleMode.LOCK ? LockHandle.active : null;
        if (owner!=windowOwner || locked!=onLock) {
            detach();
            windowOwner=owner;
            onLock=locked;
            wm=owner==null ? getSystemService(WindowManager.class) :
                    (WindowManager)owner.getSystemService(Context.WINDOW_SERVICE);
        }
        if (mode==HandleMode.HIDDEN) {
            if (screen && enabled && !locked && !paused() && !overlay)
                problem="Allow display over other apps to show the handle.";
            detach();
            refresh();
            return;
        }
        left = prefs.getBoolean("left", false);
        try {
        available = getResources().getDisplayMetrics().heightPixels;
        if (Build.VERSION.SDK_INT >= 30) {
            WindowMetrics m = wm.getCurrentWindowMetrics();
            Insets bars = m.getWindowInsets().getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            available = m.getBounds().height() - bars.top - bars.bottom;
        }
        int height = Math.min(px(Math.max(96,Math.min(176,prefs.getInt("height",112)))), Math.max(px(56), available / 2));
        touchWidth=px(Math.max(21,Math.min(36,prefs.getInt("width",28))));
        WindowManager.LayoutParams lp = make(touchWidth, height, true);
        handleY = lp.y = Level.top(available, height, prefs.getInt("position", 53));
            if (handle == null) {
                handle = new Handle();
                wm.addView(handle, lp);
            } else wm.updateViewLayout(handle, lp);
            handle.invalidate();
            ui.removeCallbacks(verify);
            ui.postDelayed(verify, 550);
        } catch (RuntimeException ex) {
            Log.w("Hush", "Cannot attach edge", ex);
            detach();
            problem = "Couldn’t show the handle. Check permissions and the lock screen setup.";
        }
        refresh();
    }
    private final Runnable verify = () -> {
        if (handle != null && (!handle.isAttachedToWindow() || !handle.isShown()
                || handle.getWindowVisibility() != View.VISIBLE || handle.getWidth() == 0)) {
            problem = "Handle hidden. Check MIUI pop-up permissions or try the home screen.";
        }
        refresh();
    };
    private final Runnable fade = this::hideBadge;
    private void hideBadge() {
        ui.removeCallbacks(fade);
        if (badge != null) {
            try { wm.removeViewImmediate(badge); } catch (RuntimeException ignored) {}
            badge = null;
        }
    }
    /** A small, non-touchable window. The pointer stays in the original edge strip. */
    private final class Readout extends View {
        final boolean expanded;
        final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        int value, percent, max;
        float fill;
        String title;
        Readout(boolean large) {
            super(EdgeService.this.windowOwner==null?EdgeService.this:EdgeService.this.windowOwner);
            expanded=large;
            GradientDrawable shape=new GradientDrawable();
            shape.setColor(0xff103b35); shape.setCornerRadius(px(22)); setBackground(shape);
            ink.setTextAlign(Paint.Align.CENTER);
            ink.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            ink.setStrokeCap(Paint.Cap.ROUND);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void showLevel(int s) {
            Level range=audio.range(s);
            value=audio.get(s); max=range.max; percent=range.percent(value);
            title=audio.name(s);
            fill=(value-range.min)/(float)Math.max(1,max-range.min);
            invalidate();
        }
        protected void onDraw(Canvas c) {
            float mid=getWidth()/2f;
            ink.setColor(0xffacffce);
            if (!expanded) {
                String line=title+"  "+percent+"%   ·   "+value+"/"+max;
                ink.setTextSize(14*d);
                if (ink.measureText(line)>getWidth()-px(16))
                    ink.setTextSize(ink.getTextSize()*(getWidth()-px(16))/ink.measureText(line));
                c.drawText(line,mid,(getHeight()-ink.ascent()-ink.descent())/2f,ink);
                return;
            }
            ink.setTextSize(12*d); c.drawText(title,mid,20*d,ink);
            ink.setColor(Color.WHITE); ink.setTextSize(20*d); c.drawText(percent+"%",mid,44*d,ink);
            float top=62*d, bottom=getHeight()-40*d, knob=bottom-(bottom-top)*fill;
            ink.setStrokeWidth(12*d); ink.setColor(0xff44695e); c.drawLine(mid,top,mid,bottom,ink);
            ink.setColor(0xffa7f9ca); c.drawLine(mid,knob,mid,bottom,ink);
            ink.setColor(Color.WHITE); c.drawCircle(mid,knob,9*d,ink);
            ink.setTextSize(13*d); c.drawText(value+" / "+max,mid,getHeight()-14*d,ink);
        }
    }
    private void feedback(int stream, boolean large) {
        if (handle==null) return;
        if (badge!=null && large!=badge.expanded) hideBadge();
        if (badge==null) {
            badge=new Readout(large);
            WindowManager.LayoutParams p=make(px(large?92:184),large?Math.min(available,px(230)):px(44),false);
            p.x=touchWidth+px(large?46:8);
            p.y=Math.max(0,Math.min(available-p.height,handleY+(handle.getHeight()-p.height)/2));
            p.alpha=.79f;
            try { wm.addView(badge,p); } catch (RuntimeException e) { badge=null; return; }
        }
        badge.showLevel(stream);
        ui.removeCallbacks(fade);
        if (!busy) ui.postDelayed(fade,850);
    }
    private void detach() {
        if (handle!=null) handle.cancel();
        busy=false;
        hideBadge();
        ui.removeCallbacks(verify);
        if (handle != null) {
            try { wm.removeViewImmediate(handle); } catch (RuntimeException ignored) {}
            handle = null;
        }
    }
    public void onDestroy() {
        foreground=false;
        unregisterReceiver(screenEvents);
        detach();
        ui.removeCallbacksAndMessages(null);
        if (live == this) live = null;
        refresh();
        super.onDestroy();
    }
    private final class Handle extends View implements Hold.Owner {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Hold hold = new Hold(this,audio,this);
        int s, start, direction, pointer, motion, sensitivity;
        float down, x0;
        boolean travel;
        Handle() {
            super(EdgeService.this.windowOwner==null? EdgeService.this : EdgeService.this.windowOwner);
            setContentDescription("Volume. Tap or hold either end, slide vertically, or swipe inward to expand.");
            setClickable(true);
            setFilterTouchesWhenObscured(true);
        }
        protected void onWindowVisibilityChanged(int v) {
            super.onWindowVisibilityChanged(v);
            if (v == VISIBLE && handle == this) { problem = null; post(EdgeService::refresh); }
            else if (handle==this && busy) cancel();
        }
        public boolean onFilterTouchEventForSecurity(MotionEvent e) {
            if (super.onFilterTouchEventForSecurity(e)) return true;
            cancel(); return false;
        }
        protected void onSizeChanged(int w,int h,int w0,int h0) {
            if (Build.VERSION.SDK_INT >= 29) setSystemGestureExclusionRects(
                    Collections.singletonList(new Rect(0,0,w,h)));
        }
        protected void onDraw(Canvas c) {
            if (!firstFrame) {
                firstFrame=true;
                Log.i("Hush","First edge frame");
            }
            float x = left ? 6.5f*d : getWidth()-6.5f*d, h = getHeight();
            int a = busy ? 255 : Math.round(2.55f * prefs.getInt("opacity", 62));
            if (onLock) a=Math.max(166,a);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(11*d);
            p.setColor(0xffedfff6); p.setAlpha(a);
            c.drawLine(x,6*d,x,h-6*d,p);
            p.setStrokeWidth(9*d); p.setColor(0xff123c38); p.setAlpha(a);
            c.drawLine(x,6*d,x,h-6*d,p);
            p.setStrokeWidth(1.4f*d); p.setColor(0xffafffce); p.setAlpha(a);
            float y = 0.21f*h;
            c.drawLine(x-2.4f*d,y,x+2.4f*d,y,p);
            c.drawLine(x,y-2.4f*d,x,y+2.4f*d,p);
            c.drawLine(x-2.4f*d,h-y,x+2.4f*d,h-y,p);
            p.setStrokeWidth(2.4f*d);
            c.drawPoint(x,h/2,p);
        }
        private boolean usable() {
            return handle==this && permitted() && onLock==lock.isKeyguardLocked()
                    && (onLock || !paused()) && prefs.getBoolean("handle",false);
        }
        @Override public boolean valid() {
            return busy && motion==Gesture.WAIT && !travel && usable();
        }
        @Override public void changed() {
            feedback(s,motion==Gesture.EXPAND);
            refresh();
        }
        void cancel() {
            hold.stop();
            if (busy) {
                busy=false; invalidate(); hideBadge();
            }
        }
        @Override protected void onDetachedFromWindow() { cancel(); super.onDetachedFromWindow(); }
        private void tap(int stream,int dir) {
            if (!usable() || stream!=audio.stream()) return;
            int old=audio.get(stream);
            if (audio.tap(stream,dir)!=old) audio.tick(this);
            feedback(stream,false); refresh();
        }
        @Override public boolean performClick() {
            super.performClick();
            if (busy) tap(s,direction);
            else tap(audio.stream(),1);
            return true;
        }
        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setText(audio.label(audio.stream()));
            info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(
                    android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK,"Raise volume"));
            info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(
                    android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD,"Lower volume"));
        }
        @Override public boolean performAccessibilityAction(int action, Bundle args) {
            if (action==android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD && usable()) {
                tap(audio.stream(),-1); if (onLock) publish(); return true;
            }
            return super.performAccessibilityAction(action,args);
        }
        private void move(MotionEvent e) {
            float up=(down-e.getRawY())/d;
            float inward=(e.getRawX()-x0)/d*(left?1:-1);
            if (motion==Gesture.WAIT) {
                if (Math.max(Math.abs(up),Math.abs(inward))>=Gesture.SLOP) { travel=true; hold.stop(); }
                motion=Gesture.edge(inward,up);
                if (motion==Gesture.CANCEL) { cancel(); return; }
                if (motion==Gesture.WAIT) return;
                start=audio.get(s);
                if (motion==Gesture.EXPAND) {
                    down=e.getRawY(); changed(); return;
                }
            }
            int before=audio.get(s), next=audio.range(s).drag(start,up,sensitivity);
            if (next!=before) {
                if (audio.set(s,next)!=before) audio.tick(this);
                changed();
            }
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            int action=e.getActionMasked();
            if (action==MotionEvent.ACTION_DOWN) {
                cancel();
                if (!usable()) return false;
                pointer=e.getPointerId(0);
                down=e.getRawY(); x0=e.getRawX();
                s=audio.stream();
                direction=e.getY()<getHeight()/2f ? 1 : -1;
                sensitivity=prefs.getInt("sensitivity",1);
                motion=Gesture.WAIT; travel=false; busy=true; invalidate();
                feedback(s,false); hold.begin(s,direction); return true;
            }
            if (!busy) return true;
            if (action==MotionEvent.ACTION_CANCEL || e.getPointerCount()!=1 ||
                    pointer!=e.getPointerId(0) || !usable() || audio.stream()!=s) {
                cancel(); return true;
            }
            if (action==MotionEvent.ACTION_MOVE) move(e);
            if (action==MotionEvent.ACTION_UP) {
                hold.stop();
                if (motion==Gesture.WAIT && !travel && !hold.repeated()) {
                    if (Math.max(Math.abs(down-e.getRawY()),Math.abs(x0-e.getRawX()))<d*Gesture.SLOP) performClick();
                }
                busy=false; invalidate();
                if (motion==Gesture.EXPAND) hideBadge();
                else { ui.removeCallbacks(fade); ui.postDelayed(fade,850); }
                if (lockControls()) publish();
            }
            return true;
        }
    }
}
