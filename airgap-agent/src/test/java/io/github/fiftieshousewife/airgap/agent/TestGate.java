package io.github.fiftieshousewife.airgap.agent;

// Opens and closes the gate for the gates' own tests in other packages, as the agent does at start.
public final class TestGate {

    private TestGate() {
    }

    // decider: the decider, or null to close the gate
    public static void open(final Decider decider) {
        Gate.open(decider);
    }
}
