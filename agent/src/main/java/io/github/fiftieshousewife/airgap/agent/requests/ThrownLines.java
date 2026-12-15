package io.github.fiftieshousewife.airgap.agent.requests;

import io.github.fiftieshousewife.airgap.agent.Json;
import java.util.ArrayList;
import java.util.List;

// One exception a request met, as a line of <report>-requests.jsonl: the request's id, the exception's class and
// message, the frame its deepest cause was made in, its causes, outermost first, each as its class and message, and
// its deepest cause's frames outside the JDK
final class ThrownLines {

    private static final int LONGEST = 500;
    private static final int MOST_CAUSES = 5;
    private static final int MOST_FRAMES = 32;
    private static final String[] JDK = {"java.", "javax.", "jdk.", "sun.", "com.sun."};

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
                .array("frames", frames(deepest)).toString();
    }

    private static String shown(final Throwable thrown) {
        return thrown.getClass().getName() + ": " + cut(thrown.getMessage());
    }

    private static String at(final Throwable thrown) {
        final StackTraceElement[] frames = thrown.getStackTrace();
        return frames.length == 0 ? null
                : frames[0].getClassName() + "." + frames[0].getMethodName() + ":" + frames[0].getLineNumber();
    }

    // The deepest cause's frames outside the JDK, innermost first, so the method that made a check a shared helper
    // threw for is among them, and the application's method that called a service past a framework's proxies, which
    // add several frames each
    private static List<String> frames(final Throwable thrown) {
        final List<String> kept = new ArrayList<>();
        for (final StackTraceElement frame : thrown.getStackTrace()) {
            if (kept.size() < MOST_FRAMES && !inTheJdk(frame.getClassName())) {
                kept.add(frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber());
            }
        }
        return kept;
    }

    private static boolean inTheJdk(final String className) {
        for (final String prefix : JDK) {
            if (className.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static String cut(final String message) {
        return message == null || message.length() <= LONGEST ? message : message.substring(0, LONGEST);
    }
}
