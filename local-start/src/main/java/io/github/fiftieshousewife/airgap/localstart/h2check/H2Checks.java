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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * An attempt's checks of the SQL the application sent in H2, run by the start's own java with H2 on its class path:
 * after each start, the schema round for each database whose schema the loop infers; after the attempt, the verdict
 * of the run itself for each other database H2 stands in for (see {@link OwnSchemaChecks}). Both write
 * {@link Verdicts#FILE}.
 */
@Builder
public final class H2Checks {

    private static final Pattern H2_JAR = Pattern.compile("h2-(\\d[\\w.-]*)\\.jar");

    private final List<String> start;
    private final ServerLibraries libraries;
    private final File root;
    private final File project;
    private final File folder;
    private final File report;
    private final int timeLimitSeconds;
    private final String application;

    /**
     * @param systems the attempt's systems, of which only those whose schema the loop infers are inferred
     * @param mapped the tables the application's entities and mapping files name
     * @return the round inferring their schemas after each start
     */
    public Round schemaRound(final List<ExternalSystem> systems, final List<MappedTable> mapped) {
        final SchemaFiles files = new SchemaFiles(root, project, folder);
        return SchemaRound.builder().systems(systems.stream().filter(files::infers).collect(Collectors.toList()))
                .files(files).record(SchemaRound.recordOf(report)).checks(statementChecks())
                .verdicts(new Verdicts(folder)).mapped(mapped).application(application).build();
    }

    /**
     * @param systems the attempt's systems
     * @return a line for each other database H2 stands in for, saying how its check went
     * @throws IOException if the record can't be read or the verdicts written
     */
    public List<String> ownSchemas(final List<ExternalSystem> systems) throws IOException {
        return OwnSchemaChecks.builder().h2(h2Version()).files(new SchemaFiles(root, project, folder))
                .verdicts(new Verdicts(folder)).record(SchemaRound.recordOf(report)).application(application).build()
                .run(systems);
    }

    // H2's version, from its jar's name, as h2-2.5.252.jar; unknown if the start has no H2
    private String h2Version() {
        return H2Jars.of(start, libraries).stream().map(File::getName).map(H2Checks::versionIn)
                .filter(version -> !version.isEmpty()).findFirst().orElse("unknown");
    }

    static String versionIn(final String jar) {
        final Matcher version = H2_JAR.matcher(jar);
        return version.matches() ? version.group(1) : "";
    }

    private StatementChecks statementChecks() {
        return StatementChecks.builder().command(CheckCommand.of(start, H2Jars.of(start, libraries))).root(root)
                .timeLimitSeconds(timeLimitSeconds).build();
    }
}
