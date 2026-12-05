package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.accepting.BuiltFiles;
import io.github.fiftieshousewife.airgap.localstart.choosing.CallToUnknownSystem;
import io.github.fiftieshousewife.airgap.localstart.choosing.Choosing;
import io.github.fiftieshousewife.airgap.localstart.classpath.ClassPathResources;
import io.github.fiftieshousewife.airgap.localstart.classpath.Places;
import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.console.CarriedOnNumbers;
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
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedTables;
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
import io.github.fiftieshousewife.airgap.localstart.starting.SettingsFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Builder;

/** One run of local start, as both plugins make it. The libraries fetch what a database server runs on. */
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
     */
    public Outcome run() throws IOException, InterruptedException {
        final Outcome ended = Attempts.untilNothingMoreChosen(toBuilder().progress(new CarriedOnNumbers(progress))
                .build());
        progress.ended(ended.isFinished() ? "finished" : "stopped", Afterwards.builder().settings(settings).root(root)
                .folder(folder).relaunch(this::attempt).command(command).project(directory).build().rows(ended));
        return ended;
    }

    @Override
    public LoopRun withChosenFor(final List<CallToUnknownSystem> calls) throws IOException {
        final List<ExternalSystem> chosen = Choosing.builder().settings(settings).root(root).folder(folder)
                .progress(progress).build().choose(calls);
        return chosen.isEmpty() ? null : toBuilder().settings(settings.withChosen(chosen)).build();
    }

    @Override
    public Outcome attempt() throws IOException, InterruptedException {
        Attempts.requireReportInFolder(folder, report);
        final List<File> places = Places.of(command, root);
        final List<Resource> files = ClassPathResources.of(places, name -> SchemaSources.wants(name)
                || HbmMappings.wants(name) || Explorer.reads(name));
        final Profiles profiles = Profiles.of(command, environment, files);
        LocalProfile.checkActive(settings.getSystems(), profiles, files);
        final Set<String> makers = SchemaSources.of(files, profiles);
        final LocalStartSettings used = makers.isEmpty() ? settings : settings.withNoSchemaForChosenSystems();
        final SchemaFiles schemas = new SchemaFiles(root, folder);
        final List<String> start = DialectStandIns.writeRedirects(used, report, schemas)
                ? DialectStandIns.withH2(command, libraries) : command;
        Files.deleteIfExists(SchemaRound.recordOf(report).toPath());
        BuiltFiles.clearIn(folder);
        final List<MappedTable> mapped = MappedTables.of(files, places);
        final Outcome outcome = loop(start, schemaRound(used.getSystems().stream().filter(schemas::infers)
                .collect(Collectors.toList()), start, mapped), starter(start, files));
        return withFirstLine(outcome, SchemaSources.verdict(makers, mapped));
    }

    private static Outcome withFirstLine(final Outcome outcome, final String line) {
        final List<String> starts = new ArrayList<>(outcome.getStarts());
        starts.add(0, line);
        return new Outcome(outcome.isFinished(), outcome.getMessage(), starts, outcome.getStandIns(),
                outcome.getUnknownSystemCalls());
    }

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
                    .localPorts(LocalPorts.of(servers, databases, settings.getLocalPorts())).progress(progress)
                    .starter(starter.toBuilder().before(SettingsFiles.putBackBefore(SchemaRound.markingEachLaunch(
                            databases::fresh, report), directory)).build()).build().run();
        }
    }

    private Round schemaRound(final List<ExternalSystem> inferred, final List<String> start,
            final List<MappedTable> mapped) {
        return SchemaRound.builder().systems(inferred).files(new SchemaFiles(root, folder))
                .record(SchemaRound.recordOf(report))
                .checks(StatementChecks.builder().command(CheckCommand.of(start, H2Jars.of(start, libraries)))
                        .root(root).timeLimitSeconds(settings.getTimeLimitSeconds()).build())
                .verdicts(new Verdicts(folder)).mapped(mapped).build();
    }

    private ProcessStarter starter(final List<String> start, final List<Resource> files) {
        return ProcessStarter.builder().command(start).directory(directory).environment(environment)
                .readyLog(settings.getReadyLog()).timeLimitSeconds(settings.getTimeLimitSeconds())
                .settleSeconds(settings.getSettleSeconds()).log(new File(folder, "start.log"))
                .exercise(Exercisers.builder().settings(settings).root(root).folder(folder).report(report).files(files)
                        .progress(progress).build().inTurn()).build();
    }
}
