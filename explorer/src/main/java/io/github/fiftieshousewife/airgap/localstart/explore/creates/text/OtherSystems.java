package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.util.Arrays;
import java.util.List;

/**
 * Whether a request failed reaching another system, such as a mail server or another service: the exceptions it met
 * name a connection that failed. Such a failure says nothing about the values its text names, as a mail server's
 * failure names the address it was sending to; a field that switched the request onto that path is the cause.
 */
public final class OtherSystems {

    private static final List<String> CONNECTION_FAILURES = Arrays.asList("java.net.ConnectException",
            "java.net.UnknownHostException", "java.net.NoRouteToHostException", "java.net.SocketTimeoutException");

    private OtherSystems() {
    }

    /**
     * @param thrown the messages of the exceptions the request met, with their classes, as the agent kept them
     * @return whether one of them is a connection that failed
     */
    public static boolean reached(final String thrown) {
        return thrown != null && CONNECTION_FAILURES.stream().anyMatch(thrown::contains);
    }
}
