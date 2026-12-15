package io.github.fiftieshousewife.airgap.dialectcontracts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import liquibase.changelog.ChangeSet;
import liquibase.changelog.visitor.ChangeExecListener;
import org.junit.jupiter.api.Test;

// The listener tells the ledger each changeset that starts, by the name Liquibase stores it under, and answers the
// object methods as any object does, so Liquibase can keep it in a set
class ChangeStartsTest {

    @Test
    void tellsTheLedgerEachChangesetThatStarts() {
        final Ledger ledger = new Ledger();
        final ChangeExecListener listener = ChangeStarts.telling(ledger);
        listener.willRun(new ChangeSet("1", "me", false, false, "a.xml", null, null, null), null, null, null);
        listener.willRun((ChangeSet) null, null, null, null);
        listener.ran(new ChangeSet("2", "me", false, false, "a.xml", null, null, null), null, null, null);
        ledger.record("CREATE TABLE t (id INT)", "rewritten by x => y");
        assertThat(ledger.lines(Collections.singletonList("a.xml::1::me EXECUTED")))
                .containsExactly("a.xml::1::me EXECUTED", "    rewritten by x => y | CREATE TABLE t (id INT)");
    }

    @Test
    void answersTheObjectMethods() {
        final ChangeExecListener listener = ChangeStarts.telling(new Ledger());
        final ChangeExecListener other = ChangeStarts.telling(new Ledger());
        assertAll(
                () -> assertThat(listener.equals(other)).isFalse(),
                () -> assertThat(listener.hashCode()).isEqualTo(System.identityHashCode(listener)),
                () -> assertThat(listener).hasToString("the ledger's changeset listener"));
    }
}
