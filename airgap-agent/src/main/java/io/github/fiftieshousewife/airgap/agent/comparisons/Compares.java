package io.github.fiftieshousewife.airgap.agent.comparisons;

// What a comparison is: its kind (the method called, such as equals, or for an instruction ints, intOrder, zero, null,
// branch or index) and, for a jump, the relation it tests (see Relations); null for a call or an array's read
final class Compares {

    private final String kind;
    private final String relation;

    Compares(final String kind, final String relation) {
        this.kind = kind;
        this.relation = relation;
    }

    String getKind() {
        return kind;
    }

    String getRelation() {
        return relation;
    }
}
