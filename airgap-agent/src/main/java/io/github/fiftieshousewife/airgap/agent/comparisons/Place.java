package io.github.fiftieshousewife.airgap.agent.comparisons;

// A comparison in the application's code, found as its class was rewritten: the class, method and line, what it is
// (see Compares), and the name of the getter or field the compared value was last read by, or null when it came from
// elsewhere
final class Place {

    private final String at;
    private final Compares compares;
    private final String read;

    Place(final String at, final Compares compares, final String read) {
        this.at = at;
        this.compares = compares;
        this.read = read;
    }

    String getAt() {
        return at;
    }

    String getKind() {
        return compares.getKind();
    }

    String getRelation() {
        return compares.getRelation();
    }

    String getRead() {
        return read;
    }
}
