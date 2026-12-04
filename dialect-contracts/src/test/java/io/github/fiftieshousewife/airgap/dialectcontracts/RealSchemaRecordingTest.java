package io.github.fiftieshousewife.airgap.dialectcontracts;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

// Records what each corpus leaves in a real Postgres, into approved/<corpus>/postgres-schema.txt, for layer 3 to hold
// H2 to without a database. Runs only with -PrecordRealSchemas, where Postgres can start (it needs System V shared
// memory); CI on Linux, or a maintainer, refreshes the recordings when a corpus changes. Read what changed before
// committing it.
class RealSchemaRecordingTest {

    static final String FILE = "postgres-schema.txt";

    @TestFactory
    Stream<DynamicTest> recordsEachCorpusFromARealPostgres() {
        Assumptions.assumeTrue(Boolean.getBoolean("airgap.recordRealSchemas"),
                "recording only with -PrecordRealSchemas");
        final Approved approved = Contracts.approved();
        return Stream.of(DynamicTest.dynamicTest("every corpus", () -> {
            try (RealPostgres postgres = RealPostgres.started()) {
                for (final Corpus corpus : Contracts.onPostgres()) {
                    try (Replay replay = Replay.into(corpus, postgres.newDatabase(corpus.getName()))) {
                        approved.record(corpus.getName() + "/" + FILE, replay.snapshot());
                    }
                }
            }
            assertThat(approved.recorded("fineract/" + FILE)).isNotEmpty();
        }));
    }
}
