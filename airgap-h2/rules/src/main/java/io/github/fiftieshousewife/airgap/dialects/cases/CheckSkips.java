package io.github.fiftieshousewife.airgap.dialects.cases;

import io.github.fiftieshousewife.airgap.dialects.Outcomes;

// The last skip the rules told of, for the statement the check is on
final class CheckSkips implements Outcomes {

    private String why;

    @Override
    public void record(final String sql, final String outcome) {
        if (outcome.startsWith("skipped")) {
            why = outcome;
        }
    }

    void forget() {
        why = null;
    }

    // What the check said, or that the statement was skipped, if H2 never judged it
    String or(final String said) {
        return why != null && said.startsWith("0\t") ? "skipped\t" + StatementCheck.oneLine(why) : said;
    }
}
