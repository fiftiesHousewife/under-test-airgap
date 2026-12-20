package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
// What a body's evaluation reads beside the body: the rows the chain made and the application's methods to run
final class Context {

    private final ChainRows rows;
    private final MethodRuns runs;

    Context(final ChainRows rows, final MethodRuns runs) {
        this.rows = rows;
        this.runs = runs;
    }

    ChainRows getRows() {
        return rows;
    }

    MethodRuns getRuns() {
        return runs;
    }
}
