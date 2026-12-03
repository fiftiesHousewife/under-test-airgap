package io.github.fiftieshousewife.airgap.agent.files;

import io.github.fiftieshousewife.airgap.agent.Decider;
import io.github.fiftieshousewife.airgap.agent.text.Prefixes;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

// Who is writing or reading a file: the agent's own work and the build tool's go ahead unchecked.
final class OwnCalls {

    private static final String AGENT = "io.github.fiftieshousewife.airgap.agent.";
    private static final List<String> JDK = Collections.unmodifiableList(Arrays.asList("java.", "javax.", "jdk.",
            "sun.", "com.sun."));

    private OwnCalls() {
    }

    // Whether the first class outside the JDK that's writing or reading is the agent's or the build tool's.
    static boolean isOwnCall(final Decider decider, final StackTraceElement... frames) {
        final String writing = writingClass(frames);
        return writing.startsWith(AGENT) || decider.isBuildToolsOwn(writing);
    }

    private static boolean isTheGate(final String type) {
        return type.equals(FileGate.class.getName()) || type.equals(CopyGate.class.getName())
                || type.equals(SecureStreamGate.class.getName())
                || type.equals(ReadGate.class.getName());
    }

    // The class that asked for the write or read: the first frame that isn't the JDK's or the file gates'.
    //
    // frames: a stack, innermost first
    // Returns the class's name, or empty if the JDK alone is writing
    static String writingClass(final StackTraceElement... frames) {
        for (final StackTraceElement frame : frames) {
            final String type = frame.getClassName();
            if (!Prefixes.startsWithAny(type, JDK) && !isTheGate(type)) {
                return type;
            }
        }
        return "";
    }
}
