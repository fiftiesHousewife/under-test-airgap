package io.github.fiftieshousewife.airgap.dialectcontracts;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

// Layer 3: each corpus, replayed into a real Postgres and into H2 through the flipper, leaves the same tables,
// columns, keys, indexes, sequences, seeded rows and record of changes, but for the differences approved. A new
// difference, or one gone, shows for a person to read. Needs a real Postgres, so shared memory, which some sandboxes
// refuse.
class EquivalenceContractTest {

    private static RealPostgres postgres;

    @BeforeAll
    static void start() throws IOException {
        postgres = RealPostgres.started();
    }

    @AfterAll
    static void stop() throws IOException {
        postgres.close();
    }

    @TestFactory
    Stream<DynamicTest> eachCorpusLeavesWhatTheRealDatabaseDoesButForTheApprovedDifferences() {
        final Approved approved = Contracts.approved();
        return Contracts.corpora().stream().map(corpus -> DynamicTest.dynamicTest(corpus.getName(), () -> {
            final List<String> real;
            try (Replay replay = Replay.into(corpus, postgres.newDatabase(corpus.getName()))) {
                real = replay.snapshot();
            }
            try (Replay replay = Replay.intoH2(corpus)) {
                assertThat(approved.check(corpus.getName() + "/differences.txt",
                        Differences.between(real, replay.snapshot()))).isNull();
            }
        }));
    }
}
