package io.github.fiftieshousewife.airgap.testbench.explore.lending.shared;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * An exception no handler turns into an error: the framework's own body, with no errors and the time it was sent, a
 * later one each time, so the same error met twice differs in its text.
 */
public final class ServerError {

    private static final Instant SENT_FROM = Instant.parse("2026-12-14T17:33:11.565Z");
    private static final AtomicLong SENT = new AtomicLong();

    private ServerError() {
    }

    /**
     * The 500 and its body.
     *
     * @return the response
     */
    public static Response response() {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("timestamp", SENT_FROM.plusSeconds(SENT.incrementAndGet()).toString());
        error.put("status", 500);
        error.put("error", "Internal Server Error");
        return new Response(500, JsonWriting.of(error));
    }
}
