package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import org.junit.jupiter.api.Test;

// An endpoint's writes are the tables its requests with a 2xx changed rows in: an update that changed no row, or a
// request that failed after its insert, writes nothing
class EndpointWritesTest {

    private static final String CATCH_UP = "POST /loans/catch-up";
    private static final String CREATE = "POST /loanproducts";

    private static String writesAfter(final String endpoint, final int status, final RecordLines lines) {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent(endpoint, Collections.emptyMap(), lines.text());
        mapping.responded(endpoint, status);
        return mapping.json();
    }

    @Test
    void keepsOnlyTheTablesARequestWithA2xxChangedRowsIn() {
        assertAll(
                () -> assertThat(writesAfter(CATCH_UP, 200, new RecordLines()
                        .statement("u", "update loans set closed_on = current_date").changed("u", 0)))
                        .contains("\"writes\":[]"),
                () -> assertThat(writesAfter(CREATE, 400, new RecordLines()
                        .statement("i", "insert into commands (action) values ('create')").changed("i", 1)))
                        .contains("\"writes\":[]"),
                () -> assertThat(writesAfter(CREATE, 200, new RecordLines()
                        .statement("i", "insert into products (name) values ('loan')").changed("i", 1)))
                        .contains("\"writes\":[\"products\"]"));
    }
}
