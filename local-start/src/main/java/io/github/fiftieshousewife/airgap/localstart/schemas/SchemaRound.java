package io.github.fiftieshousewife.airgap.localstart.schemas;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.Round;
import io.github.fiftieshousewife.airgap.localstart.StartResult;
import io.github.fiftieshousewife.airgap.localstart.databases.DialectStandIns;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * After each start, ready or not, infers the schema of each database whose schema the loop infers (see
 * {@link SchemaFiles}) from all the SQL the application has been recorded sending to it since the loop began (see
 * {@link Inference}), and writes it, with a made-up row a table, as the loop's schema file, which H2 standing in for
 * the database makes from the next start on. A schema that changed has the loop start again; one that didn't, or with
 * no table yet, doesn't.
 */
@Builder
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own files, in its folder")
public final class SchemaRound implements Round {

    private final List<ExternalSystem> systems;
    private final SchemaFiles files;
    private final File record;

    /**
     * @param report the start's report
     * @return the agent's record of the SQL the start sent, beside it
     */
    public static File recordOf(final File report) {
        return new File(report.getAbsoluteFile().getParentFile(),
                report.getName().replaceFirst("\\.jsonl$", "") + "-sql.jsonl");
    }

    @Override
    public List<String> build(final StartResult result) throws IOException {
        final List<String> built = new ArrayList<>();
        for (final ExternalSystem system : record.isFile() ? systems : Collections.<ExternalSystem>emptyList()) {
            final String line = infer(system);
            if (line != null) {
                built.add(line);
            }
        }
        return built;
    }

    @Override
    public String saying() {
        return "inferred a database's schema from the SQL the application sent, for a person to review, for:";
    }

    // A line saying what was inferred for the system, or null if nothing new was
    private String infer(final ExternalSystem system) throws IOException {
        final String dialect = DialectStandIns.dialectOf(system);
        final InferredSchema schema = Inference.of(Recorded.read(Collections.singletonList(record.toPath()), dialect));
        final File file = files.inferred(system);
        final String text = SchemaDdl.of(schema, dialect) + SampleRows.of(schema);
        if (schema.getTables().isEmpty() || file.isFile()
                && text.equals(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8))) {
            return null;
        }
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
        return system.getId() + ": " + SchemaDdl.summary(schema) + ", in " + file;
    }
}
