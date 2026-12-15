package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.embedded;

// Code that reads an entity's embedded object, passed on to another method or read on the same line, and a field that
// isn't embedded. The tests name the lines
public final class Assembling {

    private Assembling() {
    }

    public static boolean assemble(final ProductTerms terms) {
        final PreClosure detail = terms.preClosureDetail();
        return applicable(detail);
    }

    static boolean applicable(final PreClosure detail) {
        return detail.isPenalApplicable();
    }

    public static boolean inline(final ProductTerms terms) {
        return terms.preClosureDetail().isPenalApplicable();
    }

    public static long term(final ProductTerms terms) {
        return terms.getMinimumTerm().longValue();
    }
}
