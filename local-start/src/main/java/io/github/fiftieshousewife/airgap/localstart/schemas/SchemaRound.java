package io.github.fiftieshousewife.airgap.localstart.schemas;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Checked;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.StatementChecks;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Verdicts;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedTable;
import io.github.fiftieshousewife.airgap.localstart.settings.Dialects;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.starting.Exerciser;
import io.github.fiftieshousewife.airgap.localstart.starting.Round;
import io.github.fiftieshousewife.airgap.localstart.starting.StartResult;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * After each start, ready or not, infers the schema of each database whose schema the loop infers (see {@link
 * SchemaFiles}) from all the SQL the application has been recorded sending to it since the loop began (see {@link
 * Inference}), and writes it, with a made-up row a table, as the loop's schema file, which H2 standing in for the
 * database makes from the next start on; and checks every statement recorded against it in H2, columns H2 names as
 * missing added (see {@link SchemaPasses}), the verdict written for a reviewer (see {@link Verdicts}). A schema that
 * changed has the loop start again; one that didn't, or with no table yet, doesn't.
 */
@Builder
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own files, in its folder")
public final class SchemaRound implements Round {

    public static final String LAUNCH_MARK = "{\"line\":\"launch\"}";
    private static final int REJECTED_SHOWN = 5;

    private final List<ExternalSystem> systems;
    private final SchemaFiles files;
    private final File record;
    private final StatementChecks checks;
    private final Verdicts verdicts;
    @Builder.Default
    private final List<MappedTable> mapped = Collections.emptyList();
    private final Map<String, SchemaPasses> passes = new HashMap<>();

    /**
     * @param before what to do before each launch
     * @param report the launch's report
     * @return that, then a line in the record of the SQL sent saying a launch begins, so what was refused in an
     *     earlier launch, before its schema had a table, can be told from what still fails
     */
    public static Exerciser markingEachLaunch(final Exerciser before, final File report) {
        return () -> {
            before.run();
            final File record = recordOf(report);
            Files.createDirectories(record.getAbsoluteFile().getParentFile().toPath());
            Files.write(record.toPath(), Collections.singletonList(LAUNCH_MARK), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        };
    }

    /**
     * @param report the start's report
     * @return the agent's record of the SQL the start sent, beside it
     */
    public static File recordOf(final File report) {
        final String name = report.getName();
        final String stem = name.endsWith(".jsonl") ? name.substring(0, name.length() - ".jsonl".length()) : name;
        return new File(report.getAbsoluteFile().getParentFile(), stem + "-sql.jsonl");
    }

    @Override
    public List<String> build(final StartResult result) throws IOException, InterruptedException {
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

    // A line saying what was inferred for the system, and how its check went, or null if nothing new was
    private String infer(final ExternalSystem system) throws IOException, InterruptedException {
        final File file = files.inferred(system);
        final SchemaPasses schema = passesOf(system, file);
        final String before = text(file);
        final Recorded recorded = Recorded.read(Collections.singletonList(record.toPath()), schema.getDialect());
        final InferredSchema inferred = schema.infer(recorded);
        if (schema.getChecked() != null && verdicts != null) {
            verdicts.add(system.getId(), schema.getChecked(), recorded);
        }
        return inferred.getTables().isEmpty() || text(file).equals(before) ? null
                : system.getId() + ": " + SchemaDdl.summary(inferred) + checked(schema.getChecked(), recorded) + ", in "
                        + file;
    }

    // The system's passes, kept from the starts before, or new ones
    private SchemaPasses passesOf(final ExternalSystem system, final File file) throws IOException {
        final SchemaPasses kept = passes.get(system.getId());
        if (kept != null) {
            return kept;
        }
        final SchemaPasses made = SchemaPasses.builder().dialect(Dialects.of(system)).file(file)
                .changelog(files.changelog(system)).checks(checks).kept(KeptRows.read(files.rows(system)))
                .mapped(mapped).leavingOutExistingTables(true).build();
        passes.put(system.getId(), made);
        return made;
    }

    // How many statements compiled in H2, and the first few that didn't, with the code that sent each and H2's reason
    private static String checked(final Checked checked, final Recorded recorded) {
        if (checked == null) {
            return "; not checked in H2";
        }
        final List<String> rejected = checked.getRejected();
        final int skipped = checked.getSkipped().size();
        final StringBuilder said = new StringBuilder("; " + (checked.getIds().size() - rejected.size() - skipped)
                + " of " + checked.getIds().size() + " statements compile in H2" + (skipped == 0 ? ""
                : ", " + skipped + " skipped by the stand-in's rules") + " (" + Verdicts.FILE + ")");
        rejected.stream().limit(REJECTED_SHOWN).forEach(id -> said.append("\n    rejected: ")
                .append(recorded.getStatements().get(id).getCaller()).append(": ").append(checked.messageOf(id)));
        return said.toString();
    }

    private static String text(final File file) throws IOException {
        return TextFiles.readOr(file, "");
    }
}
