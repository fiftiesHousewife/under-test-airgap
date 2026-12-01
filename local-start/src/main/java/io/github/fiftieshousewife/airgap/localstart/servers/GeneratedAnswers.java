package io.github.fiftieshousewife.airgap.localstart.servers;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.json.JsonText;
import io.github.fiftieshousewife.airgap.localstart.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Builds stand-in answers by running the generator ({@link GeneratorCommand}) in a JVM of its own: the types go to it
 * in a file, one a line, each after the JSON library that reads it and a tab if the agent named one, and the answers
 * come back in another, one JSON line each. Its output is kept in
 * {@code answers.log}, in the loop's folder. A generator that doesn't finish in time is stopped, and builds nothing.
 */
public final class GeneratedAnswers implements AnswerBuilder {

    private static final int TIME_LIMIT_SECONDS = 120;
    private static final int OK = 200;

    private final List<String> command;
    private final File folder;

    /**
     * @param command the generator's command, from {@link GeneratorCommand}; empty for none, which builds nothing
     * @param folder the loop's folder, where the generator's files go
     */
    public GeneratedAnswers(final List<String> command, final File folder) {
        this.command = Collections.unmodifiableList(new ArrayList<>(command));
        this.folder = folder;
    }

    @Override
    @SuppressFBWarnings(value = "COMMAND_INJECTION", justification = "The build's own start command, as the start")
    public Map<String, RecordedResponses.Answer> build(final Collection<String> types)
            throws IOException, InterruptedException {
        if (command.isEmpty() || types.isEmpty()) {
            return Collections.emptyMap();
        }
        Files.createDirectories(folder.toPath());
        final File in = new File(folder, "answer-types.txt");
        final File out = new File(folder, "answers.jsonl");
        Files.write(in.toPath(), types, StandardCharsets.UTF_8);
        Files.deleteIfExists(out.toPath());
        final List<String> run = new ArrayList<>(command);
        run.add(in.getAbsolutePath());
        run.add(out.getAbsolutePath());
        final Process process = new ProcessBuilder(run).redirectErrorStream(true)
                .redirectOutput(new File(folder, "answers.log")).start();
        if (!process.waitFor(TIME_LIMIT_SECONDS, TimeUnit.SECONDS)) {
            process.destroyForcibly().waitFor();
            return Collections.emptyMap();
        }
        return read(out);
    }

    private static Map<String, RecordedResponses.Answer> read(final File out) throws IOException {
        final Map<String, RecordedResponses.Answer> answers = new LinkedHashMap<>();
        if (!out.isFile()) {
            return answers;
        }
        for (final String line : Files.readAllLines(out.toPath(), StandardCharsets.UTF_8)) {
            final Map<?, ?> read = Values.object(JsonText.parse(line), "an answer");
            answers.put(Values.text(read, "type", ""), new RecordedResponses.Answer(OK,
                    Values.text(read, "content_type", "application/json"), Values.text(read, "body", "")));
        }
        return answers;
    }
}
