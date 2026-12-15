package io.github.fiftieshousewife.airgap.localstart.accepting;

import java.io.IOException;

/** Launches the application again, as local start did last, so what it built can be tried once more. */
@FunctionalInterface
public interface Relaunch {

    /**
     * @throws IOException if a server can't start, or local start's files can't be read or written
     * @throws InterruptedException if the build is stopped
     */
    void run() throws IOException, InterruptedException;
}
