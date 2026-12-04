package io.github.fiftieshousewife.airgap.dialects.probes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;

// What H2 itself does with a transaction, which the transaction model compares with each database's: a statement that
// fails rolls back only itself; a table made commits the work before it, as Oracle's DDL does and SQL Server's
// doesn't; BEGIN TRANSACTION is a statement H2 reads; and a string of statements in one execute all run, with one
// count back.
class TransactionsProbe {

    private static int rows(final Connection connection) throws SQLException {
        return Integer.parseInt(Probe.answer(connection, "SELECT COUNT(*) FROM books"));
    }

    @Test
    void rollsBackOnlyTheStatementThatFailedAndCommitsAtATableMade() throws SQLException {
        try (Connection h2 = Probe.connect("Regular")) {
            Probe.run(h2, "CREATE TABLE books (id INT PRIMARY KEY)");
            h2.setAutoCommit(false);
            Probe.run(h2, "INSERT INTO books VALUES (1)");
            final int duplicate = Probe.refusal(h2, "INSERT INTO books VALUES (1)");
            final int afterFailing = rows(h2);
            Probe.run(h2, "INSERT INTO books VALUES (2)");
            Probe.run(h2, "CREATE TABLE authors (id INT)");
            h2.rollback();
            assertAll(
                    () -> assertThat(duplicate).isNotZero(),
                    () -> assertThat(afterFailing).isEqualTo(1),
                    () -> assertThat(rows(h2)).isEqualTo(2));
        }
    }

    @Test
    void readsBeginTransactionAndRunsEveryStatementOfAString() throws SQLException {
        try (Connection h2 = Probe.connect("MSSQLServer"); Statement statement = h2.createStatement()) {
            Probe.run(h2, "CREATE TABLE books (id INT)");
            final int begin = Probe.refusal(h2, "BEGIN TRANSACTION");
            final boolean autoCommitAfterBegin = h2.getAutoCommit();
            h2.rollback();
            h2.setAutoCommit(true);
            statement.execute("INSERT INTO books VALUES (1); INSERT INTO books VALUES (2)");
            assertAll(
                    () -> assertThat(begin).isZero(),
                    () -> assertThat(autoCommitAfterBegin).isFalse(),
                    () -> assertThat(statement.getUpdateCount()).isEqualTo(1),
                    () -> assertThat(rows(h2)).isEqualTo(2));
        }
    }
}
