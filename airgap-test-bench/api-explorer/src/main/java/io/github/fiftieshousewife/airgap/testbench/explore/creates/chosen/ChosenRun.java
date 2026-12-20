package io.github.fiftieshousewife.airgap.testbench.explore.creates.chosen;

import io.github.fiftieshousewife.airgap.testbench.classpath.ProgramCommand;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bodies.ChosenBodies;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.run.MethodRunsProgram;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.run.SeparateJvmMethodRuns;
import io.github.fiftieshousewife.airgap.testbench.web.RouteHandlers;
import java.io.File;
import java.util.Collections;
import java.util.List;

/**
 * The chosen bodies of one run of the creates, with the JVM the application's methods run in, started as the
 * application is under its agent and stopped when the run ends. With no handler known it chooses none and starts
 * nothing.
 */
public final class ChosenRun implements AutoCloseable {

    private final SeparateJvmMethodRuns runs;
    private final ChosenFirstBodies chosen;

    private ChosenRun(final SeparateJvmMethodRuns runs, final ChosenFirstBodies chosen) {
        this.runs = runs;
        this.chosen = chosen;
    }

    /**
     * @param start the application's start command
     * @param record the SQL record, beside which the JVM's report and output are written
     * @param handlers the method each route runs; none to choose no body
     * @return the run's chosen bodies
     */
    public static ChosenRun of(final List<String> start, final File record, final RouteHandlers handlers) {
        final File folder = record.getAbsoluteFile().getParentFile();
        final List<String> program = handlers.isEmpty() ? Collections.emptyList() : ProgramCommand.of(start,
                new File(folder, "method-runs-calls.jsonl"), MethodRunsProgram.class.getName());
        final SeparateJvmMethodRuns runs = new SeparateJvmMethodRuns(program, new File(folder, "method-runs.log"));
        if (handlers.isEmpty()) {
            return new ChosenRun(runs, ChosenFirstBodies.NONE);
        }
        return new ChosenRun(runs, new ChosenFirstBodies(
                new ChosenBodies(new ClassPathFiles(ProgramCommand.classPath(start)), runs), handlers));
    }

    /**
     * @return the body each create's first request sends
     */
    public ChosenFirstBodies firstBodies() {
        return chosen;
    }

    @Override
    public void close() {
        runs.close();
    }
}
