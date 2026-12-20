package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.List;

public class Reported {

    public void create(final String name) {
        final Builder builder = new Builder();
        builder.notBlank(name);
        builder.throwIfAny();
    }

    public static final class Builder {

        private final List<ParameterError> errors = new ArrayList<>();

        void notBlank(final String value) {
            if (value == null || value.isEmpty()) {
                errors.add(ParameterError.of("validation.name.blank"));
            }
        }

        void throwIfAny() {
            if (!errors.isEmpty()) {
                throw new ValidationException(errors);
            }
        }
    }

    @SuppressFBWarnings(value = "URF_UNREAD_FIELD", justification = "A fixture the walk reads, never runs")
    public static final class ParameterError {

        final String code;

        private ParameterError(final String code) {
            this.code = code;
        }

        static ParameterError of(final String code) {
            return new ParameterError(code);
        }
    }

    public static final class ValidationException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        ValidationException(final List<ParameterError> errors) {
            super(String.valueOf(errors.size()));
        }
    }
}
