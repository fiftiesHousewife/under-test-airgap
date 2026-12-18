package io.github.fiftieshousewife.airgap.agent.comparisons;

// Where a comparison is: its class, method and line, and which comparison of its method it is, counted from 0 in the
// order the method's code holds them, as one line can hold several and the line alone can't tell them apart
final class Site {

    private final String at;
    private final int comparison;

    Site(final String at, final int comparison) {
        this.at = at;
        this.comparison = comparison;
    }

    String getAt() {
        return at;
    }

    int getComparison() {
        return comparison;
    }
}
