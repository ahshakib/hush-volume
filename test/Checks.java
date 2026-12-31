package app.hush.volume;
public class Checks {
    public static void main(String[] args) {
        for (int mask=0;mask<64;mask++) {
            boolean unlocked=(mask&1)!=0, boot=(mask&2)!=0, handle=(mask&4)!=0;
            boolean buttons=(mask&8)!=0, lock=(mask&16)!=0, running=(mask&32)!=0;
            boolean canRestore=unlocked && (handle || buttons) && !running;
            assert Startup.APP_UPDATED.shouldStart(unlocked,boot,handle,buttons,lock,running)==canRestore;
            assert Startup.BOOT_COMPLETED.shouldStart(unlocked,boot,handle,buttons,lock,running)==(canRestore && boot);
            assert Startup.LOCK_CONNECTED.shouldStart(unlocked,boot,handle,buttons,lock,running)==(canRestore && boot && handle && lock);
            assert Startup.LOCK_CREATED.shouldStart(unlocked,boot,handle,buttons,lock,running)==(canRestore && boot && handle && lock);
            assert Startup.FIRST_UNLOCK.shouldStart(unlocked,boot,handle,buttons,lock,running)==(canRestore && boot && handle && lock);
        }
        System.out.println("Passed 320 startup cases including opt-out, already running, fallback and pre-unlock.");
        for (int mask=0;mask<64;mask++) {
            boolean on=(mask&1)!=0, enabled=(mask&2)!=0, locked=(mask&4)!=0;
            boolean showLocked=(mask&8)!=0, connected=(mask&16)!=0, overlay=(mask&32)!=0;
            int mode=HandleMode.choose(on,enabled,locked,showLocked,connected,overlay);
            assert (mode==HandleMode.LOCK)==(on && enabled && locked && showLocked && connected);
            assert (mode==HandleMode.NORMAL)==(on && enabled && overlay && (!locked || (showLocked && !connected)));
            if (!on || !enabled || (locked&&!showLocked)) assert mode==HandleMode.HIDDEN;
        }
        System.out.println("All 64 display, lock, service and permission combinations passed.");
        int pairs = 0;
        for(int[] r:new int[][]{{0,150},{0,15},{1,8},{0,25},{0,100},{1,1}}) {
            Level l=new Level(r[0],r[1]);
            for(int v=l.min;v<=l.max;v++) {
                assert l.percent(v)>=0 && l.percent(v)<=100;
                assert l.tap(v,1,false)>=v && l.tap(v,1,false)<=l.max;
                assert l.tap(v,-1,false)<=v && l.tap(v,-1,false)>=l.min;
                assert l.tap(v,1,true)==Math.min(l.max,v+1);
                assert l.tap(v,-1,true)==Math.max(l.min,v-1);
                for (int speed=0;speed<3;speed++) {
                    assert l.drag(v,0,speed)==v;
                    assert l.drag(v,-7.9f,speed)==v && l.drag(v,7.9f,speed)==v;
                    assert l.drag(v,-8,speed)==l.clamp(v-1) && l.drag(v,8,speed)==l.clamp(v+1);
                    assert l.drag(v,-500,speed)==l.min && l.drag(v,500,speed)==l.max;
                    assert l.delay(speed)>=95;
                }
                for (int i=0;i<15;i++) for(boolean fine:new boolean[]{true,false}) {
                    assert l.repeat(v,-1,fine,i)>=l.min && l.repeat(v,-1,fine,i)<=v;
                    assert l.repeat(v,1,fine,i)<=l.max && l.repeat(v,1,fine,i)>=v;
                }
                assert l.byFraction(-.2f)==l.min && l.byFraction(1.2f)==l.max;
                if(v>=l.min+l.step(false)) assert l.tap(l.tap(v,-1,false),1,false)==v;
                pairs++;
            }
        }
        Level redmi=new Level(0,150);
        assert redmi.tap(83,-1,false)==75 && redmi.tap(75,1,false)==83;
        assert redmi.drag(83,-20,1)==76;
        assert redmi.percent(83)==55 && redmi.percent(82)==55;
        assert redmi.repeat(83,-1,true,0)==82 && redmi.repeat(83,-1,true,3)==80;
        assert redmi.delay(2)<redmi.delay(1) && redmi.delay(1)<redmi.delay(0);
        assert redmi.drag(70,42,0)<redmi.drag(70,42,1) && redmi.drag(70,42,1)<redmi.drag(70,42,2);
        assert Gesture.edge(0,7)==Gesture.WAIT && Gesture.edge(0,-8)==Gesture.DRAG;
        assert Gesture.edge(28,5)==Gesture.EXPAND && Gesture.edge(-15,-6)==Gesture.CANCEL;
        assert Gesture.meter(3,2,10)==Gesture.WAIT && Gesture.meter(30,10,10)==Gesture.HORIZONTAL;
        assert Gesture.meter(14,40,10)==Gesture.CANCEL && Gesture.meter(12,-11,10)==Gesture.CANCEL;
        assert Gesture.hidden(false,0,600000) && !Gesture.hidden(true,0,600000);
        assert !Gesture.hidden(false,600000,600000);
        for(int h:new int[]{20,320,880,1080,2200}) for(int p=-1;p<=101;p++) {
            int top=Level.top(h,308,p);
            assert top>=0 && top<=Math.max(0,h-308);
        }
        System.out.println("Passed range, tap, drag and boundary checks across "+pairs+" levels and 515 placements.");
    }
}
