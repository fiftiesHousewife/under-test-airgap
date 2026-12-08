package io.github.fiftieshousewife.airgap.shared;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * The JVM arguments that start a program with the agent: the jar on the bootstrap class path as well as named as the
 * agent, since added later, by the agent, it makes HotSpot 17 and later print a class-data sharing warning; where it
 * reports, the build's root, the settings file if there is one, then the rest of its settings in the order given. A
 * test JVM may also attach agents to itself ({@link #ALLOW_ATTACH_SELF}), as Mockito's inline mock maker does:
 * otherwise, on JDK 9 and later, Byte Buddy starts a second {@code java} program to attach from outside, which the
 * agent refuses. A start the local-start loop runs has the settings {@link #LOCAL_START}: it is reported as such, and
 * refuses every call not allowed.
 */
@Builder
public final class AgentCommandLine {

    public static final String ALLOW_ATTACH_SELF = "-Djdk.attach.allowAttachSelf=true";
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
        named.forEach(AgentCommandLine::requireOneSetting);
        final List<String> arguments = new ArrayList<>(Arrays.asList("-Xbootclasspath/a:" + path,
                "-javaagent:" + path + "=" + String.join(";", named)));
        if (settings.contains("run=test")) {
            arguments.add(ALLOW_ATTACH_SELF);
        }
        return arguments;
    }

    /**
     * @param argument a JVM argument
     * @return whether it names airgap's agent, as {@link #arguments()} writes it, not another agent such as JaCoCo's
     */
    public static boolean isAirgaps(final String argument) {
        return argument.startsWith("-javaagent:") && argument.contains("=report=");
    }

    /** @return the arguments as one line, as Surefire's argLine takes them: each in double quotes if it has a space */
    public String line() {
        return arguments().stream()
                .map(argument -> argument.indexOf(' ') < 0 ? argument : '"' + argument + '"')
                .collect(Collectors.joining(" "));
    }

    /**
     * Stops a path or a list's item from adding a setting of its own: the agent reads its settings separated by
     * {@code ;}, so a folder named {@code x;mode=off} would otherwise switch it off.
     *
     * @param setting one setting, {@code key=value}
     * @throws IllegalArgumentException if it holds a {@code ;}
     */
    public static void requireOneSetting(final String setting) {
        if (setting.indexOf(';') >= 0) {
            throw new IllegalArgumentException("airgap: '" + setting + "' holds a ; which separates the agent's"
                    + " settings, so it could add one: rename the folder, or take the ; out of the list");
        }
    }
}
