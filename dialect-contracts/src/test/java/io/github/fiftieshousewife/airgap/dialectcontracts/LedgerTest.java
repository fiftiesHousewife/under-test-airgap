package io.github.fiftieshousewife.airgap.dialectcontracts;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

// A ledger lists each change and how it ran, with what the rules did to its statements beneath it, each statement
// on one line and cut short; what was told outside any change listed comes last, under where it came.
class LedgerTest {

    @Test
    void listsWhatTheRulesDidUnderEachChange() {
        final Ledger ledger = new Ledger();
        ledger.record("CREATE TABLE databasechangelog (id INT)", "rewritten by x => y");
        ledger.starts("a.xml::1::me");
        ledger.record("CREATE INDEX\n   CONCURRENTLY i ON t (c)", "rewritten by CONCURRENTLY => ");
        assertThat(ledger.lines(Arrays.asList("a.xml::1::me EXECUTED", "a.xml::2::me MARK_RAN"))).containsExactly(
                "a.xml::1::me EXECUTED",
                "    rewritten by CONCURRENTLY =>  | CREATE INDEX CONCURRENTLY i ON t (c)",
                "a.xml::2::me MARK_RAN",
                "(before any change) (not a change the corpus lists)",
                "    rewritten by x => y | CREATE TABLE databasechangelog (id INT)");
    }
}
