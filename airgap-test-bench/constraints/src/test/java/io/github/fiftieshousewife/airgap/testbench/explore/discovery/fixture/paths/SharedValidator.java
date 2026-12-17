package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.paths;

import java.util.List;
import java.util.Map;

public final class SharedValidator {

    @SuppressWarnings("PMD.CyclomaticComplexity") // two conditions sharing one throw are the shape read
    public void shared(final Map<String, Integer> body) {
        if (body.get("type") == 1 && body.get("b") == null || body.get("type") == 2 && body.get("c") == null) {
            throw new IllegalArgumentException("x");
        }
    }

    @SuppressWarnings("PMD.CyclomaticComplexity") // a check under either of two conditions is the shape read
    public void either(final Map<String, Integer> body) {
        if (body.get("type") == 1 || body.get("other") != null) {
            if (body.get("a") == null) {
                throw new IllegalArgumentException("a");
            }
        }
    }

    public void looped(final List<Map<String, Integer>> charges) {
        for (final Map<String, Integer> charge : charges) {
            if (charge.get("type") == 1 && charge.get("amount") == null) {
                throw new IllegalArgumentException("amount");
            }
        }
    }
}
