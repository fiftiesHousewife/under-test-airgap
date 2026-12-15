package io.github.fiftieshousewife.airgap.dialects.data;

import java.io.File;

/**
 * Runs work once a folder appears, on a daemon thread of its own: so the stand-in keeps every table as soon as the
 * explorer, or the loop's second start, makes its data folder, whether or not the application then runs a statement.
 */
public final class FolderWatch {

    private static final long PAUSE_MILLIS = 100;

    private FolderWatch() {
    }

    /**
     * @param folder the folder to wait for
     * @param work what to run once it is there
     */
    public static void whenMade(final File folder, final Runnable work) {
        final Thread watching = new Thread(() -> waitFor(folder, work), "airgap-data-folder");
        watching.setDaemon(true);
        watching.start();
    }

    private static void waitFor(final File folder, final Runnable work) {
        try {
            while (!folder.isDirectory()) {
                Thread.sleep(PAUSE_MILLIS);
            }
            work.run();
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
    }
}
