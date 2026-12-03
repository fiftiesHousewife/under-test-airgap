package io.github.fiftieshousewife.airgap.localstart.starting;

import java.io.IOException;

/** Starts the application once under the agent, and says how the start went. */
public interface Starter {

    /**
     * @return whether it became ready, how it ended, and the last of its output
     * @throws IOException if it can't be started
     * @throws InterruptedException if the build is stopped while it runs
     */
    StartResult start() throws IOException, InterruptedException;
}
