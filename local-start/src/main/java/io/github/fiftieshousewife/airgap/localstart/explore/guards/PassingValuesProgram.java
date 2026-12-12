package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The passing values found in a JVM of its own, on the application's class path under the agent (see
 * {@link SeparateJvmPassingValues}): each line of the first file a question, each line of the second its answer, in
 * order.
 */
public final class PassingValuesProgram {

    private PassingValuesProgram() {
    }

    /**
     * @param arguments the questions' file, and the answers' file
     * @throws IOException if either can't be read or written
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The files the loop that starts it names")
    public static void main(final String... arguments) throws IOException {
        final InProcessPassingValues values = new InProcessPassingValues(PassingValuesProgram.class.getClassLoader());
        final List<String> answers = Files.readAllLines(Paths.get(arguments[0]), StandardCharsets.UTF_8).stream()
                .map(question -> PassingValueLines.answer(question, values)).collect(Collectors.toList());
        Files.write(Paths.get(arguments[1]), answers, StandardCharsets.UTF_8);
    }
}
