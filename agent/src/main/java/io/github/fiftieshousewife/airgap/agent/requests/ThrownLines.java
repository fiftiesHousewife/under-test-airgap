package io.github.fiftieshousewife.airgap.agent.requests;

import io.github.fiftieshousewife.airgap.agent.Json;
import java.util.ArrayList;
import java.util.List;

// One exception a request met, as a line of <report>-requests.jsonl: the request's id, the exception's class and
// message, the frame its deepest cause was made in, and its causes, outermost first, each as its class and message
final class ThrownLines {

    private static final int LONGEST = 500;
    private static final int MOST_CAUSES = 5;

    private ThrownLines() {
    }

    static String line(final String id, final Throwable thrown) {
        final List<String> causes = new ArrayList<>();
        Throwable deepest = thrown;
        for (Throwable cause = thrown.getCause(); cause != null && causes.size() < MOST_CAUSES;
                cause = cause.getCause()) {
            causes.add(shown(cause));
            deepest = cause;
        }
        return new Json().field("id", id).field("class", thrown.getClass().getName())
                .field("message", cut(thrown.getMessage())).field("at", at(deepest)).array("causes", causes)
                .toString();
    }

    private static String shown(final Throwable thrown) {
        return thrown.getClass().getName() + ": " + cut(thrown.getMessage());
    }

    private static String at(final Throwable thrown) {
        final StackTraceElement[] frames = thrown.getStackTrace();
        return frames.length == 0 ? null
                : frames[0].getClassName() + "." + frames[0].getMethodName() + ":" + frames[0].getLineNumber();
    }

    private static String cut(final String message) {
        return message == null || message.length() <= LONGEST ? message : message.substring(0, LONGEST);
    }
}
