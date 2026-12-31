package app.hush.volume;

/** Scale gestures to the actual Android stream, including MIUI's 150-level media range. */
final class Level {
    final int min, max;
    Level(int low, int high) { min = low; max = Math.max(low, high); }
    int clamp(int value) { return Math.max(min, Math.min(max, value)); }
    int step(boolean fine) { return fine ? 1 : Math.max(1, Math.round((max - min) / 20f)); }
    int tap(int at, int direction, boolean fine) { return clamp(at + direction * step(fine)); }
    int percent(int value) { return Math.round(100f * (clamp(value) - min) / Math.max(1, max - min)); }
    int drag(int start, float upDp, int sensitivity) {
        float distance = Math.abs(upDp) - Gesture.SLOP;
        if (distance < 0) return clamp(start);
        float span = sensitivity == 0 ? 450f : sensitivity == 2 ? 210f : 300f;
        int steps = 1 + Math.round(distance * (max - min) / span);
        return clamp(start + (upDp > 0 ? steps : -steps));
    }
    int repeat(int at, int dir, boolean fine, int count) {
        // Start slowly. Bound the speed on streams with very few levels.
        int jump = fine && count < 3 ? 1 : Math.max(1, Math.round((max - min) / (fine ? 50f : 30f)));
        return clamp(at + dir * jump);
    }
    int delay(int speed) {
        int ms = speed == 0 ? 215 : speed == 2 ? 95 : 140;
        return max - min <= 20 ? Math.max(ms, 240) : ms;
    }
    int byFraction(float fraction) { return clamp(min + Math.round((max - min) * fraction)); }
    static int top(int space, int height, int position) {
        return Math.round(Math.max(0, space - height) * Math.min(100, Math.max(0, position)) / 100f);
    }
}
