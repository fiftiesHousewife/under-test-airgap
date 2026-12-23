package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.RecordedQuery;
import io.github.fiftieshousewife.airgap.testbench.explore.record.BoundValue;
import io.github.fiftieshousewife.airgap.testbench.explore.record.Ran;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RequestEvidenceTest {

    @Test
    @DisplayName("A statement ran is a query with each bound value at its placeholder, a missing one null")
    void placesEachBoundValueAtItsPlaceholder() {
        final Ran ran = Ran.builder()
                .sql("select id from loan where code = ? and office = ? and state = ?")
                .caller("a.b.Loans.find(Loans.java:3)")
                .bound(Arrays.asList(new BoundValue(3, "open"), new BoundValue(1, "L1")))
                .build();
        assertThat(RequestEvidence.query(ran)).isEqualTo(new RecordedQuery("a.b.Loans.find(Loans.java:3)",
                "select id from loan where code = ? and office = ? and state = ?", Arrays.asList("L1", null, "open")));
    }
}
