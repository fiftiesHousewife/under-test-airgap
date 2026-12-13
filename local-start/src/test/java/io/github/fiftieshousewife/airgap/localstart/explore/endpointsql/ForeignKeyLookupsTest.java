package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A field whose marker reached a foreign key's column is looked up by the column the key refers to, so it is sent the
// values rows hold there; one sent a value the key refused, as an insert's failing with 23506 shows, names no row
// whatever the response says, and the failed insert's values aren't kept as rows'
class ForeignKeyLookupsTest {

    private static final String POST = "POST /clients/{clientId}/members";
    private static final String INSERT = "insert into member (relation_id) values (?)";

    private static EndpointSqlMapping mapping(final Path folder, final String before) throws IOException {
        Files.write(folder.resolve("calls-foreign-keys.jsonl"), ("{\"table\":\"member\",\"column\":\"relation_id\","
                + "\"refers_to\":\"code_value\",\"refers_to_column\":\"id\"}\n").getBytes(StandardCharsets.UTF_8));
        final Path record = folder.resolve("calls-sql.jsonl");
        Files.write(record, before.getBytes(StandardCharsets.UTF_8));
        return EndpointSqlMapping.after(record.toFile());
    }

    private static String sentWithMarker(final EndpointSqlMapping mapping, final int failedWith) {
        final String marker = new UniqueValueMarkers().forField("relationId", "integer", "").get(0);
        mapping.sent(POST, Collections.singletonMap("relationId", marker), new RecordLines().statement("i", INSERT)
                .failed("i", failedWith, marker).text());
        return marker;
    }

    @Test
    void looksUpAFieldByTheColumnItsForeignKeyRefersToAndNamesItWhenTheKeyRefusedItsValue(@TempDir final Path folder)
            throws IOException {
        final EndpointSqlMapping mapping = mapping(folder, new RecordLines()
                .statement("r", "select v.id from code_value v").rows("r", "executeQuery", "code_value.id", "40")
                .text());
        sentWithMarker(mapping, 23506);
        assertAll(
                () -> assertThat(mapping.noRowFor(ignored -> Collections.emptySet())).containsExactly("relationId"),
                () -> assertThat(mapping.apply(POST, "relationId")).contains(Collections.singletonList("40")),
                () -> assertThat(mapping.rows().of("member.relation_id")).isEmpty());
    }

    @Test
    void namesNoFieldWhenTheInsertFailedForAnotherReason(@TempDir final Path folder) throws IOException {
        final EndpointSqlMapping mapping = mapping(folder, "");
        sentWithMarker(mapping, 23505);
        assertThat(mapping.last().getKeysRefused()).isEmpty();
    }
}
