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
}
