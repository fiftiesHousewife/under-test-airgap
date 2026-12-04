package io.github.fiftieshousewife.airgap.localstart.schemas;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Checked;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.StatementChecks;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedTable;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

// One database's schema, inferred and checked in passes, kept across the loop's starts: inferred from all the SQL
// recorded, written with a made-up row a table, and every statement checked against it in H2; columns H2 names as
// missing are added, and it is written and checked again, up to five passes. What the last check said goes with the
// file as written. Beside it, if given, the same schema as a Liquibase changelog (see SchemaChangelog).
@Builder
final class SchemaPasses {

    private static final int PASSES = 5;

    private final String dialect;
    private final File file;
    private final File changelog;
    private final StatementChecks checks;
    private final KeptRows kept;
    @Builder.Default
    private final List<MappedTable> mapped = Collections.emptyList();
    private final boolean leavingOutExistingTables;
    private final NamedByH2 named = new NamedByH2();
    private Checked checked;

    String getDialect() {
        return dialect;
    }

    // What the last check said, or null if there was none
    Checked getChecked() {
        return checked;
    }

    InferredSchema infer(final Recorded recorded) throws IOException, InterruptedException {
        InferredSchema schema = fresh(recorded);
        checked = null;
        if (schema.getTables().isEmpty()) {
            return schema;
        }
        write(schema);
        for (int pass = 1; checks != null && isNamingMore(recorded, pass); pass++) {
            schema = fresh(recorded);
            write(schema);
        }
        return schema;
    }

    // Checks the schema as written: whether H2 named a column it lacks, and another pass may add it
    private boolean isNamingMore(final Recorded recorded, final int pass) throws IOException, InterruptedException {
        checked = checks.run(dialect, file, recorded);
        return checked != null && pass < PASSES && named.learn(checked, recorded);
    }

    private InferredSchema fresh(final Recorded recorded) {
        final InferredSchema schema = Inference.of(recorded, mapped);
        named.addTo(schema);
        if (leavingOutExistingTables) {
            schema.leaveOut(ExistingTables.on(recorded));
        }
        return schema;
    }

    private void write(final InferredSchema schema) throws IOException {
        final String rows = SampleRows.of(schema, kept);
        TextFiles.write(file, SchemaDdl.of(schema, dialect) + rows);
        if (changelog != null) {
            TextFiles.write(changelog, SchemaChangelog.of(schema, dialect, rows));
        }
    }
}
