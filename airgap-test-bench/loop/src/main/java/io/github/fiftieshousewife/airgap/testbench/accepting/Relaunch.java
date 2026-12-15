package io.github.fiftieshousewife.airgap.testbench.accepting;

import java.io.IOException;

/** Launches the application again, as the test bench did last, so what it built can be tried once more. */
@FunctionalInterface
public interface Relaunch {

    /**
     * @throws IOException if a server can't start, or the test bench's files can't be read or written
     * @throws InterruptedException if the build is stopped
     */
    void run() throws IOException, InterruptedException;
}
