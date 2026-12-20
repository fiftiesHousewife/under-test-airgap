package io.github.fiftieshousewife.airgap.testbench.explore.paths.run;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs each recipe in one JVM of its own, kept running, started as the application is under its agent (see
 * {@link MethodRunsProgram}), so the application's code runs where every call it makes is checked. Each answer is kept,
 * so a recipe is run once. A JVM that doesn't answer in time is stopped, and every recipe after it is undecided. The
 * JVM's own output is in the log file.
 */
public final class SeparateJvmMethodRuns implements MethodRuns, AutoCloseable {

    private final List<String> command;
    private final File log;
    private final Map<String, Map<String, Object>> answered = new HashMap<>();
    private RunningJvm jvm;
    private boolean stopped;

    /**
     * @param command the program's command, the start's java and class path with {@link MethodRunsProgram} as the
     *     main class; empty for none, which runs nothing
     * @param log where the JVM's own output goes
     */
    public SeparateJvmMethodRuns(final List<String> command, final File log) {
        this.command = Collections.unmodifiableList(new ArrayList<>(command));
        this.log = log;
    }

    @Override
    public Map<String, Object> run(final Map<String, Object> recipe) {
        return answered.computeIfAbsent(JsonWriting.of(recipe), this::asked);
    }

    @Override
    public void close() {
        if (jvm != null) {
            jvm.close();
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asked(final String question) {
        if (command.isEmpty() || stopped) {
            return Collections.emptyMap();
        }
        try {
            if (jvm == null) {
                jvm = RunningJvm.start(command, log);
            }
            return (Map<String, Object>) JsonText.parse(jvm.answer(question));
        } catch (IOException unanswered) {
            stopped = true;
            close();
            return Collections.emptyMap();
        }
    }
}
