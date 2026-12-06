package io.github.fiftieshousewife.airgap.localstart.h2check;

import io.github.fiftieshousewife.airgap.localstart.databases.H2Jars;
import io.github.fiftieshousewife.airgap.localstart.databases.ServerLibraries;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaRound;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.CheckCommand;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.StatementChecks;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Verdicts;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedTable;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.starting.Round;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * An attempt's checks of the SQL the application sent in H2, run by the start's own java with H2 on its class path:
 * after each start, the schema round for each database whose schema the loop infers; after the attempt, the check
 * for each other database H2 stands in for (see {@link OwnSchemaChecks}). Both write {@link Verdicts#FILE}.
 */
@Builder
public final class H2Checks {

    private final List<String> start;
    private final ServerLibraries libraries;
    private final File root;
    private final File folder;
    private final File report;
    private final int timeLimitSeconds;

    /**
     * @param systems the attempt's systems, of which only those whose schema the loop infers are inferred
     * @param mapped the tables the application's entities and mapping files name
     * @return the round inferring their schemas after each start
     */
    public Round schemaRound(final List<ExternalSystem> systems, final List<MappedTable> mapped) {
        final SchemaFiles files = new SchemaFiles(root, folder);
        return SchemaRound.builder().systems(systems.stream().filter(files::infers).collect(Collectors.toList()))
                .files(files).record(SchemaRound.recordOf(report)).checks(statementChecks())
                .verdicts(new Verdicts(folder)).mapped(mapped).build();
    }

    /**
     * @param systems the attempt's systems
     * @return a line for each other database H2 stands in for, saying how its check went
     * @throws IOException if the record or the check's files can't be read or written
     * @throws InterruptedException if the build is stopped
     */
    public List<String> ownSchemas(final List<ExternalSystem> systems) throws IOException, InterruptedException {
        return OwnSchemaChecks.builder().checks(statementChecks()).files(new SchemaFiles(root, folder))
                .verdicts(new Verdicts(folder)).record(SchemaRound.recordOf(report)).build().run(systems);
    }

    private StatementChecks statementChecks() {
        return StatementChecks.builder().command(CheckCommand.of(start, H2Jars.of(start, libraries))).root(root)
                .timeLimitSeconds(timeLimitSeconds).build();
    }
}
