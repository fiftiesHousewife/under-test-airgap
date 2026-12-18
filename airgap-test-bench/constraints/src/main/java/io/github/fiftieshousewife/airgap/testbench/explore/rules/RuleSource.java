package io.github.fiftieshousewife.airgap.testbench.explore.rules;

/**
 * Where a rule was read from, ranked as the ranking of evidence says: what the code compared, the SQL a request ran,
 * the database's schema and the bytecode together first, then the API document, then a failure's message, then a
 * field's name, which is a guess.
 */
public enum RuleSource {
    COMPARISON(0), SQL(0), DATABASE_SCHEMA(0), BYTECODE(0), API_DOCUMENT(1), MESSAGE(2), NAME(3);

    private final int order;

    RuleSource(final int rank) {
        this.order = rank;
    }

    /** @return 0 for the firmest sources, higher for weaker ones */
    public int firmness() {
        return order;
    }
}
