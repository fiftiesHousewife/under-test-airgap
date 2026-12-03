package io.github.fiftieshousewife.airgap.localstart.servers;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;

/**
 * The command that builds stand-in answers: the start's own java, options and agent, with its own report, on the
 * application's class path and this code's, running {@link #GENERATOR}, so it reads types with the application's own
 * classes and Jackson, under the agent. The generator is named rather than referred to, since it needs that Jackson.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build's own files and this code's own")
public final class GeneratorCommand {

    public static final String GENERATOR = "io.github.fiftieshousewife.airgap.localstart.answers.BuiltAnswers";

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
        final List<String> command = new ArrayList<>();
        final String report = new File(folder, "answers-calls.jsonl").getAbsolutePath();
        for (final String part : start.subList(0, classPath)) {
            command.add(part.startsWith("-javaagent:")
                    ? part.replaceAll("report=[^;]*", Matcher.quoteReplacement("report=" + report)) : part);
        }
        command.add("-cp");
        command.add(start.get(classPath + 1) + File.pathSeparator + ownCode());
        command.add(GENERATOR);
        return command;
    }

    /**
     * @return the class path of the loop's own code, which holds the generator and the Postgres server: the jar or
     *     folder it came from, and the shared code's, which a plugin's jar holds too but the repo's builds keep apart
     */
    public static String ownCode() {
        final String loop = codeOf(GeneratorCommand.class);
        final String shared = codeOf(JsonWriting.class);
        return loop.equals(shared) ? loop : loop + File.pathSeparator + shared;
    }

    private static String codeOf(final Class<?> type) {
        try {
            return new File(type.getProtectionDomain().getCodeSource().getLocation().toURI()).getAbsolutePath();
        } catch (URISyntaxException | RuntimeException unknown) {
            throw new IllegalStateException("airgap: can't tell where the local-start loop's own code is", unknown);
        }
    }
}
