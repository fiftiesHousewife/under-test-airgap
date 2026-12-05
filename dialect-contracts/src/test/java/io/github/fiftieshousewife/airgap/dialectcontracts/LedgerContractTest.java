package io.github.fiftieshousewife.airgap.dialectcontracts;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

// Layer 2: each corpus, replayed through the dialect rules into H2, runs every change, and what happened to each
// change and to each statement the rules touched is what was approved. A rule firing somewhere new, a statement no
// longer needing one, or an H2 that takes or refuses something new, shows here as a difference for a person to read.
class LedgerContractTest {

    @TestFactory
    Stream<DynamicTest> eachCorpusRunsOnTheDialectRulesAsApproved() {
        final Approved approved = Contracts.approved();
        return Contracts.corpora().stream().map(corpus -> DynamicTest.dynamicTest(corpus.getName(), () -> {
            try (Replay replay = Replay.intoH2(corpus)) {
                assertThat(approved.check(corpus.getName() + "/ledger.txt", replay.ledger())).isNull();
            }
        }));
    }
}
