package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// Which statements mark the databases changed, so a test after them starts from the kept copy: any but a plain read,
// and a read that hands out a sequence's next value.
class StartedCopiesChangesTest {

    private static boolean changedBy(final String sql) throws Exception {
        StartedCopies.restoreEach();
        StartedCopies.ran(sql);
        return StartedCopies.isChanged();
    }

    @Test
    void marksTheDatabasesChangedByAnyStatementButAPlainRead() {
        assertAll(
                () -> assertThat(changedBy("select * from orders")).isFalse(),
                () -> assertThat(changedBy("  WITH t AS (select 1) select * from t")).isFalse(),
                () -> assertThat(changedBy("set search_path to app")).isFalse(),
                () -> assertThat(changedBy("insert into orders values (1)")).isTrue(),
                () -> assertThat(changedBy("update orders set id = 2")).isTrue(),
                () -> assertThat(changedBy("delete from orders")).isTrue(),
                () -> assertThat(changedBy("create table t (id int)")).isTrue(),
                () -> assertThat(changedBy("{call total(?)}")).isTrue(),
                () -> assertThat(changedBy("select nextval('orders_seq')")).isTrue(),
                () -> assertThat(changedBy("select next value for orders_seq")).isTrue());
    }
}
