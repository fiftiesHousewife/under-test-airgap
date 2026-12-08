package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// The bar's counts are in columns five wide, every class shown, a request with no response counted as none
class StatusCountsTest {

    @Test
    void countsEachClassOfStatusInColumnsFiveWide() {
        final StatusCounts counts = new StatusCounts();
        counts.count(200);
        counts.count(404);
        counts.count(0);
        assertThat(counts.row(3, 12)).isEqualTo("    3 HTTP requests:  2xx     1  3xx     0  4xx     1  5xx     0"
                + "  none     1     12 new SQL statements");
    }
}
