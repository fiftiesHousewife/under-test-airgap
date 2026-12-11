package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import lombok.Value;

// The frame an exception was thrown at, as the agent keeps it: the class's binary name, the method, and the line
@Value
public class ThrownAt {

    String className;
    String method;
    int line;

    // Reads a.b.C.method:12; a frame with no line is line 0
    public static ThrownAt of(final String frame) {
        final int colon = frame.lastIndexOf(':');
        final String place = colon < 0 ? frame : frame.substring(0, colon);
        final int dot = place.lastIndexOf('.');
        return new ThrownAt(place.substring(0, Math.max(dot, 0)), place.substring(dot + 1), lineOf(frame, colon));
    }

    private static int lineOf(final String frame, final int colon) {
        try {
            return colon < 0 ? 0 : Integer.parseInt(frame.substring(colon + 1));
        } catch (NumberFormatException noLine) {
            return 0;
        }
    }

    String path() {
        return className.replace('.', '/') + ".class";
    }
}
