package io.github.fiftieshousewife.airgap.testbench.classpath;

import io.github.fiftieshousewife.airgap.agentapi.AgentCommandLine;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The command that runs one of the loop's own programs as the application's start runs: the start's own java,
 * options and airgap's agent, the agent writing a report of its own, on the application's class path and the loop's
 * own code. Another tool's agent, such as JaCoCo's, is left out, so the program writes nothing into the application's
 * own files.
 */
public final class ProgramCommand {

    private static final Pattern REPORT_OPTION = Pattern.compile("report=[^;]*");

    private ProgramCommand() {
    }

    /**
     * @param start the start's command: java, its options, {@code -cp} and the class path, the main class, arguments
     * @param report where the agent's report of the program's own calls goes
     * @param program the program's main class
     * @return the program's command, without its arguments; empty if the start's names no class path
     */
    public static List<String> of(final List<String> start, final File report, final String program) {
        final int classPath = classPathAt(start);
        if (classPath < 0) {
            return Collections.emptyList();
        }
        final List<String> command = start.subList(0, classPath).stream()
                .filter(part -> !part.startsWith("-javaagent:") || AgentCommandLine.isAirgaps(part))
                .map(part -> AgentCommandLine.isAirgaps(part) ? REPORT_OPTION.matcher(part)
                        .replaceAll(Matcher.quoteReplacement("report=" + report.getAbsolutePath())) : part)
                .collect(Collectors.toCollection(ArrayList::new));
        command.add("-cp");
        command.add(start.get(classPath + 1) + File.pathSeparator + OwnCode.classPath());
        command.add(program);
        return command;
    }

    /**
     * @param start the start's command
     * @return the folders and jars of the class path it names, in order; empty if it names none
     */
    public static List<File> classPath(final List<String> start) {
        final int classPath = classPathAt(start);
        return classPath < 0 ? Collections.emptyList() : Collections.unmodifiableList(
                Arrays.stream(start.get(classPath + 1).split(Pattern.quote(File.pathSeparator)))
                        .filter(place -> !place.isEmpty()).map(File::new).collect(Collectors.toList()));
    }

    // Where -cp or -classpath is, if a class path follows it; -1 if not
    private static int classPathAt(final List<String> start) {
        final int at = Math.max(start.indexOf("-cp"), start.indexOf("-classpath"));
        return at < 0 || at + 1 >= start.size() ? -1 : at;
    }
}
