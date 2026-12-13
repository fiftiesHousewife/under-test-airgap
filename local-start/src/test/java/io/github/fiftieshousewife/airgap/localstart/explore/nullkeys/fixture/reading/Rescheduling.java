package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.reading;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

// Code that fails with a NullPointerException when a request leaves out a value it reads by name: a value read into a
// local only if present, and a flag read from a nested object. The tests name the lines each throws at
public final class Rescheduling {

    private Rescheduling() {
    }

    @SuppressFBWarnings(value = "NP_NULL_ON_SOME_PATH", justification = "The null of a value left out")
    public static int type(final Command command) {
        Integer type = null;
        if (command.parameterExists("reschedulingType")) {
            type = command.integerValueOfParameterNamed("reschedulingType");
        }
        return type;
    }

    public static boolean overridden(final Command command) {
        return command.settings().child("allowAttributeOverrides").flag("amortizationType");
    }
}
