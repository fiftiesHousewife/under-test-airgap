package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import java.util.Set;
import org.junit.jupiter.api.Test;

// An endpoint lacks rows in a table in which a query its value reached found no row, until a row of the table is seen;
// a query no value it was sent reached, as one every request makes, leaves it lacking none
class RowsLackedTest {

    private static final String POST = "POST /loans";
    private static final String CLIENT = "select c.id from client c where c.id = ?";

    private static EndpointSqlMapping lookedUp() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        final String marker = new UniqueValueMarkers().forField("clientId", "integer", "").get(0);
        mapping.sent(POST, Collections.singletonMap("clientId", marker), new RecordLines()
                .statement("s", CLIENT).values("s", marker).rows("s", "executeQuery")
                .statement("h", "select h.id from hook h").rows("h", "executeQuery").text());
        return mapping;
    }

    @Test
    void lacksRowsInATableAQueryItsValueReachedFoundNoRowIn() {
        assertThat(lookedUp().lacking(POST)).containsExactly("client");
    }

    @Test
    void lacksNoneOnceARowOfTheTableIsSeen() {
        final EndpointSqlMapping mapping = lookedUp();
        final Set<String> before = mapping.lacking(POST);
        mapping.sent("POST /clients", Collections.singletonMap("name", "Ann Lee"), new RecordLines()
                .statement("r", "select c.id from client c").rows("r", "executeQuery", "client.id", "7").text());
        assertAll(
                () -> assertThat(before).isNotEmpty(),
                () -> assertThat(mapping.lacking(POST)).isEmpty());
    }
}
