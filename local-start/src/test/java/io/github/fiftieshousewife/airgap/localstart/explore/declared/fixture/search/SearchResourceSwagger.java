package io.github.fiftieshousewife.airgap.localstart.explore.declared.fixture.search;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

// The classes an API document's schemas are made from, written only to describe the resource's bodies
final class SearchResourceSwagger {

    private SearchResourceSwagger() {
    }

    @SuppressFBWarnings(value = "UUF_UNUSED_FIELD", justification = "Read only as a class file")
    static final class PostAdhocSearchRequest {

        String entities;
        String loanFromDate;
        String loanToDate;

        private PostAdhocSearchRequest() {
        }
    }
}
