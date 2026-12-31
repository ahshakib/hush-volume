package app.hush.volume;

/** Startup events are independent. The normal boot broadcast may arrive much later. */
enum Startup {
    FIRST_UNLOCK, LOCK_CREATED, LOCK_CONNECTED, BOOT_COMPLETED, APP_UPDATED;

    boolean shouldStart(boolean unlocked, boolean boot, boolean handle, boolean buttons,
                        boolean lockEnabled, boolean alreadyRunning) {
        if (!unlocked || alreadyRunning || (!handle && !buttons)) return false;
        if (this == APP_UPDATED) return true;
        if (!boot) return false;
        return this == BOOT_COMPLETED || (handle && lockEnabled);
    }
}
