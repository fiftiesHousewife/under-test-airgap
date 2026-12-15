package io.github.fiftieshousewife.airgap.localstart.databases;

import org.junit.platform.launcher.LauncherSession;
import org.junit.platform.launcher.LauncherSessionListener;

/**
 * Removes the shared memory segments the tests' Postgres servers left once the tests end, so a server a test killed,
 * or one stopped with its JVM, doesn't hold one of the 32 segments macOS allows into the next build (see LeftSegments).
 */
public final class LeftSegmentsAtTheEnd implements LauncherSessionListener {

    @Override
    public void launcherSessionClosed(final LauncherSession session) {
        LeftSegments.removeAll();
    }
}
