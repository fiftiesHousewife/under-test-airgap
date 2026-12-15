package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.comparing;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.passing.PathParam;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.passing.QueryParam;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.reading.Command;
import java.util.Locale;

// Code that compares a value read by name with text: a parameter a framework binds, passed to a helper with each
// constant, the same passed on by a public method through private ones to one that compares it with a helper called
// on an instance, and a value read from a command, compared with equals either way round
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "Code as an application writes it, read as bytecode")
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

    public static int transition(@PathParam("id") final Long id, @QueryParam("command") final String command) {
        return routed(command, id);
    }

    private static int routed(final String command, final Long id) {
        return transition(id, command, "");
    }

    private static int transition(final Long id, final String command, final String body) {
        if (new Comparing().matches(command, "approve")) {
            return body.length();
        }
        if (new Comparing().matches(command, "activate")) {
            return id.intValue();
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

    boolean matches(final String value, final String expected) {
        return is(value, expected);
    }

    static boolean is(final String value, final String expected) {
        return value != null && value.trim().toLowerCase(Locale.ROOT).equals(expected);
    }
}
