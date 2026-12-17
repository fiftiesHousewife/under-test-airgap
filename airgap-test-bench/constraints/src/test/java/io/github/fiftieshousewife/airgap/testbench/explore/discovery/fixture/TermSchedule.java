package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.util.ArrayList;
import java.util.List;

public final class TermSchedule {

    private final List<TermError> lines;

    public TermSchedule(final List<TermError> lines) {
        this.lines = new ArrayList<>(lines);
    }

    public int size() {
        return lines.size();
    }
}
