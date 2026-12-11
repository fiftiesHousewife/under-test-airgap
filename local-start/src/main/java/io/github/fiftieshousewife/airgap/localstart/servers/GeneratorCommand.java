package io.github.fiftieshousewife.airgap.localstart.servers;

import io.github.fiftieshousewife.airgap.localstart.classpath.OwnCode;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The command that builds stand-in answers: the start's own java, options and agent, with its own report, on the
 * application's class path and this code's, running {@link #GENERATOR}, so it reads types with the application's own
 * classes and Jackson, under the agent. The generator is named rather than referred to, since it needs that Jackson.
 */
public final class GeneratorCommand {

    public static final String GENERATOR = "io.github.fiftieshousewife.airgap.localstart.answers.BuiltAnswers";
    private static final Pattern REPORT_OPTION = Pattern.compile("report=[^;]*");

    private GeneratorCommand() {
    }

    /**
     * @param start the start's command: java, its options, {@code -cp} and the class path, the main class, arguments
     * @param folder where the generator's own report goes
     * @return the generator's command, without its two arguments; empty if the start's names no class path
     */
    public static List<String> of(final List<String> start, final File folder) {
        final int classPath = Math.max(start.indexOf("-cp"), start.indexOf("-classpath"));
        if (classPath < 0 || classPath + 1 >= start.size()) {
            return Collections.emptyList();
        }
        final String report = new File(folder, "answers-calls.jsonl").getAbsolutePath();
        final List<String> command = start.subList(0, classPath).stream()
                .map(part -> part.startsWith("-javaagent:")
                        ? REPORT_OPTION.matcher(part).replaceAll(Matcher.quoteReplacement("report=" + report)) : part)
                .collect(Collectors.toCollection(ArrayList::new));
        command.add("-cp");
        command.add(start.get(classPath + 1) + File.pathSeparator + OwnCode.classPath());
        command.add(GENERATOR);
        return command;
    }
}
