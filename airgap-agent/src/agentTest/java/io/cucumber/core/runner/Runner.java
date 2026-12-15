package io.cucumber.core.runner;

import io.cucumber.core.gherkin.Pickle;

/**
 * A stand-in for Cucumber's runner, under its class name, so the agent's hook on it is proved: running a scenario runs
 * its glue, here the code the test gives.
 */
public final class Runner {

    private final Runnable glue;

    /** @param glue what running a scenario does: its object factory's start, its hooks and its steps */
    public Runner(final Runnable glue) {
        this.glue = glue;
    }

    /** @param pickle the scenario to run */
    public void runPickle(final Pickle pickle) {
        glue.run();
    }
}
