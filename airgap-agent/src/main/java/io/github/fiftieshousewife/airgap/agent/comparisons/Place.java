package io.github.fiftieshousewife.airgap.agent.comparisons;

// A comparison in the application's code, found as its class was rewritten: where it is (see Site), what it is
// (see Compares), and the name of the getter or field the compared value was last read by, or null when it came from
// elsewhere
final class Place {

    private final Site site;
    private final Compares compares;
    private final String read;

    Place(final Site site, final Compares compares, final String read) {
        this.site = site;
        this.compares = compares;
        this.read = read;
    }

    String getAt() {
        return site.getAt();
    }

    int getComparison() {
        return site.getComparison();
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
