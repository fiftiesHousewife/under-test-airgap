package io.github.fiftieshousewife.airgap.agent.comparisons;

// A comparison in the application's code, found as its class was rewritten: the class, method and line, what compares
// (the method called, such as equals, or for an instruction ints, intOrder, branch or index), and the name of the
// getter or field the compared value was last read by, or null when it came from elsewhere
final class Place {

    private final String at;
    private final String kind;
    private final String read;

    Place(final String at, final String kind, final String read) {
        this.at = at;
        this.kind = kind;
        this.read = read;
    }

    String getAt() {
        return at;
    }

    String getKind() {
        return kind;
    }

    String getRead() {
        return read;
    }
}
