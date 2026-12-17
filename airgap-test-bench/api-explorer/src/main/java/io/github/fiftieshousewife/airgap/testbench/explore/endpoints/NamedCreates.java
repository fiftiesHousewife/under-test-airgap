package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

/**
 * The creates a creates-only run runs when the settings name some: each named, and each whose path a named one's is
 * under, as {@code POST /loans} is for {@code POST /loans/{loanId}/charges}, so its parent rows are made.
 */
public final class NamedCreates {

    private NamedCreates() {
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
