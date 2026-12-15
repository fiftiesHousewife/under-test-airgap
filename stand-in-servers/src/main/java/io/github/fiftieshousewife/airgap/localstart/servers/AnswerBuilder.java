package io.github.fiftieshousewife.airgap.localstart.servers;

import java.io.IOException;
import java.util.Collection;
import java.util.Map;

/** Builds an answer for each type an application reads answers into, for its stand-in servers to give. */
public interface AnswerBuilder {

    /**
     * @param types the types, as Java writes generic types
     * @return an answer for each type one could be built for
     * @throws IOException if the builder can't run
     * @throws InterruptedException if the build is stopped while it runs
     */
    Map<String, RecordedResponses.Answer> build(Collection<String> types) throws IOException, InterruptedException;
}
