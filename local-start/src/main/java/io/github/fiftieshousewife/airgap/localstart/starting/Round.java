package io.github.fiftieshousewife.airgap.localstart.starting;

import java.io.IOException;
import java.util.List;

/**
 * Something the loop builds after a start with nothing new refused, for the next start: answers for its stand-in
 * servers, a database's schema. A round that builds something new has the loop start again.
 */
public interface Round {

    /**
     * @param result how the start went
     * @return what it built, a line each, or nothing if it built nothing new
     * @throws IOException if what it reads or writes can't be
     * @throws InterruptedException if the build is stopped
     */
    List<String> build(StartResult result) throws IOException, InterruptedException;

    /** @return what it builds, as the loop says it, before the lines it built */
    String saying();
}
