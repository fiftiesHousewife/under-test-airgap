package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The mapping from record lines alone: parameters mapped to the columns their values reached, by a rule; other values
// traced to where they came from; and the queries that found no row
class EndpointSqlMappingTest {

    private static final String CLIENT_BY_ID = "select c.name from clients c where c.id = ?";
    private static final String GET = "GET /clients/{clientId}";
    private static final String POST = "POST /clients";

    private static Map<String, String> fields(final String... namesAndValues) {
        final Map<String, String> fields = new LinkedHashMap<>();
        for (int at = 0; at < namesAndValues.length; at += 2) {
            fields.put(namesAndValues[at], namesAndValues[at + 1]);
        }
        return fields;
    }

    @Test
    void linksAPathValueToTheColumnItWasComparedWithAndKeepsTheLookupThatFoundNoRow() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent(GET, fields("clientId", "7919"), new RecordLines().statement("a", CLIENT_BY_ID)
                .values("a", "7919").rows("a", "executeQuery").text());
        assertThat(mapping.json()).isEqualTo("{\"" + GET + "\":{\"requests\":1,\"parameters\":{\"clientId\":[{"
                + "\"column\":"
                + "\"clients.id\",\"how\":\"=\",\"statement\":\"select\",\"rule\":\"exact\"}]},\"ambiguous\":{},"
                + "\"other_values\":{},\"writes\":[],\"found_no_row\":[{\"table\":\"clients\",\"columns\":"
                + "[\"clients.id\"],\"parameters\":[\"clientId\"]}]}}");
    }

    @Test
    void knowsTheSqlOfAStatementTheRecordHeldBeforeTheExplorerStarted() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after(new RecordLines().statement("a", CLIENT_BY_ID)
                .text());
        mapping.sent(GET, fields("clientId", "7919"), new RecordLines().values("a", "7919").text());
        assertThat(mapping.json()).contains("\"clientId\":[{\"column\":\"clients.id\"");
    }

    @Test
    void linksEachValueAnInsertWroteByTheRuleThatMatchedIt() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent(POST, fields("name", " Ann ", "joined", "04 March 2009", "office", "042"), new RecordLines()
                .statement("i", "insert into clients (name, joined_on, office_id) values (?, ?, ?)")
                .values("i", "ANN", "2009-03-04", "42").text());
        assertThat(mapping.json()).contains("\"joined\":[{\"column\":\"clients.joined_on\",\"how\":\"value\","
                + "\"statement\":\"insert\",\"rule\":\"date\"}]", "\"rule\":\"case and trimming\"",
                "\"office\":[{\"column\":\"clients.office_id\",\"how\":\"value\",\"statement\":\"insert\","
                        + "\"rule\":\"numeric\"}]", "\"writes\":[\"clients\"]");
    }

    @Test
    void tracesAValueNoFieldSentToTheKeyAnEarlierInsertGenerated() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent(POST, fields("name", "Ann"), new RecordLines()
                .statement("i", "insert into clients (name) values (?)")
                .values("i", "Ann").rows("i", Got.GENERATED_KEYS, "ID", "65537")
                .statement("n", "insert into notes (client_id) values (?)").values("n", "65537").text());
        assertThat(mapping.json()).contains("\"other_values\":{\"notes.client_id\":[\"generated key clients.id\"]}");
    }

    @Test
    void linksAFieldToTheColumnAValueItLookedUpWasWrittenTo() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent(POST, fields("type", "PERSON"), new RecordLines()
                .statement("c", "select id from code_values where code_value = ?").values("c", "PERSON")
                .rows("c", "executeQuery", "CODE_VALUES.ID", "17")
                .statement("i", "insert into clients (client_type) values (?)").values("i", "17").text());
        assertThat(mapping.json()).contains("\"type\":[{\"column\":\"code_values.code_value\"",
                "{\"column\":\"clients.client_type\",\"how\":\"value\",\"statement\":\"insert\","
                        + "\"rule\":\"looked up in code_values.id\"}");
    }

    @Test
    void linksNoFieldWhenTwoSentTheValue() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent(GET, fields("clientId", "5", "page", "5"), new RecordLines().statement("a", CLIENT_BY_ID)
                .values("a", "5").text());
        assertThat(mapping.json()).contains("\"parameters\":{},\"ambiguous\":{\"clients.id\":[\"clientId\",\"page\"]}");
    }

    @Test
    void mapsNothingForARequestThatSentNoSql() {
        final EndpointSqlMapping mapping = EndpointSqlMapping.after("");
        mapping.sent(GET, Collections.emptyMap(), "");
        assertThat(mapping.json()).contains("\"requests\":1,\"parameters\":{}");
    }

    @Test
    void keepsOnlyTheMappingAUniqueValueMarkerFoundOnceOneHas() {
        final String marker = new UniqueValueMarkers().forField("clientId", "integer", "").get(0);
        final EndpointSqlMapping mapping = EndpointSqlMapping.after(new RecordLines()
                .statement("r", "select role_id from roles where role_id = ?").statement("a", CLIENT_BY_ID).text());
        mapping.sent(GET, fields("clientId", "1"), new RecordLines().values("r", "1").text());
        mapping.sent(GET, fields("clientId", marker), new RecordLines().values("a", marker).text());
        assertThat(mapping.json()).contains("\"parameters\":{\"clientId\":[{\"column\":\"clients.id\"")
                .doesNotContain("roles.role_id\",\"how");
    }
}
