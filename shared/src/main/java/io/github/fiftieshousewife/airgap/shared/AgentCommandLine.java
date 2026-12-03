package io.github.fiftieshousewife.airgap.shared;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * The JVM arguments that start a program with the agent: the jar on the bootstrap class path as well as named as the
 * agent, since added later, by the agent, it makes HotSpot 17 and later print a class-data sharing warning; where it
 * reports, the build's root, the settings file if there is one, then the rest of its settings in the order given. A
 * test JVM may also attach agents to itself, as Mockito's inline mock maker does: otherwise, on JDK 9 and later, Byte
 * Buddy starts a second {@code java} program to attach from outside, which the agent refuses.
 */
@Builder
public final class AgentCommandLine {

    /** Lets a JVM attach an agent to itself, from inside, with no second program. */
    public static final String ALLOW_ATTACH_SELF = "-Djdk.attach.allowAttachSelf=true";
    /** The settings of a start the local-start loop runs: reported as such, and refusing every call not allowed. */
    public static final List<String> LOCAL_START = Collections.unmodifiableList(
            Arrays.asList("run=local-start", "mode=refuse"));

    private final File jar;
    private final File report;
    private final File root;
    private final File settingsFile;
    @Builder.Default
    private final List<String> settings = Collections.emptyList();

    /** @return the arguments, each on its own */
    public List<String> arguments() {
        final String path = jar.getAbsolutePath();
        final List<String> named = new ArrayList<>();
        named.add("report=" + report.getAbsolutePath());
        named.add("root=" + root.getAbsolutePath());
        if (settingsFile != null) {
            named.add("settings=" + settingsFile.getAbsolutePath());
        }
        named.addAll(settings);
        final List<String> arguments = new ArrayList<>(Arrays.asList("-Xbootclasspath/a:" + path,
                "-javaagent:" + path + "=" + String.join(";", named)));
        if (settings.contains("run=test")) {
            arguments.add(ALLOW_ATTACH_SELF);
        }
        return arguments;
    }

    /** @return the arguments as one line, as Surefire's argLine takes them: each in double quotes if it has a space */
    public String line() {
        final List<String> quoted = new ArrayList<>();
        for (final String argument : arguments()) {
            quoted.add(argument.indexOf(' ') < 0 ? argument : '"' + argument + '"');
        }
        return String.join(" ", quoted);
    }
}
