package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.ArrayList;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

// A transaction holds the tables its connection wrote with autocommit off until a commit, a rollback, autocommit set
// on, or the connection closing ends it; COMMIT and ROLLBACK sent as SQL end it too, but not a rollback to a savepoint
class TransactionTest {

    private static Transaction writing(final String table) {
        final Transaction transaction = new Transaction();
        transaction.called("setAutoCommit", false);
        transaction.wrote(table);
        return transaction;
    }

    @Test
    void holdsWhatItWroteUntilItEnds() {
        final Transaction open = writing("shop/orders");
        final boolean heldWhileOpen = open.holds("shop/orders");
        assertAll(
                () -> assertThat(heldWhileOpen).isTrue(),
                () -> assertThat(open.called("getAutoCommit")).isEmpty(),
                () -> assertThat(open.called("commit")).containsExactly("shop/orders"),
                () -> assertThat(open.holds("shop/orders")).isFalse());
    }

    @Test
    void endsOnEachWayATransactionEnds() {
        assertAll(
                () -> assertThat(writing("a/b").called("rollback")).containsExactly("a/b"),
                () -> assertThat(writing("a/b").called("close")).containsExactly("a/b"),
                () -> assertThat(writing("a/b").called("setAutoCommit", true)).containsExactly("a/b"),
                () -> assertThat(writing("a/b").called("setAutoCommit", false)).isEmpty());
    }

    @Test
    void holdsNothingWrittenWithAutocommitOn() {
        final Transaction autocommitted = new Transaction();
        autocommitted.wrote("a/b");
        assertThat(autocommitted.holds("a/b")).isFalse();
    }

    @Test
    void tellsACommitOrRollbackSentAsSql() {
        assertAll(
                () -> assertThat(Transaction.endedBy("  COMMIT")).isEqualTo("commit"),
                () -> assertThat(Transaction.endedBy("rollback work")).isEqualTo("rollback"),
                () -> assertThat(Transaction.endedBy("ROLLBACK TO SAVEPOINT s1")).isEmpty(),
                () -> assertThat(Transaction.endedBy("select commit_date from t")).isEmpty());
    }

    @Test
    void writesOutTheTableWrittenToBeforeItsFirstWriteInTheTransaction() {
        final Transaction open = writing("a/held");
        assertAll(
                () -> assertThat(open.toWriteOut(new ArrayList<>(Arrays.asList("a/x")), "a/y"))
                        .containsExactly("a/x", "a/y"),
                () -> assertThat(open.toWriteOut(new ArrayList<>(), "a/held")).isEmpty(),
                () -> assertThat(open.toWriteOut(new ArrayList<>(Arrays.asList("a/x")), "a/x"))
                        .containsExactly("a/x"));
    }
}
