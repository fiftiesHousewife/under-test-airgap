package io.github.fiftieshousewife.airgap.dialectcontracts;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

// Layer 3: each corpus, replayed into H2 through the dialect rules, leaves what it left in a real Postgres, as recorded in
// approved/<corpus>/postgres-schema.txt (tables, columns, keys, indexes, sequences, seeded rows, record of changes),
// but for the differences approved. Needs no database: a real Postgres only records the schema
// (RealSchemaRecordingTest).
class EquivalenceContractTest {

    @TestFactory
    Stream<DynamicTest> eachCorpusLeavesWhatTheRealDatabaseDidButForTheApprovedDifferences() {
        final Approved approved = Contracts.approved();
        return Contracts.onPostgres().stream().map(corpus -> DynamicTest.dynamicTest(corpus.getName(), () -> {
            final List<String> real = approved.recorded(corpus.getName() + "/" + RealSchemaRecordingTest.FILE);
            assertThat(real).as("no schema recorded from a real Postgres for " + corpus.getName()
                    + ": run with -PrecordRealSchemas where Postgres can start").isNotNull();
            try (Replay replay = Replay.intoH2(corpus)) {
                assertThat(approved.check(corpus.getName() + "/differences.txt",
                        Differences.between(real, replay.snapshot()))).isNull();
            }
        }));
    }
}
