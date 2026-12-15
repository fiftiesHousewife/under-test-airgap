package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import io.github.fiftieshousewife.airgap.localstart.explore.record.Got;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The mapping from record lines alone: parameters mapped to the columns their unique value markers reached, by a
// rule; other values traced to where they came from; and the queries that found no row
class EndpointSqlMappingTest {

    private static final String CLIENT_BY_ID = "select c.name from clients c where c.id = ?";
    private static final String GET = "GET /clients/{clientId}";
    private static final String POST = "POST /clients";
    private final UniqueValueMarkers markers = new UniqueValueMarkers();

    private static Map<String, String> fields(final String... namesAndValues) {
        final Map<String, String> fields = new LinkedHashMap<>();
        for (int at = 0; at < namesAndValues.length; at += 2) {
            fields.put(namesAndValues[at], namesAndValues[at + 1]);
        }
        return fields;
    }

    private String marker(final String parameter, final String type, final String example) {
        return markers.forField(parameter, type, example).get(0);
    }

    @Test
    void mapsAPathMarkerToTheColumnItWasComparedWithAndKeepsTheLookupThatFoundNoRow() {
        final String id = marker("clientId", "integer", "");
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent(GET, fields("clientId", id), new RecordLines().statement("a", CLIENT_BY_ID)
                .values("a", id).rows("a", "executeQuery").text());
        assertThat(mapping.json()).isEqualTo("{\"" + GET + "\":{\"requests\":1,\"responses\":{},"
                + "\"parameters\":{\"clientId\":[{"
                + "\"column\":"
                + "\"clients.id\",\"how\":\"=\",\"statement\":\"select\",\"rule\":\"exact\"}]},\"ambiguous\":{},"
                + "\"other_values\":{},\"writes\":[],\"found_no_row\":[{\"table\":\"clients\",\"columns\":"
                + "[\"clients.id\"],\"parameters\":[\"clientId\"]}]}}");
    }

    @Test
    void knowsTheSqlOfAStatementTheRecordHeldBeforeTheExplorerStarted() {
        final String id = marker("clientId", "integer", "");
        final EndpointSqlMapping mapping = EndpointSqlMapping.after(new RecordLines().statement("a", CLIENT_BY_ID)
                .text());
        mapping.sent(GET, fields("clientId", id), new RecordLines().values("a", id).text());
        assertThat(mapping.json()).contains("\"clientId\":[{\"column\":\"clients.id\"");
    }

    @Test
    void mapsEachMarkerAnInsertWroteByTheRuleThatMatchedIt() {
        final String name = marker("name", "password", "");
        final String joined = marker("joined", "string", "04 March 2009");
        final String office = marker("office", "integer", "");
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent(POST, fields("name", name, "joined", joined, "office", office), new RecordLines()
                .statement("i", "insert into clients (name, joined_on, office_id) values (?, ?, ?)")
                .values("i", name.toUpperCase(Locale.ROOT), SentDates.of(joined).iterator().next(), office + ".0")
                .text());
        mapping.responded(POST, 201);
        assertThat(mapping.json()).contains("\"joined\":[{\"column\":\"clients.joined_on\",\"how\":\"value\","
                + "\"statement\":\"insert\",\"rule\":\"date\"}]", "\"rule\":\"case and trimming\"",
                "\"office\":[{\"column\":\"clients.office_id\",\"how\":\"value\",\"statement\":\"insert\","
                        + "\"rule\":\"numeric\"}]", "\"writes\":[\"clients\"]");
    }

    @Test
    void tracesAValueNoFieldSentToTheKeyAnEarlierInsertGenerated() {
        final String name = marker("name", "password", "");
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent(POST, fields("name", name), new RecordLines()
                .statement("i", "insert into clients (name) values (?)")
                .values("i", name).rows("i", Got.GENERATED_KEYS, "ID", "65537")
                .statement("n", "insert into notes (client_id) values (?)").values("n", "65537").text());
        assertThat(mapping.json()).contains("\"other_values\":{\"notes.client_id\":[\"generated key clients.id\"]}");
    }

    @Test
    void mapsAParameterToTheColumnAValueItsMarkerLookedUpWasWrittenTo() {
        final String type = marker("type", "password", "");
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent(POST, fields("type", type), new RecordLines()
                .statement("c", "select id from code_values where code_value = ?").values("c", type)
                .rows("c", "executeQuery", "CODE_VALUES.ID", "17")
                .statement("i", "insert into clients (client_type) values (?)").values("i", "17").text());
        assertThat(mapping.json()).contains("\"type\":[{\"column\":\"code_values.code_value\"",
                "{\"column\":\"clients.client_type\",\"how\":\"value\",\"statement\":\"insert\","
                        + "\"rule\":\"looked up in code_values.id\"}");
    }

    @Test
    void mapsNothingFromAValueTheExplorerSentThatIsNoMarker() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after(new RecordLines()
                .statement("r", "select permission from role_permissions where role_id = ?").text());
        mapping.sent(GET, fields("clientId", "1", "active", "true"), new RecordLines().values("r", "1").text());
        assertThat(mapping.json()).contains("\"parameters\":{},\"ambiguous\":{}");
    }

    @Test
    void countsEachStatusUnderTheEndpointNamedWithItsBraces() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent(GET, Collections.emptyMap(), "");
        mapping.responded("GET /clients/%7BclientId%7D", 404);
        assertThat(mapping.json()).isEqualTo("{\"" + GET + "\":{\"requests\":1,\"responses\":{\"404\":1},"
                + "\"parameters\":{},\"ambiguous\":{},\"other_values\":{},\"writes\":[],\"found_no_row\":[]}}");
    }

    @Test
    void mapsAValueToTheColumnOfTheQuestionMarkItWasBoundToInAStatementWithLiterals() {
        final String id = marker("clientId", "integer", "");
        final EndpointSqlMapping mapping = EndpointSqlMapping.after(new RecordLines().shaped("a",
                "select name from clients where status = ? and id = ?", "string", "param").text());
        mapping.sent(GET, fields("clientId", id), new RecordLines().values("a", id).text());
        assertThat(mapping.json()).contains("\"clientId\":[{\"column\":\"clients.id\"");
    }
}
