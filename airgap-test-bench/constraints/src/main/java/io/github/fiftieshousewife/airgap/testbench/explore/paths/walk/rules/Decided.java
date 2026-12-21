package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

/**
 * How a rule is decided: from the bytecode alone; depending on the database's rows the body's fields find, with the
 * find, those rows being prerequisites; by running the application's code, with the call to run; not yet, with why;
 * or, for the database's rules on a saved row, from the database's catalog or the entity's annotations.
 */
public enum Decided {
    FROM_BYTECODE("from the bytecode"),
    ON_ROWS("depends on the database's rows"),
    BY_RUNNING("by running the application's code"),
    UNDECIDED("undecided"),
    FROM_ANNOTATIONS("from the entity's annotations"),
    FROM_CATALOG("from the database's catalog");

    private final String text;

    Decided(final String text) {
        this.text = text;
    }

    /** @return how the rules file writes it */
    public String written() {
        return text;
    }
}
