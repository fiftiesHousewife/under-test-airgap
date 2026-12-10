package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The first stack trace in the lines an application logged, in any log format: a line naming an exception class,
// followed by a line of a frame. Shown as its root cause, the last "Caused by", with its message and the first frame
// of the application's own code, past the JDK, the server and the common frameworks
@SuppressFBWarnings(value = "REDOS", justification = "Run only on the log of the application on this machine, a"
        + " request's lines at a time")
final class LoggedTrace {

    private static final Pattern HEADER = Pattern.compile(
            "((?:[A-Za-z_$][\\w$]*+\\.)++[A-Za-z_$][\\w$]*?(?:Exception|Error|Throwable))(?::\\s?(.*))?");
    private static final Pattern FRAME = Pattern.compile("^\\s+at\\s+([\\w$.<>/]+)\\(([^)]*)\\)");
    private static final Pattern IN_TRACE = Pattern.compile("^\\s+(?:at\\s|\\.\\.\\.\\s\\d+)|^Caused by:");
    private static final List<String> LIBRARIES = Arrays.asList("java.", "javax.", "jakarta.", "jdk.", "sun.",
            "com.sun.", "org.springframework.", "org.apache.catalina.", "org.apache.tomcat.", "org.apache.coyote.",
            "org.hibernate.", "org.eclipse.persistence.", "org.eclipse.jetty.", "io.undertow.", "org.glassfish.",
            "org.jboss.", "com.fasterxml.", "org.h2.", "com.zaxxer.", "net.bytebuddy.", "io.github.fiftieshousewife.");
    private static final int MOST_MESSAGE = 200;
    private static final int MOST_MESSAGE_LINES = 4;

    private LoggedTrace() {
    }

    static Optional<String> firstIn(final String logged) {
        final String[] lines = logged.split("\n");
        for (int at = 0; at + 1 < lines.length; at++) {
            final Matcher header = HEADER.matcher(lines[at]);
            if (header.find() && FRAME.matcher(lines[at + 1]).find()) {
                return Optional.of(rootOf(lines, at));
            }
        }
        return Optional.empty();
    }

    // The trace's last header, and the first frame below it in the application's own code, or its first frame
    private static String rootOf(final String[] lines, final int start) {
        String root = lines[start];
        Frames frames = new Frames();
        for (int at = start + 1; at < lines.length && isInTrace(lines, at); at++) {
            if (lines[at].startsWith("Caused by:")) {
                root = lines[at];
                frames = new Frames();
            } else {
                frames.add(lines[at]);
            }
        }
        return shown(root, frames.shown());
    }

    private static boolean isInTrace(final String[] lines, final int at) {
        return IN_TRACE.matcher(lines[at]).find() || isMessageGoingOn(lines, at);
    }

    // A line of a message that runs over several lines, such as the SQL a database's exception quotes: a frame follows
    // within a few lines, with no other exception named first
    private static boolean isMessageGoingOn(final String[] lines, final int at) {
        for (int next = at; next < Math.min(lines.length, at + MOST_MESSAGE_LINES); next++) {
            if (FRAME.matcher(lines[next]).find()) {
                return true;
            }
            if (HEADER.matcher(lines[next]).find() && !lines[next].startsWith("Caused by:")) {
                return false;
            }
        }
        return false;
    }

    private static boolean isLibrary(final String frame) {
        return LIBRARIES.stream().anyMatch(frame::startsWith);
    }

    private static String shown(final String root, final String frame) {
        final Matcher header = HEADER.matcher(root);
        header.find();
        final String message = header.group(2) == null ? "" : ": " + header.group(2).trim();
        final String cut = message.length() > MOST_MESSAGE ? message.substring(0, MOST_MESSAGE) + "..." : message;
        return header.group(1) + cut + (frame == null ? "" : " at " + frame);
    }

    // The first frame of a trace, and the first of the application's own code
    private static final class Frames {

        private String first;
        private String own;

        void add(final String line) {
            final Matcher frame = FRAME.matcher(line);
            if (frame.find()) {
                final String shown = frame.group(1) + "(" + frame.group(2) + ")";
                first = first == null ? shown : first;
                own = own == null && !isLibrary(frame.group(1)) ? shown : own;
            }
        }

        String shown() {
            return own == null ? first : own;
        }
    }
}
