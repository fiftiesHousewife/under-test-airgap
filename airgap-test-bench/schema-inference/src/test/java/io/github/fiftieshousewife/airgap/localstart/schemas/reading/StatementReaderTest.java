package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A statement's shape says which tables it reaches, by their aliases too; the columns it names, but not functions,
// types, keywords or the names it gives its results; the column each placeholder is compared with, LIKE loosely; an
// INSERT's columns and values, by name or by position, NULL included; a column compared alone in its WHERE clause;
// joins; and the tables it makes itself, its CTEs among them.
class StatementReaderTest {

    private static List<String> columns(final ReadStatement read) {
        return read.getReferences().stream().map(reference -> (reference.getQualifier() == null ? ""
                : reference.getQualifier() + ".") + reference.getColumn()).collect(Collectors.toList());
    }

    private static List<String> compared(final ReadStatement read) {
        return read.getComparisons().stream().map(comparison -> comparison.getColumn().getColumn() + " "
                + comparison.getHow() + " " + comparison.getPlaceholder()).collect(Collectors.toList());
    }

    @Test
    void readsTablesAliasesColumnsAndComparisons() {
        final ReadStatement read = StatementReader.read("SELECT o.id, upper(c.name) AS who, o.total::numeric(10, 2)"
                + " FROM shop.orders o JOIN customers AS c ON o.customer_id = c.id WHERE o.status = ? AND"
                + " c.name NOT LIKE ? AND o.kind NOT IN(?) AND \"Placed\" BETWEEN ? AND ? ORDER BY who DESC");
        assertAll(
                () -> assertThat(read.getKind()).isEqualTo("select"),
                () -> assertThat(read.getTables()).containsExactly("shop.orders", "customers"),
                () -> assertThat(read.tableOf("o")).isEqualTo("shop.orders"),
                () -> assertThat(read.tableOf("orders")).isEqualTo("shop.orders"),
                () -> assertThat(columns(read)).containsExactly("o.id", "c.name", "o.total", "o.customer_id", "c.id",
                        "o.status", "c.name", "o.kind", "Placed"),
                () -> assertThat(read.namesResult("who")).isTrue(),
                () -> assertThat(compared(read)).containsExactly("status = 0", "name not like 1", "kind not in 2",
                        "Placed between 3"),
                () -> assertThat(read.getComparisons().get(1).isLoose()).isTrue(),
                () -> assertThat(read.getJoins()).hasSize(1),
                () -> assertThat(read.getSoleKey()).isNull());
    }

    @Test
    void readsAnInsertsValuesByNameAndByPosition() {
        final ReadStatement named = StatementReader.read("INSERT INTO orders(id, status, note) VALUES(?, lower(?), ?)");
        final ReadStatement positional = StatementReader.read("INSERT INTO book_info VALUES(NULL, ?, now(), ?)");
        assertAll(
                () -> assertThat(named.getValues().getColumns()).containsExactly("id", "status", "note"),
                () -> assertThat(compared(named)).containsExactly("id value 0", "note value 2"),
                () -> assertThat(named.getValues().getPositional()).isZero(),
                () -> assertThat(positional.getTables()).containsExactly("book_info"),
                () -> assertThat(positional.getValues().getPositional()).isEqualTo(4),
                () -> assertThat(positional.getValues().getNulls()).containsExactly(0),
                () -> assertThat(positional.getValues().placeholderAt(3)).isEqualTo(1),
                () -> assertThat(positional.getValues().placeholderAt(2)).isNull());
    }

    @Test
    void findsAColumnComparedAloneInAWhereClause() {
        assertAll(
                () -> assertThat(StatementReader.read("DELETE FROM t WHERE id = ?").getSoleKey().getColumn())
                        .isEqualTo("id"),
                () -> assertThat(StatementReader.read("SELECT * FROM t x WHERE x.id = ? FOR UPDATE").getSoleKey()
                        .getQualifier()).isEqualTo("x"),
                () -> assertThat(StatementReader.read("UPDATE t SET a = ? WHERE id = ? AND b IS NULL").getSoleKey())
                        .isNull(),
                () -> assertThat(StatementReader.read("INSERT INTO t VALUES(?) WHERE id = ?").getSoleKey()).isNull(),
                () -> assertThat(StatementReader.read("SELECT a FROM t").getSoleKey()).isNull());
    }

    @Test
    void leavesOutWhatTheStatementMakesAndSequences() {
        final ReadStatement created = StatementReader.read("CREATE TABLE IF NOT EXISTS audit(id BIGINT, at TIMESTAMP)");
        final ReadStatement cte = StatementReader.read("WITH recent AS(SELECT id FROM orders) SELECT r.id, NEXT"
                + " VALUE FOR order_ids, s.nextval FROM recent r, lines l");
        assertAll(
                () -> assertThat(created.getMade()).containsExactly("audit"),
                () -> assertThat(created.getTables()).isEmpty(),
                () -> assertThat(cte.getMade()).containsExactly("recent"),
                () -> assertThat(cte.getTables()).containsExactly("orders", "lines"),
                () -> assertThat(columns(cte)).containsExactly("id", "r.id"));
    }
}
