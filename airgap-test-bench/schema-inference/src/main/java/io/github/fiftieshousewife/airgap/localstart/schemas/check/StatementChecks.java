package io.github.fiftieshousewife.airgap.localstart.schemas.check;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.starting.Processes;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import lombok.Builder;

/**
 * uns the statement check (see {@link CheckCommand}) for one database: writes each statement recorded in its dialect,
 * a line each, with its literals given back, has the check prepare them against its schema with the project's rules
 * for the dialect and the system's procedures' stubs, and reads what it said. Its files, and its output, are beside
 * the schema, in {@code schemas/} in the loop's folder; it is stopped at the time limit.
 */
@Builder
@SuppressFBWarnings(value = {"PATH_TRAVERSAL_IN", "COMMAND_INJECTION"},
        justification = "The loop's own files, and the start's own java with the agent's jar")
public final class StatementChecks {

    private static final Pattern LINE_BREAKS = Pattern.compile("[\r\n]+");

    private final List<String> command;
    private final File root;
    private final int timeLimitSeconds;

    /**
     * @param dialect the database's dialect
     * @param schema the DDL file the statements are checked against, or one not there to check them from nothing;
     *     the check's files are written beside it
     * @param recorded the statements recorded in its dialect
     * @return what the check said, or null if there is no check to run or it didn't finish
     * @throws IOException if its files can't be written or read
     * @throws InterruptedException if the build is stopped
     */
    public Checked run(final String dialect, final File schema, final Recorded recorded)
            throws IOException, InterruptedException {
        if (command.isEmpty()) {
            return null;
        }
        final String name = schema.getName().endsWith(".sql")
                ? schema.getName().substring(0, schema.getName().length() - 4) : schema.getName();
        final File input = written(new File(schema.getParentFile(), name + ".statements.tsv"), recorded);
        final File output = new File(schema.getParentFile(), name + ".checked.tsv");
        Files.deleteIfExists(output.toPath());
        final File log = new File(schema.getParentFile(), name + ".check.log");
        final boolean finished = check(Arrays.asList(dialect, rules(dialect), orNone(schema),
                input.getAbsolutePath(), output.getAbsolutePath(), stubs(schema, name)), log);
        return finished && output.isFile() ? new Checked(schema, Files.readAllLines(output.toPath(),
                StandardCharsets.UTF_8)) : null;
    }

    // The statements, a line each with its literals given back, for the check to read
    private static File written(final File input, final Recorded recorded) throws IOException {
        Files.createDirectories(input.getAbsoluteFile().getParentFile().toPath());
        final List<String> lines = new ArrayList<>();
        recorded.getStatements().forEach((id, statement) -> lines.add(id + "\t"
                + LINE_BREAKS.matcher(statement.checkable()).replaceAll(" ")));
        Files.write(input.toPath(), lines, StandardCharsets.UTF_8);
        return input;
    }

    private static String orNone(final File schema) {
        return schema.isFile() ? schema.getAbsolutePath() : "-";
    }

    // Whether the check ran to its end with no error
    private boolean check(final List<String> arguments, final File log) throws IOException, InterruptedException {
        final List<String> run = new ArrayList<>(command);
        run.addAll(arguments);
        final Process process = new ProcessBuilder(run).directory(root).redirectErrorStream(true).redirectOutput(log)
                .start();
        return Processes.finished(process, timeLimitSeconds) && process.exitValue() == 0;
    }

    // The system's procedures' stubs file, in the loop's folder above the schemas', or - for none
    private static String stubs(final File schema, final String system) {
        final File folder = schema.getAbsoluteFile().getParentFile().getParentFile();
        final File stubs = new File(folder, "stubs-" + system + ".txt");
        return stubs.isFile() ? stubs.getAbsolutePath() : "-";
    }

    private String rules(final String dialect) {
        final File rules = new File(root, "testing/airgap-dialects/" + dialect);
        return rules.isDirectory() ? rules.getAbsolutePath() : "-";
    }
}
