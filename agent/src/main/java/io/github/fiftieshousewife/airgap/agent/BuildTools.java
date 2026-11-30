package io.github.fiftieshousewife.airgap.agent;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

// Recognises the build tools' own classes, whose native libraries (Gradle's file watching, Maven's coloured console)
// are theirs, not the project's, and whose connections to their own processes on the machine aren't reported. See
// the decision "Native libraries are refused unless allowed, except the JDK's and the build tool's own". Applications
// use Maven's console library too, so it counts as the build tool's only in the build JVM.
final class BuildTools {

    private static final List<String> ALWAYS = Collections.unmodifiableList(Arrays.asList(
            "org.gradle.", "worker.org.gradle.", "net.rubygrapefruit.", "org.apache.maven."));
    private static final String MAVEN_CONSOLE_LIBRARY = "org.fusesource.jansi.";
    private static final List<String> JDK_AND_AGENT = Collections.unmodifiableList(Arrays.asList(
            "java.", "javax.", "jdk.", "sun.", "com.sun.", "io.github.fiftieshousewife.airgap.agent."));

    private BuildTools() {
    }

    // Whether a class belongs to the build tool.
    //
    // className: the class asking for a native library
    // run: the kind of JVM: test, application or build
    // Returns true for Gradle's and Maven's own classes
    static boolean own(final String className, final String run) {
        return startsWithAny(className, ALWAYS) || "build".equals(run) && className.startsWith(MAVEN_CONSOLE_LIBRARY);
    }

    // Whether the build tool made a call itself, such as a Gradle test worker connecting to the Gradle daemon that
    // started it: the first class on the stack outside the JDK and the agent is the build tool's.
    //
    // run: the kind of JVM: test, application or build
    // frames: the stack, innermost first
    static boolean madeTheCall(final String run, final StackTraceElement... frames) {
        for (final StackTraceElement frame : frames) {
            if (!startsWithAny(frame.getClassName(), JDK_AND_AGENT)) {
                return own(frame.getClassName(), run);
            }
        }
        return false;
    }

    private static boolean startsWithAny(final String className, final List<String> prefixes) {
        for (final String prefix : prefixes) {
            if (className.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
