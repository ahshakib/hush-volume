package app.hush.volume;
final class HandleMode {
    static final int HIDDEN=0, NORMAL=1, LOCK=2;
    static int choose(boolean displayOn,boolean enabled,boolean locked,boolean onLock,boolean connected,boolean overlay) {
        if (!displayOn || !enabled || (locked && !onLock)) return HIDDEN;
        if (locked && connected) return LOCK;
        return overlay ? NORMAL : HIDDEN;
    }
}
