package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import java.util.List;

public class Orders {

    public void firstLines(final List<List<String>> orders) {
        for (final List<String> lines : orders) {
            if (lines.iterator().next().isEmpty()) {
                throw new IllegalArgumentException("first.line.empty");
            }
        }
    }

    public void unique(final List<String> codes) {
        for (final String a : codes) {
            for (final String b : codes) {
                if (a.equals(b)) {
                    throw new IllegalArgumentException("code.duplicate");
                }
            }
        }
    }

    public void named(final List<String> codes) {
        boolean found = false;
        for (final String code : codes) {
            if (code.isEmpty()) {
                throw new IllegalArgumentException("code.empty");
            }
            if ("main".equals(code)) {
                found = true;
            }
        }
        required(found);
    }

    private static void required(final boolean found) {
        if (!found) {
            throw new IllegalArgumentException("code.missing");
        }
    }
}
