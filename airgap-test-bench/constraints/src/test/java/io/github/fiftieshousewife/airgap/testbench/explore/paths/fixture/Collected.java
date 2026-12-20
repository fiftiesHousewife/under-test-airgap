package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.List;

public class Collected {

    public void validate(final int amount, final int term) {
        final List<Problem> problems = new ArrayList<>();
        if (amount < 0) {
            problems.add(new Problem("amount.negative"));
        }
        if (term > 360) {
            problems.add(new Problem("term.too.long"));
        }
        if (!problems.isEmpty()) {
            throw new IllegalArgumentException("validation.errors.exist");
        }
    }

    @SuppressFBWarnings(value = "URF_UNREAD_FIELD", justification = "A fixture the walk reads, never runs")
    public static final class Problem {

        final String code;

        Problem(final String code) {
            this.code = code;
        }
    }
}
