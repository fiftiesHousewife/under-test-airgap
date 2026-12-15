package io.github.fiftieshousewife.airgap.localstart.starting;

import java.io.IOException;

/** What the loop runs once a start is ready, so the application sends what it sends only when used. */
public interface Exerciser {

    /**
     * Exercises the running application, until done or the time it has runs out.
     *
     * @throws IOException if what it writes or reads fails
     * @throws InterruptedException if the build is stopped
     */
    void run() throws IOException, InterruptedException;
}
