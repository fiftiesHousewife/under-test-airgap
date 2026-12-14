package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A field whose value reached a text column is sent values cut to the column's most characters, read from the log of
// text columns beside the SQL record; a value the request sent links the field to a column it reached exactly, marker
// or not, if it is distinct enough
class ColumnLengthsTest {

    private static final String POST = "POST /products";
    private static final String INSERT = "insert into product (short_name) values (?)";

    private static EndpointSqlMapping sent(final Path folder, final String shortName) throws IOException {
        Files.write(folder.resolve("calls-columns.jsonl"), ("{\"table\":\"product\",\"column\":\"short_name\","
                + "\"most_characters\":4}\n").getBytes(StandardCharsets.UTF_8));
        final EndpointSqlMapping mapping = EndpointSqlMapping.after(folder.resolve("calls-sql.jsonl").toFile());
        mapping.sent(POST, Collections.singletonMap("shortName", shortName), new RecordLines()
                .statement("i", INSERT).values("i", shortName).text());
        return mapping;
    }

    @Test
    void cutsTheValuesOfAFieldWhoseValueReachedATextColumnToItsMostCharacters(@TempDir final Path folder)
            throws IOException {
        final String marker = new UniqueValueMarkers().forField("shortName", "string", "").get(0);
        final List<String> fitted = sent(folder, "PBSV").fitting(POST, "shortName",
                Arrays.asList(marker, "PB", "Passbook"));
        assertAll(
                () -> assertThat(fitted).containsExactly(UniqueValueMarkers.cut(marker, 4), "PB", "Pass"),
                () -> assertThat(UniqueValueMarkers.isMarker(fitted.get(0))).isTrue());
    }

    @Test
    void linksNoFieldByAValueTooCommonToTell(@TempDir final Path folder) throws IOException {
        assertThat(sent(folder, "1").fitting(POST, "shortName", Collections.singletonList("Passbook")))
                .containsExactly("Passbook");
    }
}
