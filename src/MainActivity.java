package app.hush.volume;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;

public final class MainActivity extends Activity {
    private static final int INK=0xff123732, GREEN=0xff00765e, MUTED=0xff516860,
            LIGHT=0xffedf3f0, MINT=0xffa7f9ca, PAPER=0xfff2f5f1, WHITE=Color.WHITE;
    private SharedPreferences prefs;
    private Audio audio;
    private TextView level, streamLabel, exact, state, hide, mute, save, recall, lockInfo,
            lockSetup, status, setupButton, overlayInfo, troubleshoot, notificationInfo, speedLabel;
    private LinearLayout setup, speeds, mediaActions;
    private TextView[] modes;
    private Switch boot, lockScreen, repeat, haptic;
    private VolumeButton minus,plus;
    private boolean expanded;
    private ScrollView scroll;
    private Meter meter;
    private boolean requesting, failed;
    private int px(float n) {return Math.round(getResources().getDisplayMetrics().density*n);}
    private LinearLayout.LayoutParams size(int w, int h) {return new LinearLayout.LayoutParams(w,h);}
    private LinearLayout.LayoutParams flex(int h) {return new LinearLayout.LayoutParams(0,h,1);}
    private GradientDrawable bg(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(px(radius)); shape.setColor(color);
        return shape;
    }
    private void pressable(View v, int color, int radius) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x28199773),
                bg(color,radius), bg(WHITE,radius)));
    }
    private LinearLayout layout(boolean row) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        if (row) l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    private LinearLayout panel(LinearLayout parent, int color, int top) {
        LinearLayout p = layout(false);
        p.setBackground(bg(color,24)); p.setPadding(px(19),px(15),px(19),px(15));
        LinearLayout.LayoutParams lp = size(-1,-2);
        lp.topMargin=px(top); parent.addView(p,lp);
        return p;
    }
    private TextView text(String value,float sp,int color,boolean medium) {
        TextView v = new TextView(this); v.setText(value); v.setTextSize(sp); v.setTextColor(color);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif",Typeface.NORMAL));
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    private void gap(LinearLayout p,int height) {p.addView(new View(this),size(-1,px(height)));}
    private void line(LinearLayout p) {
        View v = new View(this); v.setBackgroundColor(0xffe6eee9);
        LinearLayout.LayoutParams lp=size(-1,px(1)); lp.setMargins(0,px(10),0,px(10));p.addView(v,lp);
    }
    private TextView button(String value, int color, int fill, float sp, View.OnClickListener listener) {
        TextView t = text(value,sp,color,true); t.setGravity(Gravity.CENTER);
        pressable(t,fill,32); t.setOnClickListener(listener); t.setFocusable(true);
        t.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            public void onInitializeAccessibilityNodeInfo(View v, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(v, info);
                info.setClassName(Button.class.getName());
            }
        });
        return t;
    }
    private Switch toggle(LinearLayout p,String title, String desc, View.OnClickListener click) {
        LinearLayout row=layout(true), copy=layout(false);
        row.setMinimumHeight(px(52));
        copy.addView(text(title,16,INK,true));
        TextView detail=text(desc,13,MUTED,false);
        gap(copy,4); copy.addView(detail);
        copy.setPadding(0,0,px(8),0);row.addView(copy,flex(-2));
        Switch sw=new Switch(this);sw.setContentDescription(title);
        sw.setOnClickListener(click);
        row.addView(sw,size(-2,px(48)));
        row.setOnClickListener(v->sw.performClick());
        sw.setFilterTouchesWhenObscured(true);
        p.addView(row,size(-1,-2));return sw;
    }
    private void heading(LinearLayout p, String name) {
        TextView t=text(name,19,INK,true); t.setLetterSpacing(-.025f); p.addView(t); gap(p,14);
    }
    private void select(TextView[] buttons,int index) {
        for (int i=0;i<buttons.length;i++) {
            TextView v=buttons[i]; boolean chosen=i==index;
            if (v.getTag()!=null && v.isSelected()==chosen) continue;
            v.setTag(Boolean.TRUE);
            pressable(v,chosen?INK:LIGHT,22);v.setTextColor(chosen?WHITE:MUTED);v.setSelected(chosen);
        }
    }
    private TextView[] options(LinearLayout p,String key,String[] names,int initial) {
        LinearLayout pair=layout(true); pair.setBackground(bg(LIGHT,26));
        pair.setPadding(px(3),px(3),px(3),px(3));
        TextView[] result=new TextView[names.length];
        for(int i=0;i<names.length;i++) {
            final int index=i;
            TextView item=button(names[i],INK,LIGHT,14,v->{
                if ("mode".equals(key)) { mode(index); return; }
                SharedPreferences.Editor edit=prefs.edit();
                if ("left".equals(key)) edit.putBoolean(key,index==0);
                else if ("fine".equals(key)) edit.putBoolean(key,index==1);
                else edit.putInt(key,index);
                edit.apply();
                select(result,index);
                if ("left".equals(key) && EdgeService.live!=null) EdgeService.live.updateHandle();
            });
            result[i]=item;
            item.setMinimumHeight(px(44)); pair.addView(item,flex(-2));
        }
        select(result,initial);
        p.addView(pair,size(-1,-2)); return result;
    }
    private void duo(LinearLayout p,String title,String key,String a,String b,boolean selected) {
        LinearLayout row=layout(true); row.addView(text(title,15,INK,true),flex(-2));
        LinearLayout group=layout(false); row.addView(group,size(px(162),-2));
        options(group,key,new String[]{a,b},selected?1:0);
        p.addView(row,size(-1,-2));
    }
    private void slider(LinearLayout p,String name,String key,int low,int high,int fallback,String unit) {
        LinearLayout row=layout(true);
        row.addView(text(name,15,INK,true),flex(-2));
        TextView value=text(prefs.getInt(key,fallback)+unit,14,GREEN,true);
        row.addView(value);p.addView(row,size(-1,-2));
        SeekBar bar=new SeekBar(this);
        bar.setContentDescription(name);bar.setMin(low);bar.setMax(high);
        bar.setProgress(prefs.getInt(key,fallback));
        bar.setPadding(px(10),0,px(10),0);
        bar.setProgressTintList(ColorStateList.valueOf(GREEN));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xffbdd0c7));
        bar.setThumbTintList(ColorStateList.valueOf(GREEN));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b,int progress,boolean byUser) {
                value.setText(progress+unit);
                if (!byUser) return;
                prefs.edit().putInt(key,progress).apply();
                if (EdgeService.live!=null) EdgeService.live.updateHandle();
            }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        });
        p.addView(bar,size(-1,px(43)));
    }
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs=Boot.prefs(this); audio=new Audio(this);
        requesting=saved!=null && saved.getBoolean("requesting");
        scroll=new ScrollView(this);
        scroll.setFilterTouchesWhenObscured(true);
        expanded=saved!=null && saved.getBoolean("expanded");
        scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(PAPER);
        if(Build.VERSION.SDK_INT>=35) scroll.setOnApplyWindowInsetsListener((v,ins)->{
            Insets i=ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left,i.top,i.right,i.bottom);return ins;
        });
        LinearLayout page=layout(false);
        page.setPadding(px(18),px(14),px(18),px(28));
        int width=getResources().getDisplayMetrics().widthPixels;
        scroll.addView(page,new FrameLayout.LayoutParams(Math.min(width,px(550)),-2,Gravity.CENTER_HORIZONTAL));
        LinearLayout header=layout(true);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.signal);
        logo.setColorFilter(GREEN);header.addView(logo,size(px(30),px(30)));
        TextView title=text("Hush Volume",23,INK,true);
        title.setPadding(px(10),0,0,0);title.setLetterSpacing(-.035f);
        header.addView(title,flex(-2));
        TextView help=button("?",INK,WHITE,19,v->help());
        help.setContentDescription("Setup help");header.addView(help,size(px(42),px(42)));
        page.addView(header,size(-1,-2));

        LinearLayout hero=panel(page,INK,14);
        hero.setPadding(px(18),px(18),px(18),px(14));
        LinearLayout labels=layout(true);
        streamLabel=text("",15,0xffcef0df,true);
        exact=text("",15,MINT,true);
        labels.addView(streamLabel,flex(-2));labels.addView(exact);
        hero.addView(labels,size(-1,-2));gap(hero,7);
        LinearLayout readout=layout(true);
        level=text("",45,WHITE,true); level.setLetterSpacing(-.05f);
        level.setSingleLine(); level.setAutoSizeTextTypeUniformWithConfiguration(24,45,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        readout.addView(level,flex(px(58)));
        minus=new VolumeButton(-1); plus=new VolumeButton(1);
        readout.addView(minus,size(px(54),px(54)));readout.addView(new View(this),size(px(10),1));
        readout.addView(plus,size(px(54),px(54)));
        hero.addView(readout,size(-1,-2));gap(hero,5);
        meter=new Meter();hero.addView(meter,size(-1,px(50)));
        mediaActions=layout(true);
        mute=button("Mute",MINT,0xff28534a,14,v->muteOrRestore());
        save=button("Save level",MINT,0xff28534a,14,v->remember());
        recall=button("Use saved",INK,MINT,14,v->restoreSaved());
        for (TextView v:new TextView[]{mute,save,recall}) {
            LinearLayout.LayoutParams lp=flex(-2);
            if (v!=mute) lp.leftMargin=px(6);
            v.setMinimumHeight(px(44)); mediaActions.addView(v,lp);
        }
        hero.addView(mediaActions,size(-1,-2));
        LinearLayout quick=panel(page,WHITE,12);
        modes=options(quick,"mode",new String[]{"Handle","Buttons","Off"},2);
        gap(quick,10);
        LinearLayout activity=layout(true);
        state=text("",13,MUTED,false);state.setPadding(0,0,px(6),0);
        activity.addView(state,flex(-2));
        hide=button("Hide 10 min",GREEN,LIGHT,14,v->{
            EdgeService service=EdgeService.live;
            if(service!=null) service.pauseHandle(!service.paused());
        });
        hide.setMinimumHeight(px(46));
        activity.addView(hide,size(px(106),-2));quick.addView(activity,size(-1,-2));
        troubleshoot=button("Review permissions",GREEN,LIGHT,14,v->{
            if (!Boot.allowed(this)) overlaySettings(); else openMiui();
        });
        quick.addView(troubleshoot,size(-1,px(46)));
        LinearLayout look=panel(page,WHITE,12);
        heading(look,"Appearance");
        duo(look,"Screen edge","left","Left","Right",!prefs.getBoolean("left",false));
        gap(look,14);
        slider(look,"Position","position",0,100,53,"%");
        slider(look,"Visibility","opacity",20,100,62,"%");
        slider(look,"Handle height","height",96,176,112," dp");
        slider(look,"Touch width","width",21,36,28," dp");
        look.addView(text("A wider touch area keeps the same thin line but covers more of the screen edge.",13,MUTED,false));
        LinearLayout behavior=panel(page,WHITE,12);
        heading(behavior,"Behavior");
        duo(behavior,"Tap size","fine","Normal","Fine",prefs.getBoolean("fine",false));
        gap(behavior,14);
        behavior.addView(text("Slide sensitivity",15,INK,true)); gap(behavior,6);
        options(behavior,"sensitivity",new String[]{"Low","Medium","High"},prefs.getInt("sensitivity",1));
        line(behavior);
        repeat=toggle(behavior,"Press and hold","Repeat after a short pause.",v->{
            prefs.edit().putBoolean("repeat",repeat.isChecked()).apply(); render();
        });
        speeds=layout(false); gap(speeds,12);
        speedLabel=text("Hold speed",15,INK,true); speeds.addView(speedLabel); gap(speeds,6);
        options(speeds,"speed",new String[]{"Slow","Medium","Fast"},prefs.getInt("speed",1));
        behavior.addView(speeds,size(-1,-2));
        line(behavior);
        haptic=toggle(behavior,"Touch feedback","Gentle vibration when allowed by your phone.",v->{
            prefs.edit().putBoolean("haptic",haptic.isChecked()).apply();
            if (haptic.isChecked()) audio.tick(haptic);
        });
        line(behavior);
        lockScreen=toggle(behavior,"Lock screen","Anyone holding the phone can adjust volume while the display is awake.",v->{
            prefs.edit().putBoolean("locked",lockScreen.isChecked()).apply();
            if(lockScreen.isChecked()) notifyPermission();
            applyState();
        });
        LinearLayout system=panel(page,WHITE,12);
        LinearLayout row=layout(true);
        row.addView(text("System status",18,INK,true),flex(-2));
        setupButton=button("Details",GREEN,LIGHT,14,v->{
            expanded=!expanded; render();
            if(expanded) scroll.post(()->scroll.smoothScrollTo(0,system.getTop()-px(16)));
        });
        row.addView(setupButton,size(px(94),px(46))); system.addView(row,size(-1,-2));
        status=text("",13,MUTED,false); gap(system,7); system.addView(status);
        setup=layout(false); system.addView(setup,size(-1,-2));
        line(setup);
        overlayInfo=text("",14,INK,true); setup.addView(overlayInfo); gap(setup,6);
        notificationInfo=text("",14,INK,true);setup.addView(notificationInfo);gap(setup,8);
        setup.addView(button("Display over other apps",GREEN,LIGHT,14,v->overlaySettings()),size(-1,px(46)));
        line(setup);
        lockInfo=text("",14,MUTED,false); setup.addView(lockInfo,size(-1,-2)); gap(setup,10);
        lockSetup=button("Set up lock handle",GREEN,LIGHT,14,v->lockSettings());
        setup.addView(lockSetup,size(-1,px(46)));
        line(setup);
        boot=toggle(setup,"Start after reboot","Restore controls after you unlock.",v->{
            prefs.edit().putBoolean("boot",boot.isChecked()).apply(); render();
        });
        gap(setup,12);
        if (isMiui()) {
            setup.addView(text("Check Autostart in App info and set Battery saver to No restrictions. MIUI manages these settings separately.",13,MUTED,false));
            gap(setup,10);
            setup.addView(button("Autostart  ·  App info  ↗",GREEN,LIGHT,14,v->appInfo()),size(-1,px(46)));
            gap(setup,8);
            setup.addView(button("Battery saver  ↗",GREEN,LIGHT,14,v->battery()),size(-1,px(46)));
            gap(setup,8);
            setup.addView(button("MIUI pop-up permissions  ↗",GREEN,LIGHT,14,v->openMiui()),size(-1,px(46)));
        } else setup.addView(button("App info & battery settings  ↗",GREEN,LIGHT,14,v->appInfo()),size(-1,px(46)));
        gap(page,18);
        TextView footer=text("Hush Volume 3.0.2    ·    Offline",13,MUTED,false);
        footer.setGravity(Gravity.CENTER); page.addView(footer,size(-1,px(30)));
        setContentView(scroll);
        render();
    }
    private void mode(int index) {
        if (index==0) {
            if (Boot.allowed(this)) startHandle(); else enable(true);
            return;
        }
        prefs.edit().putBoolean("notification",index==1).putBoolean("handle",false).apply();
        if(index==1) notifyPermission();
        applyState();
    }
    private void enable(boolean on) {
        if (!on) {
            prefs.edit().putBoolean("handle",false).putBoolean("notification",false).apply();
            applyState();
        } else if (!Boot.allowed(this)) {
            requesting=false;
            new AlertDialog.Builder(this).setTitle("Show the edge handle")
                .setMessage("Choose Hush Volume on the next screen and allow Display over other apps. Then come back here.\n\nOnly the small handle and a brief volume readout appear over your apps.")
                .setPositiveButton("Open settings",(d,w)->overlaySettings())
                .setNegativeButton("Cancel",null).show();
        } else startHandle();
    }
    private void startHandle() {
        prefs.edit().putBoolean("handle",true).putBoolean("notification",false).apply();
        notifyPermission();
        applyState();
    }
    private void notifyPermission() {
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=0)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},7);
    }
    private void applyState() {
        failed=false;
        if (prefs.getBoolean("handle",false) || prefs.getBoolean("notification",false)) {
            failed=!Boot.start(this);
        } else stopService(new Intent(this,EdgeService.class));
        render();
    }
    private boolean unlocked() {
        return hasWindowFocus() && !getSystemService(KeyguardManager.class).isKeyguardLocked()
                && getSystemService(PowerManager.class).isInteractive();
    }
    private static final int MEDIA=android.media.AudioManager.STREAM_MUSIC;
    private void adjust(View v,int stream,int value) {
        if (!unlocked() || stream!=audio.stream()) return;
        int before=audio.get(stream);
        if (audio.set(stream,value)!=before) audio.tick(v);
        readLevel();
    }
    private void remember() {
        if (!unlocked() || audio.stream()!=MEDIA || audio.get(MEDIA)==0) return;
        int value=audio.get(MEDIA);
        prefs.edit().putInt("favorite",value).apply();
        audio.tick(save);
        readLevel();
        Toast.makeText(this,"Saved "+audio.range(MEDIA).percent(value)+"% for media",Toast.LENGTH_SHORT).show();
    }
    private void restoreSaved() {
        int value=prefs.getInt("favorite",0);
        if (value>0) adjust(recall,MEDIA,value);
    }
    private void muteOrRestore() {
        if (!unlocked() || audio.stream()!=MEDIA) return;
        int value=audio.get(MEDIA);
        if(value>0) {
            prefs.edit().putInt("beforeMute",value).apply();
            adjust(mute,MEDIA,0);
        } else {
            int before=prefs.getInt("beforeMute",0);
            if (before>0) adjust(mute,MEDIA,before);
        }
    }
    private void active(TextView t, boolean on) { t.setEnabled(on); t.setAlpha(on?1f:.58f); }
    private void readLevel() {
        int s=audio.stream(), value=audio.get(s);
        Level range=audio.range(s);
        int percent=range.percent(value);
        streamLabel.setText(audio.name(s)+" volume");
        exact.setText(value+" / "+range.max);
        level.setText(percent+"%");
        mediaActions.setVisibility(s==MEDIA?View.VISIBLE:View.GONE);
        if(s==MEDIA) {
            int before=prefs.getInt("beforeMute",0), fav=prefs.getInt("favorite",0);
            mute.setText(value>0?"Mute":before>0?"Restore "+range.percent(before)+"%":"Muted");
            active(mute,value>0 || before>0);
            active(save,value>0);
            recall.setVisibility(fav>0?View.VISIBLE:View.GONE);
            save.setText(fav>0?"Save":"Save level");
            recall.setText("Use "+range.percent(fav)+"%");
            recall.setContentDescription("Restore saved media volume to "+range.clamp(fav)+" of "+range.max);
        }
        meter.setContentDescription(audio.name(s)+" volume, "+value+" of "+range.max);
        meter.invalidate();
    }
    private void render() {
        readLevel();
        boolean h=prefs.getBoolean("handle",false), n=prefs.getBoolean("notification",false);
        boolean lockOn=prefs.getBoolean("locked",true);
        lockScreen.setChecked(lockOn);
        boolean connected=LockHandle.active!=null;
        lockSetup.setText(connected?"Manage lock handle":"Set up lock handle");
        lockInfo.setText(!lockOn?"Lock screen controls are off.":!h?"Choose Handle to use it while locked.":
            connected?"Lock handle connected. Your edge and position also apply while locked.":"If MIUI hides the handle, enable Hush lock handle in Accessibility.");
        lockInfo.setTextColor(connected && lockOn && h?GREEN:MUTED);
        select(modes,h?0:n?1:2);
        boot.setChecked(prefs.getBoolean("boot",false));
        repeat.setChecked(prefs.getBoolean("repeat",true));
        haptic.setChecked(prefs.getBoolean("haptic",false));
        speeds.setVisibility(repeat.isChecked()?View.VISIBLE:View.GONE);
        boolean ok=Boot.allowed(this);
        boolean shown=h && EdgeService.shown();
        boolean paused=h && EdgeService.live!=null && EdgeService.live.paused();
        boolean alert=failed || ((h||n)&&EdgeService.problem!=null);
        boolean notifications=getSystemService(NotificationManager.class).areNotificationsEnabled();
        String detail="Background controls are off.";
        if(n) detail=notifications?"Volume buttons in your notification.":"Enable notifications in App info.";
        if(h) detail=paused?"Hidden while unlocked.":shown?"Active  ·  Swipe inward to expand.":"Starting the handle…";
        if(alert) detail=failed?"Android blocked startup. Check app info.":EdgeService.problem;
        if(h&&!ok) detail="Allow display over other apps, then return.";
        state.setText(detail);state.setTextColor(shown?GREEN:alert?0xff92451a:MUTED);
        hide.setVisibility((shown || paused)?View.VISIBLE:View.GONE);
        hide.setText(paused?"Show now":"Hide 10 min");
        troubleshoot.setVisibility(alert || (h&&!ok) || (n&&!notifications)?View.VISIBLE:View.GONE);
        if(n&&!notifications) troubleshoot.setOnClickListener(v->appInfo());
        else troubleshoot.setOnClickListener(v->{ if (!ok) overlaySettings(); else openMiui(); });
        setupButton.setText(expanded?"Close  −":"Details  +");
        setup.setVisibility(expanded?View.VISIBLE:View.GONE);
        overlayInfo.setText("Display over other apps   ·   "+(ok?"Allowed":"Off"));
        notificationInfo.setText("Notifications   ·   "+(notifications?"Allowed":"Off"));
        String lockState=!lockOn || (!n&&!h)?"Lock controls off":n?"Lock buttons":connected?"Lock handle connected":"Standard lock overlay";
        status.setText(lockState+"   ·   "+(boot.isChecked()?"Autostart on":"Autostart off"));
    }
    private void battery() {
        Intent i=new Intent("miui.intent.action.HIDDEN_APPS_CONFIG_ACTIVITY")
                .setPackage("com.miui.powerkeeper").putExtra("package_name",getPackageName())
                .putExtra("package_label","Hush Volume");
        if(!launch(i)) appInfo();
    }
    private final class VolumeButton extends TextView implements Hold.Owner {
        final int dir;
        final Hold hold;
        int s;
        boolean down, cancelled;
        float x,y;
        VolumeButton(int direction) {
            super(MainActivity.this);
            dir=direction;
            hold=new Hold(this,audio,this);
            setText(dir<0?"−":"+"); setTextSize(30); setIncludeFontPadding(false);
            setGravity(Gravity.CENTER); setTextColor(dir<0?MINT:INK);
            pressable(this,dir<0?0xff28534a:MINT,28);
            setClickable(true); setFocusable(true);
            setContentDescription(dir<0?"Lower volume":"Raise volume");
        }
        @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
        @Override public boolean valid() { return down && !cancelled && unlocked(); }
        @Override public void changed() { readLevel(); }
        void end() { hold.stop();down=false;setPressed(false); }
        @Override protected void onDetachedFromWindow() { end();super.onDetachedFromWindow(); }
        @Override public boolean performClick() {
            super.performClick(); int stream=down?s:audio.stream();
            adjust(this,stream,audio.range(stream).tap(audio.get(stream),dir,prefs.getBoolean("fine",false)));
            return true;
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            int a=e.getActionMasked();
            if (a==MotionEvent.ACTION_DOWN) {
                if (!unlocked()) return false;
                down=true;cancelled=false;x=e.getX();y=e.getY();s=audio.stream();
                setPressed(true);hold.begin(s,dir);return true;
            }
            if(a==MotionEvent.ACTION_CANCEL || e.getPointerCount()!=1 ||
                    Math.hypot(e.getX()-x,e.getY()-y)>px(14)) { cancelled=true; end();return true; }
            if(a==MotionEvent.ACTION_UP) {
                if(valid() && !hold.repeated()) performClick();
                end();
            }
            return true;
        }
    }
    protected void onResume() {
        super.onResume();
        EdgeService.changed=this::render;
        if (requesting) {
            requesting=false;
            if (Boot.allowed(this)) { startHandle(); return; }
        }
        if (prefs.getBoolean("handle",false) && !Boot.allowed(this)) {
            prefs.edit().putBoolean("handle",false).putBoolean("notification",true).apply();
        }
        if (prefs.getBoolean("handle",false) || prefs.getBoolean("notification",false)) {
            if (EdgeService.live==null) applyState(); else EdgeService.live.updateHandle();
        }
        render();
    }
    private void releaseTouches() {
        if (minus!=null) { minus.end();plus.end();meter.cancel(); }
    }
    protected void onPause() { releaseTouches(); EdgeService.changed=null; super.onPause(); }
    protected void onSaveInstanceState(Bundle b) {
        b.putBoolean("requesting",requesting); b.putBoolean("expanded",expanded);super.onSaveInstanceState(b);
    }
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus && meter!=null) readLevel(); else if(!focus) releaseTouches();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if((e.getFlags() & MotionEvent.FLAG_WINDOW_IS_OBSCURED)!=0) {
            releaseTouches();
            MotionEvent cancel=MotionEvent.obtain(e);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel); cancel.recycle();
            return true;
        }
        return super.dispatchTouchEvent(e);
    }
    private boolean isMiui() { return "xiaomi".equalsIgnoreCase(Build.MANUFACTURER); }
    private boolean launch(Intent i) {
        try { startActivity(i);return true; }
        catch (RuntimeException ex) { return false; }
    }
    private Uri pkg() { return Uri.parse("package:"+getPackageName()); }
    private void appInfo() {
        if (!launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,pkg()))) launch(new Intent(Settings.ACTION_SETTINGS));
    }
    private void overlaySettings() {
        prefs.edit().putBoolean("tried",true).apply();
        requesting=true;
        if (!launch(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,pkg()))
                && !launch(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))) openMiui();
    }
    private void openMiui() {
        requesting=!Boot.allowed(this);
        Intent i=new Intent("miui.intent.action.APP_PERM_EDITOR").setPackage("com.miui.securitycenter")
                .putExtra("extra_pkgname",getPackageName());
        if (!isMiui() || !launch(i)) appInfo();
    }
    private void lockSettings() {
        new AlertDialog.Builder(this).setTitle("Lock screen handle")
            .setMessage("Open Accessibility, find Hush lock handle under Downloaded apps or Installed services and turn it on. You can turn it off there at any time.\n\nThis optional service draws the volume strip while locked. It requests no screen contents, accessibility events, screenshots, gestures or key presses. Anyone holding your locked phone can change its volume.")
            .setPositiveButton("Accessibility",(d,w)->{
                if(!launch(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))) appInfo();
            }).setNegativeButton("Cancel",null).show();
    }
    private void help() {
        new AlertDialog.Builder(this).setTitle("Using Hush")
            .setMessage("Tap + or − for one adjustment. Hold to repeat. Fine moves one system level per tap.\n\nSlide up or down on the edge. Swipe inward, then slide vertically for the large slider. Lift to close.\n\nTap the waveform or drag across it. Mute remembers the last media level. Save level remembers a favorite until you replace it.\n\nHide pauses only the unlocked handle for 10 minutes. Buttons uses just the notification. Off stops background controls.\n\nHush switches to call volume during calls. The lock handle works while the display is awake. Anyone holding the phone can adjust volume.\n\nOpen System status for permissions and startup help. Hush works offline.")
            .setPositiveButton("Done",null).show();
    }
    private final class Meter extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int slop=ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
        int s, motion=Gesture.CANCEL;
        float dx,dy;
        Meter() { super(MainActivity.this);setClickable(true); }
        void cancel() {
            motion=Gesture.CANCEL;
            if (getParent()!=null) getParent().requestDisallowInterceptTouchEvent(false);
        }
        protected void onDraw(Canvas c) {
            int count=Math.max(18,getWidth()/px(6));
            float cell=getWidth()/(float)count;
            p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(cell*.56f);
            float mid=getHeight()/2f, fill=audio.percent(audio.stream())/100f;
            for(int i=0;i<count;i++) {
                double wave=Math.sin(i*.46)+.62*Math.sin(i*.25+1.2)+.45*Math.cos(i*.73);
                float half=(float)(mid*(.15+.36*Math.abs(wave)));
                p.setColor(i+.5f<=count*fill?MINT:0xff46665e);
                c.drawLine((i+.5f)*cell,mid-half,(i+.5f)*cell,mid+half,p);
            }
        }
        @Override public boolean performClick(){super.performClick();return true;}
        @Override public boolean onTouchEvent(MotionEvent e) {
            int a=e.getActionMasked();
            if(a==MotionEvent.ACTION_DOWN) {
                if(!unlocked()) return false;
                s=audio.stream();dx=e.getX();dy=e.getY();motion=Gesture.WAIT;
                return true;
            }
            if(a==MotionEvent.ACTION_CANCEL || e.getPointerCount()!=1 || !unlocked() || s!=audio.stream()) {
                cancel();return true;
            }
            if(motion==Gesture.WAIT) {
                motion=Gesture.meter(e.getX()-dx,e.getY()-dy,slop);
                if(motion==Gesture.HORIZONTAL) getParent().requestDisallowInterceptTouchEvent(true);
            }
            if(motion==Gesture.HORIZONTAL || (a==MotionEvent.ACTION_UP && motion==Gesture.WAIT)) {
                adjust(this,s,audio.range(s).byFraction(e.getX()/Math.max(getWidth(),1)));
                if(a==MotionEvent.ACTION_UP && motion==Gesture.WAIT) performClick();
            }
            if(a==MotionEvent.ACTION_UP) cancel();
            return true;
        }
    }
}
