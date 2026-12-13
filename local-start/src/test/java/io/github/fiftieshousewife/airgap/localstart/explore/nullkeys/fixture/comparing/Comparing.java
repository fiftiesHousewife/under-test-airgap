package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.comparing;

import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.passing.QueryParam;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.reading.Command;
import java.util.Locale;

// Code that compares a value read by name with text: a parameter a framework binds, passed to a helper with each
// constant, and a value read from a command, compared with equals either way round
public final class Comparing {

    private static final String START = "start";
    private static final String STOP = "stop";

    private Comparing() {
    }

    public static int status(@QueryParam("command") final String command) {
        if (is(command, START)) {
            return 1;
        }
        if (is(command, STOP)) {
            return 2;
        }
        throw new IllegalArgumentException(command);
    }

    public static int period(final Command command) {
        final String period = command.stringValueOfParameterNamed("period");
        if ("daily".equals(period)) {
            return 1;
        }
        return period.equals("weekly") ? 7 : 0;
    }

    static boolean is(final String value, final String expected) {
        return value != null && value.trim().toLowerCase(Locale.ROOT).equals(expected);
    }
}
