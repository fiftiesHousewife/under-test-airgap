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
import org.junit.jupiter.api.Test;

// A loan saved as a JPA provider saves it, binding NULL to each column it was given no value for. The database refused
// the INSERT as NOT NULL, or as a CHECK broken, and the schema says which column, as the record holds only the code;
// and what the schema holds on each column an INSERT wrote, whether it made its row or not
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

    // An INSERT that made its row shows what the schema holds on its columns too: a text column's size, as the most
    // characters the value bound to it may have; a number column's size isn't a length
    @Test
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
}
