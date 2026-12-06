package io.github.fiftieshousewife.airgap.localstart.h2check;

import io.github.fiftieshousewife.airgap.localstart.databases.DialectStandIns;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.CheckSummary;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Checked;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.StatementChecks;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Verdicts;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.settings.Dialects;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * After an attempt, checks the SQL recorded for each database H2 stands in for whose schema the loop doesn't infer:
 * against its kept schema, or, where the application's own migrations make it, from nothing, the migrations' own
 * statements making it as they are run again in the order the application sent them. Each verdict goes into
 * {@link Verdicts#FILE}, and a line says how many statements compile in H2.
 */
@Builder
public final class OwnSchemaChecks {

    private final StatementChecks checks;
    private final Verdicts verdicts;
    private final SchemaFiles files;
    private final File record;

    /**
     * @param systems the loop's systems
     * @return a line for each checked, saying how its check went
     * @throws IOException if the record or the check's files can't be read or written
     * @throws InterruptedException if the build is stopped
     */
    public List<String> run(final List<ExternalSystem> systems) throws IOException, InterruptedException {
        final List<String> said = new ArrayList<>();
        for (final ExternalSystem system : record.isFile() ? systems : Collections.<ExternalSystem>emptyList()) {
            said.addAll(isChecked(system) ? check(system) : Collections.<String>emptyList());
        }
        return said;
    }

    private boolean isChecked(final ExternalSystem system) {
        return DialectStandIns.APPROACH.equals(system.getApproach()) && !files.infers(system);
    }

    // How the system's check went, as a line, or none if nothing was recorded in its dialect
    private List<String> check(final ExternalSystem system) throws IOException, InterruptedException {
        final String dialect = Dialects.of(system);
        final Recorded recorded = Recorded.read(Collections.singletonList(record.toPath()), dialect);
        if (recorded.getStatements().isEmpty()) {
            return Collections.emptyList();
        }
        final File kept = files.of(system);
        final Checked checked = checks.run(dialect, startingFrom(kept, files.checked(system)), recorded);
        if (checked != null) {
            verdicts.add(system.getId(), checked, recorded);
        }
        return Collections.singletonList(system.getId() + ": checked against " + (kept == null
                ? "the schema its own statements make" : kept.getPath()) + CheckSummary.of(checked, recorded));
    }

    // The check's schema: a copy of the kept one, or none, for the statements to make it
    private static File startingFrom(final File kept, final File start) throws IOException {
        Files.createDirectories(start.getAbsoluteFile().getParentFile().toPath());
        if (kept == null) {
            Files.deleteIfExists(start.toPath());
        } else {
            Files.copy(kept.toPath(), start.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        return start;
    }
}
