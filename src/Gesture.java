package app.hush.volume;

/** Direction lock and dead zones. Distances are density-independent pixels. */
final class Gesture {
    static final int SLOP=8, WAIT=0, DRAG=1, EXPAND=2, CANCEL=3, HORIZONTAL=4;
    static final int HOLD_MS=400;
    static int edge(float inward, float up) {
        if (Math.abs(inward) > Math.abs(up)) {
            if (inward >= 26) return EXPAND;
            if (inward <= -12) return CANCEL;
            return WAIT;
        }
        return Math.abs(up) >= SLOP ? DRAG : WAIT;
    }
    static int meter(float dx, float dy, int slop) {
        if (Math.max(Math.abs(dx), Math.abs(dy)) < slop) return WAIT;
        return Math.abs(dx) > Math.abs(dy)*1.25f ? HORIZONTAL : CANCEL;
    }
    static boolean hidden(boolean locked, long now, long until) {
        return !locked && now < until;
    }
}
