package io.github.fiftieshousewife.airgap.localstart.explore.lending.searches;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.time.LocalDate;

// The class the API document's schema for a search is made from, written only to describe it
final class SearchResourceSwagger {

    private SearchResourceSwagger() {
    }

    @SuppressFBWarnings(value = "UUF_UNUSED_FIELD", justification = "Read only as a class file")
    static final class PostAdhocQuerySearchRequest {

        String locale;
        String dateFormat;
        String loanDateOption;
        LocalDate loanFromDate;

        private PostAdhocQuerySearchRequest() {
        }
    }
}
