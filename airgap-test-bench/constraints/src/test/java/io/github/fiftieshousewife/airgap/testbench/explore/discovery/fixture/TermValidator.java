package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class TermValidator {

    public void validate(final int type) {
        if (type < 1 || type > 4) {
            throw new IllegalArgumentException("type");
        }
    }

    public void named(final int type, final String name) {
        if (type > 0) {
            if (name == null) {
                throw new IllegalStateException("name");
            }
        }
    }

    public List<TermError> gathered(final Integer term) {
        final List<TermError> errors = new ArrayList<>();
        if (term == null) {
            errors.add(new TermError("term"));
        }
        return errors;
    }

    public void readFrom(final Map<String, Object> body) {
        final Object term = body.get("termFrequency");
        if (term == null) {
            throw new IllegalArgumentException("termFrequency");
        }
    }

    public void described(final Map<String, String> body) {
        if (!body.containsKey("locale")) {
            throw new IllegalArgumentException("locale");
        }
        if (body.get("name").length() > 100) {
            throw new IllegalArgumentException("name");
        }
    }

    public void byType(final Map<String, Integer> body) {
        if (body.get("rateType") == 2) {
            if (body.get("minRate") < 5) {
                throw new IllegalArgumentException("minRate");
            }
        }
    }

    public void flagged(final Map<String, Boolean> body) {
        if (!body.get("active")) {
            throw new IllegalArgumentException("active");
        }
    }

    public void requested(final TermRequest request) {
        if (request.getTerm() == null) {
            throw new IllegalArgumentException("term");
        }
    }
}
