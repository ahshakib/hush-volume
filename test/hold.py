"""Exercise the production repeat controller with a fake Android clock and audio stream."""
import os
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

root=Path(__file__).resolve().parents[1]
bin=Path(os.environ['JAVA_HOME'])/'bin'
fake={
'android/os/SystemClock':'''package android.os;
public class SystemClock {
    public static long now;
    public static long elapsedRealtime(){ return now; }
}''',
'android/os/Looper':'''package android.os;
public class Looper { public static Looper getMainLooper(){return new Looper();} }''',
'android/os/Handler':'''package android.os;
public class Handler {
    public static Runnable pending;
    public static long delay;
    public Handler(Looper l) {}
    public void removeCallbacks(Runnable r) { if (r==pending) pending=null; }
    public void postDelayed(Runnable r,long ms) { assert pending==null; pending=r; delay=ms; }
    public static void fire() {
        Runnable r=pending; pending=null; SystemClock.now+=delay; r.run();
    }
}''',
'android/view/View':'''package android.view;
public class View {
    public static final int VISIBLE=0;
    public boolean visible=true;
    public boolean isShown() {return visible;}
    public int getWindowVisibility(){return visible ? VISIBLE : 8;}
    public Object getContext(){return this;}
}''',
'android/content/SharedPreferences':'''package android.content;
public class SharedPreferences {
    public boolean enabled=true;
    public int getInt(String k,int d){return d;}
    public boolean getBoolean(String k,boolean d){return k.equals("repeat")?enabled:true;}
}''',
'Harness':'''package app.hush.volume;
import android.os.*;
import android.view.View;
import android.content.SharedPreferences;
class Boot {
    static final SharedPreferences settings=new SharedPreferences();
    static SharedPreferences prefs(Object o){return settings;}
}
class Audio {
    int value=73, stream=3, ticks;
    boolean blocked;
    int stream(){return stream;}
    Level range(int s){return new Level(0,150);}
    int get(int s){return value;}
    int set(int s,int n){assert s==stream; if(!blocked)value=n; return value;}
    void tick(View v){ticks++;}
}
public class Harness implements Hold.Owner {
    boolean valid=true;
    int changes;
    public boolean valid(){return valid;}
    public void changed(){changes++;}
    public static void main(String[] args) {
        Harness owner=new Harness();
        Audio a=new Audio();
        View v=new View();
        Hold h=new Hold(v,a,owner);
        h.begin(3,-1);
        assert Handler.delay==400 && !h.repeated();
        h.stop(); assert Handler.pending==null && a.value==73;
        h.begin(3,-1);
        for(int value:new int[]{72,71,70,67}) {
            Handler.fire(); assert h.repeated() && a.value==value && Handler.delay==140;
        }
        h.stop(); assert Handler.pending==null && owner.changes==4 && a.ticks==4;
        h.begin(3,1); a.stream=0; Handler.fire();
        assert a.value==67 && Handler.pending==null; a.stream=3;
        h.begin(3,1); v.visible=false; Handler.fire();
        assert a.value==67 && Handler.pending==null; v.visible=true;
        h.begin(3,1); owner.valid=false; Handler.fire();
        assert a.value==67 && Handler.pending==null; owner.valid=true;
        h.begin(3,1); a.blocked=true; Handler.fire();
        assert a.value==67 && Handler.pending==null; a.blocked=false;
        h.begin(3,1); SystemClock.now+=7000; Handler.fire();
        assert a.value==67 && Handler.pending==null;
        a.value=149; h.begin(3,1); Handler.fire();
        assert a.value==150 && Handler.pending==null;
        Boot.settings.enabled=false; h.begin(3,-1);
        assert !h.repeated() && Handler.pending==null;
        System.out.println("PASS hold timing, release, acceleration, stream switch, visibility, cancellation, blocked audio, timeout, limit and disable");
    }
}'''
}
with TemporaryDirectory() as tmp:
    files=[root/'src'/f for f in ('Hold.java','Level.java','Gesture.java')]
    for name,code in fake.items():
        path=Path(tmp)/(name+'.java')
        path.parent.mkdir(parents=True,exist_ok=True)
        path.write_text(code,encoding='utf8')
        files.append(path)
    run([bin/'javac','-encoding','UTF-8','-d',tmp,*files],check=True)
    run([bin/'java','-ea','-cp',tmp,'app.hush.volume.Harness'],check=True)
