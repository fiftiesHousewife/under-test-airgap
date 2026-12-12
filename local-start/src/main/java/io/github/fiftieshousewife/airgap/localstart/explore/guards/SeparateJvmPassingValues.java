package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.starting.Processes;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Finds the value that passes a check in a JVM of its own (see {@link PassingValuesProgram}), started as the
 * application is, under its agent, so the entity's code runs where every call it makes is checked, and apart from the
 * loop. Its files and output are in the folder given, the output in {@code passing-values.log}. Each check's answer is
 * kept, so a check is put to a JVM once a run; a JVM that doesn't finish in time is stopped, and finds no value.
 */
public final class SeparateJvmPassingValues implements PassingValues {

    private static final int TIME_LIMIT_SECONDS = 120;

    private final List<String> command;
    private final File folder;
    private final Map<String, Optional<String>> answered = new HashMap<>();

    /**
     * @param command the program's command, from the start's (see
     *     {@link io.github.fiftieshousewife.airgap.localstart.classpath.ProgramCommand}); empty for none, which finds
     *     nothing
     * @param folder where its files go
     */
    public SeparateJvmPassingValues(final List<String> command, final File folder) {
        this.command = Collections.unmodifiableList(new ArrayList<>(command));
        this.folder = folder;
    }

    @Override
    public Optional<String> valueFor(final Guard guard, final String field) {
        final String question = PassingValueLines.question(guard, field);
        return answered.computeIfAbsent(question, this::run);
    }

    private Optional<String> run(final String question) {
        if (command.isEmpty()) {
            return Optional.empty();
        }
        try {
            return ran(question);
        } catch (IOException unrun) {
            return Optional.empty();
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    @SuppressFBWarnings(value = "COMMAND_INJECTION", justification = "The build's own start command, as the start")
    private Optional<String> ran(final String question) throws IOException, InterruptedException {
        Files.createDirectories(folder.toPath());
        final File in = new File(folder, "passing-values-asked.jsonl");
        final File out = new File(folder, "passing-values-found.jsonl");
        Files.write(in.toPath(), Collections.singletonList(question), StandardCharsets.UTF_8);
        Files.deleteIfExists(out.toPath());
        final List<String> run = new ArrayList<>(command);
        run.add(in.getAbsolutePath());
        run.add(out.getAbsolutePath());
        final Process process = new ProcessBuilder(run).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(new File(folder, "passing-values.log"))).start();
        if (!Processes.finished(process, TIME_LIMIT_SECONDS) || !out.isFile()) {
            return Optional.empty();
        }
        final List<String> answers = Files.readAllLines(out.toPath(), StandardCharsets.UTF_8);
        return answers.isEmpty() ? Optional.empty() : PassingValueLines.valueIn(answers.get(0));
    }
}
