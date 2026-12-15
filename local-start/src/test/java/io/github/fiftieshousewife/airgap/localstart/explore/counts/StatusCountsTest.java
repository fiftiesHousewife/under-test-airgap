package io.github.fiftieshousewife.airgap.localstart.explore.counts;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// The bar's counts are in columns five wide: the distinct routes with a 2xx of those tried, then every class of status,
// a request with no response counted as none
class StatusCountsTest {

    @Test
    void countsEachClassOfStatusInColumnsFiveWide() {
        final StatusCounts counts = new StatusCounts();
        counts.count("GET /owners", 200);
        counts.count("GET /owners", 200);
        counts.count("GET /owners/{id}", 404);
        counts.count("POST /owners", 0);
        assertThat(counts.row(4, 12)).isEqualTo("    1 of     3 endpoints tried got a 2xx, from     4 requests:"
                + "  2xx     2  3xx     0  4xx     1  5xx     0  none     1     12 new SQL statements");
    }
}
