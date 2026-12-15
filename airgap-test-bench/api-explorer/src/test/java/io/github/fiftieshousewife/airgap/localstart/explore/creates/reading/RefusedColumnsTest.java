package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Column;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// A loan saved as a JPA provider saves it, binding NULL to each column it was given no value for. The database refused
// the INSERT as NOT NULL, or as a CHECK broken, and the schema says which column, as the record holds only the code
class RefusedColumnsTest {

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
        assertThat(read("loan-kind-check.jsonl").getCheckedValues()).hasEntrySatisfying("ag34zw",
                declared -> assertThat(declared.getAllowed()).containsExactly("TERM", "FLEXIBLE"));
    }
}
