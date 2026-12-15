package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import io.github.fiftieshousewife.airgap.localstart.explore.record.Got;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

// What the last request's SQL showed, for the explorer to act on before any response's wording: each field whose value
// a lookup by the column the field is mapped to found no row, and the keys its inserts generated
class LastRequestTest {

    private static final String GET = "GET /clients/{clientId}";
    private static final String CLIENT_BY_ID = "select c.name from clients c where c.id = ?";
    private final UniqueValueMarkers markers = new UniqueValueMarkers();

    @Test
    void namesAMappedFieldWhoseValueALookupFoundNoRowForButNotAnotherSentTheSameValue() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        RowValuesTest.probed(mapping, markers);
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("clientId", "7");
        sent.put("page", "7");
        mapping.sent(GET, sent, new RecordLines().statement("a", CLIENT_BY_ID).values("a", "7")
                .rows("a", "executeQuery").text());
        final Set<String> missing = new HashSet<>(mapping.last().getNotFound());
        sent.put("clientId", "8");
        mapping.sent(GET, sent, new RecordLines().statement("a", CLIENT_BY_ID).values("a", "8")
                .rows("a", "executeQuery", "c.name", "Ann").text());
        assertAll(
                () -> assertThat(missing).containsExactly("clientId"),
                () -> assertThat(mapping.last().getNotFound()).isEmpty());
    }

    @Test
    void holdsTheKeysTheLastRequestsInsertsGeneratedEitherWay() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent("POST /clients", Collections.emptyMap(), new RecordLines()
                .statement("i", "insert into clients (name) values (?)").values("i", "Ann")
                .rows("i", Got.GENERATED_KEYS, "ID", "9")
                .statement("n", "insert into notes (text) values (?)").values("n", "hello")
                .statement("k", "select lastval()").rows("k", "executeQuery", "lastval", "12").text());
        assertThat(mapping.last().getGenerated()).containsExactlyInAnyOrder("9", "12");
    }

    @Test
    void holdsWhetherAStatementOfTheLastRequestBrokeAUniqueKey() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent("POST /clients", Collections.emptyMap(), new RecordLines()
                .statement("i", "insert into clients (name) values (?)").failed("i", 23505, "Ann").text());
        final boolean broken = mapping.last().isUniqueKeyBroken();
        mapping.sent("POST /clients", Collections.emptyMap(), new RecordLines()
                .statement("i", "insert into clients (name) values (?)").values("i", "Bo").changed("i", 1).text());
        assertAll(
                () -> assertThat(broken).isTrue(),
                () -> assertThat(mapping.last().isUniqueKeyBroken()).isFalse());
    }
}
