package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

// A statement that inserts, updates or deletes writes the first table it names; each table any statement names is
// read; names are lowercased, and a plain read writes nothing.
class TableUseTest {

    @Test
    void readsEveryTableNamedAndWritesTheFirstOfAWrite() {
        assertThat(TableUse.of(Arrays.asList("select c.name from Clients c join offices o on o.id = c.office_id",
                "update loans set status = ? where client_id = ?", "delete from notes where id = ?",
                "insert into audit (what) values (?)")))
                .isEqualTo(new TableUse(new TreeSet<>(Arrays.asList("audit", "clients", "loans", "notes",
                        "offices")), new TreeSet<>(Arrays.asList("audit", "loans", "notes")), new TreeSet<>()));
    }
}
