package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;

/**
 * Which of a document's operations are creates: each POST whose path ends in a word, not an id, as one ending in an id
 * acts on a row. And the creates a creates-only run runs when the settings name some: each named, and each whose path
 * a named one's is under, as {@code POST /loans} is for {@code POST /loans/{loanId}/charges}, so its parent rows are
 * made.
 */
public final class NamedCreates {

    private NamedCreates() {
    }

    /**
     * @param operation an operation of the document
     * @return whether it is a POST whose path doesn't end in an id
     */
    public static boolean isCreate(final Operation operation) {
        return operation.key().startsWith("POST ") && !operation.key().endsWith("}");
    }

    /**
     * @param named a create the settings name, as its method and path
     * @param create another create, the same way
     * @return whether the create is the one named, or one whose path the named one's is under
     */
    public static boolean isUnder(final String named, final String create) {
        return named.equals(create) || named.startsWith(create + "/");
    }
}
