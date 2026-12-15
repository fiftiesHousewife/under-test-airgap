package io.github.fiftieshousewife.airgap.junit;

import io.github.fiftieshousewife.airgap.agent.Gate;

// Allows calls for the running test as airgap's JUnit part does for @AllowCalls, from one of airgap's own packages:
// the gate refuses that entry point to a test's own code.
public final class AsTheJUnitPart {

    private AsTheJUnitPart() {
    }

    public static void allow(final String... targets) {
        Gate.allowForThread(targets);
    }
}
