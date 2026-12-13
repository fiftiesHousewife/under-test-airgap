package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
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
import java.util.Map;
import org.junit.jupiter.api.Test;

// What a lending application's client create showed in the SQL it caused, as the agent recorded it
class TryReadingTest {

    private static final List<Table> KEYS = Arrays.asList(new Table("m_client", Collections.emptyList(),
            Collections.singletonList(ForeignKey.builder().table("m_client").column("office_id").refersTo("m_office")
                    .referredColumn("id").build())), new Table("m_fund", Arrays.asList(column("external_id", false),
            column("name", true)), Collections.emptyList()), new Table("m_staff", Arrays.asList(
            column("display_name", true), column("office_id", true)), Collections.emptyList()));

    private static Column column(final String name, final boolean unique) {
        return Column.builder().name(name).type("VARCHAR").inUniqueKey(unique).build();
    }

    private static TrySent sent(final int status, final String record) throws IOException {
        try (InputStream lines = TryReadingTest.class.getResourceAsStream(record)) {
            return TrySent.builder().status(status).text("").lines(new String(readAll(lines),
                    StandardCharsets.UTF_8)).build();
        }
    }

    static byte[] readAll(final InputStream in) throws IOException {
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

    // Neither the command's record, written before the client's row, nor a row written after it is the row made
    @Test
    void readsNoTableWhereNoInsertBoundAValueSent() throws IOException {
        assertThat(new TryReading(KEYS).of(sent(200, "client-made.jsonl"), Collections.singleton("unsent"))
                .getMadeIn()).isNull();
    }

    // A body of examples: the command's own record binds the office's id and a false the body sent too, the client's
    // row binds more of them
    @Test
    void readsTheTableOfTheInsertThatBoundMostOfTheValuesSent() throws IOException {
        assertThat(new TryReading(KEYS).of(sent(200, "client-made-from-examples.jsonl"), Arrays.asList("1", "false",
                "Client_FirstName", "test@test.com")).getMadeIn()).isEqualTo("m_client");
    }

    @Test
    void readsTheTracedValueAnInsertThatBrokeAUniqueKeyWroteToAUniqueColumn() throws IOException {
        assertThat(new TryReading(KEYS).of(sent(403, "fund-clash.jsonl"), Arrays.asList("agzrsm", "agf3hh", null))
                .getClashes()).containsExactly("agzrsm");
    }

    @Test
    void readsEachMarkerWithinAValueAnInsertThatBrokeAUniqueKeyWroteToAUniqueColumn() throws IOException {
        final UniqueValueMarkers markers = new UniqueValueMarkers();
        final List<String> traced = Arrays.asList(marker(markers, "lastname"), marker(markers, "firstname"), "en");
        final TrySent sent = sent(403, "staff-clash.jsonl");
        final String lines = sent.getLines().replace("LASTNAME", traced.get(0)).replace("FIRSTNAME", traced.get(1));

        assertThat(new TryReading(KEYS).of(sent.toBuilder().lines(lines).build(), traced).getClashes())
                .containsExactlyInAnyOrderElementsOf(traced.subList(0, 2));
    }

    @Test
    void readsTheTracedValueAnInsertBoundThatWasOutOfItsColumnsRange() throws IOException {
        assertThat(new TryReading(KEYS).of(sent(403, "charge-overflow.jsonl"), Arrays.asList("6197771", "Good Friday"))
                .getOverflows()).containsExactly("6197771");
    }

    @Test
    void readsTheTracedTextAnInsertBoundThatWasLongerThanItsColumnHoldsWithTheColumnsSize() throws IOException {
        final List<Table> tables = Collections.singletonList(new Table("incident_type", Arrays.asList(
                Column.builder().name("code").type("VARCHAR").size(12).build(),
                Column.builder().name("description").type("VARCHAR").size(40).build()), Collections.emptyList()));

        assertThat(new TryReading(tables).of(sent(500, "code-too-long.jsonl"),
                Arrays.asList("DIRTY_PROTEST_agx6nr", "Dirty protest agx7k2")).getTooLong())
                .containsExactly(Map.entry("DIRTY_PROTEST_agx6nr", 12));
    }

    @Test
    void readsEachRowAQueryFoundByAnyValueBoundButNotAQueryThatFoundNone() throws IOException {
        final TryOutcome outcome = new TryReading(KEYS).of(sent(403, "office-lookup.jsonl"), Collections.emptySet());

        assertThat(outcome.getReads()).isNotEmpty().allSatisfy(read -> assertAll(
                () -> assertThat(read.getTable()).isEqualTo("m_office"),
                () -> assertThat(read.getColumn()).isEqualTo("id"),
                () -> assertThat(read.getValue()).isEqualTo("1"),
                () -> assertThat(read.isFound()).isTrue()));
    }

    @Test
    void readsTheExceptionTheTryMet() throws IOException {
        final Fault fault = new Fault("not active", "a.NotActive", "a.Validator.check:3");

        assertThat(new TryReading(KEYS).of(sent(403, "office-lookup.jsonl").toBuilder().fault(fault).build(),
                Collections.emptySet()).getFault()).isEqualTo(fault);
    }

    private static String marker(final UniqueValueMarkers markers, final String field) {
        return markers.forField("POST /staff " + field, "string", "").get(0);
    }
}
