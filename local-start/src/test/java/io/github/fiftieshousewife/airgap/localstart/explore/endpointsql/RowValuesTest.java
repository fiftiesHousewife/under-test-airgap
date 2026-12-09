package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// The registry of row values: a parameter whose marker a lookup compared is given the values rows hold in that column,
// read by any statement or generated as keys, newest first; a parameter no lookup compared is given none
class RowValuesTest {

    private static final String CLIENT_BY_ID = "select c.name from clients c where c.id = ?";
    private static final String GET = "GET /clients/{clientId}";
    private final UniqueValueMarkers markers = new UniqueValueMarkers();

    @Test
    void givesAParameterTheValuesRowsHoldInTheColumnItsMarkerWasLookedUpBy() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after(new RecordLines()
                .statement("l", "select c.id from clients c").rows("l", "executeQuery", "clients.id", "3").text());
        final Optional<?> before = mapping.inRows(GET, "clientId");
        probed(mapping);
        mapping.sent("POST /clients", Collections.emptyMap(), new RecordLines()
                .statement("i", "insert into clients (name) values (?)").values("i", "Ann")
                .rows("i", Got.GENERATED_KEYS, "ID", "9").text());
        assertAll(
                () -> assertThat(before).isEmpty(),
                () -> assertThat(mapping.inRows(GET, "clientId")).contains(Arrays.asList("9", "3")));
    }

    @Test
    void givesNoneForAColumnTheMarkerWasWrittenToRatherThanLookedUpBy() {
        final String name = markers.forField("name", "password", "").get(0);
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent("POST /clients", Collections.singletonMap("name", name), new RecordLines()
                .statement("i", "insert into clients (name) values (?)").values("i", name)
                .statement("l", "select c.name from clients c").rows("l", "executeQuery", "clients.name", "Ann")
                .text());
        assertThat(mapping.inRows("POST /clients", "name")).isEmpty();
    }

    @Test
    void keepsTheValuesAnInsertBoundAndTheColumnsOfATableNamedWithItsSchemaButNoEmptyValue() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent("POST /clients", Collections.emptyMap(), new RecordLines()
                .statement("i", "insert into app.clients (id, code) values (?, ?)").values("i", "41", "")
                .statement("r", "select c.code from clients c").rows("r", "executeQuery", "clients.code", "")
                .text());
        final String id = markers.forField("clientId", "integer", "").get(0);
        final String code = markers.forField("code", "password", "").get(0);
        mapping.sent(GET, fields(id, code), new RecordLines()
                .statement("a", "select c.name from app.clients c where c.id in (?) and c.code = ?")
                .values("a", id, code).rows("a", "executeQuery").text());
        assertAll(
                () -> assertThat(mapping.inRows(GET, "clientId")).contains(Collections.singletonList("41")),
                () -> assertThat(mapping.inRows(GET, "code")).contains(Collections.emptyList()));
    }

    @Test
    void keepsOnlyTheLastValuesAColumnHeld() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        final RecordLines read = new RecordLines().statement("l", "select c.id from clients c");
        for (int id = 1; id <= 20; id++) {
            read.rows("l", "executeQuery", "clients.id", Integer.toString(id));
        }
        mapping.sent("GET /clients", Collections.emptyMap(), read.text());
        probed(mapping);
        assertThat(mapping.inRows(GET, "clientId").orElse(Collections.emptyList()))
                .hasSize(16).startsWith("20").endsWith("5");
    }

    private static Map<String, String> fields(final String id, final String code) {
        final Map<String, String> fields = new LinkedHashMap<>();
        fields.put("clientId", id);
        fields.put("code", code);
        return fields;
    }

    private void probed(final EndpointSqlMapping mapping) {
        final String id = markers.forField("clientId", "integer", "").get(0);
        mapping.sent(GET, Collections.singletonMap("clientId", id), new RecordLines().statement("a", CLIENT_BY_ID)
                .values("a", id).rows("a", "executeQuery").text());
    }
}
