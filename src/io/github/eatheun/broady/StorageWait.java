package io.github.eatheun.broady;

/**
 * When Home reads the user's own files: once shared storage, where Broady's folder is, is mounted. Android mounts it on
 * its own, up to some seconds after the unlock at boot, and does not always tell, so it is looked at again and again.
 * Mounted at the first look, as at every start but the one at boot, the files are read at once. Home does not wait
 * longer than {@link #LIMIT}: then the files are read as if there were none, and once more when the storage comes. When
 * it goes while Broady is in use, {@link #again} waits for it to come back. It runs on a thread of its own, and nothing
 * here touches Android, so what a late mount does is a unit test.
 */
abstract class StorageWait implements Runnable {
    /** The longest Home waits, and the time between two looks before and after that, in milliseconds. */
    static final int LIMIT = 3000, SOON = 100, LATER = 1000;
    private volatile boolean over;
    /** {@link #run} or {@link #again} is still looking. */
    private boolean looking = true;

    abstract boolean mounted();

    abstract void pause(int ms);

    /** Read the files and build Home from them; {@code again} when Home was built without them. */
    abstract void read(boolean again);

    @Override public final void run() {
        boolean mounted = mounted();
        for (int left = LIMIT; !mounted && left > 0 && !over; left -= SOON) {
            pause(SOON);
            mounted = mounted();
        }
        if (!over) read(false);
        if (!mounted) comeBack();
        synchronized (this) { looking = false; }
    }

    /**
     * Home was built or a theme taken without the storage, which was there before: read the files again once it is back.
     * Runs until then on the calling thread, unless one is looking already.
     */
    final void again() {
        synchronized (this) {
            if (looking) return;
            looking = true;
        }
        comeBack();
        synchronized (this) { looking = false; }
    }

    private void comeBack() {
        boolean mounted = false;
        while (!mounted && !over) {
            pause(LATER);
            mounted = mounted();
        }
        if (!over) read(true);
    }

    /** The activity is gone: look no more, and read nothing from here on. */
    final void end() {
        over = true;
    }
}
