package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.tables.Column;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.ForeignKey;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// What a lending application's client create showed in the SQL it caused, as the agent recorded it
class TryReadingTest {

    private static final List<Table> KEYS = Arrays.asList(new Table("m_client", Collections.emptyList(),
            Collections.singletonList(ForeignKey.builder().table("m_client").column("office_id").refersTo("m_office")
                    .referredColumn("id").build())), new Table("m_fund", Arrays.asList(column("external_id", false),
            column("name", true)), Collections.emptyList()));

    private static Column column(final String name, final boolean unique) {
        return Column.builder().name(name).type("VARCHAR").inUniqueKey(unique).build();
    }

    private static TrySent sent(final int status, final String record) throws IOException {
        try (InputStream lines = TryReadingTest.class.getResourceAsStream(record)) {
            return TrySent.builder().status(status).text("").lines(new String(readAll(lines),
                    StandardCharsets.UTF_8)).build();
        }
    }

    private static byte[] readAll(final InputStream in) throws IOException {
        final ByteArrayOutputStream all = new ByteArrayOutputStream();
        final byte[] buffer = new byte[8192];
        for (int read = in.read(buffer); read > 0; read = in.read(buffer)) {
            all.write(buffer, 0, read);
        }
        return all.toByteArray();
    }

    @Test
    void readsAMarkerLookedUpByTheColumnAForeignKeyRefersToThatFoundNoRow() throws IOException {
        final TryOutcome outcome = new TryReading(KEYS).of(sent(404, "office-lookup.jsonl"),
                Collections.singleton("1000003"));

        assertThat(outcome.getLookups()).singleElement().satisfies(lookup -> assertAll(
                () -> assertThat(lookup.getTable()).isEqualTo("m_office"),
                () -> assertThat(lookup.getColumn()).isEqualTo("id"),
                () -> assertThat(lookup.isFound()).isFalse(),
                () -> assertThat(lookup.isReferred()).isTrue()));
    }

    @Test
    void readsALookupWhoseStatementTheRecordHeldBeforeTheTry() throws IOException {
        final String[] lines = sent(404, "office-lookup.jsonl").getLines().split("\n", 2);
        final TryReading reading = new TryReading(KEYS);
        reading.readBefore(lines[0]);

        assertThat(reading.of(TrySent.builder().status(404).text("").lines(lines[1]).build(),
                Collections.singleton("1000003")).getLookups()).hasSize(1);
    }

    @Test
    void readsTheTableOfTheInsertThatWroteAMarkerNotTheOneThatRecordedTheCommand() throws IOException {
        assertThat(new TryReading(KEYS).of(sent(200, "client-made.jsonl"), Collections.singleton("a3k9"))
                .getMadeIn()).isEqualTo("m_client");
    }

    @Test
    void readsTheTracedValueAnInsertThatBrokeAUniqueKeyWroteToAUniqueColumn() throws IOException {
        assertThat(new TryReading(KEYS).of(sent(403, "fund-clash.jsonl"), Arrays.asList("agzrsm", "agf3hh", null))
                .getClashes()).containsExactly("agzrsm");
    }
}
