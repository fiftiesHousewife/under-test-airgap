package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.Table;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The schema's constraints on each column an INSERT wrote, read for a refused INSERT and for one that made"
        + " its row")
class WrittenColumnsTest {

    private static final List<Table> TABLES = Collections.singletonList(new Table("loan", Arrays.asList(
            Column.builder().name("name").nullable(false).build(),
            Column.builder().name("office_id").nullable(false).build(),
            Column.builder().name("note").nullable(true).build(),
            Column.builder().name("kind").nullable(true).check("\"KIND\" IN('TERM', 'FLEXIBLE')").build(),
            Column.builder().name("id").nullable(false).identity(true).build()), Collections.emptyList()));

    private static TryOutcome read(final String file) throws IOException {
        return RecordedTries.failed(file, TABLES, Collections.singleton("ag12xy"));
    }

    @Test
    void readsTheNotNullColumnAFailedInsertBoundANullTo() throws IOException {
        assertThat(read("loan-office-null.jsonl").getNullColumns()).containsExactly("loan.office_id");
    }

    @Test
    void readsWhatTheCheckAllowsByTheValueAFailedInsertBoundToItsColumn() throws IOException {
        assertThat(read("loan-kind-check.jsonl").getColumnConstraints()).singleElement()
                .satisfies(each -> assertAll(
                        () -> assertThat(each.getKey()).isEqualTo("ag34zw"),
                        () -> assertThat(each.getValue().getAllowed()).containsExactly("TERM", "FLEXIBLE")));
    }

    @Test
    @DisplayName("A text column's size is the most characters its value may have; a number column's size isn't")
    void readsWhatTheSchemaHoldsOnEachColumnAnInsertThatMadeItsRowWrote() throws IOException {
        final List<Table> clients = Collections.singletonList(new Table("m_client", Arrays.asList(
                Column.builder().name("office_id").type("BIGINT").size(64).nullable(false).build(),
                Column.builder().name("account_no").type("CHARACTER VARYING").size(20).nullable(false).build()),
                Collections.emptyList()));

        assertThat(RecordedTries.failed("client-made.jsonl", clients, Collections.singleton("a3k9"))
                .getColumnConstraints()).singleElement()
                .satisfies(each -> assertAll(
                        () -> assertThat(each.getKey()).isEqualTo("a3k9"),
                        () -> assertThat(each.getValue().getLimits()).containsExactly(Map.entry("maxLength", "20"))));
    }

    @Test
    @DisplayName("A boolean column's size of one is no length a value sent to it must keep within")
    void readsNoLengthFromABooleanColumn() throws IOException {
        final List<Table> clients = Collections.singletonList(new Table("m_client", Arrays.asList(
                Column.builder().name("office_id").type("BIGINT").size(64).nullable(false).build(),
                Column.builder().name("account_no").type("BOOLEAN").size(1).nullable(false).build()),
                Collections.emptyList()));

        assertThat(RecordedTries.failed("client-made.jsonl", clients, Collections.singleton("a3k9"))
                .getColumnConstraints()).isEmpty();
    }
}
