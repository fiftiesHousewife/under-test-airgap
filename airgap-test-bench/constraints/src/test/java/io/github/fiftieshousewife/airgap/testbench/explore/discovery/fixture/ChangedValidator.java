package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Map;

public final class ChangedValidator {

    public void validate(final Command command) {
        if (!command.isChangeInParameterNamed("password", "current")) {
            throw new IllegalArgumentException("password");
        }
        if (!command.parameterExists("name", command)) {
            throw new IllegalArgumentException("name");
        }
    }

    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "A command holds its body")
    public static final class Command {

        private final Map<String, String> body;

        public Command(final Map<String, String> body) {
            this.body = body;
        }

        public boolean isChangeInParameterNamed(final String name, final String existing) {
            return !existing.equals(body.get(name));
        }

        public boolean parameterExists(final String name, final Object element) {
            return element != null && body.containsKey(name);
        }
    }
}
