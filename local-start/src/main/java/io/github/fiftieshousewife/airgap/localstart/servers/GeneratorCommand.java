package io.github.fiftieshousewife.airgap.localstart.servers;

import io.github.fiftieshousewife.airgap.localstart.classpath.ProgramCommand;
import java.io.File;
import java.util.List;

/**
 * The command that builds stand-in answers: the start's own java, options and agent, with its own report, on the
 * application's class path and this code's, running {@link #GENERATOR}, so it reads types with the application's own
 * classes and Jackson, under the agent. The generator is named rather than referred to, since it needs that Jackson.
 */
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
        return ProgramCommand.of(start, new File(folder, "answers-calls.jsonl"), GENERATOR);
    }
}
