package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.choosing.CallToUnknownSystem;
import io.github.fiftieshousewife.airgap.localstart.choosing.Choosing;
import io.github.fiftieshousewife.airgap.localstart.classpath.ClassPathResources;
import io.github.fiftieshousewife.airgap.localstart.classpath.Places;
import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.databases.DatabaseServers;
import io.github.fiftieshousewife.airgap.localstart.databases.DialectStandIns;
import io.github.fiftieshousewife.airgap.localstart.databases.H2Jars;
import io.github.fiftieshousewife.airgap.localstart.databases.ServerLaunch;
import io.github.fiftieshousewife.airgap.localstart.databases.ServerLibraries;
import io.github.fiftieshousewife.airgap.localstart.explore.Explorer;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaRound;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.CheckCommand;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.StatementChecks;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Verdicts;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.HbmMappings;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedTable;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.Profiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.SchemaSources;
import io.github.fiftieshousewife.airgap.localstart.servers.AnswerRound;
import io.github.fiftieshousewife.airgap.localstart.servers.Exchanges;
import io.github.fiftieshousewife.airgap.localstart.servers.GeneratedAnswers;
import io.github.fiftieshousewife.airgap.localstart.servers.GeneratorCommand;
import io.github.fiftieshousewife.airgap.localstart.servers.ParsedRequest;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.starting.ProcessStarter;
import io.github.fiftieshousewife.airgap.localstart.starting.Round;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * One run of the loop, as the Gradle plugin and the Maven plugin both make it: the stand-in servers and database
 * servers started for its length, each start the build tool's start command, its profile, generator's files, start log,
 * exercise log and inferred schemas in its folder; the record of the SQL sent cleared before the first start. The
 * libraries are how the build tool fetches what a database server runs on.
 */
@Builder(toBuilder = true)
public final class LoopRun implements Attempts.Attempt {

    private final LocalStartSettings settings;
    private final File root;
    private final List<String> command;
    private final File directory;
    private final Map<String, String> environment;
    private final File report;
    private final File folder;
    @Builder.Default
    private final ServerLibraries libraries = ServerLibraries.none();
    @Builder.Default
    private final Progress progress = Progress.NONE;

    /**
     * @return how the loop ended, after any attempts again with stand-ins it chose itself
     * @throws IOException if a stand-in or database server can't start, or the loop's files can't be read or written
     * @throws InterruptedException if the build is stopped
     * @throws IllegalArgumentException if the start's report isn't in the loop's folder, or a Spring application
     *     wouldn't read the stand-ins the loop gives it as settings
     */
    public Outcome run() throws IOException, InterruptedException {
        final Outcome ended = Attempts.untilNothingMoreChosen(this);
        progress.ended(ended.isFinished() ? "finished" : "stopped", ended.endingRows());
        return ended;
    }

    @Override
    public LoopRun withChosenFor(final List<RefusedCall> calls) throws IOException {
        final List<ExternalSystem> chosen = Choosing.builder().settings(settings).root(root).folder(folder)
                .progress(progress).build().choose(calls.stream().map(call -> new CallToUnknownSystem(call.getKind(),
                        call.getTarget(), call.getStack())).collect(Collectors.toList()));
        return chosen.isEmpty() ? null : toBuilder().settings(settings.withChosen(chosen)).build();
    }

    @Override
    public Outcome attempt() throws IOException, InterruptedException {
        Attempts.requireReportInFolder(folder, report);
        final SchemaFiles schemas = new SchemaFiles(root, folder);
        final List<String> start = DialectStandIns.writeRedirects(settings, report, schemas)
                ? DialectStandIns.withH2(command, libraries) : command;
        Files.deleteIfExists(SchemaRound.recordOf(report).toPath());
        final List<Resource> files = ClassPathResources.of(Places.of(start, root),
                name -> SchemaSources.wants(name) || HbmMappings.wants(name) || Explorer.reads(name));
        final List<MappedTable> mapped = HbmMappings.of(files);
        final Profiles profiles = Profiles.of(start, environment, files);
        LocalProfile.checkActive(settings.getSystems(), profiles, files);
        final Outcome outcome = loop(start, schemaRound(schemas, start, mapped), starter(start, files));
        final List<String> starts = new ArrayList<>(outcome.getStarts());
        starts.add(0, SchemaSources.verdict(SchemaSources.of(files, profiles), mapped));
        return new Outcome(outcome.isFinished(), outcome.getMessage(), starts, outcome.getStandIns(),
                outcome.getUnknownSystemCalls());
    }

    // The loop itself, with its servers for its length
    private Outcome loop(final List<String> start, final Round schemaRound, final ProcessStarter starter)
            throws IOException, InterruptedException {
        try (StandInServers servers = StandInServers.start(settings, root,
                Exchanges.into(new File(folder, Exchanges.FILE), Clock.systemUTC()));
                DatabaseServers databases = DatabaseServers.start(settings, ServerLaunch.builder()
                        .java(command.get(0)).libraries(libraries).folder(folder)
                        .schemas(new SchemaFiles(root, folder)).build())) {
            return LocalStart.builder().standIns(new StandIns(settings, servers, databases))
                    .maxStarts(settings.getMaxStarts())
                    .report(report).profile(new File(folder, "application-local.properties"))
                    .rounds(Arrays.asList(schemaRound, AnswerRound.builder().servers(servers)
                            .parsed(ParsedRequest.fileFor(report)).folder(folder)
                            .answers(new GeneratedAnswers(GeneratorCommand.of(start, folder), folder)).build()))
                    .localPorts(localPorts(servers, databases)).progress(progress)
                    .starter(starter.toBuilder().before(databases::fresh).build()).build().run();
        }
    }

    private Round schemaRound(final SchemaFiles schemas, final List<String> start, final List<MappedTable> mapped) {
        final List<ExternalSystem> inferred = new ArrayList<>();
        settings.getSystems().stream().filter(schemas::infers).forEach(inferred::add);
        return SchemaRound.builder().systems(inferred).files(schemas).record(SchemaRound.recordOf(report))
                .checks(StatementChecks.builder().command(CheckCommand.of(start, H2Jars.of(start, libraries)))
                        .root(root).timeLimitSeconds(settings.getTimeLimitSeconds()).build())
                .verdicts(new Verdicts(folder)).mapped(mapped).build();
    }

    private LocalPorts localPorts(final StandInServers servers, final DatabaseServers databases) {
        final Set<Integer> opened = new HashSet<>(servers.ports());
        opened.addAll(databases.ports());
        return new LocalPorts(opened, settings.getLocalPorts());
    }

    private ProcessStarter starter(final List<String> start, final List<Resource> files) {
        return ProcessStarter.builder().command(start).directory(directory).environment(environment)
                .readyLog(settings.getReadyLog()).timeLimitSeconds(settings.getTimeLimitSeconds())
                .settleSeconds(settings.getSettleSeconds()).log(new File(folder, "start.log"))
                .exercise(Exercisers.builder().settings(settings).root(root).folder(folder).report(report).files(files)
                        .progress(progress).build().inTurn()).build();
    }
}
