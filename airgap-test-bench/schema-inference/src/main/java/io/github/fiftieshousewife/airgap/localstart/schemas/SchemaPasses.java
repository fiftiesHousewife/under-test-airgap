package io.github.fiftieshousewife.airgap.localstart.schemas;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Checked;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.StatementChecks;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedTable;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.Builder;

// One database's schema, inferred and checked in passes, kept across the loop's starts: inferred from all the SQL
// recorded, written with a made-up row a table, and every statement checked against it in H2; columns H2 names as
// missing are added, and it is written and checked again, up to five passes. What the last check said goes with the
// file as written. Beside it, if given, the same schema as a Liquibase changelog (see SchemaChangelog), and every piece
// of evidence for each column's type, with the type chosen, as JSON.
@Builder
final class SchemaPasses {

    private static final int PASSES = 5;
    private static final String EVIDENCE_SCHEMA = "https://github.com/fiftieshousewife/under-test-airgap/schema/"
            + "airgap-schema-evidence.schema.json";

    private final String dialect;
    private final File file;
    private final File changelog;
    private final File evidence;
    private final StatementChecks checks;
    private final KeptRows kept;
    @Builder.Default
    private final List<MappedTable> mapped = Collections.emptyList();
    private final boolean leavingOutExistingTables;
    private final NamedByH2 named = new NamedByH2();
    private final Set<String> written = new HashSet<>();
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
            schema.leaveOut(notWritten(ExistingTables.on(recorded)));
        }
        return schema;
    }

    // The tables found already there that this schema didn't make: one it wrote, which the application's statements
    // then ran on without error, is still its own
    private Set<String> notWritten(final Set<String> existing) {
        final Set<String> theirs = new HashSet<>(existing);
        theirs.removeAll(written);
        return theirs;
    }

    private void write(final InferredSchema schema) throws IOException {
        schema.getTables().forEach(table -> written.add(table.getName().toLowerCase(Locale.ROOT)));
        final String rows = SampleRows.of(schema, kept);
        TextFiles.write(file, SchemaDdl.of(schema, dialect) + rows);
        if (changelog != null) {
            TextFiles.write(changelog, SchemaChangelog.of(schema, dialect, rows));
        }
        if (evidence != null) {
            final Map<String, Object> written = new LinkedHashMap<>();
            written.put("$schema", EVIDENCE_SCHEMA);
            written.putAll(schema.described(dialect));
            TextFiles.write(evidence, JsonWriting.of(written));
        }
    }
}
